package com.aftermove.game;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Cloud save status and the outbox of balance events.
 * Design: the phone never sends a balance. It sends events (id, kind, amount, evidence) and the server alone decides the balance,
 * applying each id once, in order, with limits. See server/BALANCES.md. Nothing is uploaded in this build: with no backend the status is NOT_CONNECTED
 * and events only wait in the outbox on this phone.
 */
public final class CloudSync {
    private CloudSync() {}
    public enum Status { NOT_CONNECTED, GUEST, READY }
    private static final String PREFS = "waimzel_outbox";
    private static final int KEEP = 500;
    private static SharedPreferences sp(Context c) { return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE); }

    public static Status status(Context c) {
        if (!CloudConfig.configured()) return Status.NOT_CONNECTED;
        return Session.hasAccount(c) ? Status.READY : Status.GUEST;
    }
    /** True only when a backend answered for this player. Never true in a build without one. */
    public static boolean savedToCloud(Context c) { return status(c) == Status.READY && sp(c).getInt("acked", 0) >= sp(c).getInt("seq", 0); }

    /** Records a wallet or XP change as an event. Called by Wallet after the local change is applied. */
    static synchronized void record(Context c, String kind, String txId, int delta) {
        SharedPreferences s = sp(c);
        String[] old = s.getString("q", "").isEmpty() ? new String[0] : s.getString("q", "").split("\n");
        StringBuilder sb = new StringBuilder();
        for (int i = Math.max(0, old.length - (KEEP - 1)); i < old.length; i++) sb.append(old[i]).append('\n');
        int seq = s.getInt("seq", 0) + 1;
        sb.append(seq).append('|').append(kind).append('|').append(txId.replace('|', '_').replace('\n', '_')).append('|').append(delta);
        s.edit().putString("q", sb.toString()).putInt("seq", seq).commit();
    }
    public static int pending(Context c) { SharedPreferences s = sp(c); return s.getInt("seq", 0) - s.getInt("acked", 0); }
    static void reset(Context c) { sp(c).edit().clear().commit(); }
}
