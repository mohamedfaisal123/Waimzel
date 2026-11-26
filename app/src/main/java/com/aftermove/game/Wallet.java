package com.aftermove.game;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Coins and Diamonds wallet. Stored on this phone only (no server), so values are not tamper-proof.
 * Every credit or debit carries a transaction id; an id that was already applied is ignored,
 * so a repeated callback (ad reward, match result, purchase check) can never pay or charge twice.
 */
public final class Wallet {
    private Wallet() {}
    private static final int KEEP_IDS = 400;
    private static final String PREFS = "waimzel_wallet";

    private static SharedPreferences sp(Context c) { return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE); }
    public static int coins(Context c) { return sp(c).getInt("coins", 0); }
    public static int diamonds(Context c) { return sp(c).getInt("diamonds", 0); }
    static long today() { return System.currentTimeMillis() / 86400000L; }
    static long today(Context c) { return sp(c).getLong("testday", today()); }

    private static boolean seen(SharedPreferences s, String id) {
        String all = s.getString("tx", "");
        return ("\n" + all + "\n").contains("\n" + id + "\n");
    }
    private static String remember(SharedPreferences s, String id) {
        String all = s.getString("tx", "");
        String[] parts = all.isEmpty() ? new String[0] : all.split("\n");
        StringBuilder sb = new StringBuilder();
        int from = Math.max(0, parts.length - (KEEP_IDS - 1));
        for (int i = from; i < parts.length; i++) sb.append(parts[i]).append('\n');
        sb.append(id);
        return sb.toString();
    }

    /** Applies a signed change once per id. Returns false when the id was used before or a debit would go below zero. */
    private static boolean apply(Context c, String key, String txId, int delta) {
        if (txId == null || txId.isEmpty() || delta == 0) return false;
        SharedPreferences s = sp(c);
        synchronized (Wallet.class) {
            if (seen(s, txId)) return false;
            int cur = s.getInt(key, 0);
            if (cur + delta < 0) return false;
            s.edit().putInt(key, cur + delta).putString("tx", remember(s, txId)).commit();
            CloudSync.record(c, key, txId, delta);
            return true;
        }
    }
    /** Credits an amount the SERVER already made (a match it witnessed). Once per tx id, never queued back to the server. */
    static boolean applyServer(Context c, String kind, String txId, int n) {
        if (n <= 0 || txId == null || txId.isEmpty() || !(kind.equals("coins") || kind.equals("diamonds"))) return false;
        SharedPreferences s = sp(c);
        synchronized (Wallet.class) {
            String id = "srv:" + txId;
            if (seen(s, id)) return false;
            s.edit().putInt(kind, s.getInt(kind, 0) + n).putString("tx", remember(s, id)).commit();
            return true;
        }
    }
    public static boolean addCoins(Context c, String txId, int n) { return n > 0 && apply(c, "coins", txId, n); }
    public static boolean addDiamonds(Context c, String txId, int n) { return n > 0 && apply(c, "diamonds", txId, n); }
    public static boolean spendCoins(Context c, String txId, int n) { return n > 0 && apply(c, "coins", txId, -n); }
    public static boolean spendDiamonds(Context c, String txId, int n) { return n > 0 && apply(c, "diamonds", txId, -n); }

    /** Pays a finished match once. matchId must be unique per match, so a repeat pays nothing. Returns Coins added. */
    public static int awardMatch(Context c, String matchId, String game, java.util.Map<String, Integer> facts, int level) {
        if (facts.containsKey("complete")) sp(c).edit().putLong("match_day", today(c)).commit();   // a completed match unlocks today's login bonus
        if (facts.containsKey("complete")) Account.addXp(c, "xp:" + matchId, Account.XP_COMPLETE + (facts.containsKey("win") ? Account.XP_WIN : 0));
        int n = RewardConfig.get(c).matchCoins(game, facts, level);
        return n > 0 && addCoins(c, "match:" + matchId, n) ? n : 0;
    }

    // ---- rewarded ad limits (per calendar day on this phone)
    public static int coinAdsLeft(Context c) { return Math.max(0, RewardConfig.get(c).coinAdDaily() - used(c, "cad")); }
    public static int diamondAdsLeft(Context c) { return Math.max(0, RewardConfig.get(c).diamondAdDaily() - used(c, "dad")); }
    private static int used(Context c, String k) { SharedPreferences s = sp(c); return s.getLong(k + "_day", -1) == today(c) ? s.getInt(k, 0) : 0; }
    private static void markUsed(Context c, String k) { SharedPreferences s = sp(c); s.edit().putInt(k, used(c, k) + 1).putLong(k + "_day", today(c)).commit(); }

    /** One finished rewarded ad for Coins. Returns Coins added (0 when the daily limit is reached or the id repeats). */
    public static int grantCoinAd(Context c, String adTxId) {
        int r = RewardConfig.get(c).coinAdReward();
        if (coinAdsLeft(c) <= 0 || !addCoins(c, adTxId, r)) return 0;
        markUsed(c, "cad");
        return r;
    }
    public static int grantDiamondAd(Context c, String adTxId) {
        int r = RewardConfig.get(c).diamondAdReward();
        if (diamondAdsLeft(c) <= 0 || !addDiamonds(c, adTxId, r)) return 0;
        markUsed(c, "dad");
        return r;
    }

    // ---- daily login: available after the first completed match of the day, once per day
    public static boolean dailyLoginReady(Context c) { SharedPreferences s = sp(c); return s.getLong("match_day", -1) == today(c) && s.getLong("login_day", -1) != today(c); }
    public static boolean dailyLoginClaimed(Context c) { return sp(c).getLong("login_day", -1) == today(c); }
    /** Returns Coins added (0 when not ready or already claimed today). */
    public static int claimDailyLogin(Context c) {
        if (!dailyLoginReady(c)) return 0;
        int r = RewardConfig.get(c).dailyLogin();
        if (!addCoins(c, "login:" + today(c), r)) return 0;
        sp(c).edit().putLong("login_day", today(c)).commit();
        return r;
    }

    static void reset(Context c) { sp(c).edit().clear().commit(); CloudSync.reset(c); Session.reset(c); }
    static void setTestDay(Context c, long day) { sp(c).edit().putLong("testday", day).commit(); }
}
