package com.aftermove.game;

import android.content.Context;
import android.content.SharedPreferences;
import java.security.MessageDigest;

/**
 * Per-account storage. Coins, Diamonds, XP and level, outfits, dances, the gift box, stats and the upload outbox each live in their own file
 * per account (name + hash of the account id). Without an account (never signed in, or signed out) the file is a guest file that is
 * wiped on sign-out and never credited, so the app shows the zero state with the base outfit. Signing in again opens that account's files.
 * Data that existed before accounts were separated (the unsuffixed files) moves once into the first account that opens it.
 */
final class Store {
    private Store() {}
    static String suffix(Context c) {
        String uid = Session.accountId(c);
        if (uid.isEmpty()) return "__guest";
        try { byte[] d = MessageDigest.getInstance("SHA-256").digest(uid.getBytes("UTF-8")); StringBuilder sb = new StringBuilder("__u"); for (int i = 0; i < 6; i++) sb.append(String.format("%02x", d[i])); return sb.toString(); }
        catch (Exception e) { return "__u" + Math.abs(uid.hashCode()); }
    }
    static SharedPreferences prefs(Context c, String name) {
        Context app = c.getApplicationContext() != null ? c.getApplicationContext() : c;
        String sfx = suffix(app);
        SharedPreferences mine = app.getSharedPreferences(name + sfx, Context.MODE_PRIVATE);
        if (!sfx.equals("__guest")) migrate(app, name, mine);
        return mine;
    }
    private static synchronized void migrate(Context app, String name, SharedPreferences mine) {
        SharedPreferences flags = app.getSharedPreferences("waimzel_store_migrated", Context.MODE_PRIVATE);
        if (flags.getBoolean(name, false)) return;
        SharedPreferences legacy = app.getSharedPreferences(name, Context.MODE_PRIVATE);
        flags.edit().putBoolean(name, true).commit();
        if (legacy.getAll().isEmpty() || !mine.getAll().isEmpty()) return;
        SharedPreferences.Editor e = mine.edit();
        for (java.util.Map.Entry<String, ?> en : legacy.getAll().entrySet()) {
            Object v = en.getValue();
            if (v instanceof Integer) e.putInt(en.getKey(), (Integer) v); else if (v instanceof Long) e.putLong(en.getKey(), (Long) v);
            else if (v instanceof Boolean) e.putBoolean(en.getKey(), (Boolean) v); else if (v instanceof Float) e.putFloat(en.getKey(), (Float) v); else if (v instanceof String) e.putString(en.getKey(), (String) v);
        }
        e.commit(); legacy.edit().clear().commit();
    }
    /** Names of the per-account files. */
    static final String[] NAMES = {"waimzel_wallet", "waimzel_account", "waimzel_level", "waimzel_box", "waimzel_stats", "aftermove_points", "waimzel_outfit", "waimzel_dance", "waimzel_outbox", "waimzel_ledger"};
    /** Wipes the guest files (called on sign-out, so a signed-out phone is back at zero). */
    static void wipeGuest(Context c) {
        Context app = c.getApplicationContext() != null ? c.getApplicationContext() : c;
        for (String n : NAMES) app.getSharedPreferences(n + "__guest", Context.MODE_PRIVATE).edit().clear().commit();
    }
    /** Guests earn nothing: no Coins, Diamonds, XP, gifts or points. */
    static boolean canEarn(Context c) { return Session.hasAccount(c); }
}
