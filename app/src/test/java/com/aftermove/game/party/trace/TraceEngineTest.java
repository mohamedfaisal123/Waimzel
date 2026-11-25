package com.aftermove.game.party.trace;

import static org.junit.Assert.*;
import java.util.List;
import org.junit.Test;

public class TraceEngineTest {
    private static TraceEngine mk(int players, long seed, boolean humanHunter) {
        TraceEngine e = new TraceEngine();
        boolean[] h = new boolean[players]; h[0] = true;
        e.startWithRole(players, h, seed, humanHunter, 1);
        return e;
    }
    private static int firstRunner(TraceEngine e) { for (int i = 0; i < e.players(); i++) if (e.role(i) == TraceEngine.ROLE_RUNNER) return i; return -1; }
    private static int firstHunter(TraceEngine e) { for (int i = 0; i < e.players(); i++) if (e.role(i) == TraceEngine.ROLE_HUNTER) return i; return -1; }
    private static void release(TraceEngine e) { e.tick(TraceEngine.HUNTER_RELEASE_MS); }

    @Test public void mazeFullyConnectedAndStable() {
        for (long s = 0; s < 60; s++) {
            TraceEngine e = mk(4, s, false);
            for (int step = 0; step < 40; step++) {
                int[] d = e.testDist(0);
                for (int c = 0; c < TraceEngine.W * TraceEngine.H; c++) assertTrue("unreachable cell seed " + s, d[c] >= 0);
                e.tick(2000);
                if (e.isOver()) break;
            }
        }
    }

    @Test public void roleCountsAndPlayerRange() {
        for (int p = 2; p <= 8; p++) {
            TraceEngine e = mk(p, 7, false);
            int hunters = 0; for (int i = 0; i < p; i++) if (e.role(i) == TraceEngine.ROLE_HUNTER) hunters++;
            assertEquals(p >= 6 ? 2 : 1, hunters);
            assertEquals(TraceEngine.ROLE_RUNNER, e.role(0));
            TraceEngine h = mk(p, 7, true);
            assertEquals(TraceEngine.ROLE_HUNTER, h.role(0));
        }
        for (int bad : new int[]{0, 1, 9}) {
            try { TraceEngine x = new TraceEngine(); x.start(bad, new boolean[Math.max(bad, 1)], 1); fail(); } catch (IllegalArgumentException ok) { }
        }
    }

    @Test public void normalizedCoordinates() {
        TraceEngine e = mk(8, 3, false);
        for (int i = 0; i < 8; i++) { assertTrue(e.x(i) > 0 && e.x(i) < 1); assertTrue(e.y(i) > 0 && e.y(i) < 1); }
    }

    @Test public void hunterFrozenUntilRelease() {
        TraceEngine e = mk(3, 5, true);
        for (int d = 0; d < 4; d++) assertFalse(e.act(0, TraceActions.MOVE, d));
        release(e);
        boolean moved = false;
        for (int d = 0; d < 4; d++) moved |= e.act(0, TraceActions.MOVE, d);
        assertTrue(moved);
    }

    @Test public void walkingLeavesNoPrintsRunningDoes_twoSecondLife() {
        TraceEngine e = mk(3, 11, false);
        e.testClearDoors();
        int r = 0;
        int c = e.testCell(r);
        int d = e.testOpenDir(c);
        assertTrue(d >= 0);
        assertTrue(e.act(r, TraceActions.MOVE, d));
        assertEquals(0, e.footprints().size());
        e.tick(1000);
        int c2 = e.testCell(r); int d2 = -1;
        for (int k = 0; k < 4; k++) if (e.edgeState(c2 % TraceEngine.W, c2 / TraceEngine.W, k) == 1) d2 = k;
        assertTrue(e.act(r, TraceActions.SET_RUN, 1));
        assertTrue(e.act(r, TraceActions.MOVE, d2));
        assertEquals(1, e.footprints().size());
        e.tick(1900);
        assertEquals(1, e.footprints().size());
        e.tick(200);
        assertEquals(0, e.footprints().size());
    }

    @Test public void huntersCannotRun() {
        TraceEngine e = mk(3, 5, true);
        assertFalse(e.act(0, TraceActions.SET_RUN, 1));
    }

