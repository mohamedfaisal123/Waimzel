package com.aftermove.game;

import static org.junit.Assert.*;
import java.util.concurrent.atomic.AtomicBoolean;
import org.json.JSONObject;
import org.junit.Test;

/** Simulation only (Robolectric not needed): the Play now search against a fake queue. */
@org.junit.runner.RunWith(org.robolectric.RobolectricTestRunner.class)
public class QuickPlayTest {
    private static JSONObject j(String s) { try { return new JSONObject(s); } catch (Exception e) { throw new RuntimeException(e); } }
    private static QuickPlay.Net net(final String quick, final String[] states, final String cancel, final int[] calls) {
        return new QuickPlay.Net() {
            int i = 0;
            public JSONObject quick() { calls[0]++; return j(quick); }
            public JSONObject state(String c) { return j(states[Math.min(i++, states.length - 1)]); }
            public JSONObject cancel() { calls[1]++; return j(cancel); }
        };
    }
    @Test public void matchedAtOnceNeedsNoWaiting() {
        int[] k = new int[2];
        assertEquals("ABC234", QuickPlay.find(net("{\"code\":\"ABC234\",\"waiting\":false}", new String[]{"{}"}, "{}", k), 1000, 10, new AtomicBoolean()));
        assertEquals(0, k[1]);
    }
    @Test public void waitsThenOpponentJoins() {
        int[] k = new int[2];
        assertEquals("ABC234", QuickPlay.find(net("{\"code\":\"ABC234\",\"waiting\":true}", new String[]{"{\"status\":\"open\"}", "{\"status\":\"playing\"}"}, "{}", k), 2000, 10, new AtomicBoolean()));
        assertEquals(0, k[1]);
    }
    @Test public void nobodyComesThenCancelsAndReturnsNullForTheBot() {
        int[] k = new int[2];
        assertNull(QuickPlay.find(net("{\"code\":\"ABC234\",\"waiting\":true}", new String[]{"{\"status\":\"open\"}"}, "{\"ok\":true,\"matched\":false}", k), 80, 10, new AtomicBoolean()));
        assertEquals(1, k[1]);
    }
    @Test public void joinedAtTheLastMomentStillPlaysThePerson() {
        int[] k = new int[2];
        assertEquals("ABC234", QuickPlay.find(net("{\"code\":\"ABC234\",\"waiting\":true}", new String[]{"{\"status\":\"open\"}"}, "{\"ok\":true,\"matched\":true,\"code\":\"ABC234\"}", k), 50, 10, new AtomicBoolean()));
    }
    @Test public void serverErrorMeansBot() {
        int[] k = new int[2];
        assertNull(QuickPlay.find(net("{\"error\":\"network\"}", new String[]{"{}"}, "{}", k), 50, 10, new AtomicBoolean()));
    }
}
