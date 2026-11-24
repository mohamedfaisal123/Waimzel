package com.aftermove.game;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * INK WAR rules, 2 to 4 runners on 7x7. Every round each player in turn draws one ink wall (1 to 3 tile edges, or skips).
 * Then all runners auto-run 3 steps along the shortest path to the nearest target. First to 3 targets wins.
 * Walls may never cut a runner off from every target. Pure Java, no Android types.
 */
public final class InkGame {
    private InkGame() {}
    public static final int N = 7, STEPS = 3, TARGET = 3, MAX_ROUNDS = 14, DRAW = 9;
    static final int[][] STARTS = {{0, 6}, {6, 0}, {0, 0}, {6, 6}};
    static final int[][] TARGETS0 = {{3, 3}, {0, 3}, {6, 3}, {3, 0}, {3, 6}};
    static final int[][] DIRS = {{0, -1}, {1, 0}, {0, 1}, {-1, 0}};

    /** A wall run: horizontal (type 0) edges ('between row r-1 and r' at columns c..c+len-1) or vertical (type 1). */
    public static final class Run {
        public final int type, c, r, len;
        Run(int type, int c, int r, int len) { this.type = type; this.c = c; this.r = r; this.len = len; }
    }
    public static final List<Run> RUNS = new ArrayList<>();
    static {
        for (int r = 1; r < N; r++) for (int c = 0; c < N; c++) for (int L = 1; L <= 3; L++) if (c + L <= N) RUNS.add(new Run(0, c, r, L));
        for (int c = 1; c < N; c++) for (int r = 0; r < N; r++) for (int L = 1; L <= 3; L++) if (r + L <= N) RUNS.add(new Run(1, c, r, L));
    }

    public static final class Step {
        public int player, fromC, fromR, toC, toR;
        public boolean got;
    }

    public static final class State {
        public int players;
        public final int[][] h = new int[N][N + 1], v = new int[N + 1][N];   // owner+1, 0 none
        public final int[][] pos = new int[4][];
        public final int[] score = new int[4];
        public final List<int[]> targets = new ArrayList<>();
        public int round, first, placed, winner = -1;
        public int lastWall = -1;

        public State copy() {
            State s = new State();
            s.players = players;
            for (int i = 0; i < N; i++) s.h[i] = h[i].clone();
            for (int i = 0; i <= N; i++) s.v[i] = v[i].clone();
            for (int i = 0; i < players; i++) { s.pos[i] = pos[i].clone(); s.score[i] = score[i]; }
            for (int[] t : targets) s.targets.add(t.clone());
            s.round = round; s.first = first; s.placed = placed; s.winner = winner; s.lastWall = lastWall;
            return s;
        }
        /** Seat that draws next. */
        public int placer() { return (first + placed) % players; }
    }

    public static State newGame(int players) {
        State s = new State();
        s.players = players;
        int[] seat = players == 2 ? new int[]{0, 1} : new int[]{0, 1, 2, 3};
        for (int i = 0; i < players; i++) s.pos[i] = STARTS[seat[i]].clone();
        for (int[] t : TARGETS0) s.targets.add(t.clone());
        return s;
    }

    static boolean blocked(State s, int c1, int r1, int c2, int r2) {
        if (c1 == c2) return s.h[c1][Math.max(r1, r2)] != 0;
        return s.v[Math.max(c1, c2)][r1] != 0;
    }

    static int[][] distMap(State s) {
        int[][] d = new int[N][N];
        for (int[] row : d) java.util.Arrays.fill(row, -1);
        ArrayDeque<int[]> q = new ArrayDeque<>();
        for (int[] t : s.targets) { d[t[0]][t[1]] = 0; q.add(t); }
        while (!q.isEmpty()) {
            int[] p = q.poll();
            for (int[] dd : DIRS) {
                int c = p[0] + dd[0], r = p[1] + dd[1];
                if (c < 0 || r < 0 || c >= N || r >= N || d[c][r] >= 0 || blocked(s, p[0], p[1], c, r)) continue;
                d[c][r] = d[p[0]][p[1]] + 1; q.add(new int[]{c, r});
            }
        }
        return d;
    }

    static boolean isLegalShape(State s, Run w) {
        for (int i = 0; i < w.len; i++) {
            if (w.type == 0 ? s.h[w.c + i][w.r] != 0 : s.v[w.c][w.r + i] != 0) return false;
        }
        return true;
    }

    static void apply(State s, Run w, int owner) {
        for (int i = 0; i < w.len; i++) { if (w.type == 0) s.h[w.c + i][w.r] = owner + 1; else s.v[w.c][w.r + i] = owner + 1; }
    }
    static void undo(State s, Run w) {
        for (int i = 0; i < w.len; i++) { if (w.type == 0) s.h[w.c + i][w.r] = 0; else s.v[w.c][w.r + i] = 0; }
    }

