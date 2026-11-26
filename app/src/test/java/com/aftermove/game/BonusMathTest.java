package com.aftermove.game;

import static org.junit.Assert.*;
import org.junit.Test;

/** The ribbon percentages are real coins-per-EGP versus the smallest pack. */
public class BonusMathTest {
    private static int pct(int a, int p, int a0, int p0) { return (int) Math.round(((double) a / p) / ((double) a0 / p0) * 100.0 - 100.0); }
    @Test public void bonusesFollowTheRealRates() {
        int[] a = RewardsActivity.COIN_PACKS, p = RewardsActivity.COIN_PRICE;
        assertEquals(0, pct(a[0], p[0], a[0], p[0])); assertEquals(24, pct(a[1], p[1], a[0], p[0]));
        assertEquals(146, pct(a[2], p[2], a[0], p[0])); assertEquals(391, pct(a[3], p[3], a[0], p[0]));
        assertEquals(50, pct(RewardsActivity.GEM_PACKS[1], RewardsActivity.GEM_PRICE[1], RewardsActivity.GEM_PACKS[0], RewardsActivity.GEM_PRICE[0]));
    }
}