    @Test public void moveCooldownEnforcedAndRunFaster() {
        TraceEngine e = mk(2, 4, false);
        e.testClearDoors();
        int c = e.testCell(0); int d = e.testOpenDir(c);
        assertTrue(e.act(0, TraceActions.MOVE, d));
        assertEquals(TraceEngine.RUNNER_WALK_MS, e.cooldownMs(0));
        assertFalse(e.act(0, TraceActions.MOVE, (d + 2) % 4));
        e.tick(TraceEngine.RUNNER_WALK_MS);
        assertTrue(e.act(0, TraceActions.SET_RUN, 1));
        assertTrue(e.act(0, TraceActions.MOVE, (d + 2) % 4));
        assertEquals(TraceEngine.RUNNER_RUN_MS, e.cooldownMs(0));
    }

    @Test public void wallsBlockMovement() {
        TraceEngine e = mk(2, 8, false);
        int c = e.testCell(0);
        for (int d = 0; d < 4; d++) {
            int st = e.edgeState(c % TraceEngine.W, c / TraceEngine.W, d);
            if (st == 0 || st == 5) assertFalse(e.act(0, TraceActions.MOVE, d));
        }
        assertFalse(e.act(0, TraceActions.MOVE, 9));
    }

    @Test public void doorOpeningMakesSoundHunterCanHear() {
        for (long s = 0; s < 50; s++) {
            TraceEngine e = mk(2, s, false);
            int c = e.testCell(0);
            // walk the runner by BFS-free search: place next to a closed door
            int found = -1;
            for (int cc = 0; cc < TraceEngine.W * TraceEngine.H && found < 0; cc++) if (e.testClosedDoorDir(cc) >= 0) found = cc;
            if (found < 0) continue;
            e.testPlace(0, found);
            int d = e.testClosedDoorDir(found);
            assertEquals(0, e.soundsHeard().size());
            assertTrue(e.act(0, TraceActions.MOVE, d));
            assertEquals(1, e.soundsHeard().size());
            assertEquals(TraceEngine.DOOR_EXTRA_MS + TraceEngine.RUNNER_WALK_MS, e.cooldownMs(0));
            assertEquals(3, e.edgeState(found % TraceEngine.W, found / TraceEngine.W, d));
            e.tick(TraceEngine.SOUND_TTL_MS + 100);
            assertEquals(0, e.soundsHeard().size());
            return;
        }
        fail("no closed door found in 50 seeds");
    }

    @Test public void decoyCreatesFakeTrailTwoCharges() {
        TraceEngine e = mk(2, 9, false);
        assertEquals(2, e.decoyCharges(0));
        assertTrue(e.act(0, TraceActions.DECOY, 0));
        assertTrue(e.fakePrintCount() > 0);
        e.tick(400);
        assertTrue(e.act(0, TraceActions.DECOY, 0));
        e.tick(400);
        assertFalse(e.act(0, TraceActions.DECOY, 0));
        assertEquals(0, e.decoyCharges(0));
        e.tick(6000);
        assertEquals(0, e.fakePrintCount());
        // hunter cannot use it
        TraceEngine h = mk(2, 9, true);
        assertFalse(h.act(0, TraceActions.DECOY, 0));
    }

    @Test public void hideAndSearch() {
        TraceEngine e = mk(2, 13, false);
        release(e);
        int L = e.testLockerCell();
        assertTrue(L >= 0);
        int r = 0, h = 1;
        e.testPlace(r, 0 == L ? 1 : 0);
        assertFalse(e.act(r, TraceActions.HIDE, 0));      // not on a locker
        e.testPlace(r, L);
        assertTrue(e.act(r, TraceActions.HIDE, 0));
        assertTrue(e.isHidden(r));
        assertFalse(e.act(r, TraceActions.MOVE, 0));      // hidden runners do not move
        // hunter on same cell does not auto-catch
        e.testPlace(h, L);
        e.tick(50);
        assertEquals(TraceEngine.ST_ACTIVE, e.status(r));
        assertTrue(e.visibleRunners(h).isEmpty());
        assertTrue(e.nearbyMotion(h));
        assertTrue(e.act(h, TraceActions.SEARCH, 0));
        assertEquals(TraceEngine.ST_CAUGHT, e.status(r));
        assertTrue(e.isOver());
    }

