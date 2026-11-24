package com.aftermove.game;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * AFTERMOVE rules for 2 to 4 runners on one of several 9x9 board templates. Pure Java.
 * Turn: your echo (the move you made two of your own turns ago) fires first, then you make a new move.
 * Echoes and moves slide up to 3 tiles and stop at walls, the edge or another runner.
 * An echo that stops against a runner shoves that runner one tile if the tile behind is free.
 * A beacon is collected only when your own turn ends on it. First to TARGET beacons wins.
 */
public final class Game {
    public static final int N = 9;
    public static final int TARGET = 4;
    public static final int DRAW = 9;
    public static final int[][] DIRS = {{0, -1}, {0, 1}, {-1, 0}, {1, 0}};   // U D L R
    /** Start tiles at the edge midpoints: bottom, left, top, right (clockwise turn order). */
    public static final int[][] STARTS = {{4, 8}, {0, 4}, {4, 0}, {8, 4}};

    private Game() {}

    public static int maxTurns(int players) { return 45 * players; }

    public static final class Move {
        public final int d, n;
        public Move(int d, int n) { this.d = d; this.n = n; }
        @Override public String toString() { return "UDLR".charAt(d) + "" + n; }
        @Override public boolean equals(Object o) { return o instanceof Move && ((Move) o).d == d && ((Move) o).n == n; }
        @Override public int hashCode() { return d * 10 + n; }
    }

    public static final class Event {
        public boolean echo;
        public int player;
        public Move move;                 // null = pass
        public int[] from, to;
        public int steps;
        public String blocked;            // "edge", "wall", "runner" or null
        public int shoved = -1;           // index of the runner that was shoved
        public int[] shovedFrom, shovedTo;
        public int[] collected;
        public int[] respawn;             // where a replacement beacon appeared, or null
    }

    /** Immutable board layout. Four-fold rotation symmetry, so every seat sees the same board. */
    public static final class Template {
        public final String id;
        public final boolean[][] wall = new boolean[N][N];
        public final List<int[]> beacons = new ArrayList<>();
        Template(String id, int[][] wallReps, int[][] beaconReps, boolean centerBeacon) {
            this.id = id;
            for (int[] w : wallReps) for (int[] t : orbit(w)) wall[t[0]][t[1]] = true;
            for (int[] b : beaconReps) for (int[] t : orbit(b)) addBeacon(t);
            if (centerBeacon) addBeacon(new int[]{4, 4});
        }
        private void addBeacon(int[] t) {
            for (int[] b : beacons) if (b[0] == t[0] && b[1] == t[1]) return;
            beacons.add(t);
        }
    }

    static List<int[]> orbit(int[] t) {
        List<int[]> out = new ArrayList<>();
        int x = t[0], y = t[1];
        for (int k = 0; k < 4; k++) {
            boolean dup = false;
            for (int[] o : out) if (o[0] == x && o[1] == y) dup = true;
            if (!dup) out.add(new int[]{x, y});
            int nx = N - 1 - y, ny = x;   // rotate 90 degrees
            x = nx; y = ny;
        }
        return out;
    }

    private static int[][] t(int... v) { int[][] r = new int[v.length / 2][]; for (int i = 0; i < r.length; i++) r[i] = new int[]{v[2 * i], v[2 * i + 1]}; return r; }

    public static final Template[] TEMPLATES = {
        new Template("open",     t(), t(2, 2, 4, 2), true),
        new Template("pillars",  t(2, 2), t(3, 3, 4, 1), false),
        new Template("bunkers",  t(3, 3), t(2, 2, 4, 2), true),
        new Template("gates",    t(3, 1, 1, 3), t(2, 2, 4, 3), false),
        new Template("rings",    t(2, 3, 2, 4), t(1, 1, 3, 2), true),
        new Template("diamond",  t(2, 2, 3, 3), t(1, 3, 4, 2), false),
        new Template("walls",    t(1, 2, 2, 2), t(3, 1, 3, 3), true),
        new Template("maze",     t(2, 1, 1, 4, 3, 3), t(2, 2, 4, 3), false),
        new Template("islands",  t(3, 2, 2, 3), t(1, 1, 4, 1), true),
        new Template("crossfire",t(2, 4, 4, 2), t(2, 2, 3, 3), false),
    };

