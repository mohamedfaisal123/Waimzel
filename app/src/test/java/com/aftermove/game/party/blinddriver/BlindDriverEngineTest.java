package com.aftermove.game.party.blinddriver;

import static org.junit.Assert.*;
import static com.aftermove.game.party.blinddriver.BlindDriverActions.*;
import static com.aftermove.game.party.blinddriver.BlindDriverEngine.*;
import java.util.Random;
import org.junit.Test;

public class BlindDriverEngineTest {
    private static BlindDriverEngine make(int players, long seed) {
        BlindDriverEngine e = new BlindDriverEngine();
        boolean[] h = new boolean[players]; h[0] = true;
        e.start(players, h, seed);
        return e;
    }
    /** Open test map with no random events, car parked on node 0 (top-left). */
    private static BlindDriverEngine flat(long seed) {
        BlindDriverEngine e = make(2, seed);
        for (int i = 0; i < EDGES; i++) e.setEdge(i, E_OPEN);
        e.forceBarrier(-1, 0);
        e.suppressEvents();
        e.placeCar(0);
        return e;
    }

    // ---- perfect bot using only public getters ----
    private static int firstStep(BlindDriverEngine e, int from, int target, boolean useBarriers) {
        if (from == target) return -1;
        int[] dist = new int[NODES], first = new int[NODES], q = new int[NODES];
        java.util.Arrays.fill(dist, -1);
        int h = 0, t = 0; q[t++] = from; dist[from] = 0;
        while (h < t) {
            int u = q[h++];
            for (int d = 0; d < 4; d++) {
                int v = neighbor(u, d);
                if (v < 0 || dist[v] >= 0) continue;
                if (!(useBarriers ? e.moveAllowed(u, d) : e.staticAllowed(u, d))) continue;
                dist[v] = dist[u] + 1; first[v] = u == from ? d : first[u]; q[t++] = v;
                if (v == target) return first[v];
            }
        }
        return -1;
    }
    private static void botStep(BlindDriverEngine e) {
        int dr = e.driverSeat();
        e.act(dr, SPEED, 1);
        int u = e.carOnEdge() ? e.carTo() : e.carNode();
        int target = e.packageInCar() ? e.destNode() : e.packageNode();
        int d = firstStep(e, u, target, true);
        if (d < 0) d = firstStep(e, u, target, false);
        if (d < 0) { e.act(dr, STOP, 0); return; }
        e.act(dr, TURN, e.reversedControls() ? (d + 2) % 4 : d);
    }

    /** Map: strongly connected, destination far from start, time limit from the shortest route. */
    @Test public void mapIsSolvable() {
        for (long s = 0; s < 200; s++) {
            BlindDriverEngine e = make(2, s);
            assertNotEquals(e.startNode(), e.destNode());
            for (int a = 0; a < NODES; a += 7) for (int b = 0; b < NODES; b++) assertTrue(e.distance(a, b) >= 0);
            int d = e.distance(e.startNode(), e.destNode());
            assertTrue(d >= 5);
            assertEquals(d * 2400 + 10000, e.timeLimitMs());
            assertTrue(e.packageInCar());
        }
    }

    /** Roles: only the driver steers, only navigators hint; bad args refused. */
    @Test public void roles() {
        BlindDriverEngine e = make(3, 1);
        assertEquals(0, e.driverSeat());
        assertEquals(1, e.navigatorSeat());
        assertEquals(0, e.role(0)); assertEquals(1, e.role(1)); assertEquals(1, e.role(2));
        assertTrue(e.act(0, TURN, 1)); assertFalse(e.act(1, TURN, 1)); assertFalse(e.act(2, SPEED, 1)); assertFalse(e.act(1, STOP, 0));
        assertTrue(e.act(1, HINT, 2)); assertTrue(e.act(2, HINT, 3)); assertFalse(e.act(0, HINT, 1));
        assertEquals(3, e.hint());
        assertTrue(e.act(1, HINT, -1)); assertEquals(-1, e.hint());
        assertFalse(e.act(0, TURN, 4)); assertFalse(e.act(0, TURN, -1)); assertFalse(e.act(0, SPEED, 3));
        assertFalse(e.act(1, HINT, 4)); assertFalse(e.act(5, HINT, 1)); assertFalse(e.act(-1, HINT, 1)); assertFalse(e.act(0, 99, 0));
        BlindDriverEngine c = new BlindDriverEngine();
        c.configure(2);
        c.start(4, new boolean[]{true, true, true, true}, 5);
        assertEquals(2, c.driverSeat()); assertEquals(3, c.navigatorSeat());
        assertTrue(c.act(2, TURN, 0)); assertFalse(c.act(0, TURN, 0));
    }