    @Test public void nearbyMotionOnlyWhenCloseAndNoExactPosition() {
        TraceEngine e = mk(2, 13, false);
        release(e);
        int L = e.testLockerCell();
        e.testPlace(0, L); assertTrue(e.act(0, TraceActions.HIDE, 0));
        int far = -1;
        int[] d = e.testDist(L);
        for (int c = 0; c < d.length; c++) if (d[c] > 8 && Math.abs(c % TraceEngine.W - L % TraceEngine.W) + Math.abs(c / TraceEngine.W - L / TraceEngine.W) > 4) { far = c; break; }
        e.testPlace(1, far);
        assertFalse(e.nearbyMotion(1));
    }

    @Test public void hunterCatchesVisibleRunnerOnSameCell() {
        TraceEngine e = mk(2, 21, true);
        release(e);
        int r = 1;
        int c = e.testCell(r);
        e.testPlace(0, c);
        e.act(0, TraceActions.SEARCH, 0);   // no effect on visible runner
        // catch happens via moving onto the runner
        e.testClearDoors();
        int d = e.testOpenDir(c);
        int n = c + (d == 0 ? -TraceEngine.W : d == 1 ? 1 : d == 2 ? TraceEngine.W : -1);
        e.testPlace(0, n);
        e.tick(1000);
        assertTrue(e.act(0, TraceActions.MOVE, (d + 2) % 4));
        assertEquals(TraceEngine.ST_CAUGHT, e.status(r));
        assertTrue(e.isOver());
        assertArrayEquals(new int[]{1, 0}, e.outcome());
    }

    @Test public void runnerMovingIntoHunterIsCaught() {
        TraceEngine e = mk(2, 21, false);
        release(e);
        e.testClearDoors();
        int c = e.testCell(0); int d = e.testOpenDir(c);
        int n = c + (d == 0 ? -TraceEngine.W : d == 1 ? 1 : d == 2 ? TraceEngine.W : -1);
        e.testPlace(1, n);
        assertTrue(e.act(0, TraceActions.MOVE, d));
        assertEquals(TraceEngine.ST_CAUGHT, e.status(0));
    }

    @Test public void threeKeyPartsOpenGateThenEscapeWins() {
        TraceEngine e = mk(2, 31, false);
        e.testFreezeShift();
        release(e);
        assertFalse(e.gateOpen());
        for (int k = 0; k < 3; k++) {
            assertEquals(3 - k, e.keyPartCells().size());
            walkTo(e, 0, e.testKeyCell(k));
        }
        assertEquals(3, e.keysCollected_());
        assertTrue(e.gateOpen());
        assertEquals(TraceEngine.ST_ACTIVE, e.status(0));
        walkTo(e, 0, e.testGateCell());
        assertEquals(TraceEngine.ST_ESCAPED, e.status(0));
        assertTrue(e.isOver());
        assertArrayEquals(new int[]{1, 0}, e.outcome());
    }

    @Test public void gateDoesNotLetRunnerOutBeforeAllKeys() {
        TraceEngine e = mk(2, 31, false);
        e.testFreezeShift();
        walkTo(e, 0, e.testKeyCell(0));
        walkTo(e, 0, e.testGateCell());
        assertEquals(TraceEngine.ST_ACTIVE, e.status(0));
        assertFalse(e.gateOpen());
    }

    /** Walks along a BFS path, keeping hunters parked far away. */
    private static void walkTo(TraceEngine e, int seat, int target) {
        for (int guard = 0; guard < 500 && e.testCell(seat) != target; guard++) {
            int c = e.testCell(seat);
            int[] dist = e.testDist(target);
            int best = -1;
            for (int d = 0; d < 4; d++) {
                int st = e.edgeState(c % TraceEngine.W, c / TraceEngine.W, d);
                if (st == 0 || st == 5) continue;
                int n = c + (d == 0 ? -TraceEngine.W : d == 1 ? 1 : d == 2 ? TraceEngine.W : -1);
                if (best < 0 || dist[n] < dist[c + (best == 0 ? -TraceEngine.W : best == 1 ? 1 : best == 2 ? TraceEngine.W : -1)]) best = d;
            }
            e.tick(1000);
            // keep hunters away from the walker so the walk is not interrupted
            for (int i = 0; i < e.players(); i++) if (e.role(i) == TraceEngine.ROLE_HUNTER) e.testPlace(i, farFrom(e, c));
            assertTrue(e.act(seat, TraceActions.MOVE, best));
        }
        assertEquals(target, e.testCell(seat));
    }
    private static int farFrom(TraceEngine e, int c) {
        int[] d = e.testDist(c); int best = 0;
        for (int i = 0; i < d.length; i++) if (d[i] > d[best]) best = i;
        return best;
    }

