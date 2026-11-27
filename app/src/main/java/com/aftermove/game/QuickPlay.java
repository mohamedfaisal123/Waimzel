package com.aftermove.game;

import org.json.JSONObject;

/** Play now (v0.42): ask the server queue for an opponent. Returns the room code when a person joined, or null when nobody came in time (the caller then plays a bot, with no rewards). Call off the main thread. */
final class QuickPlay {
    private QuickPlay() {}
    interface Net { JSONObject quick(); JSONObject state(String code); JSONObject cancel(); }
    static final long WAIT_MS = 15000, POLL_MS = 1500;
    /** Cancel flag lets the page stop the search. */
    static String find(Net net, long waitMs, long pollMs, java.util.concurrent.atomic.AtomicBoolean stop) {
        JSONObject q = net.quick(); if (q == null || q.has("error")) return null;
        String code = q.optString("code"); if (code.isEmpty()) return null;
        if (!q.optBoolean("waiting")) return code;
        long end = System.currentTimeMillis() + waitMs;
        while (System.currentTimeMillis() < end && !stop.get()) {
            try { Thread.sleep(pollMs); } catch (InterruptedException e) { break; }
            JSONObject s = net.state(code);
            if (s != null && "playing".equals(s.optString("status"))) return code;
        }
        JSONObject c = net.cancel();
        return c != null && c.optBoolean("matched") ? code : null;      // someone joined at the last moment: the match is on
    }
    static Net net(final android.content.Context c) {
        return new Net() {
            @Override public JSONObject quick() { return WwApi.call(c, "POST", "/ww/quick", "{}"); }
            @Override public JSONObject state(String code) { return WwApi.state(c, code); }
            @Override public JSONObject cancel() { return WwApi.call(c, "POST", "/ww/quick/cancel", "{}"); }
        };
    }
}
