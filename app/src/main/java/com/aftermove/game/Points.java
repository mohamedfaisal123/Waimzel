package com.aftermove.game;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Local points ledger. Provisional numbers for the review build, not final.
 * Points here are stored on the phone, so they can be edited by anyone with the app data. Real
 * ranking or any rewards with value need a server (not built).
 */
public final class Points {
    private Points() {}
    // reward for beating the computer (index = level 1..3). Never given for same-phone human matches.
    public static final int[] WIN_REWARD = {0, 1, 4, 10};
    // loss penalty when one person on the phone loses to a computer (index = level), never below 0 points
    public static final int[] LOSS_PENALTY = {0, 0, 1, 2};
    // person against person on separate phones (Bluetooth or online): winner gains, loser loses. Daily cap on gains.
    public static final int HUMAN_WIN = 5, HUMAN_LOSS = 3, DAILY_HUMAN_CAP = 30;
    public static final int SKIN_COST = 60;
    public static final int DAILY_COMPUTER_CAP = 30;
    public static final int FREE_TEMPLATES = 3;        // first three templates are free
    public static final int TEMPLATE_COST = 40;
    // rewarded ad (test ads only until a real ad account is connected) and wall boost
    public static final boolean BOOST_ENABLED = false;
    public static final int AD_REWARD = 10, AD_DAILY_MAX = 5, BOOST_MAX = 2;
    public static final int[] BOOST_COST = {80, 160};
    public static int adsLeft(Context c) { long d = today(); return Math.max(0, AD_DAILY_MAX - (sp(c).getLong("adday", -1) == d ? sp(c).getInt("ads", 0) : 0)); }
    /** Credits one rewarded ad. Returns the points added, 0 when the daily limit is reached. */
    public static int grantAd(Context c) {
        if (adsLeft(c) <= 0) return 0;
        long d = today(); int used = sp(c).getLong("adday", -1) == d ? sp(c).getInt("ads", 0) : 0;
        sp(c).edit().putInt("balance", balance(c) + AD_REWARD).putLong("adday", d).putInt("ads", used + 1).apply();
        return AD_REWARD;
    }
    public static int wallBoost(Context c) { return Math.min(BOOST_MAX, sp(c).getInt("wallboost", 0)); }
    public static boolean buyWallBoost(Context c) {
        int lvl = wallBoost(c);
        if (lvl >= BOOST_MAX || balance(c) < BOOST_COST[lvl]) return false;
        sp(c).edit().putInt("balance", balance(c) - BOOST_COST[lvl]).putInt("wallboost", lvl + 1).apply();
        return true;
    }

    private static final String PREFS = "aftermove_points";

    private static SharedPreferences sp(Context c) { return Store.prefs(c, PREFS); }
    public static int balance(Context c) { return sp(c).getInt("balance", 0); }

    static long today() { return System.currentTimeMillis() / 86400000L; }

    /** Credits a win against the computer. Returns the points actually added (0 when capped). */
    public static int awardComputerWin(Context c, int level) {
        if (true) return 0;   // owner rule: the computer pays nothing
        if (!Store.canEarn(c)) return 0;
        SharedPreferences s = sp(c);
        long day = today();
        int earned = s.getLong("day", -1) == day ? s.getInt("earned_today", 0) : 0;
        int add = Math.max(0, Math.min(WIN_REWARD[Math.max(1, Math.min(3, level))], DAILY_COMPUTER_CAP - earned));
        s.edit().putInt("balance", balance(c) + add).putLong("day", day).putInt("earned_today", earned + add).apply();
        return add;
    }

    /** Review text listing every provisional rate. */
    public static String info(Context c) {
        return c.getString(R.string.points_info, DAILY_COMPUTER_CAP, TEMPLATE_COST, FREE_TEMPLATES, HUMAN_WIN, HUMAN_LOSS, DAILY_HUMAN_CAP, SKIN_COST);
    }

    public static int loseToComputer(Context c, int level) {
        int pen = Math.min(balance(c), LOSS_PENALTY[Math.max(1, Math.min(3, level))]);
        sp(c).edit().putInt("balance", balance(c) - pen).apply();
        return pen;
    }

    /** Result of a match against a person on another phone. Returns the signed change. */
    public static int humanMatch(Context c, boolean won) {
        SharedPreferences s = sp(c);
        if (!won) { int pen = Math.min(balance(c), HUMAN_LOSS); s.edit().putInt("balance", balance(c) - pen).apply(); return -pen; }
        long day = today();
        int earned = s.getLong("hday", -1) == day ? s.getInt("hearned", 0) : 0;
        int add = Math.max(0, Math.min(HUMAN_WIN, DAILY_HUMAN_CAP - earned));
        s.edit().putInt("balance", balance(c) + add).putLong("hday", day).putInt("hearned", earned + add).apply();
        return add;
    }

    // ---- cosmetics (visual skins). Cosmetic only: they change colours, never rules.
    public static int skin(Context c) { int k = sp(c).getInt("skin", 0); return isSkinOwned(c, k) ? k : 0; }
    public static boolean isSkinOwned(Context c, int k) { return k == 0 || sp(c).getBoolean("skin" + k, false); }
    public static boolean selectSkin(Context c, int k) {
        if (k < 0 || k >= Look.SKINS.length || !isSkinOwned(c, k)) return false;
        sp(c).edit().putInt("skin", k).apply(); Look.apply(k); return true;
    }
    public static boolean buySkin(Context c, int k) {
        if (k <= 0 || k >= Look.SKINS.length || isSkinOwned(c, k) || balance(c) < SKIN_COST) return false;
        sp(c).edit().putInt("balance", balance(c) - SKIN_COST).putBoolean("skin" + k, true).apply();
        return true;
    }

    /** Permanent unlocks, granted when the user finishes a rewarded ad for that item. */
    public static void unlockTemplate(Context c, int template) { sp(c).edit().putBoolean("tpl" + template, true).apply(); }
    public static void unlockSkin(Context c, int k) { if (k > 0 && k < Look.SKINS.length) sp(c).edit().putBoolean("skin" + k, true).apply(); }

    public static boolean isUnlocked(Context c, int template) {
        return template < FREE_TEMPLATES || sp(c).getBoolean("tpl" + template, false);
    }

    /** Buys a template. false when already owned, free or too expensive. */
    public static boolean buyTemplate(Context c, int template) {
        if (isUnlocked(c, template)) return false;
        int b = balance(c);
        if (b < TEMPLATE_COST) return false;
        sp(c).edit().putInt("balance", b - TEMPLATE_COST).putBoolean("tpl" + template, true).apply();
        return true;
    }

    /** Test and review helper. */
    static void reset(Context c) { sp(c).edit().clear().apply(); }
    static void grant(Context c, int pts) { sp(c).edit().putInt("balance", balance(c) + pts).apply(); }

    // ---- player name for rooms (typed by the user, stored on this phone)
    public static String playerName(Context c) { return sp(c).getString("name", "Player"); }
    public static void setPlayerName(Context c, String n) { sp(c).edit().putString("name", n == null ? "Player" : n).apply(); }
}
