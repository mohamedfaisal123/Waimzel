package com.aftermove.game;

import android.app.Activity;

/**
 * Seam for paid Coin and Diamond packs. The decision (user, Telegram 21963658) is Google Play Billing, but nothing is connected yet:
 * no Play Console account, no fees, no payment code. The default provider is unavailable, so the Rewards buy buttons stay drawn unavailable.
 * A real provider must hand the purchase token to the server, and only a server-verified purchase may credit Coins or Diamonds.
 */
public final class Billing {
    private Billing() {}
    public interface Result { void onVerifiedPurchase(String productId); void onUnavailable(); void onCancelled(); }
    public interface Provider { boolean available(); void purchase(Activity a, String productId, Result r); }
    /** Used until Play Billing is connected: never sells anything. */
    public static final Provider NONE = new Provider() {
        @Override public boolean available() { return false; }
        @Override public void purchase(Activity a, String productId, Result r) { r.onUnavailable(); }
    };
    public static Provider provider = NONE;
    /** Product ids for the packs, in the same order as the Rewards cards. */
    public static String coinProduct(int amount) { return "coins_" + amount; }
    public static String gemProduct(int amount) { return "gems_" + amount; }
}
