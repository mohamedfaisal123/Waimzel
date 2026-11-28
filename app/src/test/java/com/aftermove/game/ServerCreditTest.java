package com.aftermove.game;

import static org.junit.Assert.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/** Server-made credits join the single local balance once, are never queued back, and never touch a guest. Simulation only. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class ServerCreditTest {
    @Test public void serverCreditAppliesOnceAndIsNotSentBack() {
        android.content.Context c = RuntimeEnvironment.getApplication(); Wallet.reset(c);
        assertTrue(Wallet.seedCoins(c, "test-fund", 100));
        int queued = CloudSync.pending(c);
        assertTrue(Wallet.applyServer(c, "coins", "ww:ABC234", 35));
        assertEquals(135, Wallet.coins(c));
        assertFalse("same tx twice is ignored", Wallet.applyServer(c, "coins", "ww:ABC234", 35));
        assertEquals(135, Wallet.coins(c));
        assertEquals("not queued back to the server", queued, CloudSync.pending(c));
        assertFalse(Wallet.applyServer(c, "coins", "ww:NEG", -5));
        assertFalse("unknown kind refused", Wallet.applyServer(c, "gold", "ww:X", 5));
        assertTrue(Wallet.applyServer(c, "diamonds", "ww:D1", 3)); assertEquals(3, Wallet.diamonds(c));
    }
    @Test public void guestPullDoesNothing() {
        android.content.Context c = RuntimeEnvironment.getApplication(); Wallet.reset(c);
        CloudAuth.pullAsync(c, null);     // guest: returns immediately, no thread, no change
        assertEquals(0, Wallet.coins(c));
    }
}
