package com.aftermove.game.party.rooftop;

import static org.junit.Assert.*;
import com.aftermove.game.party.rooftop.RooftopActions;
import java.util.List;
import org.junit.Test;

public class RooftopEngineTest {
    static final int E = 3, S = 5, W_ = 7;
    private static RooftopEngine mk(int players, long seed, int mode, int stage, boolean last) {
        RooftopEngine e = new RooftopEngine();
        e.startMode(players, new boolean[players], seed, mode, stage, last);
        return e;
    }
    private static RooftopEngine mk2() { RooftopEngine e = mk(2, 1, 0, 0, false); e.tick(1100); e.pollEvents(); return e; }
    private static int c(int t) { return t * 1000 + 500; }
    private static int count(List<String> l, String prefix) { int n = 0; for (String s : l) if (s.startsWith(prefix)) n++; return n; }
    /** Moves both away from any item spot pickup by giving them a weapon. */
    private static void arm(RooftopEngine e, int s, int w) { e.testGive(s, w, 3); }

    @Test public void stagesAreValidAndConnected() {
        for (int st = 0; st < RooftopEngine.STAGES; st++) {
            RooftopEngine e = mk(6, 1, 0, st, false);
            int[] bag = e.testBfs(e.testBagTile());
            for (int sp : e.testSpawn()) { assertEquals(0, e.testTile(sp % 20, sp / 20)); assertTrue("spawn unreachable stage " + st, bag[sp] >= 0); }
            assertEquals(0, e.testTile(e.testBagTile() % 20, e.testBagTile() / 20));
            boolean anyDeliv = false;
            boolean[] dv = e.testDeliv();
            for (int t = 0; t < dv.length; t++) if (dv[t]) { anyDeliv = true; assertEquals(0, e.testTile(t % 20, t / 20)); assertTrue(bag[t] >= 0); }
            assertTrue(anyDeliv);
            for (int sp : e.testSpots()) { assertEquals(0, e.testTile(sp % 20, sp / 20)); assertTrue(bag[sp] >= 0); }
            for (int x = 0; x < 20; x++) { assertEquals(1, e.tileType(x, 0)); assertEquals(1, e.tileType(x, 11)); }
        }
    }

    @Test public void playerCountsAndModes() {
        for (int p = 2; p <= 6; p++) { for (int m : new int[]{0, 2}) { RooftopEngine e = mk(p, 5, m, 0, false); assertEquals(p, e.players()); } }
        mk(4, 5, RooftopEngine.MODE_2V2, 0, false);
        for (int[] bad : new int[][]{{1, 0}, {7, 0}, {3, 1}, {5, 1}}) {
            try { mk(bad[0], 1, bad[1], 0, false); fail(); } catch (IllegalArgumentException ok) { }
        }
        try { mk(2, 1, 0, 3, false); fail(); } catch (IllegalArgumentException ok) { }
        RooftopEngine t = mk(4, 1, 1, 0, false);
        assertEquals(t.team(0), t.team(1)); assertEquals(t.team(2), t.team(3)); assertNotEquals(t.team(0), t.team(2));
        RooftopEngine b = mk(5, 1, 2, 0, false);
        assertEquals(b.team(0), b.team(2)); assertNotEquals(b.team(0), b.team(1));
        RooftopEngine f = mk(3, 1, 0, 0, false);
        assertNotEquals(f.team(0), f.team(1));
    }

    @Test public void movementSpeedWallsAndNormalizedCoords() {
        RooftopEngine e = mk2();
        e.testPlace(0, c(3), c(6)); arm(e, 0, 1);
        double x0 = e.x(0);
        e.act(0, RooftopActions.MOVE, E); e.tick(1000);
        double moved = (e.x(0) - x0) * 20;
        assertTrue("moved " + moved, moved > 3.5 && moved < 4.6);
        assertTrue(e.x(0) > 0 && e.x(0) < 1 && e.y(0) > 0 && e.y(0) < 1);
        // wall at (4,4): walk north into it from (4,5) tile center; stop below it
        RooftopEngine w = mk2();
        w.testPlace(0, c(4), c(6)); w.testGive(0, 1, 3);
        w.act(0, RooftopActions.MOVE, 1); w.tick(2000);
        assertEquals(2, w.testTile(4, 4));
        assertTrue(w.testPy(0) > 5000 + 300);   // never entered the wall tile row 4 (y<5000)
        assertEquals(RooftopEngine.ST_ALIVE, w.status(0));
    }

