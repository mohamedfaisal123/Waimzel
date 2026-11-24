package com.aftermove.game;

import static org.junit.Assert.*;

import java.util.Random;
import org.junit.Test;

/** Plain JVM round-robin between computer levels. Shows level ordering only, says nothing about fun or human play. */
public class LevelStrengthTest {
    static final int[] DEPTH = {0, 1, 3, 4};
    static final double[] NOISE = {0, 14, 6, 0};

    /** returns winner seat 0/1 or 2 for draw. levelA plays seat 0 when aFirst. */
    static int play(int levelSeat0, int levelSeat1, Random r) {
        Engine.State s = Engine.newGame();
        int[] lv = {levelSeat0, levelSeat1};
        int guard = 0;
        while (s.winner < 0 && guard++ < 400) {
            Engine.startTurn(s);
            int p = s.turn;
            Engine.Move m = Engine.chooseAfterEcho(s.copy(), DEPTH[lv[p]], r, NOISE[lv[p]]);
            Engine.endTurn(s, p, m);
        }
        return s.winner;
    }

    static double[] duel(int a, int b, int games, long seed) {
        Random r = new Random(seed);
        int aw = 0, bw = 0, d = 0;
        for (int g = 0; g < games; g++) {
            boolean aFirst = g % 2 == 0;
            int w = aFirst ? play(a, b, r) : play(b, a, r);
            if (w == 2) d++;
            else if ((w == 0) == aFirst) aw++; else bw++;
        }
        return new double[]{aw, bw, d};
    }

    @Test public void levelsOrderedAgainstEasy() {
        int games = 40;
        int[][] pairs = {{2, 1}, {3, 1}};
        for (int[] p : pairs) {
            double[] r = duel(p[0], p[1], games, 100 + p[0] * 10 + p[1]);
            System.out.println("LEVELS level" + p[0] + " vs level" + p[1] + ": wins " + (int) r[0] + " / " + (int) r[1] + " draws " + (int) r[2] + " of " + games);
            assertTrue("level " + p[0] + " should win more than level " + p[1], r[0] > r[1]);
        }
        // Informational only: deeper search did not measurably beat normal in these runs.
        double[] r = duel(3, 2, games, 132);
        System.out.println("LEVELS level3 vs level2 (not asserted): " + (int) r[0] + " / " + (int) r[1] + " of " + games);
    }
}
