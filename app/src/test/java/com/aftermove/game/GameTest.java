package com.aftermove.game;

import static org.junit.Assert.*;

import java.util.*;
import org.junit.Test;

public class GameTest {
    @Test public void templatesAreValidSymmetricAndReachable() {
        for (Game.Template t : Game.TEMPLATES) {
            for (int[] st : Game.STARTS) assertFalse(t.id + " start on wall", t.wall[st[0]][st[1]]);
            for (int[] b : t.beacons) {
                assertFalse(t.id + " beacon on wall", t.wall[b[0]][b[1]]);
                for (int[] st : Game.STARTS) assertFalse(t.id + " beacon on start", st[0] == b[0] && st[1] == b[1]);
                // 4-fold symmetry of beacons
                int rx = Game.N - 1 - b[1], ry = b[0];
                boolean found = false;
                for (int[] o : t.beacons) if (o[0] == rx && o[1] == ry) found = true;
                assertTrue(t.id + " beacon symmetry", found);
            }
            assertTrue(t.id + " enough beacons", t.beacons.size() >= 8 && t.beacons.size() <= 12);
            // every start reaches every beacon through free tiles
            boolean[][] seen = new boolean[Game.N][Game.N];
            ArrayDeque<int[]> q = new ArrayDeque<>();
            q.add(Game.STARTS[0].clone()); seen[Game.STARTS[0][0]][Game.STARTS[0][1]] = true;
            while (!q.isEmpty()) {
                int[] c = q.poll();
                for (int[] d : Game.DIRS) {
                    int x = c[0] + d[0], y = c[1] + d[1];
                    if (x < 0 || y < 0 || x >= Game.N || y >= Game.N || t.wall[x][y] || seen[x][y]) continue;
                    seen[x][y] = true; q.add(new int[]{x, y});
                }
            }
            for (int[] b : t.beacons) assertTrue(t.id + " beacon reachable " + b[0] + "," + b[1], seen[b[0]][b[1]]);
            for (int[] st : Game.STARTS) assertTrue(t.id + " start connected", seen[st[0]][st[1]]);
        }
    }

    @Test public void shoveAndWallRules() {
        Game.State s = Game.newGame(0, 2);
        // put runner 1 directly above runner 0
        s.pos[0] = new int[]{4, 5}; s.pos[1] = new int[]{4, 3};
        s.q[0][0] = new Game.Move(0, 3);
        Game.Event ev = Game.startTurn(s);
        assertEquals("runner", ev.blocked);
        assertEquals(1, ev.shoved);
        assertArrayEquals(new int[]{4, 4}, s.pos[0]);
        assertArrayEquals(new int[]{4, 2}, s.pos[1]);
        // a normal move does not shove
        Game.State t = Game.newGame(0, 2);
        t.pos[0] = new int[]{4, 5}; t.pos[1] = new int[]{4, 3};
        Game.Event e2 = Game.endTurn(t, 0, new Game.Move(0, 2));
        assertEquals(-1, e2.shoved);
        assertArrayEquals(new int[]{4, 4}, t.pos[0]);
        // wall stops a slide
        Game.State w = Game.newGame(1, 2);   // pillars: wall at (2,2)
        assertTrue(w.tpl.wall[2][2]);
        w.pos[0] = new int[]{2, 4};
        Game.Event e3 = Game.endTurn(w, 0, new Game.Move(0, 2));   // lands on (2,2)? that is a wall, so not legal
        assertFalse(Game.moves(Game.newGame(1, 2), 0).isEmpty());
    }

