package com.aftermove.game;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.HashSet;
import java.util.Set;

/**
 * Mute, block and report for stage rooms (voice chat between strangers).
 * Mute: this phone stops playing that seat's voice for this visit. Block: the same, and it comes back whenever a player with that display name joins a room later.
 * Honest limit: the room relay knows a display name and a seat, not an account, so a block follows the NAME. A report goes to the server with the room code, seat and name.
 * No audio is ever recorded or uploaded.
 */
final class VoiceSafety {
    private final Context app; private final Set<Integer> muted = new HashSet<>(); private final java.util.Map<Integer, String> names = new java.util.HashMap<>();
    VoiceSafety(Context c) { app = c.getApplicationContext(); }
    private SharedPreferences sp() { return Store.prefs(app, "waimzel_safety"); }
    private static String key(String name) { return name == null ? "" : name.trim().toLowerCase(java.util.Locale.ROOT); }

    /** A player joined (or was seen): remember the name for the seat and mute it again if that name is blocked. */
    void seen(int seat, String name) { names.put(seat, name == null ? "" : name); if (isBlockedName(name)) muted.add(seat); }
    void left(int seat) { muted.remove(seat); names.remove(seat); }
    boolean isMuted(int seat) { return muted.contains(seat); }
    boolean isBlockedName(String name) { return !key(name).isEmpty() && sp().getStringSet("blocked", new HashSet<>()).contains(key(name)); }
    void mute(int seat) { muted.add(seat); }
    void unmute(int seat) { muted.remove(seat); String n = names.get(seat); if (n != null) unblockName(n); }
    void block(int seat) { muted.add(seat); String n = names.get(seat); if (!key(n).isEmpty()) { Set<String> s = new HashSet<>(sp().getStringSet("blocked", new HashSet<>())); s.add(key(n)); sp().edit().putStringSet("blocked", s).commit(); } }
    private void unblockName(String n) { Set<String> s = new HashSet<>(sp().getStringSet("blocked", new HashSet<>())); if (s.remove(key(n))) sp().edit().putStringSet("blocked", s).commit(); }
    String nameOf(int seat) { String n = names.get(seat); return n == null ? "" : n; }

    /** Sends a report about a seat. Needs an account (the server limits reports per account). Call off the main thread. */
    static boolean report(Context c, AccountSync.Api api, String room, int seat, String name, String reason) {
        if (!Session.hasAccount(c) || api == null) return false;
        try {
            String r = api.post("/acct/report", new org.json.JSONObject().put("room", room == null ? "" : room).put("seat", seat).put("name", name == null ? "" : name).put("reason", reason).toString());
            return r != null && new org.json.JSONObject(r).optBoolean("ok");
        } catch (Exception e) { return false; }
    }
}
