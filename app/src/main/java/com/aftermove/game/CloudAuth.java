package com.aftermove.game;

import android.app.Activity;
import android.content.Context;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * Account sign-up and sign-in against the account service. The recovery code is the only credential: it is shown once and the phone never stores it.
 * The session token is kept in TokenStore. An account counts as signed in only after the server answered with an account id AND the token was stored.
 * Not exercised on a device; the service itself answered a live create request.
 */
final class CloudAuth {
    private CloudAuth() {}
    interface Result { void done(boolean ok, String recoveryCode); }

    /** POST json to the account service. Returns the response JSON object, or null on any failure. */
    static org.json.JSONObject post(String endpoint, String path, String body) {
        try {
            if (endpoint == null || !endpoint.startsWith("https://")) return null;
            HttpURLConnection c = (HttpURLConnection) new URL(endpoint + path).openConnection();
            c.setConnectTimeout(8000); c.setReadTimeout(10000); c.setRequestMethod("POST"); c.setDoOutput(true);
            c.setRequestProperty("content-type", "application/json"); c.getOutputStream().write(body.getBytes("UTF-8"));
            if (c.getResponseCode() != 200) return null;
            try (InputStream in = c.getInputStream()) { ByteArrayOutputStream o = new ByteArrayOutputStream(); byte[] b = new byte[4096]; int n; while ((n = in.read(b)) > 0) o.write(b, 0, n); return new org.json.JSONObject(o.toString("UTF-8")); }
        } catch (Exception e) { return null; }
    }

    /** Applies a server answer: stores the token, then marks the account. Returns false (and stores nothing) if the answer is incomplete. */
    static boolean accept(Context c, org.json.JSONObject r) {
        if (r == null) return false;
        String uid = r.optString("account"), tok = r.optString("token");
        if (uid.isEmpty() || tok.isEmpty()) return false;
        if (!TokenStore.put(c, tok)) return false;
        Session.setAccount(c, uid);
        return true;
    }

    static void create(Activity a, Result cb) { run(a, "/acct/create", "{}", true, cb); }
    static void signIn(Activity a, String code, Result cb) {
        org.json.JSONObject o = new org.json.JSONObject();
        try { o.put("recoveryCode", code); } catch (org.json.JSONException e) { cb.done(false, null); return; }
        run(a, "/acct/login", o.toString(), false, cb);
    }
    private static void run(Activity a, String path, String body, boolean wantCode, Result cb) {
        final Context app = a.getApplicationContext();
        new Thread(() -> {
            org.json.JSONObject r = post(CloudConfig.ENDPOINT, path, body);
            boolean ok = accept(app, r);
            String code = ok && wantCode ? r.optString("recoveryCode") : null;
            a.runOnUiThread(() -> cb.done(ok, code));
        }).start();
    }

    /** Uploads waiting events for a signed-in player. Safe to call often; does nothing as a guest. */
    static void drainAsync(Context c) {
        final Context app = c.getApplicationContext();
        if (!CloudConfig.configured() || !Session.hasAccount(app)) return;
        new Thread(() -> { try { CloudSync.drain(app, new HttpTransport(CloudConfig.ENDPOINT), TokenStore.get(app)); } catch (Exception ignored) {} }).start();
    }

    /**
     * Pulls the credits the server made itself (online Wall War rewards) into the one balance on the phone. Everything else stays local and is never
     * pulled back, so nothing is counted twice: ads, login and offline play are already in the local balance. Does nothing as a guest or offline.
     */
    static void pullAsync(Context c, Runnable onChanged) {
        final Context app = c.getApplicationContext();
        if (!CloudConfig.configured() || !Session.hasAccount(app)) return;
        new Thread(() -> {
            try {
                android.content.SharedPreferences sp = app.getSharedPreferences("waimzel_ledger", Context.MODE_PRIVATE);
                long since = sp.getLong("since", 0);
                org.json.JSONObject r = WwApi.call(app, "GET", "/acct/ledger?since=" + since, null);
                org.json.JSONArray a = r.optJSONArray("entries"); if (a == null) return;
                boolean changed = false; long max = since;
                for (int i = 0; i < a.length(); i++) {
                    org.json.JSONObject e = a.getJSONObject(i);
                    if (Wallet.applyServer(app, e.optString("kind"), e.optString("tx"), e.optInt("delta"))) changed = true;
                    max = Math.max(max, e.optLong("id"));
                }
                sp.edit().putLong("since", max).commit();
                if (changed && onChanged != null) new android.os.Handler(android.os.Looper.getMainLooper()).post(onChanged);
            } catch (Exception ignored) { }
        }).start();
    }
}
