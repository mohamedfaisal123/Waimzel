package com.aftermove.game;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * INK WAR rules (v0.8), 2 to 4 runners on 7x7, race to the exact centre.
 * Each turn a player does ONE of: step one tile up/down/left/right (no wall in the way), or place one wall from their budget.
 * If the next tile holds another runner, jump over the runner(s) in a straight line to the first free tile; if that is blocked
 * (wall or board edge), step diagonally from the last runner's tile. Two runners never share a tile.
 * A wall may never cut any runner off from the centre. First runner on the centre wins. Pure Java.
 * Provisional defaults: wall length 2 tiles, budget {@link #WALLS} per player, turn limit {@link #MAX_TURNS}.
 */
public final class InkGame {
    private InkGame() {}
    public static final int COLS = 11, ROWS = 7, WALLS = 6, MAX_TURNS = 120, DRAW = 9, TARGET = 1, MOVE_BASE = 1000;
    public static final int[] CENTER = {COLS / 2, ROWS / 2};   // centre of the 11x7 board
    public static int centreC(int cols) { return cols / 2; }
    public static int centreR(int rows) { return rows / 2; }
    public static int maxTurns(int cols, int rows) { return 160; }   // provisional
    /** Starting walls per player by player count (user 17522778): 2 players 10, 3 players 8, 4 players 6. */
    public static int wallsFor(int players) { return players <= 2 ? 10 : players == 3 ? 8 : 6; }
    /** Neutral fixed walls are stored with this owner+1 value (players are 1..4). */
    public static final int NEUTRAL = 5;

    /**
     * INK board templates (several ready templates, each with a few preplaced walls spread over the board): 7x7 with sparse fixed neutral walls, rotated four ways so every seat sees the same board.
     * Each fixed wall is a pair of adjacent tiles {c1,r1,c2,r2} on the base quarter. Rules (centre race, starts, move order) are the same on every template.
     */
    public static final int TEMPLATE_COUNT = 10;
    static final int[] TPL_COLS = {11, 11, 11, 11, 11, 11, 11, 11, 11, 11}, TPL_ROWS = {7, 7, 7, 7, 7, 7, 7, 7, 7, 7};
    static final int[][][] TPL_WALLS = {
        {},
        {{2, 1, 3, 1}},
        {{3, 2, 4, 2}},
        {{3, 1, 4, 1}, {1, 2, 1, 3}},
        {{4, 1, 4, 2}},
        {{2, 1, 2, 2}, {4, 2, 5, 2}},
        {{3, 2, 3, 3}},
        {{1, 1, 2, 1}, {4, 1, 4, 2}},
        {{2, 2, 2, 3}, {4, 1, 5, 1}},
        {{1, 2, 1, 3}, {3, 3, 4, 3}},
    };
    public static int cols(int template) { return TPL_COLS[template]; }
    public static int rows(int template) { return TPL_ROWS[template]; }
    /** Prototype starts (to be steered by the user): 2 players on the left and right ends, 3 and 4 players in the corners (all corners are the same walking distance to the centre). */
    static int[][] starts(int cols, int rows, int players) {
        return players == 2 ? new int[][]{{0, rows / 2}, {cols - 1, rows / 2}} : new int[][]{{0, 0}, {cols - 1, rows - 1}, {cols - 1, 0}, {0, rows - 1}};
    }
    static final int[][] DIRS = {{0, -1}, {1, 0}, {0, 1}, {-1, 0}};

    /** A wall: 2 tile edges, horizontal (type 0) at row line r over columns c..c+1, or vertical (type 1) at column line c over rows r..r+1. */
    public static final class Run {
        public final int type, c, r, len;
        Run(int type, int c, int r, int len) { this.type = type; this.c = c; this.r = r; this.len = len; }
    }
    public static final int WALL_LEN = 2;
    private static final java.util.Map<Integer, List<Run>> RUN_CACHE = new java.util.HashMap<>();
    /** All wall placements on a cols x rows board. Index in this list is the wall action. */
    public static synchronized List<Run> runs(int cols, int rows) {
        int key = cols * 100 + rows;
        List<Run> l = RUN_CACHE.get(key);
        if (l == null) {
            l = new ArrayList<>();
            for (int r = 1; r < rows; r++) for (int c = 0; c + WALL_LEN <= cols; c++) l.add(new Run(0, c, r, WALL_LEN));
            for (int c = 1; c < cols; c++) for (int r = 0; r + WALL_LEN <= rows; r++) l.add(new Run(1, c, r, WALL_LEN));
            RUN_CACHE.put(key, l);
        }
        return l;
    }
    public static final List<Run> RUNS = runs(COLS, ROWS);

    public static final class Step {
        public int player, fromC, fromR, toC, toR;
        public boolean got;
    }

    public static final class State {
        public int players;
        public final int cols, rows, template;
        public final int[][] h, v;   // owner+1, NEUTRAL for fixed walls, 0 none
        public State() { this(0); }
        public State(int template) {
            this.template = template; this.cols = TPL_COLS[template]; this.rows = TPL_ROWS[template]; h = new int[cols][rows + 1]; v = new int[cols + 1][rows];
        }
        public final int[][] pos = new int[4][];
        public final int[] score = new int[4];                 // unused (kept for the shared HUD/link code)
        public final int[] walls = new int[4];                 // walls left
        public final List<int[]> targets = new ArrayList<>();  // always the centre
        public int round, first, placed, winner = -1;          // placed = turns taken so far
        public int lastWall = -1;
        public int maxWalls = WALLS;                           // walls each player starts with (more with the wall boost)

        public State copy() {
            State s = new State(template);
            s.players = players;
            for (int i = 0; i < cols; i++) s.h[i] = h[i].clone();
            for (int i = 0; i <= cols; i++) s.v[i] = v[i].clone();
            for (int i = 0; i < players; i++) { s.pos[i] = pos[i].clone(); s.score[i] = score[i]; s.walls[i] = walls[i]; }
            for (int[] t : targets) s.targets.add(t.clone());
            s.round = round; s.first = first; s.placed = placed; s.winner = winner; s.lastWall = lastWall; s.maxWalls = maxWalls;
            return s;
        }
        /** Seat whose turn it is. */
        public int placer() { return (first + placed) % players; }
    }

    public static State newGame(int players) { return newGame(players, 0); }

    public static State newGame(int players, int template) { return newGame(players, template, 0); }

    /** extraWalls: starting walls added on top of the default budget (points boost, local games only). */
    public static State newGame(int players, int template, int extraWalls) {
        State s = new State(template);
        s.players = players; s.maxWalls = wallsFor(players) + extraWalls;
        int[][] st = starts(s.cols, s.rows, players);
        for (int i = 0; i < players; i++) { s.pos[i] = st[i].clone(); s.walls[i] = s.maxWalls; }
        s.targets.add(new int[]{centreC(s.cols), centreR(s.rows)});
        for (int[] w : TPL_WALLS[template]) {
            int[] e = w.clone();
            for (int k = 0; k < 4; k++) {   // mirror in columns and rows so every seat sees the same board
                fixEdge(s, (k & 1) == 0 ? e[0] : s.cols - 1 - e[0], (k & 2) == 0 ? e[1] : s.rows - 1 - e[1], (k & 1) == 0 ? e[2] : s.cols - 1 - e[2], (k & 2) == 0 ? e[3] : s.rows - 1 - e[3]);
            }
        }
        return s;
    }
    private static void fixEdge(State s, int c1, int r1, int c2, int r2) {
        if (c1 == c2) s.h[c1][Math.max(r1, r2)] = NEUTRAL; else s.v[Math.max(c1, c2)][r1] = NEUTRAL;
    }

    static boolean blocked(State s, int c1, int r1, int c2, int r2) {
        if (c1 == c2) return s.h[c1][Math.max(r1, r2)] != 0;
        return s.v[Math.max(c1, c2)][r1] != 0;
    }

    static boolean occupied(State s, int c, int r, int except) {
        for (int i = 0; i < s.players; i++) if (i != except && s.pos[i][0] == c && s.pos[i][1] == r) return true;
        return false;
    }

    static boolean inside(State s, int c, int r) { return c >= 0 && r >= 0 && c < s.cols && r < s.rows; }

    /** Walking distance to the centre, walls only (runners ignored). */
    static int[][] distMap(State s) {
        int cc0 = centreC(s.cols), rr0 = centreR(s.rows);
        int[][] d = new int[s.cols][s.rows];
        for (int[] row : d) java.util.Arrays.fill(row, -1);
        ArrayDeque<int[]> q = new ArrayDeque<>();
        d[cc0][rr0] = 0; q.add(new int[]{cc0, rr0});
        while (!q.isEmpty()) {
            int[] p = q.poll();
            for (int[] dd : DIRS) {
                int c = p[0] + dd[0], r = p[1] + dd[1];
                if (!inside(s, c, r) || d[c][r] >= 0 || blocked(s, p[0], p[1], c, r)) continue;
                d[c][r] = d[p[0]][p[1]] + 1; q.add(new int[]{c, r});
            }
        }
        return d;
    }

    /**
     * Movement priority (read literally): 1) a plain step to a free neighbouring tile;
     * only if there is none, 2) a straight jump over the runner(s) in front; only if there is none, 3) a diagonal step
     * from the last runner's tile. Jump only when no ordinary move exists.
     */
    public static boolean STRICT_PRIORITY = true;

    /** Tiles player p may move to now, as c*rows+r. */
    public static List<Integer> moves(State s, int p) {
        List<Integer> steps = new ArrayList<>(), jumps = new ArrayList<>(), diags = new ArrayList<>();
        int c = s.pos[p][0], r = s.pos[p][1];
        for (int[] dd : DIRS) {
            int cc = c, rr = r;
            boolean sawRunner = false;
            while (true) {
                int nc = cc + dd[0], nr = rr + dd[1];
                if (!inside(s, nc, nr) || blocked(s, cc, rr, nc, nr)) {
                    if (sawRunner) {
                        for (int[] pd : DIRS) {
                            if (pd[0] * dd[0] + pd[1] * dd[1] != 0) continue;
                            int dc = cc + pd[0], dr = rr + pd[1];
                            if (inside(s, dc, dr) && !blocked(s, cc, rr, dc, dr) && !occupied(s, dc, dr, p)) diags.add(dc * s.rows + dr);
                        }
                    }
                    break;
                }
                if (occupied(s, nc, nr, p)) { sawRunner = true; cc = nc; rr = nr; continue; }
                (sawRunner ? jumps : steps).add(nc * s.rows + nr);
                break;
            }
        }
        if (!STRICT_PRIORITY) { List<Integer> all = new ArrayList<>(steps); all.addAll(jumps); if (jumps.size() + steps.size() == 0 || true) { /* per-direction: diagonal only where that direction's jump failed */ } all.addAll(diags); return all; }
        if (!steps.isEmpty()) return steps;
        if (!jumps.isEmpty()) return jumps;
        return diags;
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

    /** Plus-shaped crossing (provisional reading of "no interlocking walls"): a wall may not cross another wall at its own middle point. */
    static boolean crossesAtMiddle(State s, Run w) {
        int m = w.len / 2;
        if (w.type == 0) { int c = w.c + m, r = w.r; return c >= 1 && c < s.cols && s.v[c][r - 1] != 0 && s.v[c][r] != 0; }
        int c = w.c, r = w.r + m; return r >= 1 && r < s.rows && s.h[c - 1][r] != 0 && s.h[c][r] != 0;
    }

    static boolean wallLegal(State s, int idx) {
        List<Run> RUNS = runs(s.cols, s.rows);
        if (idx < 0 || idx >= RUNS.size()) return false;
        if (s.walls[s.placer()] <= 0) return false;
        Run w = RUNS.get(idx);
        if (!isLegalShape(s, w)) return false;
        if (crossesAtMiddle(s, w)) return false;
        apply(s, w, s.placer());
        int[][] d = distMap(s);
        boolean ok = true;
        for (int i = 0; i < s.players; i++) if (d[s.pos[i][0]][s.pos[i][1]] < 0) ok = false;
        undo(s, w);
        return ok;
    }

    /** Action: wall index, MOVE_BASE + c*rows + r for a move, -1 pass (only allowed when nothing else is legal). */
    public static boolean legal(State s, int a) {
        if (s.winner >= 0) return false;
        if (a == -1) return legalActions(s).isEmpty();
        if (a >= MOVE_BASE) return moves(s, s.placer()).contains(a - MOVE_BASE);
        return wallLegal(s, a);
    }

    public static List<Integer> legalActions(State s) {
        List<Integer> out = new ArrayList<>();
        for (int m : moves(s, s.placer())) out.add(MOVE_BASE + m);
        for (int i = 0; i < runs(s.cols, s.rows).size(); i++) if (wallLegal(s, i)) out.add(i);
        return out;
    }

    /** Applies one action by the current player. Returns the move step (list of 0 or 1), never null. An illegal action is a pass. */
    public static List<Step> place(State s, int a) {
        List<Step> steps = new ArrayList<>();
        int who = s.placer();
        s.lastWall = -1;
        if (a != -1 && legal(s, a)) {
            if (a >= MOVE_BASE) {
                int c = (a - MOVE_BASE) / s.rows, r = (a - MOVE_BASE) % s.rows;
                Step st = new Step(); st.player = who; st.fromC = s.pos[who][0]; st.fromR = s.pos[who][1]; st.toC = c; st.toR = r;
                s.pos[who][0] = c; s.pos[who][1] = r;
                if (c == centreC(s.cols) && r == centreR(s.rows)) { s.winner = who; st.got = true; }
                steps.add(st);
            } else { apply(s, runs(s.cols, s.rows).get(a), who); s.walls[who]--; s.lastWall = a; }
        }
        s.placed++;
        if (s.winner < 0 && s.placed >= maxTurns(s.cols, s.rows)) s.winner = closest(s);
        return steps;
    }

    /** Turn limit: nearest to the centre wins, equal distance is a draw. Provisional default; no tie-break was specified. */
    static int closest(State s) {
        int[][] d = distMap(s);
        int best = 999, bi = -1; boolean tie = false;
        for (int i = 0; i < s.players; i++) {
            int di = d[s.pos[i][0]][s.pos[i][1]];
            if (di < best) { best = di; bi = i; tie = false; } else if (di == best) tie = true;
        }
        return tie ? DRAW : bi;
    }

    // ---------------- computer player ----------------
    /** level 1 easy, 2 medium, 3 hard. Returns an action (never -1 unless nothing is legal). */
    public static int choose(State s, int level, Random rng) {
        int me = s.placer();
        List<Integer> acts = legalActions(s);
        if (acts.isEmpty()) return -1;
        if (level <= 1) {
            List<Integer> mv = new ArrayList<>();
            for (int a : acts) if (a >= MOVE_BASE) mv.add(a);
            if (!mv.isEmpty() && rng.nextInt(100) < 75) return mv.get(rng.nextInt(mv.size()));
            return acts.get(rng.nextInt(acts.size()));
        }
        if (level == 2 && rng.nextInt(100) < 25) return acts.get(rng.nextInt(acts.size()));
        double noise = level == 2 ? 1.5 : 0.15;
        int best = acts.get(0); double bv = -1e9;
        for (int a : acts) {
            State t = s.copy();
            // evaluate this action; hard looks at the opponents' best reply by distance
            place(t, a);
            if (t.winner == me) return a;
            double v = value(t, me, level) + rng.nextDouble() * noise;
            if (a < MOVE_BASE) v -= 0.25;     // a wall costs budget
            if (v > bv) { bv = v; best = a; }
        }
        return best;
    }

    private static double value(State s, int me, int level) {
        int[][] d = distMap(s);
        double dm = d[s.pos[me][0]][s.pos[me][1]];
        double sum = 0, min = 99;
        for (int i = 0; i < s.players; i++) {
            if (i == me) continue;
            double di = d[s.pos[i][0]][s.pos[i][1]];
            sum += di; min = Math.min(min, di);
        }
        double avg = sum / (s.players - 1);
        if (level >= 3) return 0.5 * avg + 1.2 * min - 1.6 * dm + 0.08 * s.walls[me];
        return 0.4 * avg + 0.3 * min - 1.5 * dm;
    }
}
