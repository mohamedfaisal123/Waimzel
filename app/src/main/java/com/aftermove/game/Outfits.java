package com.aftermove.game;

import android.content.Context;

/** Which starting outfit the hero wears. 0 is the original red hoodie, 1..COUNT are the plain starting outfits. */
final class Outfits {
    static final int COUNT = 6;
    private Outfits() {}
    static int current(Context c) {
        int o = c.getSharedPreferences("waimzel_outfit", Context.MODE_PRIVATE).getInt("current", 0);
        return o < 0 || o > COUNT ? 0 : o;
    }
    static void set(Context c, int o) {
        if (o < 0 || o > COUNT) return;
        c.getSharedPreferences("waimzel_outfit", Context.MODE_PRIVATE).edit().putInt("current", o).apply();
    }
    static int next(Context c) { int n = (current(c) + 1) % (COUNT + 1); set(c, n); return n; }
}