    @Test public void actionValidation() {
        RooftopEngine e = mk2();
        assertFalse(e.act(0, RooftopActions.MOVE, 9)); assertFalse(e.act(0, RooftopActions.FACE, 0));
        assertFalse(e.act(0, 99, 0)); assertFalse(e.act(5, RooftopActions.MOVE, 1)); assertFalse(e.act(0, RooftopActions.USE, 0)); // no weapon
        assertTrue(e.act(0, RooftopActions.FACE, 7)); assertEquals(7, e.facing(0));
    }

    @Test public void fallingOffEdgeDropsBagLosesWeaponRespawnsWithShield() {
        RooftopEngine e = mk2();
        e.testPlace(0, c(1), c(5)); e.testGive(0, 2, 2); e.testGiveBag(0);
        e.act(0, RooftopActions.MOVE, W_);
        e.tick(600);
        assertEquals(RooftopEngine.ST_FALLEN, e.status(0));
        assertEquals(0, e.weapon(0));
        assertEquals(-1, e.bagCarrier());
        assertTrue(e.bagOnField());
        double[] bp = e.bagPos();
        assertTrue(bp[0] * 20 >= 1.0);                   // dropped on solid floor, not in the void
        assertEquals(1, e.fallCount(0));
        e.tick(2000);
        assertEquals(RooftopEngine.ST_ALIVE, e.status(0));
        assertTrue(e.isShielded(0));
        assertEquals(c(1), e.testPx(0)); assertEquals(c(1), e.testPy(0));
        assertTrue(count(e.pollEvents(), "fall") >= 1);
    }

    @Test public void bagAppearsPickedUpAndSlowsCarrier() {
        RooftopEngine e = mk(2, 1, 0, 0, false);
        assertFalse(e.bagOnField());
        e.tick(1100);
        assertTrue(e.bagOnField());
        e.testPlace(0, c(10), c(6)); arm(e, 0, 1);
        e.tick(50);
        assertEquals(0, e.bagCarrier());
        e.testPlace(0, c(2), c(6)); arm(e, 0, 1);
        e.act(0, RooftopActions.MOVE, E); e.tick(1000);
        double d = e.x(0) * 20 - 2.5;
        assertTrue("carrier speed " + d, d > 2.9 && d < 4.0);   // 85% of 4.5 t/s
    }

    @Test public void deliveryScoresPointAndBagReturnsToCentre() {
        RooftopEngine e = mk2();
        e.testGiveBag(0); e.testPlace(0, c(9), c(1)); arm(e, 0, 1);
        e.tick(50);
        assertEquals(1, e.teamScore(e.team(0)));
        assertEquals(-1, e.bagCarrier());
        assertFalse(e.bagOnField());
        e.tick(1600);
        assertTrue(e.bagOnField());
        assertEquals(10.5 / 20, e.bagPos()[0], 1e-9);
        assertTrue(e.pollEvents().toString().contains("deliver"));
    }

    @Test public void holdingFifteenSecondsScoresAPoint() {
        RooftopEngine e = mk2();
        e.testGiveBag(0); e.testPlace(0, c(3), c(3)); arm(e, 0, 1);
        e.tick(14000);
        assertEquals(0, e.teamScore(e.team(0)));
        assertTrue(e.holdLeftMs() <= 1000);
        e.tick(1100);
        assertEquals(1, e.teamScore(e.team(0)));
        assertTrue(e.pollEvents().toString().contains("hold"));
    }

