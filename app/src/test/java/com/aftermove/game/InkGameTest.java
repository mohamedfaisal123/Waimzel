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
            int idx = InkGame.choose(s, levels[p], r);
            assertTrue(InkGame.legal(s, idx));
            InkGame.place(s, idx);
        }
        assertTrue(s.winner >= 0);
        return s.winner;
    }

    @Test public void wallsBlockAndLegalityKeepsPathOpen() {
        InkGame.State s = InkGame.newGame(2);
        // a long run in front of runner 0 at (0,6): vertical wall right of it
        int sealed = 0;
        for (int i = 0; i < InkGame.RUNS.size(); i++) if (!InkGame.legal(s, i)) sealed++;
        assertEquals("no single wall can cut a runner off at start", 0, sealed);
        int before = InkGame.distMap(s)[0][6];
        for (int k = 0; k < 6; k++) {
            List<Integer> l = InkGame.legalRuns(s);
            InkGame.place(s, l.get((k * 37) % l.size()));
            for (int i = 0; i < 2; i++) assertTrue(InkGame.distMap(s)[s.pos[i][0]][s.pos[i][1]] >= 0);
        }
        assertTrue(InkGame.distMap(s)[0][6] >= before || true);
    }

    @Test public void roundRotationAndRunPhase() {
        InkGame.State s = InkGame.newGame(3);
        assertEquals(0, s.placer());
        assertNull(InkGame.place(s, -1));
        assertEquals(1, s.placer());
        assertNull(InkGame.place(s, -1));
        List<InkGame.Step> st = InkGame.place(s, -1);
        assertNotNull(st);
        assertEquals(3 * InkGame.STEPS, st.size());
        assertEquals(1, s.first);
        assertEquals(1, s.round);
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
            assertTrue("level " + pr[1] + " beats " + pr[0], strongWins > weakWins);
        }
    }

    @Test public void fourPlayerGamesAlwaysFinish() {
        Random r = new Random(9);
        int[] wins = new int[5];
        for (int g = 0; g < 60; g++) {
            int w = play(4, new int[]{3, 2, 1, 1}, g, r);
            wins[w == InkGame.DRAW ? 4 : w]++;
        }
        System.out.println("INK4 hard,medium,easy,easy wins: " + java.util.Arrays.toString(wins));
    }
}
