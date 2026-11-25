package com.aftermove.game;

import static org.junit.Assert.*;

import java.io.*;
import java.util.*;
import org.junit.Test;

/** Replays traces produced by tools/gen_trace.py (Python reference rules) and compares every state. */
public class EngineCrossCheckTest {
    static Engine.Move parse(String t) {
        if (t.equals("-")) return null;
        return new Engine.Move("UDLR".indexOf(t.charAt(0)), t.charAt(1) - '0');
    }
    static String enc(Engine.Move m) { return m == null ? "-" : "" + Engine.DIR_CHARS[m.d] + m.n; }
    static String line(Engine.State s) {
        List<int[]> bs = new ArrayList<>(s.beacons);
        Collections.sort(bs, (a, b) -> a[0] != b[0] ? a[0] - b[0] : a[1] - b[1]);
        StringBuilder b = new StringBuilder();
        for (int[] x : bs) { if (b.length() > 0) b.append(';'); b.append(x[0]).append(',').append(x[1]); }
        String w = s.winner == 0 ? "H" : s.winner == 1 ? "C" : "_";
        return String.format("S H=%d,%d C=%d,%d sc=%d,%d beacons=%s q=%s %s %s %s turn=%s w=%s",
                s.pos[0][0], s.pos[0][1], s.pos[1][0], s.pos[1][1], s.score[0], s.score[1],
                b.length() == 0 ? "_" : b.toString(), enc(s.q[0][0]), enc(s.q[0][1]), enc(s.q[1][0]), enc(s.q[1][1]),
                s.turn == 0 ? "H" : "C", w);
    }
    static Engine.State parseState(String l) {
        // S H=c,r C=c,r sc=a,b beacons=.. q=a b c d turn=X w=Y
        String[] t = l.split(" ");
        Engine.State s = Engine.newGame();
        String[] h = t[1].substring(2).split(","), c = t[2].substring(2).split(","), sc = t[3].substring(3).split(",");
        s.pos[0] = new int[]{Integer.parseInt(h[0]), Integer.parseInt(h[1])};
        s.pos[1] = new int[]{Integer.parseInt(c[0]), Integer.parseInt(c[1])};
        s.score[0] = Integer.parseInt(sc[0]); s.score[1] = Integer.parseInt(sc[1]);
        s.beacons.clear();
        String bv = t[4].substring(8);
        if (!bv.equals("_")) for (String x : bv.split(";")) { String[] y = x.split(","); s.beacons.add(new int[]{Integer.parseInt(y[0]), Integer.parseInt(y[1])}); }
        s.q[0][0] = parse(t[5].substring(2)); s.q[0][1] = parse(t[6]); s.q[1][0] = parse(t[7]); s.q[1][1] = parse(t[8]);
        s.turn = t[9].substring(5).equals("H") ? 0 : 1;
        return s;
    }

    @Test public void replayGamesMatchPython() throws Exception {
        BufferedReader r = new BufferedReader(new InputStreamReader(getClass().getResourceAsStream("/aftermove_trace.txt"), "UTF-8"));
        String l; Engine.State s = null; int games = 0, moves = 0;
        while ((l = r.readLine()) != null && !l.equals("AI")) {
            if (l.startsWith("GAME")) { s = Engine.newGame(); games++; l = r.readLine(); assertEquals(l, line(s)); }
            else if (l.startsWith("MOVE")) {
                String[] t = l.split(" ");
                int p = t[1].equals("H") ? 0 : 1;
                assertEquals(p, s.turn);
                Engine.play(s, p, parse(t[2]));
                String exp = r.readLine();
                String got = line(s);
                if (s.winner == 2 || (s.n >= Engine.MAX_TURNS)) got = got.replaceAll("w=.$", "w=_");
                assertEquals("game " + games + " move " + moves, exp, got);
                moves++;
            }
        }
        assertTrue(games >= 50); assertTrue(moves > 500);
    }

    @Test public void aiChoicesMatchPython() throws Exception {
        BufferedReader r = new BufferedReader(new InputStreamReader(getClass().getResourceAsStream("/aftermove_trace.txt"), "UTF-8"));
        String l; boolean ai = false; int checked = 0;
        while ((l = r.readLine()) != null) {
            if (l.equals("AI")) { ai = true; continue; }
            if (!ai || !l.startsWith("S ")) continue;
            Engine.State s = parseState(l);
            String[] c = r.readLine().split(" ");
            Engine.Move m = Engine.choose(s, Integer.parseInt(c[1]), null, 0);
            assertEquals(l, c[2], enc(m)); checked++;
        }
        assertTrue(checked > 40);
    }

    @Test public void basicRules() {
        Engine.State s = Engine.newGame();
        // H slides U3 from (3,6) to (3,3) and collects the centre beacon
        Engine.endTurn(s, 0, new Engine.Move(0, 3));
        assertEquals(1, s.score[0]); assertEquals(5 - 1, s.beacons.size());
        // echo of that move fires two own turns later
        assertNull(Engine.startTurn(s));          // C: nothing queued
        Engine.endTurn(s, 1, null);
        assertNull(Engine.startTurn(s));          // H: q[0] was empty (first move still waiting)
        Engine.endTurn(s, 0, null);
        Engine.startTurn(s); Engine.endTurn(s, 1, null);
        Engine.Event e = Engine.startTurn(s);     // H third turn: first move echoes
        assertNotNull(e); assertTrue(e.echo);
    }

    @Test public void echoShovesOpponent() {
        Engine.State s = Engine.newGame();
        s.pos[0] = new int[]{2, 3}; s.pos[1] = new int[]{3, 3};
        s.q[0][0] = new Engine.Move(3, 2); // R2
        Engine.Event e = Engine.startTurn(s);
        assertEquals("runner", e.blocked);
        assertArrayEquals(new int[]{4, 3}, s.pos[1]);
        assertArrayEquals(new int[]{2, 3}, s.pos[0]);
    }
}