    @Test public void timeLimitEndsGameHuntersWin() {
        TraceEngine e = mk(3, 2, false);
        // no AI calls: runners idle, hunter idle
        e.tick(TraceEngine.TIME_LIMIT_MS + 100);
        assertTrue(e.isOver());
        int[] o = e.outcome();
        for (int i = 0; i < 3; i++) assertEquals(e.role(i) == TraceEngine.ROLE_HUNTER ? 1 : 0, o[i]);
        assertFalse(e.act(0, TraceActions.MOVE, 0));
    }

    @Test public void visionRangeBlackoutAndFlashlight() {
        TraceEngine e = mk(2, 17, true);
        release(e);
        e.testClearDoors();
        // find a straight open corridor of length >= 4 from some cell
        int hc = -1, dir = -1;
        outer:
        for (int c = 0; c < TraceEngine.W * TraceEngine.H; c++) for (int d = 0; d < 4; d++) {
            int cur = c; int len = 0;
            while (len < 5 && e.edgeState(cur % TraceEngine.W, cur / TraceEngine.W, d) == 1) {
                cur += (d == 0 ? -TraceEngine.W : d == 1 ? 1 : d == 2 ? TraceEngine.W : -1); len++;
            }
            if (len >= 5) { hc = c; dir = d; break outer; }
        }
        assertTrue("no straight corridor in seed", hc >= 0);
        int step = (dir == 0 ? -TraceEngine.W : dir == 1 ? 1 : dir == 2 ? TraceEngine.W : -1);
        e.testForceBlackout(false);
        e.testPlace(0, hc);
        e.testPlace(1, hc + 2 * step);
        assertEquals(1, e.visibleRunners(0).size());
        e.testPlace(1, hc + 3 * step);
        assertEquals(0, e.visibleRunners(0).size());
        assertTrue(e.act(0, TraceActions.FLASHLIGHT, 1));
        assertEquals(1, e.visibleRunners(0).size());
        e.act(0, TraceActions.FLASHLIGHT, 0);
        e.testForceBlackout(true);
        e.testPlace(1, hc + 2 * step);
        assertEquals(0, e.visibleRunners(0).size());
        e.testPlace(1, hc + step);
        assertEquals(1, e.visibleRunners(0).size());
    }

    @Test public void flashlightBatteryLimited() {
        TraceEngine e = mk(2, 17, true);
        assertTrue(e.act(0, TraceActions.FLASHLIGHT, 1));
        e.tick(TraceEngine.FLASH_BATTERY_MS + 500);
        assertEquals(0, e.batteryMs(0));
        assertFalse(e.flashlightOn(0));
        assertFalse(e.act(0, TraceActions.FLASHLIGHT, 1));
        // runners have no flashlight
        TraceEngine r = mk(2, 17, false);
        assertFalse(r.act(0, TraceActions.FLASHLIGHT, 1));
    }

    @Test public void blackoutsHappenAndEnd() {
        TraceEngine e = mk(2, 1, false);
        boolean saw = false, sawEnd = false;
        for (int i = 0; i < 3600 && !e.isOver(); i++) {
            e.tick(50);
            if (e.isBlackout()) saw = true; else if (saw) sawEnd = true;
        }
        assertTrue(saw && sawEnd);
    }

    @Test public void shiftingDoorsChangeStateDuringPlay() {
        TraceEngine e = mk(2, 3, false);
        int[] before = e.testEdges().clone();
        e.tick(17000);
        int[] after = e.testEdges();
        int diff = 0;
        for (int i = 0; i < before.length; i++) if ((before[i] == 4 || before[i] == 5) && before[i] != after[i]) diff++;
        assertTrue(diff > 0);
    }

