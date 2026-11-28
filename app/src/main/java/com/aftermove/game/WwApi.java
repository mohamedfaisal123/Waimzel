package com.aftermove.game;

import android.content.Context;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import org.json.JSONArray;
import org.json.JSONObject;

/** Client for the server-run Wall War matches. The server holds the board and judges every move; this phone only shows it and sends the player's chosen action. Call off the main thread. */
final class WwApi {
    private WwApi() {}

    /** Always returns an object. On failure it carries "error" (the server's reason, or "network"). */
    static java.util.function.BiFunction<String, String, JSONObject> testCall;   // test seam, null in the app
    static JSONObject callNoAuth(Context c, String method, String path, String body) { return call(c, method, path, body, true); }
    static JSONObject call(Context c, String method, String path, String body) { return call(c, method, path, body, false); }
    private static JSONObject call(Context c, String method, String path, String body, boolean noAuth) {
        if (testCall != null) return testCall.apply(method, path);
        try {
            String base = CloudConfig.ENDPOINT, tok = noAuth ? "-" : TokenStore.get(c.getApplicationContext());
            if (!noAuth && (tok == null || tok.isEmpty()) && !Session.hasAccount(c)) tok = GuestSession.token(c);   // a phone with no account may only use its guest token
            if (base == null || !base.startsWith("https://") || tok == null || tok.isEmpty()) return err("no_account");
            HttpURLConnection h = (HttpURLConnection) new URL(base + path).openConnection();
            h.setConnectTimeout(8000); h.setReadTimeout(10000); h.setRequestMethod(method); if (!noAuth) h.setRequestProperty("authorization", "Bearer " + tok);
            if (body != null) { h.setDoOutput(true); h.setRequestProperty("content-type", "application/json"); h.getOutputStream().write(body.getBytes("UTF-8")); }
            int code = h.getResponseCode();
            InputStream in = code == 200 ? h.getInputStream() : h.getErrorStream();
            if (in == null) return err("network");
            ByteArrayOutputStream o = new ByteArrayOutputStream(); byte[] b = new byte[4096]; int n; while ((n = in.read(b)) > 0) o.write(b, 0, n);
            JSONObject r = new JSONObject(o.toString("UTF-8"));
            if (code != 200 && !r.has("error")) r.put("error", "http_" + code);
            return r;
        } catch (Exception e) { return err("network"); }
    }

    private static JSONObject err(String why) { try { return new JSONObject().put("error", why); } catch (Exception e) { return new JSONObject(); } }

    static JSONObject create(Context c, int players, int template) { return call(c, "POST", "/ww/create", "{\"players\":" + players + ",\"template\":" + template + "}"); }
    static JSONObject join(Context c, String code) { return call(c, "POST", "/ww/join", "{\"code\":\"" + code.replaceAll("[^A-Za-z0-9]", "") + "\"}"); }
    static JSONObject state(Context c, String code) { return call(c, "GET", "/ww/state?code=" + code, null); }
    static JSONObject move(Context c, String code, int action, int ver) { return call(c, "POST", "/ww/move", "{\"code\":\"" + code + "\",\"action\":" + action + ",\"ver\":" + ver + "}"); }

    /** Server board JSON to the engine's state, so the usual board and HUD can draw it. Returns null if the data is malformed. */
    static InkGame.State toState(JSONObject s) {
        try {
            InkGame.State g = new InkGame.State(s.getInt("template"));
            g.players = s.getInt("players");
            JSONArray h = s.getJSONArray("h"), v = s.getJSONArray("v"), pos = s.getJSONArray("pos"), w = s.getJSONArray("walls");
            for (int i = 0; i < g.cols; i++) for (int j = 0; j <= g.rows; j++) g.h[i][j] = h.getJSONArray(i).getInt(j);
            for (int i = 0; i <= g.cols; i++) for (int j = 0; j < g.rows; j++) g.v[i][j] = v.getJSONArray(i).getInt(j);
            for (int i = 0; i < g.players; i++) { g.pos[i] = new int[]{pos.getJSONArray(i).getInt(0), pos.getJSONArray(i).getInt(1)}; g.walls[i] = w.getInt(i); }
            g.targets.add(new int[]{InkGame.centreC(g.cols), InkGame.centreR(g.rows)});
            g.placed = s.getInt("placed"); g.first = s.getInt("first"); g.winner = s.getInt("winner"); g.maxWalls = s.getInt("maxWalls");
            return g;
        } catch (Exception e) { return null; }
    }
}
