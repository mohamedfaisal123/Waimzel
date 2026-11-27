package com.aftermove.game;

import static org.junit.Assert.*;
import android.content.Context;
import org.robolectric.RuntimeEnvironment;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

@RunWith(RobolectricTestRunner.class)
public class WalletTest {
    private Context c;
    @Before public void setUp() { c = RuntimeEnvironment.getApplication(); Wallet.reset(c); }

    @Test public void sameTransactionPaysOnce() {
        assertTrue(Wallet.addCoins(c, "m1", 20));
        assertFalse(Wallet.addCoins(c, "m1", 20));
        assertEquals(20, Wallet.coins(c));
    }
    @Test public void cannotSpendBelowZeroAndRepeatedSpendIsIgnored() {
        Wallet.addCoins(c, "a", 100);
        assertFalse(Wallet.spendCoins(c, "s0", 120));
        assertTrue(Wallet.spendCoins(c, "s1", 60));
        assertFalse(Wallet.spendCoins(c, "s1", 60));
        assertEquals(40, Wallet.coins(c));
    }
    @Test public void adPaysCoinsAndDiamondTogetherAndCapsAtFourPerDay() {
        int total = 0;
        for (int i = 0; i < 6; i++) total += Wallet.grantAd(c, "ad" + i);
        assertEquals(400, total); assertEquals(400, Wallet.coins(c)); assertEquals(4, Wallet.diamonds(c));
        assertEquals(0, Wallet.coinAdsLeft(c));
        Wallet.setTestDay(c, Wallet.today() + 1);
        assertEquals(4, Wallet.coinAdsLeft(c));
        assertEquals(100, Wallet.grantAd(c, "adNext")); assertEquals(5, Wallet.diamonds(c));
    }
    @Test public void repeatedAdIdPaysOnce() {
        assertEquals(100, Wallet.grantAd(c, "same")); assertEquals(0, Wallet.grantAd(c, "same"));
        assertEquals(100, Wallet.coins(c)); assertEquals(1, Wallet.diamonds(c));
    }
    @Test public void balanceSurvivesNewReads() {
        Wallet.addDiamonds(c, "x", 3);
        assertEquals(3, Wallet.diamonds(c));
    }
    @Test public void matchPaysOncePerMatchId() {
        java.util.Map<String, Integer> f = new java.util.HashMap<>();
        f.put("complete", 1); f.put("win", 1); f.put("online", 1);
        assertEquals(32, Wallet.awardMatch(c, "m9", "aftermove", f, 0));
        assertEquals(0, Wallet.awardMatch(c, "m9", "aftermove", f, 0));
        assertEquals(32, Wallet.coins(c));
    }
    @Test public void computerAndOfflineGamesPayNothing() {
        java.util.Map<String, Integer> f = new java.util.HashMap<>(); f.put("complete", 1); f.put("win", 1);
        assertEquals(0, Wallet.awardMatch(c, "cpu1", "aftermove", f, 3));
        Wallet.awardHuman(c, "bt1", "aftermove", Level.SRC_FRIEND, 5, 1, new int[]{10, 9}, 0, "");   // Bluetooth or same Wi-Fi: nothing
        assertEquals(0, Wallet.coins(c)); assertEquals(0, Wallet.diamonds(c)); assertEquals(0, GiftBox.pending(c));
        assertFalse("a computer game does not unlock the login bonus", Wallet.dailyLoginReady(c));
        assertTrue(Wallet.applyServer(c, "coins", "ww1", 40));                                    // a match the server ran
        assertEquals(40, Wallet.coins(c)); assertTrue(Wallet.dailyLoginReady(c));
    }
}