    public static final class State {
        public Template tpl;
        public int players;
        public int[][] pos = new int[4][];
        public int[] score = new int[4];
        public Move[][] q = new Move[4][2];
        public List<int[]> beacons = new ArrayList<>();
        public int turn, n;
        public int winner = -1;        // -1 none, 0..3 runner, DRAW

        public State copy() {
            State s = new State();
            s.tpl = tpl; s.players = players;
            for (int i = 0; i < players; i++) { s.pos[i] = pos[i].clone(); s.score[i] = score[i]; s.q[i][0] = q[i][0]; s.q[i][1] = q[i][1]; }
            for (int[] b : beacons) s.beacons.add(b.clone());
            s.turn = turn; s.n = n; s.winner = winner;
            return s;
        }

        /** Flat form for saving: tplIndex, players, turn, n, winner, then per player pos/score/q, then beacons. */
        public int[] toArray() {
            int[] a = new int[6 + players * 7 + beacons.size() * 2];
            int i = 0, ti = 0;
            for (int k = 0; k < TEMPLATES.length; k++) if (TEMPLATES[k] == tpl) ti = k;
            a[i++] = ti; a[i++] = players; a[i++] = turn; a[i++] = n; a[i++] = winner;
            for (int p = 0; p < players; p++) {
                a[i++] = pos[p][0]; a[i++] = pos[p][1]; a[i++] = score[p];
                for (int k = 0; k < 2; k++) a[i++] = q[p][k] == null ? -1 : q[p][k].d * 10 + q[p][k].n;
                i += 2;   // reserved
            }
            a[i++] = beacons.size();
            for (int[] b : beacons) { a[i++] = b[0]; a[i++] = b[1]; }
            return a;
        }

        public static State fromArray(int[] a) {
            if (a == null || a.length < 6 + 14 + 1) return null;
            State s = new State();
            int i = 0;
            int ti = a[i++]; s.players = a[i++]; s.turn = a[i++]; s.n = a[i++]; s.winner = a[i++];
            if (ti < 0 || ti >= TEMPLATES.length || s.players < 2 || s.players > 4) return null;
            if (a.length < 5 + s.players * 7 + 1) return null;
            s.tpl = TEMPLATES[ti];
            if (s.turn < 0 || s.turn >= s.players || s.n < 0 || s.winner < -1 || (s.winner > 3 && s.winner != DRAW)) return null;
            for (int p = 0; p < s.players; p++) {
                int x = a[i++], y = a[i++];
                if (x < 0 || x >= N || y < 0 || y >= N || s.tpl.wall[x][y]) return null;
                s.pos[p] = new int[]{x, y}; s.score[p] = a[i++];
                if (s.score[p] < 0 || s.score[p] > TARGET) return null;
                for (int k = 0; k < 2; k++) {
                    int v = a[i++];
                    if (v >= 0 && (v / 10 > 3 || v % 10 < 1 || v % 10 > 3)) return null;
                    s.q[p][k] = v < 0 ? null : new Move(v / 10, v % 10);
                }
                i += 2;
            }
            int nb = a[i++];
            if (nb < 0 || nb > 40 || a.length != i + nb * 2) return null;
            for (int k = 0; k < nb; k++) {
                int x = a[i], y = a[i + 1]; i += 2;
                if (x < 0 || x >= N || y < 0 || y >= N || s.tpl.wall[x][y]) return null;
                s.beacons.add(new int[]{x, y});
            }
            return s;
        }
    }

    /** Seats used for a given player count: 2 players sit opposite each other. */
    public static int[] seats(int players) {
        return players == 2 ? new int[]{0, 2} : (players == 3 ? new int[]{0, 1, 2} : new int[]{0, 1, 2, 3});
    }

    public static State newGame(int templateIndex, int players) { return newGame(templateIndex, players, 0); }

    /** firstPlayer moves first; chosen at random by the app so no seat keeps the first-move edge. */
    public static State newGame(int templateIndex, int players, int firstPlayer) {
        State s = new State();
        s.turn = firstPlayer;
        s.tpl = TEMPLATES[templateIndex];
        s.players = players;
        int[] seat = seats(players);
        for (int p = 0; p < players; p++) s.pos[p] = STARTS[seat[p]].clone();
        for (int[] b : s.tpl.beacons) s.beacons.add(b.clone());
        return s;
    }

