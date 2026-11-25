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
    public static boolean savedToCloud(Context c) { return status(c) == Status.READY && pending(c) == 0 && unverified(c) == 0; }
    /** Events the server kept only as unverified claims: they are NOT part of the cloud balance. */
    public static int unverified(Context c) { return sp(c).getInt("unv", 0); }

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

    /** Network seam so the upload logic can be tested without a server. */
    public interface Transport {
        /** GET state: returns lastSeq, or -1 when the call failed. */
        long lastSeq(String token) throws java.io.IOException;
        /** POST events (JSON array text); returns the response JSON text, or null on failure. */
        String post(String token, String eventsJson) throws java.io.IOException;
    }

    /** Source tag the server uses to decide trust. Only the server's own rules turn an event into balance. */
    static String sourceOf(String tx) {
        int i = tx.indexOf(':'); String p = i < 0 ? tx : tx.substring(0, i);
        switch (p) { case "match": case "level": case "login": case "xp": return p; case "outfit": return "spend"; default: return "ad"; }
    }

    /**
     * Uploads waiting events in order. Returns how many the server settled (applied, duplicate, rejected or kept as unverified claims).
     * Does nothing without a backend or an account token. The server balance is the truth: this never writes a balance on the phone.
     */
    public static synchronized int drain(Context c, Transport t, String token) {
        if (!CloudConfig.configured() && !(t != null && TEST_OVERRIDE)) return 0;
        if (token == null || token.isEmpty() || t == null) return 0;
        SharedPreferences s = sp(c);
        String q = s.getString("q", ""); if (q.isEmpty()) return 0;
        int acked = s.getInt("acked", 0), settled = 0;
        try {
            long last = t.lastSeq(token); if (last < 0) return 0;
            org.json.JSONArray arr = new org.json.JSONArray(); java.util.List<Integer> ids = new java.util.ArrayList<>();
            for (String line : q.split("\n")) {
                String[] f = line.split("\\|", 4); if (f.length < 4) continue;
                int id = Integer.parseInt(f[0]); if (id <= acked) continue;
                org.json.JSONObject o = new org.json.JSONObject();
                o.put("seq", last + 1 + ids.size()); o.put("tx", f[2]); o.put("kind", f[1].equals("xp") ? "xp" : f[1]); o.put("delta", Integer.parseInt(f[3])); o.put("source", sourceOf(f[2]));
                arr.put(o); ids.add(id); if (arr.length() >= 50) break;
            }
            if (arr.length() == 0) return 0;
            String resp = t.post(token, arr.toString()); if (resp == null) return 0;
            org.json.JSONArray res = new org.json.JSONObject(resp).optJSONArray("results"); if (res == null) return 0;
            for (int i = 0; i < res.length() && i < ids.size(); i++) {
                String st = res.getJSONObject(i).optString("status");
                if (st.equals("stale_seq") || st.equals("gap")) break;      // numbering is off: next drain re-reads the server's lastSeq
                acked = ids.get(i); settled++;
                if (st.equals("unverified_claim")) s.edit().putInt("unv", s.getInt("unv", 0) + 1).commit();
            }
            s.edit().putInt("acked", acked).commit();
        } catch (Exception e) { return settled; }
        return settled;
    }
    static boolean TEST_OVERRIDE = false;
    public static int pending(Context c) { SharedPreferences s = sp(c); return s.getInt("seq", 0) - s.getInt("acked", 0); }
    static void reset(Context c) { sp(c).edit().clear().commit(); }
}
