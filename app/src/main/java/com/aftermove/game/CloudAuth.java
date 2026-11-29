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


    interface EmailResult { void done(boolean ok, String error); }
    /** Email + password sign-up or sign-in. error is a short code from the server (email_taken, bad_login, bad_password, bad_email, rate_limited) or "network". */
    static void email(Activity a, boolean register, String email, String password, EmailResult cb) {
        final Context app = a.getApplicationContext();
        new Thread(() -> {
            String err = "network"; boolean ok = false;
            try {
                if (CloudConfig.configured()) {
                    org.json.JSONObject o = new org.json.JSONObject(); o.put("email", email); o.put("password", password);
                    HttpURLConnection c = (HttpURLConnection) new URL(CloudConfig.ENDPOINT + (register ? "/acct/email/register" : "/acct/email/login")).openConnection();
                    c.setConnectTimeout(8000); c.setReadTimeout(12000); c.setRequestMethod("POST"); c.setDoOutput(true);
                    c.setRequestProperty("content-type", "application/json"); c.getOutputStream().write(o.toString().getBytes("UTF-8"));
                    int code = c.getResponseCode();
                    InputStream in = code == 200 ? c.getInputStream() : c.getErrorStream();
                    ByteArrayOutputStream bo = new ByteArrayOutputStream(); byte[] b = new byte[4096]; int n; while (in != null && (n = in.read(b)) > 0) bo.write(b, 0, n);
                    org.json.JSONObject r = new org.json.JSONObject(bo.toString("UTF-8"));
                    if (code == 200) { ok = accept(app, r); err = ok ? null : "network"; } else err = r.optString("error", "network");
                }
            } catch (Exception e) { err = "network"; ok = false; }
            final boolean fo = ok; final String fe = err;
            a.runOnUiThread(() -> cb.done(fo, fe));
        }).start();
    }



    interface JsonResult { void done(boolean ok, String error, org.json.JSONObject body); }
    /** Generic call to the account server. bearer: send the stored session token. takeSession: the answer carries a new session (password reset), store it. */
    static void call(Activity a, String method, String path, org.json.JSONObject body, boolean bearer, boolean takeSession, JsonResult cb) {
        final Context app = a.getApplicationContext();
        new Thread(() -> {
            String err = "network"; boolean ok = false; org.json.JSONObject res = null;
            try {
                if (CloudConfig.configured()) {
                    HttpURLConnection c = (HttpURLConnection) new URL(CloudConfig.ENDPOINT + path).openConnection();
                    c.setConnectTimeout(8000); c.setReadTimeout(12000); c.setRequestMethod(method);
                    if (bearer) c.setRequestProperty("authorization", "Bearer " + TokenStore.get(app));
                    if ("POST".equals(method)) { c.setDoOutput(true); c.setRequestProperty("content-type", "application/json"); c.getOutputStream().write((body == null ? "{}" : body.toString()).getBytes("UTF-8")); }
                    int code = c.getResponseCode();
                    InputStream in = code == 200 ? c.getInputStream() : c.getErrorStream();
                    ByteArrayOutputStream bo = new ByteArrayOutputStream(); byte[] b = new byte[4096]; int n; while (in != null && (n = in.read(b)) > 0) bo.write(b, 0, n);
                    res = new org.json.JSONObject(bo.toString("UTF-8"));
                    if (code == 200) { ok = !takeSession || accept(app, res); err = ok ? null : "network"; } else err = res.optString("error", "network");
                }
            } catch (Exception e) { err = "network"; ok = false; }
            final boolean fo = ok; final String fe = err; final org.json.JSONObject fr = res;
            a.runOnUiThread(() -> cb.done(fo, fe, fr));
        }).start();
    }

    /** Google sign-in: sends the Google ID token to the server, which verifies it (signature, issuer, our client id, expiry) and returns the account. */
    static void google(Activity a, String idToken, EmailResult cb) {
        final Context app = a.getApplicationContext();
        new Thread(() -> {
            String err = "network"; boolean ok = false;
            try {
                if (CloudConfig.configured()) {
                    org.json.JSONObject o = new org.json.JSONObject(); o.put("idToken", idToken);
                    HttpURLConnection c = (HttpURLConnection) new URL(CloudConfig.ENDPOINT + "/acct/google").openConnection();
                    c.setConnectTimeout(8000); c.setReadTimeout(12000); c.setRequestMethod("POST"); c.setDoOutput(true);
                    c.setRequestProperty("content-type", "application/json"); c.getOutputStream().write(o.toString().getBytes("UTF-8"));
                    int code = c.getResponseCode();
                    InputStream in = code == 200 ? c.getInputStream() : c.getErrorStream();
                    ByteArrayOutputStream bo = new ByteArrayOutputStream(); byte[] b = new byte[4096]; int n; while (in != null && (n = in.read(b)) > 0) bo.write(b, 0, n);
                    org.json.JSONObject r = new org.json.JSONObject(bo.toString("UTF-8"));
                    if (code == 200) { ok = accept(app, r); err = ok ? null : "network"; } else err = r.optString("error", "network");
                }
            } catch (Exception e) { err = "network"; ok = false; }
            final boolean fo = ok; final String fe = err;
            a.runOnUiThread(() -> cb.done(fo, fe));
        }).start();
    }

    /** Same as drainAsync, but the answer is waited for: when it is done (also on failure) `done` runs on the screen thread, after the balance and the server credits are in. */
    static void drainThen(Activity a, Runnable done) {
        final Context app = a.getApplicationContext();
        new Thread(() -> {
            if (CloudConfig.configured() && Session.hasAccount(app)) {
                try { CloudSync.drain(app, new HttpTransport(CloudConfig.ENDPOINT), TokenStore.get(app)); } catch (Exception ignored) {}
                try { AccountSync.Api api = AccountSync.http(app); if (api != null) { AccountSync.pull(app, api); if (!Wallet.tampered(app)) AccountSync.push(app, api); } } catch (Exception ignored) {}
                pullNow(app);
            }
            a.runOnUiThread(done);
        }).start();
    }

    /** Uploads waiting events for a signed-in player. Safe to call often; does nothing as a guest. */
    static void drainAsync(Context c) {
        final Context app = c.getApplicationContext();
        if (!CloudConfig.configured() || !Session.hasAccount(app)) return;
        new Thread(() -> {
            try { CloudSync.drain(app, new HttpTransport(CloudConfig.ENDPOINT), TokenStore.get(app)); } catch (Exception ignored) {}
            // events first, so the server balance already holds what the phone earned; then the server's copy replaces the phone's and progress goes up
            try { AccountSync.Api api = AccountSync.http(app); if (api != null) { AccountSync.pull(app, api); if (!Wallet.tampered(app)) AccountSync.push(app, api); } } catch (Exception ignored) {}
        }).start();
    }

    /**
     * Pulls the credits the server made itself (online Wall War rewards) into the one balance on the phone. Everything else stays local and is never
     * pulled back, so nothing is counted twice: ads, login and offline play are already in the local balance. Does nothing as a guest or offline.
     */
    static void pullAsync(Context c, Runnable onChanged) {
        final Context app = c.getApplicationContext();
        if (!CloudConfig.configured() || !Session.hasAccount(app)) return;
        new Thread(() -> { if (pullNow(app) && onChanged != null) new android.os.Handler(android.os.Looper.getMainLooper()).post(onChanged); }).start();
    }

    /** The blocking part of pullAsync. True when a server credit changed the balance. */
    static boolean pullNow(Context app) {
        {
            try {
                android.content.SharedPreferences sp = Store.prefs(app, "waimzel_ledger");
                long since = sp.getLong("since", 0);
                org.json.JSONObject r = WwApi.call(app, "GET", "/acct/ledger?since=" + since, null);
                org.json.JSONArray a = r == null ? null : r.optJSONArray("entries"); if (a == null) return false;
                boolean changed = false; long max = since;
                for (int i = 0; i < a.length(); i++) {
                    org.json.JSONObject e = a.getJSONObject(i);
                    if (Wallet.applyServer(app, e.optString("kind"), e.optString("tx"), e.optInt("delta"))) changed = true;
                    max = Math.max(max, e.optLong("id"));
                }
                sp.edit().putLong("since", max).commit();
                return changed;
            } catch (Exception ignored) { return false; }
        }
    }
}
