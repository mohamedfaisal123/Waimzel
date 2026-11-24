package com.aftermove.game;

import static org.junit.Assert.*;

import java.util.Random;
import org.junit.Test;

public class InkTemplateTest {
    @Test public void everyTemplateIsReachableAndSymmetricForAllPlayerCounts() {
        for (int t = 0; t < InkGame.TEMPLATE_COUNT; t++) for (int p = 2; p <= 4; p++) {
            InkGame.State s = InkGame.newGame(p, t);
            int n = s.n;
            assertTrue(n == 5 || n == 7 || n == 9);
            int[][] d = InkGame.distMap(s);
            for (int i = 0; i < p; i++) assertTrue("t" + t + " p" + p + " seat " + i + " cut off", d[s.pos[i][0]][s.pos[i][1]] > 0);
            // 90 degree symmetry of the fixed walls (all four seats see the same board)
            for (int c = 0; c < n; c++) for (int r = 1; r < n; r++) {
                boolean hw = s.h[c][r] != 0;
                // horizontal edge between (c,r-1)-(c,r) rotates to a vertical edge between (n-1-(r-1), c)-(n-1-r, c): v[n-1-(r-1)][c]
                assertEquals("t" + t + " asym", hw, s.v[n - r][c] != 0);
            }
            // seats have equal walking distance to the centre when 4 corners are used, or the 2 mid-edges
            int d0 = d[s.pos[0][0]][s.pos[0][1]];
            for (int i = 1; i < p && p != 3; i++) assertEquals("t" + t + " p" + p + " unequal start distance", d0, d[s.pos[i][0]][s.pos[i][1]]);
        }
    }

    @Test public void everyTemplatePlaysToAResultWithComputers() {
        Random rng = new Random(5);
        for (int t = 0; t < InkGame.TEMPLATE_COUNT; t++) for (int p = 2; p <= 4; p++) {
            InkGame.State s = InkGame.newGame(p, t);
            s.first = rng.nextInt(p);
            int guard = 0;
            while (s.winner < 0 && guard++ < 400) InkGame.place(s, InkGame.choose(s.copy(), 1 + guard % 3, rng));
            assertTrue("t" + t + " p" + p, s.winner >= 0);
            for (int i = 0; i < p; i++) for (int j = i + 1; j < p; j++) assertFalse(s.pos[i][0] == s.pos[j][0] && s.pos[i][1] == s.pos[j][1]);
        }
    }
}
