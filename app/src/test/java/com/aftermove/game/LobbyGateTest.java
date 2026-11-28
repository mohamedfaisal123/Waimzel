package com.aftermove.game;

import static org.junit.Assert.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Test;

/** Simulation only. The lobby settles once: found and timeout racing from two threads give exactly one outcome. */
public class LobbyGateTest {
    @Test public void firstSettleWinsAndLaterOnesAreIgnored() {
        LobbyGate g = new LobbyGate(); assertFalse(g.isSettled());
        assertTrue(g.settle()); assertTrue(g.isSettled());
        assertFalse(g.settle()); assertFalse(g.settle());
    }
    @Test public void foundAndTimeoutRacingGiveExactlyOneOutcome() throws Exception {
        for (int round = 0; round < 200; round++) {
            final LobbyGate g = new LobbyGate(); final AtomicInteger outcomes = new AtomicInteger(); final CountDownLatch go = new CountDownLatch(1);
            Runnable found = () -> { try { go.await(); } catch (Exception e) { } if (g.settle()) outcomes.incrementAndGet(); };
            Runnable timeout = () -> { try { go.await(); } catch (Exception e) { } if (g.settle()) outcomes.incrementAndGet(); };
            Thread a = new Thread(found), b = new Thread(timeout); a.start(); b.start(); go.countDown(); a.join(); b.join();
            assertEquals(1, outcomes.get());
        }
    }
}
