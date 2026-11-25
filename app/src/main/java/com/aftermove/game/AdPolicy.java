package com.aftermove.game;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Frequency rules for the full-screen interstitial. Pure logic, state kept on the phone so closing and reopening the app cannot cause a burst.
 * Rules (provisional, reversible): at most one interstitial per 3 finished matches, at least 60 s since any interstitial,
 * and at least 60 s since a rewarded ad. A clock that moves backwards counts as "not enough time passed".
 */
public final class AdPolicy {
    private AdPolicy() {}
    public static final int MATCHES_PER_AD = 3;
    public static final long MIN_GAP_MS = 60_000L;
    private static final String PREFS = "aftermove_adpolicy";

    private static SharedPreferences sp(Context c) { return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE); }

    public static void noteMatchFinished(Context c) { sp(c).edit().putInt("matches", sp(c).getInt("matches", 0) + 1).apply(); }
    public static void noteRewardedShown(Context c, long now) { sp(c).edit().putLong("last_rewarded", now).apply(); }
    public static void noteInterstitialShown(Context c, long now) { sp(c).edit().putInt("matches", 0).putLong("last_inter", now).apply(); }

    public static boolean interstitialDue(Context c, long now) {
        SharedPreferences s = sp(c);
        if (s.getInt("matches", 0) < MATCHES_PER_AD) return false;
        return gapOk(now, s.getLong("last_inter", 0)) && gapOk(now, s.getLong("last_rewarded", 0));
    }

    private static boolean gapOk(long now, long last) { return last == 0 || (now >= last && now - last >= MIN_GAP_MS); }
}
