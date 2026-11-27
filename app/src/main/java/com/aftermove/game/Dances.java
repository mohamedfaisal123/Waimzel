package com.aftermove.game;

import android.content.Context;

/** Dance ownership. All five dance routines start locked (Wave and Spin are free) and are unlocked only by reward boxes. */
final class Dances {
    private Dances() {}
    static final int COUNT = 5;
    private static String raw(Context c) { return c.getSharedPreferences("waimzel_dance", Context.MODE_PRIVATE).getString("owned", ""); }
    static boolean owned(Context c, int i) { return i >= 0 && i < COUNT && ("," + raw(c) + ",").contains("," + i + ","); }
    static boolean unlock(Context c, int i) {
        if (i < 0 || i >= COUNT || owned(c, i)) return false;
        String r = raw(c); c.getSharedPreferences("waimzel_dance", Context.MODE_PRIVATE).edit().putString("owned", r.isEmpty() ? String.valueOf(i) : r + "," + i).commit(); return true;
    }
    static int ownedCount(Context c) { int n = 0; for (int i = 0; i < COUNT; i++) if (owned(c, i)) n++; return n; }
    static void reset(Context c) { c.getSharedPreferences("waimzel_dance", Context.MODE_PRIVATE).edit().clear().commit(); }
}
