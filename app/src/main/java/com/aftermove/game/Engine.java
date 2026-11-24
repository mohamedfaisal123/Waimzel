package com.aftermove.game;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Pure-Java AFTERMOVE rules. No Android classes, so it can be unit tested on a plain JVM. */
public final class Engine {
    public static final int N = 7;
    /** U, D, L, R */
    public static final int[][] DIRS = {{0, -1}, {0, 1}, {-1, 0}, {1, 0}};
    public static final char[] DIR_CHARS = {'U', 'D', 'L', 'R'};
    public static final int[][] BEACONS0 = {{1, 1}, {5, 1}, {1, 5}, {5, 5}, {3, 3}};
    public static final int WIN_SCORE = 3;
    /** Added rule: after this many turns in total the higher score wins, equal scores draw. */
    public static final int MAX_TURNS = 60;

    private Engine() {}

    public static final class Move {
        public final int d, n;
        public Move(int d, int n) { this.d = d; this.n = n; }
        @Override public String toString() { return "" + DIR_CHARS[d] + n; }
        @Override public boolean equals(Object o) { return o instanceof Move && ((Move) o).d == d && ((Move) o).n == n; }
        @Override public int hashCode() { return d * 10 + n; }
    }

    public static final class Event {
        public boolean echo;
        public int player;
        public Move move;           // null = pass
        public int[] from, to;
        public int steps;
        public String blocked;      // "edge", "runner" or null
        public int[] shovedFrom, shovedTo;
        public int[] collected;
    }

    public static final class State {
        public int[][] pos = new int[2][];
        public List<int[]> beacons = new ArrayList<>();
        public int[] score = new int[2];
        public Move[][] q = new Move[2][2];
        public int turn;
        public int n;
        public int winner = -1;   // -1 none, 0 / 1 player, 2 draw (turn limit)

        /** Flat form for saving across Activity recreation. */
        public int[] toArray() {
            int[] a = new int[14 + beacons.size() * 2];
            int i = 0;
            for (int p = 0; p < 2; p++) { a[i++] = pos[p][0]; a[i++] = pos[p][1]; }
            a[i++] = score[0]; a[i++] = score[1];
            a[i++] = turn; a[i++] = n; a[i++] = winner;
            for (int p = 0; p < 2; p++) for (int k = 0; k < 2; k++) a[i++] = q[p][k] == null ? -1 : q[p][k].d * 10 + q[p][k].n;
            a[i++] = beacons.size();
            for (int[] b : beacons) { a[i++] = b[0]; a[i++] = b[1]; }
            return a;
        }

        /** Returns null when the array is not a valid saved state. */
        public static State fromArray(int[] a) {
            if (a == null || a.length < 14) return null;
            State s = new State();
            int i = 0;
            for (int p = 0; p < 2; p++) { s.pos[p] = new int[]{a[i], a[i + 1]}; i += 2; }
            s.score[0] = a[i++]; s.score[1] = a[i++];
            s.turn = a[i++]; s.n = a[i++]; s.winner = a[i++];
            for (int p = 0; p < 2; p++) for (int k = 0; k < 2; k++) {
                int v = a[i++];
                if (v >= 0 && (v / 10 > 3 || v % 10 < 1 || v % 10 > 3)) return null;
                s.q[p][k] = v < 0 ? null : new Move(v / 10, v % 10);
            }
            int nb = a[i++];
            if (nb < 0 || nb > 5 || a.length != 14 + nb * 2) return null;
            for (int k = 0; k < nb; k++) { s.beacons.add(new int[]{a[i], a[i + 1]}); i += 2; }
            for (int p = 0; p < 2; p++) if (s.pos[p][0] < 0 || s.pos[p][0] >= N || s.pos[p][1] < 0 || s.pos[p][1] >= N) return null;
            if (s.turn < 0 || s.turn > 1) return null;
            return s;
        }

        public State copy() {
            State s = new State();
            for (int i = 0; i < 2; i++) { s.pos[i] = pos[i].clone(); s.score[i] = score[i]; s.q[i][0] = q[i][0]; s.q[i][1] = q[i][1]; }
            for (int[] b : beacons) s.beacons.add(b.clone());
            s.turn = turn; s.n = n; s.winner = winner;
            return s;
        }
    }

    public static State newGame() {
        State s = new State();
        s.pos[0] = new int[]{3, 6};
        s.pos[1] = new int[]{3, 0};
        for (int[] b : BEACONS0) s.beacons.add(b.clone());
        s.turn = 0;
        return s;
    }

    public static int opp(int p) { return 1 - p; }

    private static boolean inside(int c, int r) { return c >= 0 && c < N && r >= 0 && r < N; }

