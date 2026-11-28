package com.aftermove.game;

import static org.junit.Assert.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

/** Ledger journal: reason, time and operation id are recorded; a repeated id changes nothing. Simulation only (Robolectric, not on a device). */
@RunWith(RobolectricTestRunner.class)
public class LedgerJournalTest {
    @Test public void everyChangeIsRecordedOnceAndShopCannotOverspend() {
        android.content.Context c = RuntimeEnvironment.getApplication(); Wallet.reset(c);
        int b0 = Wallet.coins(c);
        assertTrue(Wallet.seedCoins(c, "daily:1:x", 100));
        assertFalse("same op id twice", Wallet.seedCoins(c, "daily:1:x", 100));
        assertFalse("overspend refused", Wallet.seedSpendCoins(c, "shop:1", b0 + 100 + 1));
        assertTrue(Wallet.seedSpendCoins(c, "shop:2", 40));
        String[] j = Wallet.journal(c);
        assertEquals(2, j.length);
        assertTrue(j[0].contains("|coins|100|daily|daily:1:x|")); assertTrue(j[1].contains("|coins|-40|shop|shop:2|"));
        assertEquals(b0 + 60, Wallet.coins(c));
    }
}
