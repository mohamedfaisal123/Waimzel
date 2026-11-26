package com.aftermove.game;

import android.content.Context;

/**
 * The hero's wardrobe. Ids: 0 = the original red hoodie from the reference, 1..6 = the other outfits.
 * Starter outfits (simple colours, free): 1 blue tee, 2 yellow tee + jeans, 6 white tee + red shorts. The rest are locked until a price
 * is set (suggested range 500 to 900 Coins in the user's spec); there is NO purchase path yet, so nothing can be bought or deducted.
 */
final class Outfits {
    static final int COUNT = 19;
    static final int DEFAULT = 1;
    private static final boolean[] STARTER = {false, true, false, false, false, false, false, false, false, false, false, false, false, false, false, false, false, false, false, false};
    private Outfits() {}
    /** Virtual Coins prices, inside the spec's suggested 500-900 range for Basic Character Skin. Plain recolours 500, the two with extra pieces 700. */
    private static final int[] PRICE = {700, 0, 0, 500, 500, 700, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0};   // ids 7..19 have no price: not for sale until the owner sets one
    static int price(int id) { return id >= 0 && id <= COUNT ? PRICE[id] : 0; }
    private static String bought(Context c) { return c.getSharedPreferences("waimzel_outfit", Context.MODE_PRIVATE).getString("bought", ""); }
    static boolean owned(Context c, int id) { return id >= 0 && id <= COUNT && (STARTER[id] || (","+bought(c)+",").contains(","+id+",")); }
    /** Buys a locked outfit once with Coins (tx id makes a repeat free of charge). Returns true only when the purchase went through now. */
    static boolean buy(Context c, int id) {
        if (!purchasable() || id < 0 || id > COUNT || owned(c, id) || PRICE[id] <= 0) return false;   // off until the owner sets prices and the method
        if (!Wallet.spendCoins(c, "outfit:" + id, PRICE[id])) return false;
        String b = bought(c);
        c.getSharedPreferences("waimzel_outfit", Context.MODE_PRIVATE).edit().putString("bought", b.isEmpty() ? String.valueOf(id) : b + "," + id).commit();
        return true;
    }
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