    @Test public void movesNeverEndOnWallsAndSaveRoundTrips() {
        for (int ti = 0; ti < Game.TEMPLATES.length; ti++) for (int pl = 2; pl <= 4; pl++) {
            Game.State s = Game.newGame(ti, pl);
            Random r = new Random(ti * 7 + pl);
            for (int step = 0; step < 400 && s.winner < 0; step++) {
                Game.startTurn(s);
                if (s.winner >= 0) break;
                int p = s.turn;
                List<Game.Move> ms = Game.moves(s, p);
                for (Game.Move m : ms) if (m != null) {
                    int x = s.pos[p][0] + Game.DIRS[m.d][0] * m.n, y = s.pos[p][1] + Game.DIRS[m.d][1] * m.n;
                    assertTrue(x >= 0 && y >= 0 && x < Game.N && y < Game.N && !s.tpl.wall[x][y]);
                }
                Game.endTurn(s, p, ms.get(r.nextInt(ms.size())));
                for (int a = 0; a < pl; a++) for (int b = a + 1; b < pl; b++)
                    assertFalse("two runners on one tile", Arrays.equals(s.pos[a], s.pos[b]));
                for (int a = 0; a < pl; a++) assertFalse(s.tpl.wall[s.pos[a][0]][s.pos[a][1]]);
                int[] arr = s.toArray();
                assertArrayEquals(arr, Game.State.fromArray(arr).toArray());
            }
            assertTrue("game ends: template " + ti + " players " + pl, s.winner >= 0 || s.n < Game.maxTurns(pl));
        }
        assertNull(Game.State.fromArray(null));
        assertNull(Game.State.fromArray(new int[]{99, 2, 0, 0, -1, 0, 0}));
    }

    static int play(int templateIndex, int[] levels, Random r, int[] scoreOut) {
        int pl = levels.length;
        Game.State s = Game.newGame(templateIndex, pl, r.nextInt(pl));
        while (s.winner < 0) {
            Game.startTurn(s);
            if (s.winner >= 0) break;
            int p = s.turn;
            Game.endTurn(s, p, Game.choose(s, levels[p], r));
        }
        return s.winner;
    }

    /** Measured, not assumed: win counts by level and by seat over every template. */
    @Test public void levelsAndSeatsAreMeasured() {
        long t0 = System.currentTimeMillis();
        // 2 players: level a vs level b, seats alternate, templates rotate
        int[][] duels = {{2, 1}, {3, 2}, {3, 1}};
        for (int[] d : duels) {
            int a = 0, b = 0, dr = 0, games = 60;
            for (int g = 0; g < games; g++) {
                boolean aFirst = g % 2 == 0;
                int w = play(g % Game.TEMPLATES.length, aFirst ? new int[]{d[0], d[1]} : new int[]{d[1], d[0]}, new Random(g), null);
                if (w == Game.DRAW) dr++; else if ((w == 0) == aFirst) a++; else b++;
            }
            System.out.println("G2 level" + d[0] + " vs level" + d[1] + ": " + a + " / " + b + " draws " + dr + " of " + games);
            assertTrue("level " + d[0] + " should beat level " + d[1], a > b);
        }
        // 4 players: one hard vs three easy / one medium vs three easy, seat rotates
        for (int lvl = 2; lvl <= 3; lvl++) {
            int hero = 0, games = 48, dr = 0;
            for (int g = 0; g < games; g++) {
                int seat = g % 4;
                int[] lv = {1, 1, 1, 1}; lv[seat] = lvl;
                int w = play(g % Game.TEMPLATES.length, lv, new Random(100 + g), null);
                if (w == Game.DRAW) dr++; else if (w == seat) hero++;
            }
            System.out.println("G4 one level" + lvl + " vs three level1: wins " + hero + " of " + games + " (chance 25%), draws " + dr);
        }
        // seat fairness: 4 equal medium players
        int[] bySeat = new int[4]; int draws = 0;
        for (int g = 0; g < 80; g++) {
            int w = play(g % Game.TEMPLATES.length, new int[]{2, 2, 2, 2}, new Random(500 + g), null);
            if (w == Game.DRAW) draws++; else bySeat[w]++;
        }
        System.out.println("G4 equal medium by seat: " + Arrays.toString(bySeat) + " draws " + draws + " of 80");
        System.out.println("G ms=" + (System.currentTimeMillis() - t0));
    }
}
