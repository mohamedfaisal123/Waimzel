package com.aftermove.game.party.bombtag;

import static org.junit.Assert.*;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;
import org.junit.Test;

public class BombTagEngineTest {
    private static BombTagEngine make(int mode, int players, long seed) {
        BombTagEngine e = new BombTagEngine();
        e.configure(mode, 3);
        boolean[] h = new boolean[Math.max(players, 1)]; h[0] = true;
        e.start(players, h, seed);
        return e;
    }
    private static void settle(BombTagEngine e) { e.tick(BombTagEngine.PASS_COOLDOWN_MS); }

    /** Rule 2: random holder gets the bomb. */
    @Test public void randomHolderVaries() {
        Set<Integer> seen = new HashSet<>();
        for (long s = 0; s < 200; s++) {
            BombTagEngine e = make(BombTagEngine.MODE_LAST_MAN, 6, s);
            assertTrue(e.holder() >= 0 && e.holder() < 6);
            seen.add(e.holder());
        }
        assertEquals(6, seen.size());
    }

    /** Rule 3: hidden fuse 5..15 s. */
    @Test public void fuseWithinRange() {
        for (long s = 0; s < 300; s++) {
            BombTagEngine e = make(BombTagEngine.MODE_LAST_MAN, 4, s);
            int f = e.fuseTotalMs();
            if (e.bombKind() == BombTagEngine.BOMB_FAST) assertTrue(f >= 2500 && f <= 7500);
            else assertTrue(f >= 5000 && f <= 15000);
        }
    }

    /** Rule 3 hidden: UI only sees tick interval, which gets faster as time runs out (extra: faster tick). */
    @Test public void tickGetsFaster() {
        BombTagEngine e = make(BombTagEngine.MODE_LAST_MAN, 4, 1);
        e.forceBomb(BombTagEngine.BOMB_NORMAL, 10000);
        int a = e.tickIntervalMs();
        e.tick(5000);
        int b = e.tickIntervalMs();
        e.tick(4500);
        int c = e.tickIntervalMs();
        assertTrue(a > b && b > c);
        assertEquals(BombTagEngine.TICK_SLOW_MS, a);
        assertTrue(c >= BombTagEngine.TICK_FAST_MS);
    }

    /** Rules 4,5: holder passes; non-holder, self, dead target, bad target rejected; quick-pass cooldown. */
    @Test public void passingRules() {
        BombTagEngine e = make(BombTagEngine.MODE_LAST_MAN, 4, 7);
        e.forceBomb(BombTagEngine.BOMB_NORMAL, 10000);
        int h = e.holder(), other = (h + 1) % 4;
        assertFalse(e.act(h, BombTagActions.PASS, other));       // still in receive cooldown
        settle(e);
        assertFalse(e.act(other, BombTagActions.PASS, h));       // not the holder
        assertFalse(e.act(h, BombTagActions.PASS, h));           // self
        assertFalse(e.act(h, BombTagActions.PASS, 9));           // out of range
        assertFalse(e.act(h, BombTagActions.PASS, -1));
        assertFalse(e.act(h, 99, 0));                            // unknown action
        assertTrue(e.act(h, BombTagActions.PASS, other));
        assertEquals(other, e.holder());
        assertEquals(h, e.lastFrom());
        assertFalse(e.act(other, BombTagActions.PASS, h));       // receiver must wait the cooldown
        assertFalse(e.canPass());
        settle(e);
        assertTrue(e.canPass());
        assertTrue(e.act(other, BombTagActions.PASS, h));
    }

    /** Rule 6: explosion at random moment, holder loses the round; LAST_MAN removes them. */
    @Test public void lastManExplosionEliminatesHolder() {
        BombTagEngine e = make(BombTagEngine.MODE_LAST_MAN, 3, 3);
        e.forceBomb(BombTagEngine.BOMB_NORMAL, 4000);
        int h = e.holder();
        e.tick(3999);
        assertTrue(e.isAlive(h));
        e.tick(1);
        assertFalse(e.isAlive(h));
        assertEquals(h, e.lastExploded());
        assertEquals(BombTagEngine.PHASE_PAUSE, e.phase());
        assertFalse(e.act(h, BombTagActions.PASS, (h + 1) % 3));  // no actions during pause
        e.tick(BombTagEngine.ROUND_PAUSE_MS);
        assertEquals(BombTagEngine.PHASE_LIVE, e.phase());
        assertTrue(e.isAlive(e.holder()));
        assertNotEquals(h, e.holder());
    }

