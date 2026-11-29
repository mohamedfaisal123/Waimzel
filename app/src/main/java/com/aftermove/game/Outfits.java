package com.aftermove.game;

import android.content.Context;

/**
 * The hero's wardrobe. Ids: 0 = the original red hoodie from the reference, 1..6 = the other outfits.
 * Free: 1 blue tee, 2 yellow tee, 6 white tee (the first three in the store). All other outfits cost in-game Coins; ids 20 and 21 are Featured and cost Diamonds. No real money.
 * Prices are virtual currency only.
 */
final class Outfits {
    static final int COUNT = 21;
    static final int DEFAULT = 1;
    /** The first three outfits in the store are free. */
    private static final boolean[] STARTER = new boolean[COUNT + 1];
    static { STARTER[1] = true; STARTER[2] = true; STARTER[6] = true; }
    private Outfits() {}
    /** In-game Coins prices (no real money anywhere). 0 = free. Ids 20 and 21 are Featured items priced in Diamonds instead. */
    private static final int[] PRICE = {800, 0, 0, 800, 1200, 1500, 0, 80000, 12000, 2500, 20000, 3000, 4000, 25000, 40000, 5000, 8000, 60000, 6000, 100000, 0, 0};
    private static final int[] DIAMONDS = new int[COUNT + 1];
    static { DIAMONDS[20] = 300; DIAMONDS[21] = 600; }
    static int price(int id) { return id >= 0 && id <= COUNT ? PRICE[id] : 0; }
    static int diamondPrice(int id) { return id >= 0 && id <= COUNT ? DIAMONDS[id] : 0; }
    static boolean featured(int id) { return diamondPrice(id) > 0; }
    private static String bought(Context c) { return Store.prefs(c, "waimzel_outfit").getString("bought", ""); }
    static boolean owned(Context c, int id) { return id >= 0 && id <= COUNT && (STARTER[id] || (","+bought(c)+",").contains(","+id+",")); }
    static final int BOUGHT = 0, NOT_ENOUGH = 1, REFUSED = 2, OFFLINE = 3;
    /** Buys an outfit at the SERVER (v0.48): the server prices it, takes the Coins or Diamonds and keeps the item. Never touches real money. Call off the UI thread. */
    static int tryBuy(Context c, int id) {
        if (id < 0 || id > COUNT || owned(c, id)) return REFUSED;
        boolean dia = featured(id); int cost = dia ? diamondPrice(id) : price(id);
        if (cost <= 0) return REFUSED;
        if ((dia ? Wallet.diamonds(c) : Wallet.coins(c)) < cost) return NOT_ENOUGH;   // the shown balance is the server's last answer; the server checks again
        int r = AccountSync.buyCode(c, AccountSync.http(c), id);
        return r == AccountSync.BUY_OK ? (owned(c, id) ? BOUGHT : REFUSED) : r == AccountSync.BUY_INSUFFICIENT ? NOT_ENOUGH : r == AccountSync.BUY_OFFLINE ? OFFLINE : REFUSED;
    }
    interface Done { void run(int result); }
    /** Same as tryBuy on a background thread; the answer arrives on the UI thread. */
    static void buyAsync(final android.app.Activity a, final int id, final Done done) {
        final Context app = a.getApplicationContext();
        Busy.show(a, R.string.busy_server);   // loading state until the server answers
        new Thread(() -> { final int r = tryBuy(app, id); a.runOnUiThread(() -> { if (a.isFinishing() || a.isDestroyed()) return; Busy.hide(a); done.run(r); }); }).start();
    }
    /** Shows an outfit the server says the player owns (purchase, box or restore). */
    static void grant(Context c, int id) {
        if (id < 0 || id > COUNT || owned(c, id)) return;
        String b = bought(c);
        Store.prefs(c, "waimzel_outfit").edit().putString("bought", b.isEmpty() ? String.valueOf(id) : b + "," + id).commit();
    }
    static int current(Context c) {
        int o = Store.prefs(c, "waimzel_outfit").getInt("current", DEFAULT);
        return owned(c, o) ? o : DEFAULT;
    }
    /** Wears an owned outfit; refuses anything not owned. */
    static boolean wear(Context c, int id) {
        if (!owned(c, id)) return false;
        Store.prefs(c, "waimzel_outfit").edit().putInt("current", id).apply();
        return true;
    }
    static boolean purchasable() { return true; }
}
