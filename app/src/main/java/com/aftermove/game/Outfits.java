package com.aftermove.game;

import android.content.Context;

/**
 * The hero's wardrobe. Ids: 0 = the original red hoodie from the reference, 1..6 = the other outfits.
 * Starter outfits (simple colours, free): 1 blue tee, 2 yellow tee + jeans, 6 white tee + red shorts. The rest are locked until a price
 * is set (suggested range 500 to 900 Coins in the user's spec); there is NO purchase path yet, so nothing can be bought or deducted.
 */
final class Outfits {
    static final int COUNT = 6;
    static final int DEFAULT = 1;
    private static final boolean[] STARTER = {false, true, true, false, false, false, true};
    private Outfits() {}
    static boolean owned(Context c, int id) { return id >= 0 && id <= COUNT && STARTER[id]; }
    static int current(Context c) {
        int o = c.getSharedPreferences("waimzel_outfit", Context.MODE_PRIVATE).getInt("current", DEFAULT);
        return owned(c, o) ? o : DEFAULT;
    }
    /** Wears an owned outfit; refuses anything not owned. */
    static boolean wear(Context c, int id) {
        if (!owned(c, id)) return false;
        c.getSharedPreferences("waimzel_outfit", Context.MODE_PRIVATE).edit().putInt("current", id).apply();
        return true;
    }
    static boolean purchasable() { return false; }
}
