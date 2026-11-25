package com.aftermove.game;

import static org.junit.Assert.*;

import java.util.List;
import java.util.Random;
import org.junit.Test;

public class InkGameTest {
    static int play(int players, int[] levels, int firstOffset, Random r) {
        InkGame.State s = InkGame.newGame(players);
        s.first = firstOffset % players;
        int guard = 0;
        while (s.winner < 0 && guard++ < 1000) {
            int p = s.placer();
            int a = InkGame.choose(s, levels[p], r);
            assertTrue(InkGame.legal(s, a));
            InkGame.place(s, a);
        }
        assertTrue(s.winner >= 0);
        return s.winner;
    }

    static InkGame.State empty(int players) { InkGame.State s = InkGame.newGame(players); return s; }

    @Test public void startsMatchTheUserRules() {
        InkGame.State s2 = InkGame.newGame(2);
        assertArrayEquals(new int[]{0, 3}, s2.pos[0]);
        assertArrayEquals(new int[]{10, 3}, s2.pos[1]);
        InkGame.State s4 = InkGame.newGame(4);
        java.util.Set<String> corners = new java.util.HashSet<>();
        for (int i = 0; i < 4; i++) corners.add(s4.pos[i][0] + "," + s4.pos[i][1]);
        assertEquals(new java.util.HashSet<>(java.util.Arrays.asList("0,0", "10,0", "0,6", "10,6")), corners);
        InkGame.State s3 = InkGame.newGame(3);
        for (int i = 0; i < 3; i++) assertTrue((s3.pos[i][0] == 0 || s3.pos[i][0] == 10) && (s3.pos[i][1] == 0 || s3.pos[i][1] == 6));
        assertEquals(5, InkGame.CENTER[0]); assertEquals(3, InkGame.CENTER[1]);
        assertEquals(10, InkGame.wallsFor(2)); assertEquals(8, InkGame.wallsFor(3)); assertEquals(6, InkGame.wallsFor(4));
        assertEquals(10, InkGame.newGame(2).walls[0]); assertEquals(8, InkGame.newGame(3).walls[2]); assertEquals(6, InkGame.newGame(4).walls[3]);
    }

    @Test public void oneStepAndWallBudget() {
        InkGame.State s = empty(2);
        List<Integer> m = InkGame.moves(s, 0);
        assertTrue(m.contains(1 * 7 + 3) && m.contains(0 * 7 + 2) && m.contains(0 * 7 + 4));
        assertEquals(3, m.size());
        int w0 = s.walls[0];
        int wall = -1;
        for (int i = 0; i < InkGame.RUNS.size(); i++) if (InkGame.legal(s, i)) { wall = i; break; }
        InkGame.place(s, wall);
        assertEquals(w0 - 1, s.walls[0]);
        // budget runs out
        InkGame.State t = empty(2);
        t.walls[0] = 0;
        for (int i = 0; i < InkGame.RUNS.size(); i++) assertFalse(InkGame.legal(t, i));
    }

    @Test public void jumpOverRunnerAndMultiJump() {
        InkGame.State s = empty(3);
        s.pos[0] = new int[]{3, 3}; s.pos[1] = new int[]{3, 4}; s.pos[2] = new int[]{3, 5};
        s.first = 0;
        List<Integer> m = InkGame.moves(s, 0);
        assertTrue("a free step exists so no jump yet", m.contains(2 * 7 + 3) && !m.contains(3 * 7 + 6));
        // block left, right and above with walls: jump over two runners lands on (3,6)
        for (int i = 0; i < InkGame.RUNS.size(); i++) { InkGame.Run w = InkGame.RUNS.get(i);
            if (w.type == 1 && w.c == 3 && w.r == 2) InkGame.apply(s, w, 1);
            if (w.type == 1 && w.c == 4 && w.r == 2) InkGame.apply(s, w, 1);
            if (w.type == 0 && w.r == 3 && w.c == 3) InkGame.apply(s, w, 1);
        }
        m = InkGame.moves(s, 0);
        assertEquals(java.util.Arrays.asList(3 * 7 + 6), m);
        s.pos[2] = new int[]{0, 0};
        m = InkGame.moves(s, 0);
        assertEquals(java.util.Arrays.asList(3 * 7 + 5), m);
    }