    /** Last Man Standing: last survivor wins, game ends. */
    @Test public void lastManStandingWins() {
        BombTagEngine e = make(BombTagEngine.MODE_LAST_MAN, 3, 11);
        while (!e.isOver()) { e.forceBomb(BombTagEngine.BOMB_NORMAL, 1000); e.tick(1000); e.tick(BombTagEngine.ROUND_PAUSE_MS); }
        int[] o = e.outcome();
        int wins = 0;
        for (int i = 0; i < 3; i++) { if (o[i] == 1) { wins++; assertTrue(e.isAlive(i)); } else assertEquals(0, o[i]); }
        assertEquals(1, wins);
    }

    /** Points mode: exploder loses one point, nobody leaves, ends after configured rounds. */
    @Test public void pointsMode() {
        BombTagEngine e = make(BombTagEngine.MODE_POINTS, 3, 5);
        int rounds = 0;
        while (!e.isOver()) {
            e.forceBomb(BombTagEngine.BOMB_NORMAL, 1000);
            int h = e.holder(), before = e.score(h);
            e.tick(1000);
            assertEquals(before - 1, e.score(h));
            assertTrue(e.isAlive(h));
            rounds++;
            e.tick(BombTagEngine.ROUND_PAUSE_MS);
        }
        assertEquals(3, rounds);
        int total = 0;
        for (int i = 0; i < 3; i++) total += e.score(i);
        assertEquals(-3, total);
        int[] o = e.outcome();
        int best = Integer.MIN_VALUE;
        for (int i = 0; i < 3; i++) best = Math.max(best, e.score(i));
        for (int i = 0; i < 3; i++) if (e.score(i) < best) assertEquals(0, o[i]); else assertTrue(o[i] == 1 || o[i] == 2);
    }

    /** Points mode: everybody tied gives a draw for all. */
    @Test public void pointsAllTiedIsDraw() {
        BombTagEngine e = new BombTagEngine();
        e.configure(BombTagEngine.MODE_POINTS, 2);
        e.start(2, new boolean[]{true, false}, 1);
        e.forceBomb(BombTagEngine.BOMB_NORMAL, 1000);
        e.forceHolder(0); e.tick(1000); e.tick(BombTagEngine.ROUND_PAUSE_MS);
        e.forceBomb(BombTagEngine.BOMB_NORMAL, 1000);
        e.forceHolder(1); e.tick(1000);
        assertTrue(e.isOver());
        assertArrayEquals(new int[]{2, 2}, e.outcome());
    }

    /** Team mode: holders are out, team with nobody left loses. */
    @Test public void teamMode() {
        BombTagEngine e = make(BombTagEngine.MODE_TEAM, 4, 9);   // teams: seats 0,2 vs 1,3
        while (!e.isOver()) { e.forceBomb(BombTagEngine.BOMB_NORMAL, 1000); e.tick(1000); e.tick(BombTagEngine.ROUND_PAUSE_MS); }
        int[] o = e.outcome();
        int winners = 0;
        for (int i = 0; i < 4; i++) { assertTrue(o[i] == 0 || o[i] == 1); winners += o[i]; }
        assertEquals(2, winners);
        assertEquals(o[0], o[2]);
        assertEquals(o[1], o[3]);
        assertNotEquals(o[0], o[1]);
        boolean anyAlive = false; for (int i = 0; i < 4; i++) { if (o[i] == 1 && e.isAlive(i)) anyAlive = true; if (o[i] == 0) assertFalse(e.isAlive(i)); } assertTrue(anyAlive);
    }

    /** Fake bomb: does not explode, holder survives, play continues with a real fuse. */
    @Test public void fakeBombFizzles() {
        BombTagEngine e = make(BombTagEngine.MODE_LAST_MAN, 3, 2);
        int h = e.holder();
        e.forceBomb(BombTagEngine.BOMB_FAKE, 2000);
        assertFalse(e.bombLooksFast());
        e.tick(2000);
        assertEquals(1, e.fizzleCount());
        assertTrue(e.isAlive(h));
        assertEquals(h, e.holder());
        assertEquals(BombTagEngine.PHASE_LIVE, e.phase());
        assertEquals(BombTagEngine.BOMB_NORMAL, e.bombKind());
        assertTrue(e.fuseRemainingMs() >= 5000);
        e.tick(15000);
        assertFalse(e.isAlive(h));
    }