    private static boolean free(State s, int c, int r) {
        if (c < 0 || c >= N || r < 0 || r >= N || s.tpl.wall[c][r]) return false;
        for (int p = 0; p < s.players; p++) if (s.pos[p][0] == c && s.pos[p][1] == r) return false;
        return true;
    }

    private static int runnerAt(State s, int c, int r, int except) {
        for (int p = 0; p < s.players; p++) if (p != except && s.pos[p][0] == c && s.pos[p][1] == r) return p;
        return -1;
    }

    private static void slide(State s, int p, Move m, boolean shove, Event ev) {
        int c = s.pos[p][0], r = s.pos[p][1], steps = 0;
        String blocked = null;
        int hit = -1;
        for (int i = 0; i < m.n; i++) {
            int nc = c + DIRS[m.d][0], nr = r + DIRS[m.d][1];
            if (nc < 0 || nc >= N || nr < 0 || nr >= N) { blocked = "edge"; break; }
            if (s.tpl.wall[nc][nr]) { blocked = "wall"; break; }
            int o = runnerAt(s, nc, nr, p);
            if (o >= 0) { blocked = "runner"; hit = o; break; }
            c = nc; r = nr; steps++;
        }
        ev.from = s.pos[p].clone();
        s.pos[p] = new int[]{c, r};
        ev.to = s.pos[p].clone();
        ev.steps = steps; ev.blocked = blocked;
        if (hit >= 0 && shove) {
            int tc = s.pos[hit][0] + DIRS[m.d][0], tr = s.pos[hit][1] + DIRS[m.d][1];
            if (free(s, tc, tr)) {
                ev.shoved = hit; ev.shovedFrom = s.pos[hit].clone(); ev.shovedTo = new int[]{tc, tr};
                s.pos[hit] = new int[]{tc, tr};
            }
        }
    }

    /** Echo phase of s.turn. Returns null when nothing is queued. */
    public static Event startTurn(State s) {
        int p = s.turn;
        Move e = s.q[p][0];
        if (e == null) return null;
        Event ev = new Event();
        ev.echo = true; ev.player = p; ev.move = e;
        slide(s, p, e, true, ev);
        return ev;
    }

    public static Event endTurn(State s, int p, Move move) {
        Event ev = new Event();
        ev.player = p; ev.move = move;
        if (move != null) slide(s, p, move, false, ev);
        else { ev.from = s.pos[p].clone(); ev.to = s.pos[p].clone(); }
        s.q[p][0] = s.q[p][1];
        s.q[p][1] = move;
        for (int i = 0; i < s.beacons.size(); i++) {
            int[] b = s.beacons.get(i);
            if (b[0] == s.pos[p][0] && b[1] == s.pos[p][1]) {
                s.beacons.remove(i); s.score[p]++; ev.collected = b;
                ev.respawn = respawn(s);
                break;
            }
        }
        if (s.score[p] >= TARGET) s.winner = p;
        s.turn = (p + 1) % s.players;
        s.n++;
        if (s.winner < 0 && (s.n >= maxTurns(s.players) )) {
            int best = -1, who = -1;
            boolean tie = false;
            for (int q = 0; q < s.players; q++) {
                if (s.score[q] > best) { best = s.score[q]; who = q; tie = false; }
                else if (s.score[q] == best) tie = true;
            }
            s.winner = tie ? DRAW : who;
        }
        return ev;
    }

    /**
     * After a beacon is collected a replacement appears on the template's beacon tile that is free
     * and farthest from every runner (ties: first in list). Keeps the beacon count constant, so
     * matches end on score or on the turn limit, and the board changes with how people play.
     */
    static int[] respawn(State s) {
        int[] best = null; int bd = -1;
        for (int[] c : s.tpl.beacons) {
            boolean taken = false;
            for (int[] b : s.beacons) if (b[0] == c[0] && b[1] == c[1]) taken = true;
            for (int p = 0; p < s.players; p++) if (s.pos[p][0] == c[0] && s.pos[p][1] == c[1]) taken = true;
            if (taken) continue;
            int md = 99;
            for (int p = 0; p < s.players; p++) md = Math.min(md, dist(s.pos[p], c));
            if (md > bd) { bd = md; best = c; }
        }
        if (best == null) return null;
        int[] nb = best.clone();
        s.beacons.add(nb);
        return nb;
    }

