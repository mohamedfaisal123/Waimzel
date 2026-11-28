package com.aftermove.game;

import android.content.Context;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Keeps the player's data on the server (v0.38). The server holds the truth: coins and diamonds (from validated events only), owned outfits and dances,
 * and the progress snapshot (xp points, worn outfit, nickname, queued boxes). After sign-in the phone pulls and takes the server's copy; changes go up with
 * a revision number, and when the server says the copy is stale the server's version replaces the phone's. A guest has no account and nothing to sync.
 */
public final class AccountSync {
    private AccountSync() {}
    /** The network seam: signed GET and POST of the account Worker, returning the JSON text (also of refused requests) or null when offline. */
    interface Api { String get(String path); String post(String path, String body); }
    private static android.content.SharedPreferences sp(Context c) { return Store.prefs(c, "waimzel_sync"); }
    static int rev(Context c) { return sp(c).getInt("rev", 0); }

    /** Test seam: a fake server. Null in the app. */
    static Api override;
    static Api http(Context c) {
        if (override != null) return override;
        final String token = TokenStore.get(c);
        try { final HttpTransport t = new HttpTransport(CloudConfig.ENDPOINT);
            return new Api() { @Override public String get(String path) { return t.signed("GET", path, token, null); } @Override public String post(String path, String body) { return t.signed("POST", path, token, body); } };
        } catch (Exception e) { return null; }
    }

    /** What the phone sends: progress only. Balances and items are never part of it; the server ignores them anyway. */
    static JSONObject build(Context c) throws org.json.JSONException {
        JSONObject d = new JSONObject();
        d.put("points", (int) Math.min(5000000L, Level.points(c)));
        d.put("worn", Outfits.current(c));
        String nick = PlayerStats.nickname(c); if (nick != null && nick.length() <= 24) d.put("nick", nick);
        return d;
    }

    /** Applies a server snapshot answer ({rev,data,inventory,state}) to this phone. The server's copy wins. */
    static boolean restore(Context c, JSONObject snap) {
        if (snap == null) return false;
        try {
            JSONObject st = snap.optJSONObject("state");
            if (st != null) Wallet.setFromServer(c, st.optInt("coins"), st.optInt("diamonds"));
            JSONObject inv = snap.optJSONObject("inventory");
            if (inv != null) {
                JSONArray o = inv.optJSONArray("outfits"), d = inv.optJSONArray("dances");
                for (int i = 0; o != null && i < o.length(); i++) Outfits.grant(c, o.getInt(i));
                for (int i = 0; d != null && i < d.length(); i++) Dances.unlock(c, d.getInt(i));
            }
            JSONObject data = snap.optJSONObject("data");
            if (data != null) {
                if (data.has("points")) Level.setPoints(c, data.getLong("points"));
                if (data.has("worn")) Outfits.wear(c, data.getInt("worn"));
                if (data.has("nick")) PlayerStats.setNickname(c, data.getString("nick"));
            }
            sp(c).edit().putInt("rev", snap.optInt("rev", 0)).commit();
            return true;
        } catch (org.json.JSONException e) { return false; }
    }

