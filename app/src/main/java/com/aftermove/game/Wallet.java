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

    private static SharedPreferences sp(Context c) { return Store.prefs(c, PREFS); }
    public static int coins(Context c) { return checked(c).getInt("coins", 0); }
    public static int diamonds(Context c) { return checked(c).getInt("diamonds", 0); }
    private static String sealOf(Context c, int coins, int diamonds) { return Seal.mac(c, Session.accountId(c) + "|" + coins + "|" + diamonds); }
    /**
     * The wallet file, after the tamper check: the stored seal must match the balance. A file with no seal is an older save (sealed now);
     * a seal that does not match means the file was edited or an old copy was put back: the balance reads zero and the phone asks the server for the real one.
     */
    private static SharedPreferences checked(Context c) {
        SharedPreferences s = sp(c);
        int co = s.getInt("coins", 0), di = s.getInt("diamonds", 0);
        String seal = s.getString("seal", "");
        if (seal.isEmpty()) { if (co != 0 || di != 0) s.edit().putString("seal", sealOf(c, co, di)).commit(); return s; }
        if (!seal.equals(sealOf(c, co, di))) s.edit().putInt("coins", 0).putInt("diamonds", 0).putBoolean("tampered", true).putString("seal", sealOf(c, 0, 0)).commit();
        return s;
    }
    static boolean tampered(Context c) { return checked(c).getBoolean("tampered", false); }
    /** The server's balance replaces the local one (restore after sign-in, or after a failed tamper check). The server always wins. */
    static void setFromServer(Context c, int coins, int diamonds) {
        synchronized (Wallet.class) { sp(c).edit().putInt("coins", coins).putInt("diamonds", diamonds).putString("seal", sealOf(c, coins, diamonds)).putBoolean("tampered", false).commit(); }
    }
    /** Total earned since this counter started (balance minus spending is not lifetime). */
    public static int lifetimeCoins(Context c) { return sp(c).getInt("life_coins", 0); }
    public static int lifetimeDiamonds(Context c) { return sp(c).getInt("life_diamonds", 0); }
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

    /** Ledger journal: one line per applied change, "time|currency|delta|reason|opId|balanceAfter". Last 200 lines. Home and Shop read the same balance. */
    private static String journalWith(SharedPreferences s, String key, String txId, int delta) {
        String old = s.getString("journal", ""); String[] ls = old.isEmpty() ? new String[0] : old.split("\n");
        int bal = s.getInt(key, 0) + delta; int i = txId.indexOf(':'); String why = i > 0 ? txId.substring(0, i) : txId;
        StringBuilder sb = new StringBuilder();
        for (int k = Math.max(0, ls.length - 199); k < ls.length; k++) sb.append(ls[k]).append('\n');
        return sb.append(System.currentTimeMillis()).append('|').append(key).append('|').append(delta).append('|').append(why).append('|').append(txId).append('|').append(bal).toString();
    }
    static String[] journal(Context c) { String j = sp(c).getString("journal", ""); return j.isEmpty() ? new String[0] : j.split("\n"); }

    /** Applies a signed change once per id. Returns false when the id was used before or a debit would go below zero. */
    private static boolean apply(Context c, String key, String txId, int delta) {
        if (txId == null || txId.isEmpty() || delta == 0) return false;
        if (delta > 0 && !Store.canEarn(c)) return false;   // a signed-out phone earns nothing
        SharedPreferences s = checked(c);
        synchronized (Wallet.class) {
            if (seen(s, txId)) return false;
            int cur = s.getInt(key, 0);
            if (cur + delta < 0) return false;
            int nc = key.equals("coins") ? cur + delta : s.getInt("coins", 0), nd = key.equals("diamonds") ? cur + delta : s.getInt("diamonds", 0);
            SharedPreferences.Editor ed = s.edit().putInt(key, cur + delta).putString("seal", sealOf(c, nc, nd)).putString("tx", remember(s, txId));
            if (delta > 0) ed.putInt("life_" + key, s.getInt("life_" + key, 0) + delta);
            ed.putString("journal", journalWith(s, key, txId, delta));
            ed.commit();
            CloudSync.record(c, key, txId, delta);
            return true;
        }
    }
    /** Credits an amount the SERVER already made (a match it witnessed). Once per tx id, never queued back to the server. */
    static boolean applyServer(Context c, String kind, String txId, int n) {
        if (!Store.canEarn(c)) return false;
        if (n <= 0 || txId == null || txId.isEmpty() || !(kind.equals("coins") || kind.equals("diamonds") || kind.equals("xp"))) return false;
        SharedPreferences s = checked(c);
        if (kind.equals("xp")) {          // experience the server awarded for a witnessed online match: once per tx id, added to the player's points
            synchronized (Wallet.class) {
                if (seen(s, "srv:" + txId)) return false;
                s.edit().putString("tx", remember(s, "srv:" + txId)).commit();
                Level.setPoints(c, Level.points(c) + n);
                return true;
            }
        }
        synchronized (Wallet.class) {
            String id = "srv:" + txId;
            if (seen(s, id)) return false;
            int nc = kind.equals("coins") ? s.getInt("coins", 0) + n : s.getInt("coins", 0), nd = kind.equals("diamonds") ? s.getInt("diamonds", 0) + n : s.getInt("diamonds", 0);
            s.edit().putString("seal", sealOf(c, nc, nd)).putInt(kind, s.getInt(kind, 0) + n).putInt("life_" + kind, s.getInt("life_" + kind, 0) + n).putLong("match_day", today(c)).putString("tx", remember(s, id)).commit();   // an online match the server ran also unlocks today's login bonus
            return true;
        }
    }
    public static boolean addCoins(Context c, String txId, int n) { return n > 0 && apply(c, "coins", txId, n); }
    public static boolean addDiamonds(Context c, String txId, int n) { return n > 0 && apply(c, "diamonds", txId, n); }
    public static boolean spendCoins(Context c, String txId, int n) { return n > 0 && apply(c, "coins", txId, -n); }
    public static boolean spendDiamonds(Context c, String txId, int n) { return n > 0 && apply(c, "diamonds", txId, -n); }

    /** Pays a finished match once. matchId must be unique per match, so a repeat pays nothing. Returns Coins added. */
    public static int awardMatch(Context c, String matchId, String game, java.util.Map<String, Integer> facts, int level) {
        // Owner rule (Telegram 26667278): games against the computer, and every offline game (Bluetooth, same Wi-Fi), pay NOTHING: no Coins, Diamonds, XP or boxes,
        // and they do not unlock the daily login bonus. Only an online game the server ran pays, and online play needs a signed-in account.
        if (!facts.containsKey("online") || !Store.canEarn(c)) return 0;
        if (facts.containsKey("complete")) sp(c).edit().putLong("match_day", today(c)).commit();   // a completed match unlocks today's login bonus
        if (facts.containsKey("complete")) Level.onMatch(c, matchId, facts.containsKey("win"), level, facts.containsKey("src") ? facts.get("src") : 0, facts.containsKey("opp") ? facts.get("opp") : -1, facts.containsKey("close"), game);
        int n = RewardConfig.get(c).matchCoins(game, facts, level);
        return n > 0 && addCoins(c, "match:" + matchId, n) ? n : 0;
    }

    /** Pays a finished match against another person (Bluetooth or room). result: 1 win, 0 draw, -1 loss. Returns the text to show: body plus the Coins line. */
    public static String awardHuman(Context c, String matchId, String game, int src, int oppLevel, int result, int[] scores, int winner, String body) { return awardHuman(c, matchId, game, src, oppLevel, result, scores, winner, body, false); }
    static String awardHuman(Context c, String matchId, String game, int src, int oppLevel, int result, int[] scores, int winner, String body, boolean online) {
        java.util.Map<String, Integer> f = new java.util.HashMap<>();
        if (online) f.put("online", 1);
        f.put("complete", 1); f.put("src", src); f.put("opp", oppLevel);
        if (result > 0) { f.put("win", 1); if (Level.closeScore(scores, winner)) f.put("close", 1); } else if (result == 0) f.put("draw", 1);
        int got = awardMatch(c, matchId, game, f, Math.max(1, oppLevel));
        return got > 0 ? (body == null || body.isEmpty() ? "" : body + "\n") + c.getString(R.string.coins_earned, got) : body;
    }

    // ---- rewarded ad limits (per calendar day on this phone)
    public static int coinAdsLeft(Context c) { return Math.max(0, RewardConfig.get(c).coinAdDaily() - used(c, "cad")); }
    private static int used(Context c, String k) { SharedPreferences s = sp(c); return s.getLong(k + "_day", -1) == today(c) ? s.getInt(k, 0) : 0; }
    private static void markUsed(Context c, String k) { SharedPreferences s = sp(c); s.edit().putInt(k, used(c, k) + 1).putLong(k + "_day", today(c)).commit(); }

    /** One finished rewarded ad pays its Coins and its Diamond together and counts once toward the daily limit. Returns Coins added (0 when blocked). */
    public static int grantAd(Context c, String adTxId) {
        RewardConfig rc = RewardConfig.get(c);
        if (coinAdsLeft(c) <= 0) return 0;
        if (!addCoins(c, adTxId, rc.coinAdReward())) return 0;
        addDiamonds(c, adTxId + ":g", rc.diamondAdReward());
        markUsed(c, "cad");
        return rc.coinAdReward();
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

    static void reset(Context c) { Session.setAccount(c, "test-account"); Level.reset(c); GiftBox.reset(c); Dances.reset(c); sp(c).edit().clear().commit(); CloudSync.reset(c); }
    static void setTestDay(Context c, long day) { sp(c).edit().putLong("testday", day).commit(); }
}