    @Test public void diagonalOnlyWhenNothingElseIsPossible() {
        InkGame.State s = empty(2);
        s.pos[0] = new int[]{3, 2}; s.pos[1] = new int[]{3, 3}; s.first = 0;
        // wall behind runner 1 (between row 3 and 4, columns 3..4)
        for (int i = 0; i < InkGame.RUNS.size(); i++) { InkGame.Run w = InkGame.RUNS.get(i); if (w.type == 0 && w.r == 4 && w.c == 3) { InkGame.apply(s, w, 1); break; } }
        List<Integer> m = InkGame.moves(s, 0);
        assertFalse("no straight jump", m.contains(3 * 7 + 4));
        assertFalse("a free cardinal step exists, so no diagonal yet", m.contains(2 * 7 + 3));
        // box the runner in with walls left, right and behind: now only the diagonals remain
        InkGame.State b = empty(2);
        b.pos[0] = new int[]{3, 2}; b.pos[1] = new int[]{3, 3}; b.first = 0;
        for (int i = 0; i < InkGame.RUNS.size(); i++) { InkGame.Run w = InkGame.RUNS.get(i);
            if (w.type == 0 && w.r == 4 && w.c == 3) InkGame.apply(b, w, 1);            // behind runner 1
            if (w.type == 1 && w.c == 3 && w.r == 1) InkGame.apply(b, w, 1);            // left of runner 0 (rows 1..2)
            if (w.type == 1 && w.c == 4 && w.r == 1) InkGame.apply(b, w, 1);            // right of runner 0
            if (w.type == 0 && w.r == 2 && w.c == 3) InkGame.apply(b, w, 1);            // above runner 0
        }
        List<Integer> bm = InkGame.moves(b, 0);
        assertTrue("diagonal left of the blocker", bm.contains(2 * 7 + 3));
        assertTrue("diagonal right of the blocker", bm.contains(4 * 7 + 3));
        assertEquals(2, bm.size());
        // with a free jump available there are no diagonals in that direction
        InkGame.State t = empty(2);
        t.pos[0] = new int[]{3, 2}; t.pos[1] = new int[]{3, 3}; t.first = 0;
        List<Integer> mt = InkGame.moves(t, 0);
        assertFalse(mt.contains(3 * 7 + 4));
        assertTrue(mt.contains(2 * 7 + 2) && !mt.contains(2 * 7 + 3));
    }

    @Test public void neverTwoRunnersOnOneTileAndWallsKeepCentreReachable() {
        Random r = new Random(3);
        for (int g = 0; g < 40; g++) {
            InkGame.State s = InkGame.newGame(2 + g % 3);
            for (int k = 0; k < 150 && s.winner < 0; k++) {
                List<Integer> l = InkGame.legalActions(s);
                if (l.isEmpty()) { InkGame.place(s, -1); continue; }
                InkGame.place(s, l.get(r.nextInt(l.size())));
                java.util.Set<String> seen = new java.util.HashSet<>();
                int[][] d = InkGame.distMap(s);
                for (int i = 0; i < s.players; i++) {
                    assertTrue("shared tile", seen.add(s.pos[i][0] + "," + s.pos[i][1]));
                    assertTrue("centre unreachable", d[s.pos[i][0]][s.pos[i][1]] >= 0);
                }
            }
        }
    }

    @Test public void firstOnCentreWins() {
        InkGame.State s = empty(2);
        s.pos[0] = new int[]{5, 2}; s.first = 0;
        InkGame.place(s, InkGame.MOVE_BASE + 5 * 7 + 3);
        assertEquals(0, s.winner);
    }

    @Test public void levelsAreOrderedBySimulation() {
        Random r = new Random(5);
        int[][] pairs = {{1, 3}, {1, 2}, {2, 3}};     // {weaker, stronger}
        for (int[] pr : pairs) {
            int strongWins = 0, weakWins = 0, games = 80;
            for (int g = 0; g < games; g++) {
                int strongSeat = g % 2;
                int[] lv = new int[2]; lv[strongSeat] = pr[1]; lv[1 - strongSeat] = pr[0];
                int w = play(2, lv, g / 2, r);
                if (w == strongSeat) strongWins++; else if (w == 1 - strongSeat) weakWins++;
            }
            System.out.println("INK2 level" + pr[1] + " vs level" + pr[0] + ": " + strongWins + "-" + weakWins + " of " + games);
            assertTrue("level " + pr[1] + " beats " + pr[0] + " " + strongWins + "-" + weakWins, strongWins > weakWins);
        }
    }

    @Test public void fourPlayerGamesAlwaysFinish() {
        Random r = new Random(9);
        int[] wins = new int[5];
        for (int g = 0; g < 60; g++) {
            int w = play(4, new int[]{3, 2, 1, 1}, g, r);
            wins[w == InkGame.DRAW ? 4 : w]++;
        }
        System.out.println("INK4 hard,medium,easy,easy wins (last = draw): " + java.util.Arrays.toString(wins));
    }

    @Test public void tenSkinsHaveDistinctRunnerColours() {
        assertEquals(10, Look.SKINS.length);
        for (int[] k : Look.SKINS) { java.util.Set<Integer> c = new java.util.HashSet<>(); for (int i = 0; i < 4; i++) c.add(k[i]); assertEquals(4, c.size()); }
    }
}
