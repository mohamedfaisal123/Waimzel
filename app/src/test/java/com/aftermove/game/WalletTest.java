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
    @Test public void coinAdsCapAtFourPerDay() {
        int total = 0;
        for (int i = 0; i < 6; i++) total += Wallet.grantCoinAd(c, "ad" + i);
        assertEquals(800, total);
        assertEquals(800, Wallet.coins(c));
        assertEquals(0, Wallet.coinAdsLeft(c));
        Wallet.setTestDay(c, Wallet.today() + 1);
        assertEquals(4, Wallet.coinAdsLeft(c));
        assertEquals(200, Wallet.grantCoinAd(c, "adNext"));
    }
    @Test public void diamondAdOncePerDayAndRepeatIdIgnored() {
        assertEquals(10, Wallet.grantDiamondAd(c, "d1"));
        assertEquals(10, Wallet.grantDiamondAd(c, "d2"));
        assertEquals(0, Wallet.grantDiamondAd(c, "d3"));
        assertEquals(20, Wallet.diamonds(c));
    }
    @Test public void balanceSurvivesNewReads() {
        Wallet.addDiamonds(c, "x", 3);
        assertEquals(3, Wallet.diamonds(c));
    }
    @Test public void matchPaysOncePerMatchId() {
        java.util.Map<String, Integer> f = new java.util.HashMap<>();
        f.put("complete", 1); f.put("win", 1);
        assertEquals(32, Wallet.awardMatch(c, "m9", "aftermove", f, 0));
        assertEquals(0, Wallet.awardMatch(c, "m9", "aftermove", f, 0));
        assertEquals(32, Wallet.coins(c));
    }
}
