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
    private static SharedPreferences sp(Context c) { return Store.prefs(c, PREFS); }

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

    /** Where the opponent came from. Only HARD, ONLINE and FRIEND wins count for hidden achievements. */
    static final int SRC_NONE = 0, SRC_HARD = 1, SRC_ONLINE = 2, SRC_FRIEND = 3;

    /** True when the winner's margin is small: within 20 percent of the winner's score, and at most 2 points when scores are tiny. */
    static boolean closeScore(int[] scores, int winner) {
        if (scores == null || winner < 0 || winner >= scores.length) return false;
        int best = Integer.MIN_VALUE; for (int i = 0; i < scores.length; i++) if (i != winner) best = Math.max(best, scores[i]);
        if (best == Integer.MIN_VALUE) return false;
        int margin = scores[winner] - best; return margin <= Math.max(2, Math.round(Math.abs(scores[winner]) * 0.2f));
    }
    /** Level of a Hard computer opponent: the same as the player's, so it counts as an even match. */
    static int hardLevel(int mine) { return mine; }

    /** Friends are worth less when they are low level (a Beginner pays little, a Legend pays more): 0.25 to 1.5. */
    static float friendFactor(int oppLevel) { return Math.max(0.25f, Math.min(1.5f, oppLevel / 8f)); }

    /** Points for a win. A higher opponent pays more, a much lower one pays about half. Gains are always bigger than the matching loss. */
    static int winPoints(int aiLevel, int src, int mine, int opp, int streak) {
        float m;
        if (src == SRC_NONE) { m = aiLevel >= 3 ? 1.3f : aiLevel == 1 ? 0.8f : 1f; }
        else { int d = opp - mine; m = d >= 3 ? 1.6f : d >= 1 ? 1.25f : d >= -2 ? 1f - 0.1f * Math.max(0, -d) : 0.5f; if (src == SRC_FRIEND) m *= friendFactor(opp); }
        if (streak >= 3) m *= 1.2f;
        return Math.round(PTS_COMPLETE + PTS_WIN * m);
    }
    /** Points lost for a defeat. Nothing below level 4. Losing to a higher level costs little (nothing for a much higher one, or at the top levels), to a lower level costs more. Never below the start of the level. */
    static int lossPenalty(int mine, int opp) {
        if (mine < 4 || opp < 0) return 0;
        int d = opp - mine; float f;
        if (d >= 3) f = 0f; else if (d == 2) f = 0.1f; else if (d == 1) f = mine >= 13 ? 0f : 0.2f; else if (d == 0) f = 0.35f; else f = 0.5f + 0.05f * Math.min(2, -d - 1);
        return Math.round((PTS_COMPLETE + PTS_WIN) * f);
    }
    static int matchPoints(boolean win, int aiLevel, int streak) { return win ? winPoints(aiLevel, SRC_NONE, 1, -1, streak) : PTS_COMPLETE; }

    static int onMatch(Context c, String matchId, boolean win, int aiLevel) { return onMatch(c, matchId, win, aiLevel, SRC_NONE, -1, false, ""); }

    /** Records one finished match once (matchId). Queues boxes for level ups, hidden achievements and win milestones. Returns the new level, or -1 for a repeat. */
    public static synchronized int onMatch(Context c, String matchId, boolean win, int aiLevel, int src, int opp, boolean close, String game) {
        if (!Store.canEarn(c)) return 0;
        SharedPreferences s = sp(c);
        String key = "tx:" + matchId; if (s.getBoolean(key, false)) return -1;
        SharedPreferences.Editor e = s.edit(); e.putBoolean(key, true);
        String ring = s.getString("ring", ""); String[] parts = ring.isEmpty() ? new String[0] : ring.split("\n");
        StringBuilder sb = new StringBuilder(); for (int i = Math.max(0, parts.length - 99); i < parts.length; i++) sb.append(parts[i]).append('\n');
        sb.append(key); if (parts.length >= 100) e.remove(parts[0]); e.putString("ring", sb.toString());
        long before = s.getLong("pts", 0); int mine = levelFor(before);
        if (src == SRC_HARD && opp < 0) opp = hardLevel(mine);
        if (src == SRC_NONE && opp < 0) opp = Math.max(1, mine - 3);   // easy and medium computers count as clearly weaker
        int streak = win ? s.getInt("streak", 0) + 1 : 0; int wins = s.getInt("wins", 0) + (win ? 1 : 0);
        long after;
        if (win) after = before + winPoints(aiLevel, src, mine, opp, streak);
        else if (mine < 4) after = before + PTS_COMPLETE / 3;
        else after = Math.max(totalFor(mine), before - lossPenalty(mine, opp));
        e.putLong("pts", after).putInt("streak", streak).putInt("wins", wins);
        e.commit();
        int lb = levelFor(before), la = levelFor(after);
        for (int l = lb + 1; l <= la; l++) GiftBox.queue(c, "L", l, 0f);
        if (win && streak >= 5) { sp(c).edit().putInt("streak", 0).commit(); GiftBox.queue(c, "S", la, 0f); }
        if (win && (wins == 10 || wins == 25 || wins == 50 || wins == 100 || wins == 250 || wins == 500)) GiftBox.queue(c, "W", la, 0f);
        hidden(c, win, src, mine, opp, close, game, la);
        return la;
    }

    // ---- hidden achievements (never listed in the UI). A combo counts only valid wins, a loss resets it, a win that does not qualify freezes it.
    private static void hidden(Context c, boolean win, int src, int mine, int opp, boolean close, String game, int levelNow) {
        SharedPreferences s = sp(c); SharedPreferences.Editor e = s.edit();
        boolean valid = src != SRC_NONE && close;
        int d = opp - mine; float q = Math.max(0f, Math.min(1f, (d + 2) / 5f)); if (src == SRC_FRIEND) q = Math.min(1f, q * friendFactor(opp));
        int giant = s.getInt("h_giant", 0), even = s.getInt("h_even", 0), hard = s.getInt("h_hard", 0), total = s.getInt("h_total", 0);
        if (!win) { giant = 0; even = 0; hard = 0; }
        else if (valid) {
            if (d >= 1) giant++;                         // opponents above me
            if (d >= -2 && d <= 2) even++;               // within 2 levels; others freeze
            if (src == SRC_HARD) hard++;
            total++;
            if (giant >= 3) { giant = 0; GiftBox.queue(c, "M", levelNow, q); }
            if (even >= 10) { even = 0; GiftBox.queue(c, "B", levelNow, Math.max(q, 0.6f)); }
            if (hard >= 5) { hard = 0; GiftBox.queue(c, "M", levelNow, q); }
            if (d >= 3) GiftBox.queue(c, "M", levelNow, q);                       // underdog: close win over someone 3+ levels above
            if (mine <= 5 && opp >= 14) GiftBox.queue(c, "B", levelNow, 1f);       // legend hunter: low level beats a top 3 title
            if (total > 0 && total % 25 == 0) GiftBox.queue(c, "M", levelNow, q); // marathon
        }
        if (win && game != null && !game.isEmpty() && src != SRC_NONE) {
            long day = System.currentTimeMillis() / 86400000L; String seen = s.getLong("h_day", -1) == day ? s.getString("h_games", "") : "";
            if (!("," + seen + ",").contains("," + game + ",")) { seen = seen.isEmpty() ? game : seen + "," + game; if (seen.split(",").length == 5) GiftBox.queue(c, "S", levelNow, 0.3f); }
            e.putLong("h_day", day).putString("h_games", seen);
        }
        e.putInt("h_giant", giant).putInt("h_even", even).putInt("h_hard", hard).putInt("h_total", total).commit();
    }
    static void reset(Context c) { sp(c).edit().clear().commit(); }
    /** Test helper: set points directly without paying boxes. */
    static void setPoints(Context c, long p) { sp(c).edit().putLong("pts", p).commit(); }
}