    /** Driving: normal speed crosses a street in 1200 ms, slow 1800, fast 750 (14.4 steps rounds up); car keeps going straight. */
    @Test public void drivingSpeeds() {
        int[] ms = {1800, 1200, 750};
        for (int sp = 0; sp < 3; sp++) {
            BlindDriverEngine e = flat(1);
            e.act(0, SPEED, sp); e.act(0, TURN, 1);
            e.tick(50);
            assertTrue(e.carOnEdge()); assertEquals(1, e.carTo());
            e.tick(ms[sp] - 100);
            assertEquals(0, e.carNode());
            e.tick(100);
            assertEquals(1, e.carNode()); assertEquals(2, e.carTo());     // arrived and went straight on
            assertEquals(1, e.carHeading());
            assertEquals(sp, e.carSpeed());
        }
    }

    /** Position getters stay inside 0..1 and move toward the next junction. */
    @Test public void carPosition() {
        BlindDriverEngine e = flat(2);
        float x0 = e.carX();
        e.act(0, TURN, 1); e.tick(600);
        assertTrue(e.carX() > x0 && e.carX() < nodeX(1));
        assertEquals(nodeY(0), e.carY(), 1e-6);
        for (int v = 0; v < NODES; v++) { assertTrue(nodeX(v) >= 0 && nodeX(v) <= 1 && nodeY(v) >= 0 && nodeY(v) <= 1); }
    }

    /** Border, closed road and one-way violations are crashes: stall, no move. Normal speed keeps the package. */
    @Test public void crashes() {
        BlindDriverEngine e = flat(3);
        e.act(0, TURN, 0); e.tick(50);                    // up from the top row = border
        assertEquals(1, e.crashCount()); assertTrue(e.carStalled()); assertFalse(e.carOnEdge());
        assertTrue(e.packageInCar());
        e.act(0, TURN, 1);
        e.tick(1400); assertTrue(e.carStalled()); assertFalse(e.carOnEdge());
        e.tick(200);  assertFalse(e.carStalled());
        e.tick(50);   assertTrue(e.carOnEdge());          // queued turn used after the stall
        BlindDriverEngine c = flat(3);
        c.setEdge(edgeId(0, 1), E_CLOSED);
        c.act(0, TURN, 1); c.tick(50);
        assertEquals(1, c.crashCount());
        BlindDriverEngine o = flat(3);
        o.setEdge(edgeId(0, 1), E_ONEWAY_INC);            // allowed 0 -> 1 only
        assertTrue(o.staticAllowed(0, 1)); assertFalse(o.staticAllowed(1, 3));
        o.act(0, TURN, 1); o.tick(50); assertEquals(0, o.crashCount()); o.act(0, STOP, 0);
        o.tick(1250);
        assertEquals(1, o.carNode());
        o.act(0, TURN, 3); o.tick(50);                    // wrong way
        assertEquals(1, o.crashCount());
        BlindDriverEngine w = flat(3);
        w.setEdge(edgeId(0, 1), E_ONEWAY_DEC);            // allowed 1 -> 0 only
        w.act(0, TURN, 1); w.tick(50); assertEquals(1, w.crashCount());
    }

