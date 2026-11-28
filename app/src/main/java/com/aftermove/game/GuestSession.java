package com.aftermove.game;

import android.content.Context;
import org.json.JSONObject;

/** Guest match: a server-issued guest token that lets a phone without an account queue for a real player. It can earn and hold nothing. Call off the main thread. */
final class GuestSession {
    private GuestSession() {}
    private static final String PREFS = "waimzel_guest";
    static String token(Context c) { return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("t", ""); }
    static void clear(Context c) { c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().commit(); }
    /** True once a guest token exists (new one is requested when none is stored). */
    static boolean ensure(Context c) {
        if (!token(c).isEmpty()) return true;
        JSONObject r = WwApi.callNoAuth(c, "POST", "/acct/guest", "{}");
        String t = r.optString("token", ""); if (t.isEmpty()) return false;
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("t", t).commit(); return true;
    }
    /** The first guest computer game is a little easier (level 1), later ones are level 2. */
    static int botLevel(Context c) { return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean("played", false) ? 2 : 1; }
    static void markPlayed(Context c) { c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean("played", true).commit(); }
}