    /** Pass first, then every move whose end tile is free of walls and inside the board. */
    public static List<Move> moves(State s, int p) {
        List<Move> out = new ArrayList<>();
        out.add(null);
        for (int d = 0; d < 4; d++) for (int n = 1; n <= 3; n++) {
            int c = s.pos[p][0] + DIRS[d][0] * n, r = s.pos[p][1] + DIRS[d][1] * n;
            if (c >= 0 && c < N && r >= 0 && r < N && !s.tpl.wall[c][r]) out.add(new Move(d, n));
        }
        return out;
    }

    /** Where runner p would end if m were played now (no shove, no state change). */
    public static int[] peek(State s, int p, Move m) {
        State t = s.copy();
        Event ev = new Event();
        slide(t, p, m, false, ev);
        return ev.to;
    }

    // ---------------- computer player ----------------
    private static int dist(int[] a, int[] b) { return Math.abs(a[0] - b[0]) + Math.abs(a[1] - b[1]); }
    private static int turnsTo(int[] a, int[] b) { return (Math.abs(a[0] - b[0]) + 2) / 3 + (Math.abs(a[1] - b[1]) + 2) / 3; }

    static int evaluate(State s, int me) {
        int bestOther = 0;
        for (int p = 0; p < s.players; p++) if (p != me) bestOther = Math.max(bestOther, s.score[p]);
        int v = 40 * (s.score[me] - bestOther);
        if (!s.beacons.isEmpty()) {
            int mine = 99;
            for (int[] b : s.beacons) mine = Math.min(mine, turnsTo(s.pos[me], b));
            int theirs = 99, dm = 99;
            for (int[] b : s.beacons) dm = Math.min(dm, dist(s.pos[me], b));
            for (int p = 0; p < s.players; p++) if (p != me) for (int[] b : s.beacons) theirs = Math.min(theirs, turnsTo(s.pos[p], b));
            v += 9 * (theirs - mine) - dm;
        }
        return v;
    }

    /**
     * Picks a move for s.turn. s is the state after this turn's echo has fired.
     * level 1 easy (noisy, 1 ply), 2 medium (1 ply), 3 hard (paranoid search over one full round).
     */
    public static Move choose(State s, int level, Random rng) {
        int me = s.turn;
        if (level == 1 && rng != null && rng.nextDouble() < 0.55) {   // easy: often just a random legal move
            List<Move> all = moves(s, me);
            return all.get(rng.nextInt(all.size()));
        }
        int depth = level == 3 ? Math.min(s.players + 1, 4) : (level == 2 ? 2 : 1);
        double noise = level == 1 ? 45 : (level == 2 ? 10 : 0);
        Move best = null;
        double bv = -1e18;
        for (Move m : moves(s, me)) {
            State t = s.copy();
            endTurn(t, me, m);
            double v = depth == 1 ? evalAfterMove(t, me) : searchFrom(t, me, depth - 1);
            if (noise > 0 && rng != null) v += rng.nextDouble() * noise;
            if (v > bv) { bv = v; best = m; }
        }
        return best;
    }

    private static double evalAfterMove(State t, int me) {
        if (t.winner >= 0) return t.winner == me ? 1000 : (t.winner == DRAW ? 0 : -1000);
        return evaluate(t, me);
    }

    private static int searchFrom(State t, int me, int depth) {
        if (t.winner >= 0) return t.winner == me ? 1000 + depth : (t.winner == DRAW ? 0 : -1000 - depth);
        if (depth == 0) return evaluate(t, me);
        int p = t.turn;
        boolean max = p == me;
        int best = max ? Integer.MIN_VALUE : Integer.MAX_VALUE;
        for (Move m : moves(t, p)) {
            State u = t.copy();
            startTurn(u);               // the mover's echo
            if (u.winner >= 0) continue;
            endTurn(u, p, m);
            int v = searchFrom(u, me, depth - 1);
            best = max ? Math.max(best, v) : Math.min(best, v);
        }
        return best == Integer.MIN_VALUE || best == Integer.MAX_VALUE ? evaluate(t, me) : best;
    }
}
