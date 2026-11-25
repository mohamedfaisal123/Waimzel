package com.aftermove.game;

import static org.junit.Assert.*;

import java.util.Random;
import org.junit.Test;

public class InkTemplateTest {
    @Test public void everyTemplateIsReachableAndSymmetricForAllPlayerCounts() {
        for (int t = 0; t < InkGame.TEMPLATE_COUNT; t++) for (int p = 2; p <= 4; p++) {
            InkGame.State s = InkGame.newGame(p, t);
            int cols = s.cols, rows = s.rows;
            assertEquals(11, cols); assertEquals(7, rows);
            int[][] d = InkGame.distMap(s);
            for (int i = 0; i < p; i++) assertTrue("t" + t + " p" + p + " seat " + i + " cut off", d[s.pos[i][0]][s.pos[i][1]] > 0);
            // mirror symmetry of the fixed walls (every seat sees the same board)
            for (int c = 0; c < cols; c++) for (int r = 0; r <= rows; r++) assertEquals("t" + t + " h asym", s.h[c][r], s.h[cols - 1 - c][r]);
            for (int c = 0; c < cols; c++) for (int r = 0; r <= rows; r++) assertEquals("t" + t + " h asym2", s.h[c][r], s.h[c][rows - r]);
            for (int c = 0; c <= cols; c++) for (int r = 0; r < rows; r++) assertEquals("t" + t + " v asym", s.v[c][r], s.v[cols - c][r]);
            for (int c = 0; c <= cols; c++) for (int r = 0; r < rows; r++) assertEquals("t" + t + " v asym2", s.v[c][r], s.v[c][rows - 1 - r]);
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