    /** Slow crash stalls only 500 ms; fast crash drops the package on a neighbouring junction. */
    @Test public void crashSeverity() {
        BlindDriverEngine s = flat(4);
        s.act(0, SPEED, 0); s.act(0, TURN, 0); s.tick(50);
        assertEquals(1, s.crashCount()); assertTrue(s.packageInCar());
        s.tick(450); assertTrue(s.carStalled()); s.tick(50); assertFalse(s.carStalled());
        BlindDriverEngine f = flat(4);
        f.act(0, SPEED, 2); f.act(0, TURN, 0); f.tick(50);
        assertEquals(1, f.crashCount()); assertEquals(1, f.dropCount());
        assertFalse(f.packageInCar());
        int p = f.packageNode();
        assertTrue(p == 1 || p == COLS);                  // neighbours of node 0
        BlindDriverEngine m = flat(4);
        m.act(0, SPEED, 1); m.act(0, TURN, 0); m.tick(50);
        assertTrue(m.packageInCar()); assertEquals(0, m.dropCount());
    }

    /** Dropped package must be picked up (by arriving at its junction) before delivery counts. */
    @Test public void pickupThenDeliver() {
        BlindDriverEngine e = flat(5);
        e.act(0, SPEED, 2); e.act(0, TURN, 0); e.tick(50);
        int p = e.packageNode();
        assertFalse(e.packageInCar());
        // drive over the destination without the package: no win
        e.placeCar(e.destNode());
        e.act(0, SPEED, 1);
        assertFalse(e.isOver());
        // pick it up: fetch with the bot until it is back in the car
        for (int i = 0; i < 4000 && !e.packageInCar() && !e.isOver(); i++) { botStep(e); e.tick(50); }
        assertTrue(e.packageInCar() || e.isOver());
        assertEquals(-1, e.packageNode() == p ? -1 : e.packageNode());
        for (int i = 0; i < 6000 && !e.isOver(); i++) { botStep(e); e.tick(50); }
        assertTrue(e.isOver());
        assertArrayEquals(new int[]{1, 1}, e.outcome());
    }

    /** Barriers block a street in both directions and vanish when their time is up. */
    @Test public void barriers() {
        BlindDriverEngine e = flat(6);
        int id = edgeId(0, 1);
        e.forceBarrier(id, 2000);
        assertFalse(e.moveAllowed(0, 1)); assertFalse(e.moveAllowed(1, 3));
        assertTrue(e.staticAllowed(0, 1));
        e.act(0, TURN, 1); e.tick(50);
        assertEquals(1, e.crashCount());
        e.tick(2000);
        assertTrue(e.moveAllowed(0, 1));
        assertEquals(-1, e.barrierEdgeId(0));
    }

    /** Barriers appear on their own, at most two, never under the moving car. */
    @Test public void barriersAppear() {
        int seenAny = 0;
        for (long s = 0; s < 30; s++) {
            BlindDriverEngine e = make(2, s);
            for (int i = 0; i < 800 && !e.isOver(); i++) {
                botStep(e); e.tick(50);
                int cnt = 0;
                for (int b = 0; b < 2; b++) if (e.barrierEdgeId(b) >= 0) cnt++;
                assertTrue(cnt <= 2);
                if (cnt > 0) seenAny++;
                if (e.carOnEdge()) {
                    int cur = edgeId(e.carNode(), e.carHeading());
                    assertTrue(e.barrierEdgeId(0) != cur && e.barrierEdgeId(1) != cur);
                }
            }
        }
        assertTrue(seenAny > 0);
    }