    /** Different bombs: FAST has a visible shape and shorter fuse. */
    @Test public void fastBombVisibleAndShort() {
        boolean saw = false;
        for (long s = 0; s < 200 && !saw; s++) {
            BombTagEngine e = make(BombTagEngine.MODE_LAST_MAN, 4, s);
            if (e.bombKind() == BombTagEngine.BOMB_FAST) { saw = true; assertTrue(e.bombLooksFast()); assertTrue(e.fuseTotalMs() <= 7500); }
            else assertFalse(e.bombLooksFast());
        }
        assertTrue(saw);
    }

    /** Reverse direction: flips PASS_NEXT direction, once per hold. */
    @Test public void reverseDirection() {
        BombTagEngine e = make(BombTagEngine.MODE_LAST_MAN, 5, 4);
        e.forceBomb(BombTagEngine.BOMB_NORMAL, 10000);
        e.forceHolder(2);
        settle(e);
        assertEquals(1, e.direction());
        assertTrue(e.canReverse());
        assertTrue(e.act(2, BombTagActions.REVERSE, 0));
        assertEquals(-1, e.direction());
        assertFalse(e.canReverse());
        assertFalse(e.act(2, BombTagActions.REVERSE, 0));
        assertTrue(e.act(2, BombTagActions.PASS_NEXT, 0));
        assertEquals(1, e.holder());
        settle(e);
        assertTrue(e.canReverse());                    // new holder may reverse again
        assertTrue(e.act(1, BombTagActions.PASS_NEXT, 0));
        assertEquals(0, e.holder());                   // still moving the reversed way
    }

    /** PASS_NEXT skips eliminated seats, wraps around. */
    @Test public void passNextSkipsDead() {
        BombTagEngine e = make(BombTagEngine.MODE_LAST_MAN, 4, 6);
        e.forceBomb(BombTagEngine.BOMB_NORMAL, 1000);
        e.forceHolder(1);
        e.tick(1000);                                   // seat 1 out
        e.tick(BombTagEngine.ROUND_PAUSE_MS);
        e.forceBomb(BombTagEngine.BOMB_NORMAL, 10000);
        e.forceHolder(0); settle(e);
        assertTrue(e.act(0, BombTagActions.PASS_NEXT, 0));
        assertEquals(2, e.holder());
        settle(e);
        assertFalse(e.act(2, BombTagActions.PASS, 1));  // dead target
    }

    /** Works for every supported player count, rejects others. */
    @Test public void playerCounts() {
        for (int mode = 0; mode < 3; mode++) for (int p = 2; p <= 10; p++) {
            BombTagEngine e = make(mode, p, p * 31 + mode);
            assertEquals(p, e.players());
            for (int i = 0; i < p; i++) { assertTrue(e.seatX(i) >= 0 && e.seatX(i) <= 1); assertTrue(e.seatY(i) >= 0 && e.seatY(i) <= 1); }
            e.tick(60000);
        }
        for (int bad : new int[]{0, 1, 11, -3}) {
            try { make(0, bad, 1); fail("expected exception"); } catch (IllegalArgumentException ok) { }
        }
    }

    private static void runAi(BombTagEngine e, Random pace, int maxSteps) {
        int steps = 0;
        while (!e.isOver()) {
            assertTrue("did not terminate", steps++ < maxSteps);
            e.tick(50 + pace.nextInt(200));
            for (int s = 0; s < e.players(); s++) e.aiStep(s);
        }
    }

