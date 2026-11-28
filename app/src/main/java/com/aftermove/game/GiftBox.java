package com.aftermove.game;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.List;

/**
 * Reward boxes. Queued by level ups and a few hidden achievements, opened on the Home screen. Each box holds 1 to 3 different gifts:
 * Coins, Diamonds, a dance or an outfit the player does not own yet. Amounts are random integers inside a range that grows with the level.
 * The server rolls and pays each box once, then the phone shows the result, so closing the app mid-animation can neither lose nor repeat a box.
 */
final class GiftBox {
    private GiftBox() {}
    static final int COIN = 0, DIAMOND = 1, DANCE = 2, OUTFIT = 3;
    static final class Gift { final int type, amount, id; Gift(int t, int a, int i) { type = t; amount = a; id = i; } }
    private static final String PREFS = "waimzel_box";
    private static SharedPreferences sp(Context c) { return Store.prefs(c, PREFS); }

    // ---- queue ("L:3" level up to 3, "S:3" streak at level 3, "W:3" win milestone at level 3)
    static synchronized void queue(Context c, String kind, int level) { queue(c, kind, level, 0f); }
    /** quality 0..1 pushes the amounts toward the top of the range and makes a dance or outfit more likely (opponent strength, size of the achievement). */
    static synchronized void queue(Context c, String kind, int level, float quality) {
        if (!Store.canEarn(c)) return;
        String e = kind + ":" + level + ":" + Math.round(Math.max(0f, Math.min(1f, quality)) * 100);
        String p = sp(c).getString("pending", ""); sp(c).edit().putString("pending", p.isEmpty() ? e : p + "," + e).commit();
    }
    static String pendingRaw(Context c) { return sp(c).getString("pending", ""); }
    static void setPending(Context c, String p) { sp(c).edit().putString("pending", p == null ? "" : p).commit(); }
    static int pending(Context c) { String p = sp(c).getString("pending", ""); return p.isEmpty() ? 0 : p.split(",").length; }
    /** Kind and level of the next box, or null. */
    static String[] peek(Context c) { String p = sp(c).getString("pending", ""); return p.isEmpty() ? null : p.split(",")[0].split(":"); }
    private static void pop(Context c) { String p = sp(c).getString("pending", ""); int i = p.indexOf(','); sp(c).edit().putString("pending", i < 0 ? "" : p.substring(i + 1)).commit(); }

    // ---- opening (v0.48): the SERVER rolls and pays. The phone sends the box number, kind, level and quality; the answer carries the gifts and the new balance.
    static final int OPEN_OFFLINE = -1;
    /**
     * Opens the next box on the server and stores the result so it can be shown again after a restart. Returns null when nothing is queued,
     * or an empty list when the server could not be reached or refused (the box stays queued; the same box number is sent next time, so it is paid once). Call off the UI thread.
     */
    static synchronized List<Gift> open(Context c) {
        List<Gift> cur = lastOpened(c); if (cur != null && sp(c).getBoolean("showing", false)) return cur;
        String[] k = peek(c); if (k == null) return null;
        int level = Math.max(1, Math.min(Level.MAX, Integer.parseInt(k[1])));
        int q = k.length > 2 ? Math.max(0, Math.min(100, Integer.parseInt(k[2]))) : 0;
        int n = sp(c).getInt("n", 0);
        org.json.JSONObject a = AccountSync.openBox(c, AccountSync.http(c), k[0], level, q, n);
        if (a == null) return new ArrayList<>();
        sp(c).edit().putInt("lasttier", a.optInt("tier", -1)).apply();   // celebration tier chosen by the server
        org.json.JSONArray ja = a.optJSONArray("gifts"); if (ja == null || ja.length() == 0) return new ArrayList<>();
        List<Gift> g = new ArrayList<>(); StringBuilder sb = new StringBuilder();
        for (int i = 0; i < ja.length(); i++) {
            org.json.JSONObject o = ja.optJSONObject(i); if (o == null) continue;
            int t = o.optInt("type"), am = o.optInt("amount"), id = o.optInt("id");
            g.add(new Gift(t, am, id)); if (sb.length() > 0) sb.append(';'); sb.append(t).append(',').append(am).append(',').append(id);
        }
        sp(c).edit().putInt("n", n + 1).putString("last", sb.toString()).putString("lastkind", k[0] + ":" + k[1]).putBoolean("showing", true).commit();
        pop(c);
        return g;
    }
    static List<Gift> lastOpened(Context c) {
        String s = sp(c).getString("last", ""); if (s.isEmpty()) return null;
        List<Gift> g = new ArrayList<>(); for (String p : s.split(";")) { String[] q = p.split(","); g.add(new Gift(Integer.parseInt(q[0]), Integer.parseInt(q[1]), Integer.parseInt(q[2]))); }
        return g;
    }
    /** "L:3" style tag of the box being shown (kind and level). */
    static String[] lastKind(Context c) { String s = sp(c).getString("lastkind", "L:1"); return s.split(":"); }
    static boolean showing(Context c) { return sp(c).getBoolean("showing", false); }
    static int lastTier(Context c) { return sp(c).getInt("lasttier", -1); }
    static void done(Context c) { sp(c).edit().putBoolean("showing", false).commit(); }
    static void reset(Context c) { sp(c).edit().clear().commit(); }
}
