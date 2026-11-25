package com.aftermove.game;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Account XP and level, stored on this phone. Rules from the user's economy spec: finishing a match +20 XP, winning +10 more,
 * a level needs 100 XP at the start and a little more each level (the +10 growth per level is a provisional choice, the spec leaves it open).
 * Coin level rewards from the spec are paid once per level (Level 2 100, Level 5 200, Level 15 300, Level 25 200 Coins).
 * Box, frame, emote and title rewards need systems that are not built yet and are NOT granted.
 */
public final class Account {
    private Account() {}
    private static final String PREFS = "waimzel_account";
    static final int XP_COMPLETE = 20, XP_WIN = 10, BASE = 100, GROWTH = 10;
    private static SharedPreferences sp(Context c) { return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE); }

    /** XP needed to go from this level to the next. */
    public static int need(int level) { return BASE + GROWTH * (Math.max(1, level) - 1); }
    public static int totalXp(Context c) { return sp(c).getInt("xp", 0); }
    public static int level(Context c) { return levelFor(totalXp(c)); }
    static int levelFor(int xp) { int l = 1; while (xp >= need(l)) { xp -= need(l); l++; } return l; }
    /** XP inside the current level. */
    public static int xpInLevel(Context c) { int xp = totalXp(c), l = 1; while (xp >= need(l)) { xp -= need(l); l++; } return xp; }
    static int coinReward(int level) { switch (level) { case 2: return 100; case 5: return 200; case 15: return 300; case 25: return 200; default: return 0; } }

    /** Adds XP once per id. Returns the new level, or -1 when the id was already used. */
    public static synchronized int addXp(Context c, String txId, int xp) {
        if (xp <= 0 || txId == null || txId.isEmpty()) return -1;
        SharedPreferences s = sp(c);
        String seen = s.getString("tx", "");
        if (("\n" + seen + "\n").contains("\n" + txId + "\n")) return -1;
        String[] parts = seen.isEmpty() ? new String[0] : seen.split("\n");
        StringBuilder sb = new StringBuilder();
        for (int i = Math.max(0, parts.length - 199); i < parts.length; i++) sb.append(parts[i]).append('\n');
        sb.append(txId);
        int before = levelFor(s.getInt("xp", 0)), total = s.getInt("xp", 0) + xp;
        s.edit().putInt("xp", total).putString("tx", sb.toString()).commit();
        CloudSync.record(c, "xp", txId, xp);
        int after = levelFor(total);
        for (int l = before + 1; l <= after; l++) { int r = coinReward(l); if (r > 0) Wallet.addCoins(c, "level:" + l, r); }
        return after;
    }
    static void reset(Context c) { sp(c).edit().clear().commit(); }
}