    /** Twists: reversed controls flip the steering; fog hides one quadrant from navigators. */
    @Test public void twists() {
        BlindDriverEngine e = flat(7);
        e.placeCar(COLS + 1);                              // row 1, col 1
        e.forceTwist(TWIST_REVERSE, 5000, 0);
        assertTrue(e.reversedControls());
        e.act(0, TURN, 1); e.tick(50);
        assertEquals(3, e.carHeading());                   // went left although "right" was pressed
        e.forceTwist(TWIST_NONE, 0, 0);
        assertFalse(e.reversedControls());
        BlindDriverEngine f = flat(7);
        f.forceTwist(TWIST_FOG, 5000, 3);
        assertTrue(f.fogActive()); assertEquals(3, f.fogQuadrant());
        assertFalse(f.navigatorSees(NODES - 1)); assertTrue(f.navigatorSees(0));
        int hidden = 0;
        for (int v = 0; v < NODES; v++) if (!f.navigatorSees(v)) hidden++;
        assertTrue(hidden >= 6 && hidden <= 12);
        f.tick(5000);
        assertFalse(f.fogActive()); assertEquals(-1, f.fogQuadrant());
        // twists do start by themselves
        boolean rev = false, fog = false;
        for (long s = 0; s < 20; s++) {
            BlindDriverEngine g = make(2, s);
            for (int i = 0; i < 700 && !g.isOver(); i++) { g.tick(50); rev |= g.reversedControls(); fog |= g.fogActive(); }
        }
        assertTrue(rev && fog);
    }

    /** STOP halts at the next junction; a new TURN starts the car again. */
    @Test public void stopCommand() {
        BlindDriverEngine e = flat(8);
        e.act(0, TURN, 1); e.tick(100);
        e.act(0, STOP, 0);
        e.tick(1300);
        assertEquals(1, e.carNode()); assertFalse(e.carOnEdge());
        e.tick(2000);
        assertEquals(1, e.carNode());
        e.act(0, TURN, 2); e.tick(50);
        assertTrue(e.carOnEdge()); assertEquals(2, e.carHeading());
    }

    /** Delivery wins for everyone; timeout loses for everyone; no actions after the end. */
    @Test public void winAndTimeout() {
        BlindDriverEngine e = make(3, 11);
        e.suppressEvents();
        int guard = 0;
        while (!e.isOver() && guard++ < 10000) { botStep(e); e.tick(50); }
        assertTrue(e.isOver()); assertArrayEquals(new int[]{1, 1, 1}, e.outcome());
        assertFalse(e.act(0, TURN, 1));
        BlindDriverEngine t = make(4, 12);
        t.forceTimeLeft(120);
        t.tick(100); assertFalse(t.isOver());
        t.tick(100);
        assertTrue(t.isOver()); assertArrayEquals(new int[]{0, 0, 0, 0}, t.outcome());
        assertEquals(0, t.timeLeftMs());
        assertFalse(t.act(1, HINT, 1));
        t.tick(5000); assertTrue(t.isOver());
    }

    /** Perfect play always delivers in time, all 200 seeds (maps and events are fair). */
    @Test public void perfectPlayAlwaysWins() {
        for (long s = 0; s < 200; s++) {
            BlindDriverEngine e = make(2 + (int) (s % 3), s);
            int guard = 0;
            while (!e.isOver() && guard++ < 20000) { botStep(e); e.tick(50); }
            assertTrue(e.isOver());
            assertEquals("seed " + s, 1, e.outcome()[0]);
            assertEquals(0, e.dropCount());
        }
    }

    /** Solo: computer navigator hints are mostly right but not always. */
    @Test public void computerNavigatorIsImperfect() {
        int hints = 0, wrong = 0;
        for (long s = 0; s < 100; s++) {
            BlindDriverEngine e = make(2, s);
            e.suppressEvents();
            for (int i = 0; i < 400 && !e.isOver(); i++) {
                e.aiStep(1);
                int u = e.carOnEdge() ? e.carTo() : e.carNode();
                int best = firstStep(e, u, e.packageInCar() ? e.destNode() : e.packageNode(), true);
                if (e.hint() >= 0 && best >= 0) { hints++; if (e.hint() != best) wrong++; }
                e.aiStep(0);
                e.tick(50);
            }
        }
        assertTrue(hints > 500);
        double rate = (double) wrong / hints;
        assertTrue("error rate " + rate, rate > 0.05 && rate < 0.30);
    }