    /** Slide runner p. Mutates state. result: [startC,startR,endC,endR,steps]; fills blocked / shove on ev. */
    private static void slide(State s, int p, Move m, boolean shove, Event ev) {
        int c = s.pos[p][0], r = s.pos[p][1];
        int[] o = s.pos[opp(p)];
        int steps = 0;
        String blocked = null;
        for (int i = 0; i < m.n; i++) {
            int nc = c + DIRS[m.d][0], nr = r + DIRS[m.d][1];
            if (!inside(nc, nr)) { blocked = "edge"; break; }
            if (nc == o[0] && nr == o[1]) { blocked = "runner"; break; }
            c = nc; r = nr; steps++;
        }
        ev.from = s.pos[p].clone();
        s.pos[p] = new int[]{c, r};
        ev.to = s.pos[p].clone();
        ev.steps = steps;
        ev.blocked = blocked;
        if ("runner".equals(blocked) && shove) {
            int tc = o[0] + DIRS[m.d][0], tr = o[1] + DIRS[m.d][1];
            if (inside(tc, tr)) {
                ev.shovedFrom = o.clone();
                ev.shovedTo = new int[]{tc, tr};
                s.pos[opp(p)] = new int[]{tc, tr};
            }
        }
    }

    /** Where would runner p end if move m were played now (no shove, no state change). */
    public static int[] peek(State s, int p, Move m) {
        State t = s.copy();
        Event ev = new Event();
        slide(t, p, m, false, ev);
        return ev.to;
    }

    /** Echo phase at the start of the turn of s.turn. Returns null when there is nothing queued. */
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
        ev.echo = false; ev.player = p; ev.move = move;
        if (move != null) slide(s, p, move, false, ev);
        else { ev.from = s.pos[p].clone(); ev.to = s.pos[p].clone(); }
        s.q[p][0] = s.q[p][1];
        s.q[p][1] = move;
        for (int i = 0; i < s.beacons.size(); i++) {
            int[] b = s.beacons.get(i);
            if (b[0] == s.pos[p][0] && b[1] == s.pos[p][1]) {
                s.beacons.remove(i);
                s.score[p]++;
                ev.collected = b;
                break;
            }
        }
        if (s.score[p] >= WIN_SCORE) s.winner = p;
        s.turn = opp(p);
        s.n++;
        if (s.winner < 0 && s.n >= MAX_TURNS) {
            s.winner = s.score[0] > s.score[1] ? 0 : (s.score[1] > s.score[0] ? 1 : 2);
        }
        return ev;
    }

    /** All legal moves for p: pass (null) first, then U,D,L,R with n = 1..3 whose end tile is on the board. */
    public static List<Move> moves(State s, int p) {
        List<Move> out = new ArrayList<>();
        out.add(null);
        for (int d = 0; d < 4; d++) {
            for (int n = 1; n <= 3; n++) {
                int c = s.pos[p][0] + DIRS[d][0] * n, r = s.pos[p][1] + DIRS[d][1] * n;
                if (inside(c, r)) out.add(new Move(d, n));
            }
        }
        return out;
    }

    // ---------------- computer player ----------------

    private static int dist(int[] a, int[] b) { return Math.abs(a[0] - b[0]) + Math.abs(a[1] - b[1]); }

    static int evaluate(State s, int me) {
        int o = opp(me);
        int v = 30 * (s.score[me] - s.score[o]);
        for (int k = 0; k < 2; k++) {
            int pp = k == 0 ? me : o;
            int sg = k == 0 ? 1 : -1;
            if (!s.beacons.isEmpty()) {
                int best = 99;
                for (int[] b : s.beacons) best = Math.min(best, dist(s.pos[pp], b));
                v += sg * (6 - best) * 2;
            }
        }
        return v;
    }

    static void play(State s, int p, Move m) {
        startTurn(s);
        endTurn(s, p, m);
    }

    private static int negamax(State s, int depth, int alpha, int beta) {
        if (s.winner >= 0) {
            if (s.winner == 2) return 0;
            return (s.winner != s.turn) ? (-1000 - depth) : (1000 + depth);
        }
        if (depth == 0) return evaluate(s, s.turn);
        int best = -1000000000;
        int p = s.turn;
        for (Move m : moves(s, p)) {
            State t = s.copy();
            play(t, p, m);
            int v = -negamax(t, depth - 1, -beta, -alpha);
            if (v > best) best = v;
            alpha = Math.max(alpha, v);
            if (alpha >= beta) break;
        }
        return best;
    }

    /** Picks a move for s.turn, where s is the state BEFORE this turn's echo fires. noise = 0 gives a deterministic choice. */
    public static Move choose(State s, int depth, Random rng, double noise) {
        return choose(s, depth, rng, noise, false);
    }

    /** Same, for a state whose echo for this turn has already fired (as in the live game). */
    public static Move chooseAfterEcho(State s, int depth, Random rng, double noise) {
        return choose(s, depth, rng, noise, true);
    }

    private static Move choose(State s, int depth, Random rng, double noise, boolean echoFired) {
        int p = s.turn;
        Move best = null;
        double bv = -1e18;
        for (Move m : moves(s, p)) {
            State t = s.copy();
            if (!echoFired) startTurn(t);
            endTurn(t, p, m);
            double v = -negamax(t, depth - 1, -1000000000, 1000000000);
            if (rng != null && noise > 0) v += rng.nextDouble() * noise;
            if (v > bv) { bv = v; best = m; }
        }
        return best;
    }
}