    /** After sign-in or on start: take the server's copy. Returns true when the phone now shows the server's data. */
    static boolean pull(Context c, Api api) {
        if (!Session.hasAccount(c) || api == null) return false;
        try { String r = api.get("/acct/snapshot"); return r != null && restore(c, new JSONObject(r)); } catch (Exception e) { return false; }
    }
    /** Sends the progress snapshot. A stale answer (another phone wrote first) replaces the local copy with the server's. Returns true when the server holds the phone's data. */
    static boolean push(Context c, Api api) {
        if (!Session.hasAccount(c) || api == null) return false;
        try {
            JSONObject body = new JSONObject().put("rev", rev(c)).put("data", build(c));
            String r = api.post("/acct/snapshot", body.toString()); if (r == null) return false;
            JSONObject a = new JSONObject(r);
            if ("stale".equals(a.optString("error"))) { restore(c, a.optJSONObject("snapshot")); return false; }
            if (a.optBoolean("ok")) { sp(c).edit().putInt("rev", a.optInt("rev")).commit(); return true; }
            return false;
        } catch (Exception e) { return false; }
    }
    /** Buys an outfit at the server's price. The answer carries the server's balance and items, which replace the local ones. */
    static boolean buy(Context c, Api api, int id) {
        if (!Session.hasAccount(c) || api == null) return false;
        try {
            String r = api.post("/acct/buy", new JSONObject().put("id", id).toString()); if (r == null) return false;
            JSONObject a = new JSONObject(r); if (!a.optBoolean("ok")) return false;
            JSONObject st = a.optJSONObject("state"); if (st != null) Wallet.setFromServer(c, st.optInt("coins"), st.optInt("diamonds"));
            JSONObject inv = a.optJSONObject("inventory"); JSONArray o = inv == null ? null : inv.optJSONArray("outfits");
            for (int i = 0; o != null && i < o.length(); i++) Outfits.grant(c, o.getInt(i));
            return true;
        } catch (Exception e) { return false; }
    }
    static final int BUY_OK = 0, BUY_INSUFFICIENT = 1, BUY_REFUSED = 2, BUY_OFFLINE = 3;
    /** Buys at the server: the server prices it, debits it and keeps the item. Returns BUY_OK, BUY_INSUFFICIENT, BUY_REFUSED or BUY_OFFLINE. */
    static int buyCode(Context c, Api api, int id) {
        if (!Session.hasAccount(c) || api == null) return BUY_OFFLINE;
        try {
            String r = api.post("/acct/buy", new JSONObject().put("id", id).toString()); if (r == null) return BUY_OFFLINE;
            JSONObject a = new JSONObject(r);
            if (!a.optBoolean("ok")) return "insufficient".equals(a.optString("error")) ? BUY_INSUFFICIENT : BUY_REFUSED;
            JSONObject st = a.optJSONObject("state"); if (st != null) Wallet.setFromServer(c, st.optInt("coins"), st.optInt("diamonds"));
            JSONObject inv = a.optJSONObject("inventory"); JSONArray o = inv == null ? null : inv.optJSONArray("outfits");
            for (int i = 0; o != null && i < o.length(); i++) Outfits.grant(c, o.getInt(i));
            return BUY_OK;
        } catch (Exception e) { return BUY_OFFLINE; }
    }
    /** v0.49: boxes are earned on the server (counted from server matches). Replaces the phone's waiting boxes with the server's list. Returns true when the server answered. */
    static boolean boxes(Context c, Api api) {
        if (!Session.hasAccount(c) || api == null) return false;
        try {
            String r = api.get("/acct/boxes"); if (r == null) return false;
            JSONObject a = new JSONObject(r); JSONArray p = a.optJSONArray("pending"); if (p == null) return false;
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < p.length(); i++) { JSONObject o = p.getJSONObject(i); String k = o.optString("kind"); if (!k.matches("[A-Z]")) continue; if (sb.length() > 0) sb.append(','); sb.append(k).append(':').append(Math.max(1, Math.min(Level.MAX, o.optInt("level", 1)))).append(":0"); }
            GiftBox.setPending(c, sb.toString());
            return true;
        } catch (Exception e) { return false; }
    }
    static void boxesAsync(Context c, final Runnable onDone) {
        final Context app = c.getApplicationContext();
        if (!CloudConfig.configured() && override == null || !Session.hasAccount(app)) return;
        new Thread(() -> { boolean ok = false; try { ok = boxes(app, http(app)); } catch (Exception ignored) { }
            if (ok && onDone != null) new android.os.Handler(android.os.Looper.getMainLooper()).post(onDone); }).start();
    }
    /** Opens reward box number n on the server. Returns the server answer (gifts, state, inventory) or null when offline or refused. */
    static JSONObject openBox(Context c, Api api, String kind, int level, int q, int n) {
        if (!Session.hasAccount(c) || api == null) return null;
        try {
            String r = api.post("/acct/box/open", new JSONObject().put("kind", kind).put("level", level).put("q", q).put("n", n).toString()); if (r == null) return null;
            JSONObject a = new JSONObject(r); if (!a.optBoolean("ok")) return null;
            JSONObject st = a.optJSONObject("state"); if (st != null) Wallet.setFromServer(c, st.optInt("coins"), st.optInt("diamonds"));
            JSONObject inv = a.optJSONObject("inventory");
            if (inv != null) {
                JSONArray o = inv.optJSONArray("outfits"), d = inv.optJSONArray("dances");
                for (int i = 0; o != null && i < o.length(); i++) Outfits.grant(c, o.getInt(i));
                for (int i = 0; d != null && i < d.length(); i++) Dances.unlock(c, d.getInt(i));
            }
            return a;
        } catch (Exception e) { return null; }
    }
    /** One finished rewarded ad, paid by the server. Returns Coins added, 0 when refused or offline. */
    static int ad(Context c, Api api, String tx) {
        if (!Session.hasAccount(c) || api == null) return 0;
        try {
            String r = api.post("/acct/ad", new JSONObject().put("tx", tx).toString()); if (r == null) return 0;
            JSONObject a = new JSONObject(r); if (!a.optBoolean("ok")) return 0;
            JSONObject st = a.optJSONObject("state"); if (st != null) Wallet.setFromServer(c, st.optInt("coins"), st.optInt("diamonds"));
            return a.optInt("coins");
        } catch (Exception e) { return 0; }
    }
    /** Runs a sync in the background: pull first (server wins), then push the phone's progress. Safe to call often. */
    static void syncAsync(Context c, Runnable onDone) {
        final Context app = c.getApplicationContext();
        if (!CloudConfig.configured() || !Session.hasAccount(app)) return;
        new Thread(() -> {
            Api api = http(app); if (api == null) return;
            boolean first = rev(app) == 0;
            pull(app, api); if (first || !Wallet.tampered(app)) push(app, api);
            if (onDone != null) new android.os.Handler(android.os.Looper.getMainLooper()).post(onDone);
        }).start();
    }

    /** Tells the server about an item the player got from a box. The server keeps it (and refuses past its daily cap, which only leaves the item on this phone until the next restore). */
    static boolean boxItem(Context c, Api api, String kind, int id) {
        if (!Session.hasAccount(c) || api == null) return false;
        try {
            String r = api.post("/acct/box-item", new JSONObject().put("kind", kind).put("id", id).toString()); if (r == null) return false;
            return new JSONObject(r).optBoolean("ok");
        } catch (Exception e) { return false; }
    }
    static void boxItemAsync(Context c, final String kind, final int id) {
        final Context app = c.getApplicationContext();
        if (!CloudConfig.configured() || !Session.hasAccount(app)) return;
        new Thread(() -> { try { boxItem(app, http(app), kind, id); } catch (Exception ignored) { } }).start();
    }

    // ---- v0.41: daily reward ladder, daily tasks, monthly season. The server decides amounts and days; the phone shows them and asks to claim.
    /** The server's daily status JSON, or null when offline, a guest, or refused. */
    static JSONObject daily(Context c, Api api) {
        if (!Session.hasAccount(c) || api == null) return null;
        try { String r = api.get("/acct/daily"); if (r == null) return null; JSONObject j = new JSONObject(r); return j.has("ladder") ? j : null; } catch (Exception e) { return null; }
    }
    /** kind: "daily", "task" (with id) or "season". Returns the coins paid, 0 when refused. The balance is then refreshed from the server. */
    static int claim(Context c, Api api, String kind, String id) {
        if (!Session.hasAccount(c) || api == null) return 0;
        try {
            String path = "daily".equals(kind) ? "/acct/daily/claim" : "task".equals(kind) ? "/acct/task/claim" : "/acct/season/claim";
            String r = api.post(path, new JSONObject().put("id", id == null ? "" : id).toString()); if (r == null) return 0;
            JSONObject a = new JSONObject(r); if (!a.optBoolean("ok")) return 0;
            String st = api.get("/acct/state");
            if (st != null) { JSONObject s = new JSONObject(st).optJSONObject("state"); if (s != null) Wallet.setFromServer(c, s.optInt("coins"), s.optInt("diamonds")); }
            return a.optInt("coins");
        } catch (Exception e) { return 0; }
    }
}