    @Test public void aiVsAiTerminatesWithValidOutcome_200Seeds() {
        for (long s = 0; s < 200; s++) {
            int players = 2 + (int) (s % 7);
            TraceEngine e = new TraceEngine();
            e.startWithRole(players, new boolean[players], s, s % 3 == 0, (int) (s % 3));
            // all seats are computer except seat 0 which start() forces human: drive it with a second engine call path
            // by clearing human via restore-free means: use aiStep on every seat except 0, and treat seat 0 via save/restore trick
            int guard = 0;
            while (!e.isOver() && guard++ < 20000) {
                e.tick(100);
                for (int i = 0; i < players; i++) driveAi(e, i);
            }
            assertTrue("seed " + s + " did not end", e.isOver());
            int[] o = e.outcome();
            assertEquals(players, o.length);
            int winners = 0; for (int v : o) { assertTrue(v == 0 || v == 1); winners += v; }
            assertTrue(winners > 0 && winners < players);
        }
    }

    /** Seat 0 is human in the engine contract; for AI-vs-AI the test plays it through a computer-flagged clone. */
    private static void driveAi(TraceEngine e, int seat) {
        if (seat == 0) {
            e.testAiForce(0);
        } else e.aiStep(seat);
    }

    @Test public void saveRestoreRoundTripAtRandomPoints() {
        for (long s = 0; s < 40; s++) {
            int players = 2 + (int) (s % 7);
            TraceEngine a = new TraceEngine();
            a.startWithRole(players, new boolean[players], s, false, 1);
            int cut = 20 + (int) ((s * 37) % 600);
            for (int i = 0; i < cut && !a.isOver(); i++) {
                a.tick(100);
                for (int k = 0; k < players; k++) driveAi(a, k);
            }
            String sv = a.save();
            TraceEngine b = new TraceEngine();
            b.restore(sv);
            assertEquals(sv, b.save());
            // both continue identically
            for (int i = 0; i < 100 && !a.isOver(); i++) {
                a.tick(100); b.tick(100);
                for (int k = 0; k < players; k++) { driveAi(a, k); driveAi(b, k); }
                assertEquals(a.save(), b.save());
            }
        }
    }

    @Test public void noExceptionsFor2To8Players_humansToo() {
        for (int p = 2; p <= 8; p++) {
            boolean[] h = new boolean[p]; java.util.Arrays.fill(h, true);
            TraceEngine e = new TraceEngine();
            e.start(p, h, p);
            for (int i = 0; i < 400; i++) {
                e.tick(100);
                for (int s = 0; s < p; s++) { e.act(s, TraceActions.MOVE, (i + s) % 4); e.aiStep(s); }
            }
        }
    }

    private static double runnerWinRate(int players, int aiLevel, int seeds) {
        int rw = 0;
        for (long s = 0; s < seeds; s++) {
            TraceEngine e = new TraceEngine();
            e.startWithRole(players, new boolean[players], s, false, aiLevel);
            int g = 0;
            while (!e.isOver() && g++ < 8000) { e.tick(50); for (int i = 0; i < players; i++) e.testAiForce(i); }
            if (e.escapedCount() > 0) rw++;
        }
        return rw / (double) seeds;
    }

    @Test public void balanceTwoPlayerViableAndNotOneSided() {
        double two = runnerWinRate(2, 1, 200);
        double four = runnerWinRate(4, 1, 200);
        double eight = runnerWinRate(8, 1, 200);
        System.out.println("runner win rates (AI level 1, 200 seeds): 2p=" + two + " 4p=" + four + " 8p=" + eight);
        assertTrue("2p " + two, two >= 0.15 && two <= 0.60);
        assertTrue("4p " + four, four >= 0.30 && four <= 0.75);
        assertTrue("8p " + eight, eight >= 0.30 && eight <= 0.80);
    }

    @Test public void computerRunnersUseDecoyDeviceAtHigherLevels() {
        int used = 0, usedEasy = 0;
        for (long s = 0; s < 100; s++) {
            for (int lvl : new int[]{0, 2}) {
                TraceEngine e = new TraceEngine();
                e.startWithRole(2, new boolean[2], s, false, lvl);
                int g = 0;
                while (!e.isOver() && g++ < 8000) { e.tick(50); for (int i = 0; i < 2; i++) e.testAiForce(i); }
                if (e.decoyCharges(0) < TraceEngine.DECOY_CHARGES) { if (lvl == 2) used++; else usedEasy++; }
            }
        }
        assertTrue("decoy used in " + used, used > 5);
        assertEquals(0, usedEasy);
    }

    @Test(expected = IllegalArgumentException.class) public void restoreRejectsGarbage() { new TraceEngine().restore("nope"); }
}
