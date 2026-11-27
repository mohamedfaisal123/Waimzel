package com.aftermove.game;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;

/**
 * Guest or account. Everyone starts as a guest and enters the app directly; a returning player is never asked again.
 * An account id only ever comes from a backend that verified the sign-in (setAccount). This build has no backend, so nobody can be signed in
 * and account-only features say so instead of pretending.
 */
public final class Session {
    private Session() {}
    private static final String PREFS = "waimzel_session";
    private static SharedPreferences sp(Context c) { return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE); }
    public static boolean hasAccount(Context c) { return !sp(c).getString("uid", "").isEmpty(); }
    public static String accountId(Context c) { return sp(c).getString("uid", ""); }
    public static boolean isGuest(Context c) { return !hasAccount(c); }
    /** Whether the player can sign in at all in this build. */
    public static boolean signInAvailable() { return CloudConfig.configured(); }
    /** Called only with an id a verified backend response returned. */
    static void setAccount(Context c, String uid) { sp(c).edit().putString("uid", uid == null ? "" : uid).commit(); }
    /** Whether the optional sign-up offer was already shown. Returning players and guests go straight in. */
    public static boolean welcomed(Context c) { return sp(c).getBoolean("welcomed", false); }
    public static void setWelcomed(Context c) { sp(c).edit().putBoolean("welcomed", true).commit(); }
    static void signOut(Context c) { sp(c).edit().clear().commit(); }
    /** Player sign-out: forgets the account and token, keeps the one-time welcome flag so the offer does not return. */
    public static void logout(Context c) { signOut(c); TokenStore.clear(c); Store.wipeGuest(c); setWelcomed(c); }
    static void reset(Context c) { signOut(c); }

    /** Runs the action for an account, or tells a guest what is missing. Guests keep every offline feature. */
    public static void requireAccount(Activity a, int featureRes, Runnable action) {
        if (hasAccount(a)) { action.run(); return; }
        String why = a.getString(signInAvailable() ? R.string.session_need_account : R.string.session_no_backend, a.getString(featureRes));
        new WzDialog(a).title(a.getString(R.string.session_title)).message(String.valueOf(why)).yes(a.getString(android.R.string.ok), null).show();
    }
}