    @Test public void droppingResetsHoldTimer() {
        RooftopEngine e = mk2();
        e.testGiveBag(0); e.testPlace(0, c(3), c(3)); arm(e, 0, 1);
        e.tick(10000);
        e.testGiveBag(0);  // fresh carry resets timer (as after pickup)
        assertEquals(15000, e.holdLeftMs());
    }

    @Test public void firstToThreeWins() {
        RooftopEngine e = mk2();
        for (int i = 0; i < 3; i++) { assertFalse(e.isOver()); e.testGiveBag(0); e.testPlace(0, c(9), c(1)); arm(e, 0, 1); e.tick(50); e.tick(1700); }
        assertTrue(e.isOver());
        assertArrayEquals(new int[]{1, 0}, e.outcome());
        assertFalse(e.act(0, RooftopActions.MOVE, 1));
    }

    @Test public void pillowKnocksBackDropsBagDamagesCrate() {
        RooftopEngine e = mk2();
        e.testGiveBag(0); e.testPlace(0, c(12), c(6)); e.testPlace(1, c(11), c(6)); arm(e, 0, 1); e.testGive(1, 4, 3);
        e.act(1, RooftopActions.FACE, E);
        assertTrue(e.act(1, RooftopActions.USE, 0));
        assertEquals(-1, e.bagCarrier());
        assertTrue("knock " + e.testKx(0), e.testKx(0) > 4000);
        assertEquals(RooftopEngine.ST_ALIVE, e.status(0));
        assertEquals(2, e.charges(1));
        // crate: two hits destroy
        RooftopEngine c2 = mk2();
        c2.testPlace(0, c(9), c(6)); c2.testGive(0, 4, 3);
        c2.act(0, RooftopActions.FACE, S);
        assertEquals(3, c2.tileType(9, 7));
        c2.act(0, RooftopActions.USE, 0); assertEquals(1, c2.crateHp(9, 7));
        c2.tick(700);
        c2.act(0, RooftopActions.USE, 0); assertEquals(0, c2.tileType(9, 7));
    }

    @Test public void useCooldownAndChargesRunOut() {
        RooftopEngine e = mk2();
        e.testPlace(0, c(9), c(6)); e.testGive(0, 4, 1);
        assertTrue(e.act(0, RooftopActions.USE, 0));
        assertEquals(0, e.weapon(0));       // last charge used
        assertFalse(e.act(0, RooftopActions.USE, 0));
        e.testGive(0, 4, 3);
        assertTrue(e.act(0, RooftopActions.USE, 0));
        assertFalse(e.act(0, RooftopActions.USE, 0));   // 600 ms action cooldown
        e.tick(650);
        assertTrue(e.act(0, RooftopActions.USE, 0));
    }

    @Test public void fanPushesOpponentsAwayWithoutDroppingBag() {
        RooftopEngine e = mk2();
        e.testPlace(0, c(6), c(6)); e.testPlace(1, c(8), c(6)); e.testGive(0, 2, 2); e.testGiveBag(1); e.testGive(1, 1, 1);
        e.act(0, RooftopActions.FACE, E);
        assertTrue(e.act(0, RooftopActions.USE, 0));
        assertTrue("fan knock " + e.testKx(1), e.testKx(1) > 3000);
        assertEquals(1, e.bagCarrier());
        // out of cone (behind) is not pushed
        RooftopEngine b = mk2();
        b.testPlace(0, c(6), c(6)); b.testPlace(1, c(4), c(6)); b.testGive(0, 2, 2); b.testGive(1, 1, 1);
        b.act(0, RooftopActions.FACE, E); b.act(0, RooftopActions.USE, 0);
        assertEquals(0, b.testKx(1));
    }