    /** AI vs AI, all modes, 200 seeds: always ends, outcome valid. */
    @Test public void aiPlaythroughsTerminate() {
        for (int mode = 0; mode < 3; mode++) for (long seed = 0; seed < 200; seed++) {
            int p = 2 + (int) (seed % 9);
            BombTagEngine e = new BombTagEngine();
            e.configure(mode, 4);
            e.start(p, new boolean[p], seed);               // all computer
            runAi(e, new Random(seed), 200000);
            int[] o = e.outcome();
            assertEquals(p, o.length);
            int w = 0, d = 0;
            for (int v : o) { assertTrue(v >= 0 && v <= 2); if (v == 1) w++; if (v == 2) d++; }
            if (mode == 0) { assertEquals(1, w); assertEquals(0, d); }
            else if (mode == 2) { assertTrue(w >= 1 && d == 0); }
            else assertTrue(w >= 1 || d >= 2);
            assertFalse(e.act(0, BombTagActions.PASS, 1));
            e.tick(10000);
            assertTrue(e.isOver());
        }
    }

    /** Save/restore at random mid-game points gives an identical state, and identical continuation. */
    @Test public void saveRestoreRoundTrip() {
        for (long seed = 0; seed < 60; seed++) {
            int mode = (int) (seed % 3), p = 2 + (int) (seed % 9);
            BombTagEngine a = new BombTagEngine();
            a.configure(mode, 4);
            a.start(p, new boolean[p], seed);
            Random r = new Random(seed * 7 + 1);
            int cut = r.nextInt(400);
            for (int i = 0; i < cut && !a.isOver(); i++) { a.tick(50 + r.nextInt(300)); for (int s = 0; s < p; s++) a.aiStep(s); }
            String saved = a.save();
            BombTagEngine b = new BombTagEngine();
            b.restore(saved);
            assertEquals(saved, b.save());
            Random r1 = new Random(99), r2 = new Random(99);
            for (int i = 0; i < 300 && !a.isOver(); i++) {
                int d = 50 + r1.nextInt(300); r2.nextInt(300);
                a.tick(d); b.tick(d);
                for (int s = 0; s < p; s++) { a.aiStep(s); b.aiStep(s); }
                assertEquals(a.save(), b.save());
            }
            assertEquals(a.isOver(), b.isOver());
        }
    }

    /** Same seed, same game. Different seed, different game. */
    @Test public void deterministic() {
        BombTagEngine a = make(0, 6, 42), b = make(0, 6, 42);
        assertEquals(a.save(), b.save());
        for (int i = 0; i < 100; i++) { a.tick(130); b.tick(130); for (int s = 0; s < 6; s++) { a.aiStep(s); b.aiStep(s); } }
        assertEquals(a.save(), b.save());
        Set<String> saves = new HashSet<>();
        for (long s = 0; s < 20; s++) saves.add(make(0, 6, s).save());
        assertTrue(saves.size() > 10);
    }

    /** Human seats are never moved by aiStep; computer seats act only when holding and past the cooldown. */
    @Test public void aiRespectsSeats() {
        BombTagEngine e = new BombTagEngine();
        e.start(3, new boolean[]{true, true, true}, 5);
        e.forceBomb(BombTagEngine.BOMB_NORMAL, 10000);
        settle(e);
        int h = e.holder();
        for (int s = 0; s < 3; s++) e.aiStep(s);
        assertEquals(h, e.holder());
        BombTagEngine c = new BombTagEngine();
        c.start(3, new boolean[3], 5);
        c.forceBomb(BombTagEngine.BOMB_NORMAL, 10000);
        int h2 = c.holder();
        c.aiStep(h2);                                   // cooldown not over
        assertEquals(h2, c.holder());
        settle(c);
        c.aiStep((h2 + 1) % 3);                         // not holder
        assertEquals(h2, c.holder());
        c.aiStep(h2);
        assertNotEquals(h2, c.holder());
    }

    /** Team AI hands the bomb to opponents. */
    @Test public void teamAiPassesToOpponents() {
        for (long seed = 0; seed < 50; seed++) {
            BombTagEngine e = new BombTagEngine();
            e.configure(BombTagEngine.MODE_TEAM, 3);
            e.start(6, new boolean[6], seed);
            e.forceBomb(BombTagEngine.BOMB_NORMAL, 10000);
            int h = e.holder();
            settle(e);
            e.aiStep(h);
            assertNotEquals(h, e.holder());
            assertNotEquals(BombTagEngine.teamOf(h), BombTagEngine.teamOf(e.holder()));
        }
    }

    /** Bad save text is rejected, not silently accepted. */
    @Test(expected = IllegalArgumentException.class) public void badSave() { new BombTagEngine().restore("nope"); }
}
