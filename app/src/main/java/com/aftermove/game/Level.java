package com.aftermove.game;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Player level on this phone. Points are hidden from the player (no numbers anywhere); only the level title and a bar without numbers are shown.
 * The curve is separate from the older Account XP. Early levels take a handful of matches, the last level takes thousands of won matches.
 * A level up and some achievements queue a reward box (see {@link GiftBox}); the rules are internal.
 */
public final class Level {
    private Level() {}
    static final int MAX = 16;
    private static final String PREFS = "waimzel_level";
    /** Points to go from level n to n+1 (index n-1). Sum of all is the total for level 16. */
    static final int[] NEED = {1000, 1000, 1500, 2200, 3200, 4800, 7000, 10000, 15000, 23000, 35000, 55000, 90000, 160000, 320000};
    static final int PTS_COMPLETE = 120, PTS_WIN = 180;
    static final int[] TITLES = {R.string.lvl_1, R.string.lvl_2, R.string.lvl_3, R.string.lvl_4, R.string.lvl_5, R.string.lvl_6, R.string.lvl_7, R.string.lvl_8,
            R.string.lvl_9, R.string.lvl_10, R.string.lvl_11, R.string.lvl_12, R.string.lvl_13, R.string.lvl_14, R.string.lvl_15, R.string.lvl_16};
    private static SharedPreferences sp(Context c) { return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE); }

    static int need(int level) { return level >= MAX ? 0 : NEED[Math.max(1, level) - 1]; }
    static long totalFor(int level) { long t = 0; for (int l = 1; l < level && l < MAX; l++) t += NEED[l - 1]; return t; }
    static int levelFor(long pts) { int l = 1; while (l < MAX && pts >= totalFor(l + 1)) l++; return l; }
    static long points(Context c) { return sp(c).getLong("pts", 0); }
    public static int level(Context c) { return levelFor(points(c)); }
    public static int titleRes(int level) { return TITLES[Math.max(1, Math.min(MAX, level)) - 1]; }
    /** 0..1 progress inside the current level, for a bar with no numbers. Full at the last level. */
    public static float fraction(Context c) {
        long p = points(c); int l = levelFor(p); if (l >= MAX) return 1f;
        return Math.max(0f, Math.min(1f, (p - totalFor(l)) / (float) need(l)));
    }

    /** Points for one finished match. A win against a harder computer and a winning run pay more; a loss still pays something. */
    static int matchPoints(boolean win, int aiLevel, int streak) {
        if (!win) return PTS_COMPLETE;
        float m = aiLevel >= 3 ? 1.3f : aiLevel == 1 ? 0.8f : 1f;
        if (streak >= 3) m *= 1.2f;
        return Math.round(PTS_COMPLETE + PTS_WIN * m);
    }

    /** Records one finished match once (matchId). Queues boxes for level ups, a 5-win streak and win milestones. Returns the new level, or -1 for a repeat. */
    public static synchronized int onMatch(Context c, String matchId, boolean win, int aiLevel) {
        SharedPreferences s = sp(c);
        String key = "tx:" + matchId; if (s.getBoolean(key, false)) return -1;
        // forget old ids so the file stays small
        SharedPreferences.Editor e = s.edit(); e.putBoolean(key, true);
        String ring = s.getString("ring", ""); String[] parts = ring.isEmpty() ? new String[0] : ring.split("\n");
        StringBuilder sb = new StringBuilder(); for (int i = Math.max(0, parts.length - 99); i < parts.length; i++) sb.append(parts[i]).append('\n');
        sb.append(key); if (parts.length >= 100) e.remove(parts[0]); e.putString("ring", sb.toString());
        int streak = win ? s.getInt("streak", 0) + 1 : 0; int wins = s.getInt("wins", 0) + (win ? 1 : 0);
        long before = s.getLong("pts", 0), after = before + matchPoints(win, aiLevel, streak);
        e.putLong("pts", after).putInt("streak", streak).putInt("wins", wins).commit();
        int lb = levelFor(before), la = levelFor(after);
        for (int l = lb + 1; l <= la; l++) GiftBox.queue(c, "L", l);
        if (win && streak >= 5) { sp(c).edit().putInt("streak", 0).commit(); GiftBox.queue(c, "S", la); }
        if (win && (wins == 10 || wins == 25 || wins == 50 || wins == 100 || wins == 250 || wins == 500)) GiftBox.queue(c, "W", la);
        return la;
    }
    static void reset(Context c) { sp(c).edit().clear().commit(); }
    /** Test helper: set points directly without paying boxes. */
    static void setPoints(Context c, long p) { sp(c).edit().putLong("pts", p).commit(); }
}