    @Test public void fanCanPushAnOpponentOffTheRoof() {
        RooftopEngine e = mk2();
        e.testPlace(0, c(3), c(6)); e.testPlace(1, c(2), c(6)); e.testGive(0, 2, 2); e.testGive(1, 1, 1);
        e.act(0, RooftopActions.FACE, W_);
        e.testPlace(1, 1100, c(6)); // right at the edge, 1.1 tiles
        e.testPlace(0, 2300, c(6));
        e.act(0, RooftopActions.USE, 0);
        e.tick(1000);
        assertEquals(RooftopEngine.ST_FALLEN, e.status(1));
    }

    @Test public void slipperFliesOutHitsOnceAndReturnsToOwner() {
        RooftopEngine e = mk2();
        e.testPlace(0, c(6), c(6)); e.testPlace(1, c(9), c(6)); e.testGive(0, 1, 3); e.testGive(1, 4, 1); e.testGiveBag(1);
        e.testShield(1, 0);
        e.act(0, RooftopActions.FACE, E);
        assertTrue(e.act(0, RooftopActions.USE, 0));
        assertEquals(1, e.projectiles().size());
        e.tick(400);
        assertEquals(1, count(e.pollEvents(), "slipper hit"));
        assertEquals(-1, e.bagCarrier());
        assertFalse(e.act(0, RooftopActions.USE, 0));                  // slipper still out
        e.tick(4000);
        assertEquals(0, e.projectiles().size());
        assertEquals(1, e.weapon(0)); assertEquals(2, e.charges(0));   // back in hand
        e.tick(700);
        assertTrue(e.act(0, RooftopActions.USE, 0));
    }

    @Test public void slipperStopsAtWallAndReturns() {
        RooftopEngine e = mk2();
        e.testPlace(0, c(2), c(4)); e.testPlace(1, c(15), c(6)); e.testGive(0, 1, 3); e.testGive(1, 4, 1);
        e.act(0, RooftopActions.FACE, E);   // wall at (4,4)
        e.act(0, RooftopActions.USE, 0);
        e.tick(150);
        List<int[]> p = e.projectiles();
        assertEquals(1, p.size());
        assertEquals(1, p.get(0)[4]);    // returning
        e.tick(2000);
        assertEquals(0, e.projectiles().size());
    }

    @Test public void waterBombSlowsForThreeSeconds() {
        RooftopEngine e = mk2();
        e.testPlace(0, c(6), c(6)); e.testPlace(1, c(9), c(6)); e.testGive(0, 3, 2); e.testGive(1, 4, 1);
        e.act(0, RooftopActions.FACE, E); e.act(0, RooftopActions.USE, 0);
        e.tick(500);
        assertTrue(e.isSlowed(1));
        e.act(1, RooftopActions.MOVE, E);
        e.tick(2000);
        assertTrue(e.isSlowed(1));
        e.tick(1100);
        assertFalse(e.isSlowed(1));
        // slowed speed is half
        RooftopEngine s = mk2();
        s.testPlace(1, c(8), c(6)); s.testGive(1, 4, 1); s.testPlace(0, c(5), c(6)); s.testGive(0, 3, 2);
        s.act(0, RooftopActions.FACE, E); s.act(0, RooftopActions.USE, 0);
        s.tick(300);
        assertTrue(s.isSlowed(1));
        int x0 = s.testPx(1);
        s.act(1, RooftopActions.MOVE, 1); s.tick(1000);
        assertTrue("slowed dist " + (s.testPy(1) - 6500), Math.abs(s.testPy(1) - 6500) < 2600 && Math.abs(s.testPy(1) - 6500) > 1500);
    }

    @Test public void waterBalloonBlursOpponentOnly() {
        RooftopEngine e = mk2();
        e.testPlace(0, c(6), c(6)); e.testPlace(1, c(9), c(6)); e.testGive(0, 6, 3); e.testGive(1, 4, 1);
        e.act(0, RooftopActions.FACE, E); e.act(0, RooftopActions.USE, 0);
        e.tick(500);
        assertTrue(e.isBlurred(1)); assertFalse(e.isBlurred(0));
        e.tick(3100);
        assertFalse(e.isBlurred(1));
    }