    /** AI driver + AI navigator, 200 seeds: always ends with a valid co-op outcome; they win often. */
    @Test public void aiPlaythroughsTerminate() {
        int wins = 0;
        for (long s = 0; s < 200; s++) {
            int p = 2 + (int) (s % 3);
            BlindDriverEngine e = new BlindDriverEngine();
            e.configure((int) (s % p));
            e.start(p, new boolean[p], s);
            int guard = 0;
            while (!e.isOver()) {
                assertTrue(guard++ < 30000);
                for (int k = 0; k < p; k++) e.aiStep(k);
                e.tick(50 + (int) (s % 4) * 25);
            }
            int[] o = e.outcome();
            assertEquals(p, o.length);
            for (int v : o) assertEquals(o[0], v);
            assertTrue(o[0] == 0 || o[0] == 1);
            wins += o[0];
        }
        assertTrue("AI wins " + wins, wins > 60);
    }

    /** Human seats are untouched by aiStep. */
    @Test public void aiRespectsHumanSeats() {
        BlindDriverEngine e = new BlindDriverEngine();
        e.start(2, new boolean[]{true, true}, 3);
        String before = e.save();
        e.aiStep(0); e.aiStep(1); e.aiStep(7); e.aiStep(-1);
        assertEquals(before, e.save());
    }

    /** 2..4 players work; other counts rejected. */
    @Test public void playerCounts() {
        for (int p = 2; p <= 4; p++) {
            BlindDriverEngine e = new BlindDriverEngine();
            e.start(p, new boolean[p], 9);
            assertEquals(p, e.players());
            for (int i = 0; i < 400 && !e.isOver(); i++) { for (int k = 0; k < p; k++) e.aiStep(k); e.tick(100); }
        }
        for (int bad : new int[]{0, 1, 5, -2}) {
            try { new BlindDriverEngine().start(bad, new boolean[Math.max(bad, 1)], 1); fail("expected exception"); } catch (IllegalArgumentException ok) { }
        }
    }

    /** Save/restore at random mid-game points is exact and the continuation is identical. */
    @Test public void saveRestoreRoundTrip() {
        for (long s = 0; s < 60; s++) {
            int p = 2 + (int) (s % 3);
            BlindDriverEngine a = new BlindDriverEngine();
            a.start(p, new boolean[p], s);
            Random r = new Random(s + 5);
            int cut = r.nextInt(500);
            for (int i = 0; i < cut && !a.isOver(); i++) { for (int k = 0; k < p; k++) a.aiStep(k); a.tick(30 + r.nextInt(120)); }
            String saved = a.save();
            BlindDriverEngine b = new BlindDriverEngine();
            b.restore(saved);
            assertEquals(saved, b.save());
            for (int i = 0; i < 300 && !a.isOver(); i++) {
                int d = 30 + (i * 37) % 120;
                for (int k = 0; k < p; k++) { a.aiStep(k); b.aiStep(k); }
                a.tick(d); b.tick(d);
                assertEquals(a.save(), b.save());
            }
            assertEquals(a.isOver(), b.isOver());
        }
    }

    /** Same seed same game; tick chunking does not change the result. */
    @Test public void deterministic() {
        BlindDriverEngine a = make(2, 77), b = make(2, 77);
        assertEquals(a.save(), b.save());
        for (int i = 0; i < 200; i++) { a.aiStep(0); a.aiStep(1); a.tick(100); }
        for (int i = 0; i < 200; i++) { b.aiStep(0); b.aiStep(1); b.tick(50); b.tick(50); }
        assertEquals(a.save(), b.save());
        BlindDriverEngine d = make(2, 77), f = make(2, 77);
        d.tick(5000); f.tick(30); f.tick(70); f.tick(4900);
        assertEquals(d.save(), f.save());
        BlindDriverEngine g = make(2, 78);
        assertNotEquals(make(2, 77).save(), g.save());
    }

    @Test(expected = IllegalArgumentException.class) public void badSave() { new BlindDriverEngine().restore("nope"); }
}