    /** True when the wall index can be drawn now (free edges, every runner still reaches a target). */
    public static boolean legal(State s, int idx) {
        if (idx < 0) return true;
        Run w = RUNS.get(idx);
        if (!isLegalShape(s, w)) return false;
        int[][] before = distMap(s);
        apply(s, w, 0);
        boolean ok = allReach(s, before);
        undo(s, w);
        return ok;
    }

    /** A wall may not strand a runner who could reach a target before it. */
    static boolean allReach(State s, int[][] before) {
        int[][] d = distMap(s);
        for (int i = 0; i < s.players; i++) {
            int c = s.pos[i][0], r = s.pos[i][1];
            if (before[c][r] >= 0 && d[c][r] < 0) return false;
        }
        return true;
    }

    public static List<Integer> legalRuns(State s) {
        List<Integer> out = new ArrayList<>();
        for (int i = 0; i < RUNS.size(); i++) if (legal(s, i)) out.add(i);
        return out;
    }

    /**
     * Current placer draws idx (-1 skips). Returns the run-phase steps when this was the last placer of the round, else null.
     * An illegal idx is treated as a skip.
     */
    public static List<Step> place(State s, int idx) {
        int who = s.placer();
        if (idx >= 0 && legal(s, idx)) { apply(s, RUNS.get(idx), who); s.lastWall = idx; } else s.lastWall = -1;
        s.placed++;
        if (s.placed < s.players) return null;
        List<Step> steps = runPhase(s);
        s.placed = 0; s.round++; s.first = (s.first + 1) % s.players;
        if (s.winner < 0 && (s.targets.isEmpty() || s.round >= MAX_ROUNDS)) s.winner = leader(s);
        return steps;
    }

    static int leader(State s) {
        int best = -1, bi = -1; boolean tie = false;
        for (int i = 0; i < s.players; i++) {
            if (s.score[i] > best) { best = s.score[i]; bi = i; tie = false; } else if (s.score[i] == best) tie = true;
        }
        return tie ? DRAW : bi;
    }

    static List<Step> runPhase(State s) {
        List<Step> steps = new ArrayList<>();
        for (int k = 0; k < STEPS && s.winner < 0; k++) {
            for (int j = 0; j < s.players && s.winner < 0; j++) {
                int p = (s.first + j) % s.players;
                int[][] d = distMap(s);
                int c = s.pos[p][0], r = s.pos[p][1];
                if (d[c][r] <= 0) continue;
                for (int[] dd : DIRS) {
                    int nc = c + dd[0], nr = r + dd[1];
                    if (nc < 0 || nr < 0 || nc >= N || nr >= N || blocked(s, c, r, nc, nr)) continue;
                    if (d[nc][nr] == d[c][r] - 1) {
                        Step st = new Step(); st.player = p; st.fromC = c; st.fromR = r; st.toC = nc; st.toR = nr;
                        s.pos[p][0] = nc; s.pos[p][1] = nr;
                        for (int t = 0; t < s.targets.size(); t++) {
                            int[] tg = s.targets.get(t);
                            if (tg[0] == nc && tg[1] == nr) { s.targets.remove(t); s.score[p]++; st.got = true; break; }
                        }
                        steps.add(st);
                        if (s.score[p] >= TARGET) s.winner = p;
                        break;
                    }
                }
            }
        }
        return steps;
    }

    // ---------------- computer player ----------------
    /** level 1 easy, 2 medium, 3 hard. Returns a run index or -1 (skip). */
    public static int choose(State s, int level, Random rng) {
        int me = s.placer();
        List<Integer> cand = legalRuns(s);
        if (cand.isEmpty()) return -1;
        if (level <= 1) {
            if (rng.nextInt(100) < 35) return -1;
            return cand.get(rng.nextInt(cand.size()));
        }
        if (level == 2 && rng.nextInt(100) < 35) return cand.get(rng.nextInt(cand.size()));
        double noise = level == 2 ? 2.5 : 0.3;
        int[][] base = distMap(s);
        double bestV = value(s, me, base, level), bestIdx = -1;
        double bv = bestV; int best = -1;
        for (int idx : cand) {
            Run w = RUNS.get(idx);
            apply(s, w, me);
            double v = value(s, me, distMap(s), level) - 0.12 * w.len + rng.nextDouble() * noise;
            undo(s, w);
            if (v > bv) { bv = v; best = idx; }
        }
        return best;
    }

    private static double value(State s, int me, int[][] d, int level) {
        double dm = d[s.pos[me][0]][s.pos[me][1]];
        double sum = 0, min = 99, threat = 0;
        for (int i = 0; i < s.players; i++) {
            if (i == me) continue;
            double di = d[s.pos[i][0]][s.pos[i][1]];
            sum += di; min = Math.min(min, di);
            // hard also hurts whoever is closest to winning
            threat += (s.score[i] + 1) * di;
        }
        double avg = sum / (s.players - 1);
        if (level >= 3) return 0.6 * avg + 1.0 * min + 0.5 * threat / (s.players - 1) - 2.2 * dm;
        return avg + 0.5 * min - 1.6 * dm;
    }
          }