    @Test public void mopMakesSlipperyZoneForSixSeconds() {
        RooftopEngine e = mk2();
        e.testPlace(0, c(12), c(6)); e.testGive(0, 5, 2); e.testPlace(1, c(16), c(10)); e.testGive(1, 4, 1);
        e.act(0, RooftopActions.FACE, E); e.act(0, RooftopActions.USE, 0);
        assertEquals(1, e.slipperyZones().size());
        // slide: run east through the zone then release the stick
        e.act(0, RooftopActions.MOVE, E); e.tick(600);
        e.act(0, RooftopActions.MOVE, 0);
        int x0 = e.testPx(0);
        e.tick(300);
        int slid = e.testPx(0) - x0;
        // control: same on dry floor
        RooftopEngine d = mk2();
        d.testPlace(0, c(3), c(3)); d.testGive(0, 1, 1); d.testPlace(1, c(16), c(10)); d.testGive(1, 4, 1);
        d.act(0, RooftopActions.MOVE, E); d.tick(600); d.act(0, RooftopActions.MOVE, 0);
        int dx0 = d.testPx(0); d.tick(300);
        int dry = d.testPx(0) - dx0;
        assertTrue("slid " + slid + " dry " + dry, slid > dry + 300);
        e.tick(6000);
        assertEquals(0, e.slipperyZones().size());
    }

    @Test public void noFriendlyFireInTeamModes() {
        RooftopEngine e = mk(4, 1, RooftopEngine.MODE_2V2, 0, false);
        e.tick(1100);
        e.testPlace(0, c(6), c(6)); e.testPlace(1, c(7), c(6)); e.testGive(0, 4, 3); e.testGive(1, 4, 1); e.testGiveBag(1);
        e.testPlace(2, c(16), c(10)); e.testPlace(3, c(16), c(9)); e.testGive(2, 4, 1); e.testGive(3, 4, 1);
        e.act(0, RooftopActions.FACE, E); e.act(0, RooftopActions.USE, 0);
        assertEquals(0, e.testKx(1));
        assertEquals(1, e.bagCarrier());
    }

    @Test public void shieldProtectsAfterRespawn() {
        RooftopEngine e = mk2();
        e.testPlace(0, c(6), c(6)); e.testPlace(1, c(7), c(6)); e.testGive(0, 4, 3); e.testGive(1, 4, 1);
        e.testShield(1, 1500); e.testGiveBag(1);
        e.act(0, RooftopActions.FACE, E); e.act(0, RooftopActions.USE, 0);
        assertEquals(0, e.testKx(1)); assertEquals(1, e.bagCarrier());
    }

    @Test public void itemSpotsGiveWeaponsAndRefillAfterEightSeconds() {
        RooftopEngine e = mk2();
        e.testPlace(0, c(4), c(6));
        e.tick(100);
        assertTrue(e.weapon(0) >= 1 && e.weapon(0) <= 6);
        int empty = 0; for (int[] s : e.itemSpots()) if (s[2] == 0) empty++;
        assertEquals(1, empty);
        e.tick(8200);
        empty = 0; for (int[] s : e.itemSpots()) if (s[2] == 0) empty++;
        assertEquals(0, empty);
    }

    @Test public void playersCannotOverlapSolidOrEachOther() {
        RooftopEngine e = mk2();
        e.testPlace(0, c(12), c(6)); e.testPlace(1, c(12), c(6)); e.testGive(0, 1, 1); e.testGive(1, 1, 1);
        e.tick(200);
        long dx = e.testPx(0) - e.testPx(1), dy = e.testPy(0) - e.testPy(1);
        assertTrue(dx * dx + dy * dy >= 600L * 600L);
    }

    @Test public void lastPlayerStandingWithLives() {
        RooftopEngine e = mk(2, 1, 0, 0, true);
        e.tick(1100);
        for (int life = 0; life < 3; life++) {
            assertFalse(e.isOver());
            e.testPlace(1, 500, c(5)); e.tick(100);
            assertEquals(life == 2 ? RooftopEngine.ST_OUT : RooftopEngine.ST_FALLEN, e.status(1));
            e.tick(2100);
        }
        assertTrue(e.isOver());
        assertArrayEquals(new int[]{1, 0}, e.outcome());
    }

    @Test public void timeCapGivesDrawOrHigherScore() {
        RooftopEngine e = mk2();
        e.tick(RooftopEngine.TIME_CAP_MS);
        assertTrue(e.isOver());
        assertArrayEquals(new int[]{2, 2}, e.outcome());
        RooftopEngine f = mk2();
        f.testGiveBag(1); f.testPlace(1, c(9), c(1)); f.testGive(1, 1, 1); f.tick(50);
        f.tick(RooftopEngine.TIME_CAP_MS);
        assertTrue(f.isOver());
        assertArrayEquals(new int[]{0, 1}, f.outcome());
    }

    @Test public void aiVsAiTerminatesValidOutcome_200Seeds_andScores() {
        int scored = 0, falls = 0;
        for (long s = 0; s < 200; s++) {
            int players = 2 + (int) (s % 5);
            int mode = (s % 3 == 1 && players == 4) ? 1 : (s % 2 == 0 ? 0 : 2);
            RooftopEngine e = mk(players, s, mode, (int) (s % 3), s % 17 == 0);
            int guard = 0;
            while (!e.isOver() && guard++ < 4000) {
                e.tick(100);
                for (int i = 0; i < players; i++) e.testAiForce(i);
            }
            assertTrue("seed " + s, e.isOver());
            int[] o = e.outcome();
            assertEquals(players, o.length);
            for (int v : o) assertTrue(v >= 0 && v <= 2);
            int sc = 0; for (int t = 0; t < 6; t++) sc += e.teamScore(t);
            if (sc > 0) scored++;
            for (int i = 0; i < players; i++) falls += e.fallCount(i);
        }
        System.out.println("AI-vs-AI: games with at least one point " + scored + "/200, total falls " + falls);
        assertTrue("AI never scores", scored > 100);
    }

    @Test public void saveRestoreRoundTripAtRandomPoints() {
        for (long s = 0; s < 40; s++) {
            int players = 2 + (int) (s % 5);
            RooftopEngine a = mk(players, s, s % 2 == 0 ? 0 : 2, (int) (s % 3), s % 7 == 0);
            int cut = 10 + (int) ((s * 53) % 400);
            for (int i = 0; i < cut && !a.isOver(); i++) { a.tick(100); for (int k = 0; k < players; k++) a.testAiForce(k); }
            String sv = a.save();
            RooftopEngine b = new RooftopEngine();
            b.restore(sv);
            assertEquals(sv, b.save());
            for (int i = 0; i < 80 && !a.isOver(); i++) {
                a.tick(100); b.tick(100);
                for (int k = 0; k < players; k++) { a.testAiForce(k); b.testAiForce(k); }
                assertEquals(a.save(), b.save());
            }
        }
    }

    @Test public void noExceptionsWithRandomHumanInputs2To6() {
        for (int p = 2; p <= 6; p++) {
            boolean[] h = new boolean[p]; java.util.Arrays.fill(h, true);
            RooftopEngine e = new RooftopEngine(); e.start(p, h, 100 + p);
            java.util.Random r = new java.util.Random(p);
            for (int i = 0; i < 1500 && !e.isOver(); i++) {
                e.tick(50);
                for (int s = 0; s < p; s++) { e.act(s, 1 + r.nextInt(3), r.nextInt(9)); e.aiStep(s); }
                assertTrue(e.x(0) > -1 && e.x(0) < 2);
            }
        }
    }

    @Test(expected = IllegalArgumentException.class) public void restoreRejectsGarbage() { new RooftopEngine().restore("nope"); }
}
