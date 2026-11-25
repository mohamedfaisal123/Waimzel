package com.aftermove.game.party.trace;

import com.aftermove.game.party.PartyEngine;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * TRACE (maze stealth) rules engine. 2..8 seats, 1 hunter (2..5 players) or 2 hunters (6..8), the rest runners.
 * Pure Java 8, deterministic from the seed, own saveable RNG (SplitMix64), time only via tick(dtMs).
 * Coordinates exposed to the UI are normalized 0..1 (cell centre). See README.md for the getters.
 */
public final class TraceEngine implements PartyEngine {
    public static final int W = 17, H = 11;
    public static final int MAX_PLAYERS = 8, MIN_PLAYERS = 2;
    public static final int TIME_LIMIT_MS = 180000, HUNTER_RELEASE_MS = 8000;
    public static final int PRINT_TTL_MS = 2000, SOUND_TTL_MS = 3000;
    public static final int RUNNER_WALK_MS = 300, RUNNER_RUN_MS = 200, HUNTER_MS = 300, DOOR_EXTRA_MS = 300;
    public static final int KEY_PARTS = 3, DECOY_CHARGES = 2, FLASH_BATTERY_MS = 12000;
    public static final int BLACKOUT_MS = 20000;
    public static final int ROLE_RUNNER = 0, ROLE_HUNTER = 1;
    public static final int ST_ACTIVE = 0, ST_CAUGHT = 1, ST_ESCAPED = 2;
    // edge states
    static final int E_WALL = 0, E_OPEN = 1, E_DOOR_CLOSED = 2, E_DOOR_OPEN = 3, E_SHIFT_OPEN = 4, E_SHIFT_BLOCKED = 5;
    static final int[] DX = {0, 1, 0, -1}, DY = {-1, 0, 1, 0};

    private int players, aiLevel = 1;
    private long rng;
    private int timeMs;
    private boolean over;
    private int[] edge;                    // cell*2 + (0 right | 1 down)
    private boolean[] locker;
    private int[] keyCell = new int[KEY_PARTS];
    private boolean[] keyTaken = new boolean[KEY_PARTS];
    private int[] keysBy;   // key parts taken by each seat this match (UI/reward stat, not saved)
    public int keysBy(int seat) { return keysBy != null && seat >= 0 && seat < keysBy.length ? keysBy[seat] : 0; }
    private int gateCell, gateOpen;
    private int blackoutStart, blackoutEnd;   // blackoutEnd > timeMs means active window when timeMs >= blackoutStart
    private int[] shiftEdge, shiftTimer;
    private int[] role, cell, cd, run, hidden, state, decoys, flash, battery, goal;
    private boolean[] human;
    private final List<int[]> prints = new ArrayList<>();   // x, y, ttl, fake, delay
    private final List<int[]> sounds = new ArrayList<>();   // x, y, ttl
    private int escapedCount;

    // ---------- setup ----------
    @Override public void start(int players, boolean[] human, long seed) { startWithRole(players, human, seed, false, 1); }

    /** @param humanIsHunter seat 0 becomes (the first) hunter; the other humans/computers fill the remaining seats.
     *  @param aiLevel 0 easy, 1 normal, 2 hard (computer hunter tracking quality). */
    public void startWithRole(int players, boolean[] human, long seed, boolean humanIsHunter, int aiLevel) {
        if (players < MIN_PLAYERS || players > MAX_PLAYERS) throw new IllegalArgumentException("players " + players);
        this.players = players; this.aiLevel = Math.max(0, Math.min(2, aiLevel));
        this.human = new boolean[players];
        for (int i = 0; i < players; i++) this.human[i] = (human != null && i < human.length && human[i]) || i == 0;
        rng = seed * 0x9E3779B97F4A7C15L + 0x1234567L;
        timeMs = 0; over = false; escapedCount = 0; keysBy = new int[players];
        prints.clear(); sounds.clear();
        role = new int[players]; cell = new int[players]; cd = new int[players]; run = new int[players]; hidden = new int[players];
        state = new int[players]; decoys = new int[players]; flash = new int[players]; battery = new int[players]; goal = new int[players];
        int hunters = players >= 6 ? 2 : 1;
        for (int i = 0; i < players; i++) role[i] = ROLE_RUNNER;
        if (humanIsHunter) { for (int i = 0; i < hunters; i++) role[i] = ROLE_HUNTER; }
        else { for (int i = 0; i < hunters; i++) role[players - 1 - i] = ROLE_HUNTER; }
        genMaze();
        int[] dist = bfsDist(0);
        // runners spawn nearest to cell 0, hunters near the centre
        Integer[] byStart = sortedByDist(dist);
        int ri = 0;
        for (int i = 0; i < players; i++) if (role[i] == ROLE_RUNNER) cell[i] = byStart[ri++];
        int[] dc = bfsDist(cellOf(W / 2, H / 2));
        Integer[] byCentre = sortedByDist(dc);
        int hi = 0;
        for (int i = 0; i < players; i++) if (role[i] == ROLE_HUNTER) cell[i] = byCentre[hi++];
        for (int i = 0; i < players; i++) {
            decoys[i] = role[i] == ROLE_RUNNER ? DECOY_CHARGES : 0;
            battery[i] = role[i] == ROLE_HUNTER ? FLASH_BATTERY_MS : 0;
            goal[i] = -1;
        }
        // gate: farthest cell from runner spawn
        int best = -1;
        for (int c = 0; c < W * H; c++) if (best < 0 || dist[c] > dist[best]) best = c;
        gateCell = best; gateOpen = 0;
        // key parts: dist >= 8 from start, >= 6 apart, not gate; relax if impossible
        for (int k = 0; k < KEY_PARTS; k++) {
            int minStart = 8, minApart = 6, pick = -1;
            for (int attempt = 0; attempt < 400 && pick < 0; attempt++) {
                if (attempt > 0 && attempt % 100 == 0) { minStart = Math.max(2, minStart - 2); minApart = Math.max(2, minApart - 2); }
                int c = nextInt(W * H);
                if (c == gateCell || dist[c] < minStart) continue;
                boolean ok = true;
                for (int j = 0; j < k; j++) if (manhattan(c, keyCell[j]) < minApart) ok = false;
                if (ok) pick = c;
            }
            if (pick < 0) { pick = 0; while (pick == gateCell || contains(keyCell, k, pick)) pick++; }
            keyCell[k] = pick; keyTaken[k] = false;
        }
        // lockers
        locker = new boolean[W * H];
        int want = W * H / 16;
        for (int a = 0; a < 2000 && want > 0; a++) {
            int c = nextInt(W * H);
            if (locker[c] || c == gateCell || contains(keyCell, KEY_PARTS, c)) continue;
            boolean spawn = false;
            for (int i = 0; i < players; i++) if (cell[i] == c) spawn = true;
            if (spawn) continue;
            locker[c] = true; want--;
        }
        blackoutStart = 50000 + nextInt(20000);
        blackoutEnd = blackoutStart + BLACKOUT_MS;
    }

    private boolean contains(int[] a, int n, int v) { for (int i = 0; i < n; i++) if (a[i] == v) return true; return false; }

    private long nextLong() {
        rng += 0x9E3779B97F4A7C15L;
        long z = rng;
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }
    private int nextInt(int n) { return (int) ((nextLong() >>> 1) % n); }

    static int cellOf(int x, int y) { return y * W + x; }
    private static int cx(int c) { return c % W; }
    private static int cy(int c) { return c / W; }
    private static int manhattan(int a, int b) { return Math.abs(cx(a) - cx(b)) + Math.abs(cy(a) - cy(b)); }

    private void genMaze() {
        edge = new int[W * H * 2];
        boolean[] seen = new boolean[W * H];
        int[] stack = new int[W * H]; int sp = 0;
        stack[sp++] = 0; seen[0] = true;
        List<Integer> treeEdges = new ArrayList<>();
        while (sp > 0) {
            int c = stack[sp - 1];
            int[] opts = new int[4]; int n = 0;
            for (int d = 0; d < 4; d++) {
                int nx = cx(c) + DX[d], ny = cy(c) + DY[d];
                if (nx < 0 || ny < 0 || nx >= W || ny >= H || seen[cellOf(nx, ny)]) continue;
                opts[n++] = d;
            }
            if (n == 0) { sp--; continue; }
            int d = opts[nextInt(n)];
            int nc = cellOf(cx(c) + DX[d], cy(c) + DY[d]);
            int ei = edgeIndex(c, d);
            edge[ei] = E_OPEN; treeEdges.add(ei);
            seen[nc] = true; stack[sp++] = nc;
        }
        // extra openings (braiding)
        List<Integer> extras = new ArrayList<>();
        int target = W * H / 8;
        for (int a = 0; a < 4000 && extras.size() < target; a++) {
            int c = nextInt(W * H), d = nextInt(4);
            int nx = cx(c) + DX[d], ny = cy(c) + DY[d];
            if (nx < 0 || ny < 0 || nx >= W || ny >= H) continue;
            int ei = edgeIndex(c, d);
            if (edge[ei] != E_WALL) continue;
            edge[ei] = E_OPEN; extras.add(ei);
        }
        // shifting doors only on extra edges, so the tree always keeps the maze connected
        int ns = Math.min(4, extras.size());
        shiftEdge = new int[ns]; shiftTimer = new int[ns];
        for (int i = 0; i < ns; i++) {
            shiftEdge[i] = extras.get(i);
            edge[shiftEdge[i]] = (i % 2 == 0) ? E_SHIFT_OPEN : E_SHIFT_BLOCKED;
            shiftTimer[i] = 8000 + nextInt(8000);
        }
        // closed doors on ~12% of tree edges (openable, loud)
        for (int ei : treeEdges) if (nextInt(100) < 12) edge[ei] = E_DOOR_CLOSED;
    }

    /** Normalizes so each undirected edge has one index. */
    private static int edgeIndex(int c, int d) {
        if (d == 1) return c * 2;
        if (d == 2) return c * 2 + 1;
        if (d == 3) return (c - 1) * 2;
        return (c - W) * 2 + 1;
    }
    private int edgeState(int c, int d) {
        int nx = cx(c) + DX[d], ny = cy(c) + DY[d];
        if (nx < 0 || ny < 0 || nx >= W || ny >= H) return E_WALL;
        return edge[edgeIndex(c, d)];
    }
    private boolean passable(int c, int d) { int e = edgeState(c, d); return e != E_WALL && e != E_SHIFT_BLOCKED; }
    private boolean seeThrough(int c, int d) { int e = edgeState(c, d); return e == E_OPEN || e == E_DOOR_OPEN || e == E_SHIFT_OPEN; }
    private int neighbor(int c, int d) { return cellOf(cx(c) + DX[d], cy(c) + DY[d]); }

    private int[] bfsDist(int from) {
        int[] dist = new int[W * H];
        Arrays.fill(dist, -1);
        ArrayDeque<Integer> q = new ArrayDeque<>();
        dist[from] = 0; q.add(from);
        while (!q.isEmpty()) {
            int c = q.poll();
            for (int d = 0; d < 4; d++) {
                if (!passable(c, d)) continue;
                int n = neighbor(c, d);
                if (dist[n] < 0) { dist[n] = dist[c] + 1; q.add(n); }
            }
        }
        return dist;
    }
    private Integer[] sortedByDist(final int[] dist) {
        Integer[] a = new Integer[W * H];
        for (int i = 0; i < a.length; i++) a[i] = i;
        Arrays.sort(a, (p, q) -> dist[p] != dist[q] ? Integer.compare(dist[p], dist[q]) : Integer.compare(p, q));
        return a;
    }

    // ---------- time ----------
    @Override public void tick(int dtMs) {
        int left = dtMs;
        while (left > 0 && !over) {
            int s = Math.min(left, 50);
            left -= s;
            step(s);
        }
    }

    private void step(int dt) {
        timeMs += dt;
        for (int i = 0; i < players; i++) {
            if (cd[i] > 0) cd[i] = Math.max(0, cd[i] - dt);
            if (role[i] == ROLE_HUNTER && flash[i] == 1 && battery[i] > 0) {
                battery[i] = Math.max(0, battery[i] - dt);
                if (battery[i] == 0) flash[i] = 0;
            }
        }
        for (int k = prints.size() - 1; k >= 0; k--) {
            int[] p = prints.get(k);
            if (p[4] > 0) { p[4] -= dt; continue; }
            p[2] -= dt;
            if (p[2] <= 0) prints.remove(k);
        }
        for (int k = sounds.size() - 1; k >= 0; k--) {
            int[] s = sounds.get(k);
            s[2] -= dt;
            if (s[2] <= 0) sounds.remove(k);
        }
        for (int i = 0; i < shiftEdge.length; i++) {
            shiftTimer[i] -= dt;
            if (shiftTimer[i] <= 0) {
                edge[shiftEdge[i]] = edge[shiftEdge[i]] == E_SHIFT_OPEN ? E_SHIFT_BLOCKED : E_SHIFT_OPEN;
                shiftTimer[i] = 8000 + nextInt(8000);
            }
        }
        if (timeMs >= blackoutEnd) {
            blackoutStart = timeMs + 40000 + nextInt(20000);
            blackoutEnd = blackoutStart + BLACKOUT_MS;
        }
        checkEnd();
    }

    private void checkEnd() {
        if (over) return;
        boolean anyActive = false;
        for (int i = 0; i < players; i++) if (role[i] == ROLE_RUNNER && state[i] == ST_ACTIVE) anyActive = true;
        if (!anyActive || timeMs >= TIME_LIMIT_MS) over = true;
    }

    // ---------- actions ----------
    @Override public boolean act(int seat, int action, int arg) {
        if (over || seat < 0 || seat >= players || state[seat] != ST_ACTIVE) return false;
        boolean hunter = role[seat] == ROLE_HUNTER;
        if (hunter && timeMs < HUNTER_RELEASE_MS) {
            if (action == TraceActions.FLASHLIGHT) return setFlash(seat, arg);
            return false;
        }
        switch (action) {
            case TraceActions.MOVE: return move(seat, arg);
            case TraceActions.SET_RUN:
                if (hunter || (arg != 0 && arg != 1)) return false;
                run[seat] = arg; return true;
            case TraceActions.HIDE:
                if (hunter || hidden[seat] == 1 || !locker[cell[seat]] || cd[seat] > 0) return false;
                for (int i = 0; i < players; i++) if (i != seat && hidden[i] == 1 && cell[i] == cell[seat] && state[i] == ST_ACTIVE) return false;
                hidden[seat] = 1; cd[seat] = 300; return true;
            case TraceActions.UNHIDE:
                if (hunter || hidden[seat] == 0 || cd[seat] > 0) return false;
                hidden[seat] = 0; cd[seat] = 300; catchAt(cell[seat]); checkEnd(); return true;
            case TraceActions.DECOY: return decoy(seat);
            case TraceActions.FLASHLIGHT: return setFlash(seat, arg);
            case TraceActions.SEARCH: return search(seat);
            default: return false;
        }
    }

    private boolean setFlash(int seat, int arg) {
        if (role[seat] != ROLE_HUNTER || (arg != 0 && arg != 1)) return false;
        if (arg == 1 && battery[seat] <= 0) return false;
        flash[seat] = arg; return true;
    }

    private boolean move(int seat, int dir) {
        if (dir < 0 || dir > 3 || cd[seat] > 0 || hidden[seat] == 1) return false;
        int c = cell[seat];
        if (!passable(c, dir)) return false;
        int ei = edgeIndex(c, dir);
        int extra = 0;
        boolean hunter = role[seat] == ROLE_HUNTER;
        if (edge[ei] == E_DOOR_CLOSED) {
            edge[ei] = E_DOOR_OPEN; extra = DOOR_EXTRA_MS;
            if (!hunter) sounds.add(new int[]{cx(c), cy(c), SOUND_TTL_MS});   // door sound, heard by hunters
        }
        int n = neighbor(c, dir);
        cell[seat] = n;
        int base = hunter ? HUNTER_MS : (run[seat] == 1 ? RUNNER_RUN_MS : RUNNER_WALK_MS);
        cd[seat] = base + extra;
        if (!hunter && run[seat] == 1) prints.add(new int[]{cx(c), cy(c), PRINT_TTL_MS, 0, 0});
        if (hunter) catchAt(n);
        else {
            for (int i = 0; i < players; i++)
                if (role[i] == ROLE_HUNTER && cell[i] == n && timeMs >= HUNTER_RELEASE_MS) { state[seat] = ST_CAUGHT; hidden[seat] = 0; }
            if (state[seat] == ST_ACTIVE) {
                for (int k = 0; k < KEY_PARTS; k++) if (!keyTaken[k] && keyCell[k] == n) {
                    keyTaken[k] = true; if (keysBy != null && seat < keysBy.length) keysBy[seat]++;
                    if (keysCollected() == KEY_PARTS) gateOpen = 1;
                }
                if (gateOpen == 1 && n == gateCell) { state[seat] = ST_ESCAPED; escapedCount++; }
            }
        }
        checkEnd();
        return true;
    }

    private int keysCollected() { int n = 0; for (boolean b : keyTaken) if (b) n++; return n; }

    private void catchAt(int c) {
        for (int i = 0; i < players; i++)
            if (role[i] == ROLE_RUNNER && state[i] == ST_ACTIVE && hidden[i] == 0 && cell[i] == c) state[i] = ST_CAUGHT;
    }

    private boolean decoy(int seat) {
        if (role[seat] != ROLE_RUNNER || decoys[seat] <= 0 || hidden[seat] == 1 || cd[seat] > 0) return false;
        decoys[seat]--; cd[seat] = 300;
        int c = cell[seat], prev = -1;
        for (int i = 0; i < 6; i++) {
            int[] opts = new int[4]; int n = 0;
            for (int d = 0; d < 4; d++) if (passable(c, d) && neighbor(c, d) != prev) opts[n++] = d;
            if (n == 0) break;
            int nc = neighbor(c, opts[nextInt(n)]);
            prints.add(new int[]{cx(nc), cy(nc), PRINT_TTL_MS, 1, i * 250});
            prev = c; c = nc;
        }
        return true;
    }

    private boolean search(int seat) {
        if (role[seat] != ROLE_HUNTER || cd[seat] > 0) return false;
        cd[seat] = 900;
        int c = cell[seat];
        for (int i = 0; i < players; i++)
            if (role[i] == ROLE_RUNNER && state[i] == ST_ACTIVE && hidden[i] == 1 && cell[i] == c) { state[i] = ST_CAUGHT; hidden[i] = 0; }
        checkEnd();
        return true;
    }

    // ---------- AI ----------
    @Override public void aiStep(int seat) {
        if (over || seat < 0 || seat >= players || human[seat] || state[seat] != ST_ACTIVE) return;
        if (role[seat] == ROLE_HUNTER) hunterAi(seat); else runnerAi(seat);
    }

    private int[] activeRunnerCells() {
        List<Integer> l = new ArrayList<>();
        for (int i = 0; i < players; i++) if (role[i] == ROLE_RUNNER && state[i] == ST_ACTIVE) l.add(i);
        int[] a = new int[l.size()]; for (int i = 0; i < a.length; i++) a[i] = l.get(i);
        return a;
    }

    /** First step direction toward target using BFS, or -1. */
    private int stepToward(int from, int to) {
        if (from == to) return -1;
        int[] dist = bfsDist(to);
        int bestD = -1, bestV = Integer.MAX_VALUE;
        for (int d = 0; d < 4; d++) {
            if (!passable(from, d)) continue;
            int v = dist[neighbor(from, d)];
            if (v >= 0 && v < bestV) { bestV = v; bestD = d; }
        }
        return bestD;
    }

    private void hunterAi(int seat) {
        if (timeMs < HUNTER_RELEASE_MS || cd[seat] > 0) return;
        int c = cell[seat];
        boolean black = isBlackout();
        if (aiLevel >= 1) {
            int want = (black && battery[seat] > 0) ? 1 : 0;
            if (flash[seat] != want) act(seat, TraceActions.FLASHLIGHT, want);
        }
        // 1: a visible runner
        List<Integer> vis = visibleRunners(seat);
        if (!vis.isEmpty()) {
            int best = -1, bd = Integer.MAX_VALUE;
            int[] dist = bfsDist(c);
            for (int r : vis) if (dist[cell[r]] >= 0 && dist[cell[r]] < bd) { bd = dist[cell[r]]; best = cell[r]; }
            if (best >= 0) { int d = stepToward(c, best); if (d >= 0) { act(seat, TraceActions.MOVE, d); return; } }
        }
        // 2: movement indicator -> check a close locker
        if (aiLevel >= 1 && nearbyMotion(seat)) {
            if (locker[c]) { act(seat, TraceActions.SEARCH, 0); return; }
            int[] dist = bfsDist(c);
            int best = -1;
            for (int k = 0; k < W * H; k++) if (locker[k] && dist[k] >= 0 && dist[k] <= 3 && (best < 0 || dist[k] < dist[best])) best = k;
            if (best >= 0) { int d = stepToward(c, best); if (d >= 0) { act(seat, TraceActions.MOVE, d); return; } }
        }
        // 3: footprints
        int target = -1;
        List<int[]> live = new ArrayList<>();
        for (int[] p : prints) if (p[4] <= 0) live.add(p);
        if (!live.isEmpty()) {
            if (aiLevel == 0) { int[] p = live.get(nextInt(live.size())); target = cellOf(p[0], p[1]); }
            else {
                int[] best = null;
                for (int[] p : live) if (best == null || p[2] > best[2]) best = p;
                target = cellOf(best[0], best[1]);
            }
        }
        // 4: sounds (level 2 prefers sounds over old prints; level 1 uses them when no prints)
        if (!sounds.isEmpty() && (target < 0 || aiLevel >= 2) && aiLevel >= 1) {
            int[] s = sounds.get(sounds.size() - 1);
            target = cellOf(s[0], s[1]);
        }
        if (target >= 0 && target != c) { int d = stepToward(c, target); if (d >= 0) { act(seat, TraceActions.MOVE, d); return; } }
        // 5: patrol
        if (goal[seat] < 0 || goal[seat] == c || bfsDist(c)[goal[seat]] < 0) goal[seat] = nextInt(W * H);
        int d = stepToward(c, goal[seat]);
        if (d >= 0) act(seat, TraceActions.MOVE, d);
        else { goal[seat] = nextInt(W * H); }
    }

    private void runnerAi(int seat) {
        if (cd[seat] > 0) return;
        int c = cell[seat];
        int[] mine = bfsDist(c);
        int hd = Integer.MAX_VALUE, hc = -1;
        for (int i = 0; i < players; i++)
            if (role[i] == ROLE_HUNTER && mine[cell[i]] >= 0 && mine[cell[i]] < hd) { hd = mine[cell[i]]; hc = cell[i]; }
        if (hidden[seat] == 1) {
            if (hd > (aiLevel == 0 ? 5 : 7)) act(seat, TraceActions.UNHIDE, 0);
            return;
        }
        int panic = aiLevel == 0 ? 6 : 3;          // path distance at which the runner reacts
        int sneak = aiLevel == 0 ? 0 : 7;          // band where it keeps walking quietly but avoids the hunter
        int[] hdist = hc >= 0 ? bfsDist(hc) : null;
        if (hc >= 0 && hd <= (aiLevel == 0 ? 6 : 5)) {
            if (locker[c] && !occupiedHidden(c) && act(seat, TraceActions.HIDE, 0)) return;
            int bestL = -1;
            for (int k = 0; k < W * H; k++)
                if (locker[k] && mine[k] >= 0 && mine[k] <= 3 && hdist[k] >= 2 && !occupiedHidden(k) && (bestL < 0 || mine[k] < mine[bestL])) bestL = k;
            if (bestL >= 0 && bestL != c) {
                int d = stepToward(c, bestL);
                if (d >= 0 && neighbor(c, d) != hc) { act(seat, TraceActions.SET_RUN, hd <= panic ? 1 : 0); if (act(seat, TraceActions.MOVE, d)) return; }
            }
            if (decoys[seat] > 0 && hd <= 5 && aiLevel >= 1 && (aiLevel == 2 || nextInt(3) == 0) && act(seat, TraceActions.DECOY, 0)) return;
        }
        if (hc >= 0 && hd <= panic) {
            int bestD = -1, bestV = -1;
            for (int d = 0; d < 4; d++) {
                if (!passable(c, d)) continue;
                int n = neighbor(c, d);
                if (n == hc) continue;
                int v = hdist[n] * 4 + nextInt(3);
                if (v > bestV) { bestV = v; bestD = d; }
            }
            if (bestD >= 0) { act(seat, TraceActions.SET_RUN, 1); act(seat, TraceActions.MOVE, bestD); }
            return;
        }
        // objective
        int target = gateOpen == 1 ? gateCell : -1;
        if (target < 0) {
            int bd = Integer.MAX_VALUE;
            for (int k = 0; k < KEY_PARTS; k++) if (!keyTaken[k] && mine[keyCell[k]] >= 0 && mine[keyCell[k]] < bd) { bd = mine[keyCell[k]]; target = keyCell[k]; }
        }
        if (target < 0) return;
        int d = stepToward(c, target);
        if (d < 0) return;
        if (hc >= 0 && hd <= sneak && hdist[neighbor(c, d)] < hd && hdist[neighbor(c, d)] <= 5) {
            // the objective leads toward the hunter: pick the best quiet side step away instead
            int bestD = -1, bestV = -1;
            for (int q = 0; q < 4; q++) {
                if (!passable(c, q)) continue;
                int n = neighbor(c, q);
                if (n == hc) continue;
                int v = hdist[n] * 4 + nextInt(3);
                if (v > bestV) { bestV = v; bestD = q; }
            }
            if (bestD >= 0) d = bestD;
        }
        boolean loud = hc >= 0 && aiLevel == 0 && hd <= 9;
        act(seat, TraceActions.SET_RUN, loud ? 1 : 0);
        act(seat, TraceActions.MOVE, d);
    }

    private boolean occupiedHidden(int k) {
        for (int i = 0; i < players; i++) if (state[i] == ST_ACTIVE && hidden[i] == 1 && cell[i] == k) return true;
        return false;
    }

    // ---------- views (UI getters) ----------
    public boolean isBlackout() { return timeMs >= blackoutStart && timeMs < blackoutEnd; }

    /** Runners (seat ids) this hunter currently sees: straight corridor line of sight, never hidden ones. */
    public List<Integer> visibleRunners(int seat) {
        List<Integer> out = new ArrayList<>();
        if (role[seat] != ROLE_HUNTER) return out;
        int range = (flash[seat] == 1 && battery[seat] > 0) ? 5 : (isBlackout() ? 1 : 2);
        int c = cell[seat];
        for (int i = 0; i < players; i++) {
            if (role[i] != ROLE_RUNNER || state[i] != ST_ACTIVE || hidden[i] == 1) continue;
            if (cell[i] == c) { out.add(i); continue; }
            for (int d = 0; d < 4; d++) {
                int cur = c;
                for (int s = 1; s <= range; s++) {
                    if (!seeThrough(cur, d)) break;
                    cur = neighbor(cur, d);
                    if (cur == cell[i]) { out.add(i); break; }
                }
            }
        }
        return out;
    }

    /** Vague "movement nearby" indicator: a hidden runner within 2 cells (no position given). */
    public boolean nearbyMotion(int seat) {
        if (role[seat] != ROLE_HUNTER) return false;
        for (int i = 0; i < players; i++)
            if (role[i] == ROLE_RUNNER && state[i] == ST_ACTIVE && hidden[i] == 1 && manhattan(cell[i], cell[seat]) <= 2) return true;
        return false;
    }

    public int players() { return players; }
    public int role(int seat) { return role[seat]; }
    public int status(int seat) { return state[seat]; }
    public boolean isHidden(int seat) { return hidden[seat] == 1; }
    public boolean isRunning(int seat) { return run[seat] == 1; }
    public int cellX(int seat) { return cx(cell[seat]); }
    public int cellY(int seat) { return cy(cell[seat]); }
    public double x(int seat) { return (cx(cell[seat]) + 0.5) / W; }
    public double y(int seat) { return (cy(cell[seat]) + 0.5) / H; }
    public int cooldownMs(int seat) { return cd[seat]; }
    public int decoyCharges(int seat) { return decoys[seat]; }
    public boolean flashlightOn(int seat) { return flash[seat] == 1; }
    public int batteryMs(int seat) { return battery[seat]; }
    public int timeMs() { return timeMs; }
    public int timeLeftMs() { return Math.max(0, TIME_LIMIT_MS - timeMs); }
    public int hunterReleaseLeftMs() { return Math.max(0, HUNTER_RELEASE_MS - timeMs); }
    public int keysCollected_() { return keysCollected(); }
    public boolean gateOpen() { return gateOpen == 1; }
    public boolean isLocker(int cx, int cy) { return locker[cellOf(cx, cy)]; }
    public double[] gate() { return new double[]{(cx(gateCell) + 0.5) / W, (cy(gateCell) + 0.5) / H}; }
    /** Remaining (not yet taken) key part cells {cx,cy}. Runner UI only; hide from the hunter UI. */
    public List<int[]> keyPartCells() {
        List<int[]> l = new ArrayList<>();
        for (int k = 0; k < KEY_PARTS; k++) if (!keyTaken[k]) l.add(new int[]{cx(keyCell[k]), cy(keyCell[k])});
        return l;
    }
    /** Wall query for drawing: edge state of cell (x,y) toward dir (0 up,1 right,2 down,3 left): 0 wall, 1 open, 2 closed door, 3 open door, 4 shifting open, 5 shifting blocked. */
    public int edgeState(int x, int y, int dir) { return edgeState(cellOf(x, y), dir); }
    /** Visible footprints as {cx, cy, ttlMs} (fakes are indistinguishable). */
    public List<int[]> footprints() {
        List<int[]> l = new ArrayList<>();
        for (int[] p : prints) if (p[4] <= 0) l.add(new int[]{p[0], p[1], p[2]});
        return l;
    }
    /** Heard sounds as {cx, cy, ttlMs}. */
    public List<int[]> soundsHeard() { List<int[]> l = new ArrayList<>(); for (int[] s : sounds) l.add(s.clone()); return l; }
    /** Debug/test only: how many live footprints are fake. */
    public int fakePrintCount() { int n = 0; for (int[] p : prints) if (p[3] == 1) n++; return n; }
    public int escapedCount() { return escapedCount; }

    // ---------- result ----------
    @Override public boolean isOver() { return over; }
    @Override public int[] outcome() {
        int[] o = new int[players];
        boolean runnersWin = escapedCount > 0;
        for (int i = 0; i < players; i++) o[i] = ((role[i] == ROLE_RUNNER) == runnersWin) ? 1 : 0;
        return o;
    }

    // ---------- save / restore ----------
    @Override public String save() {
        StringBuilder b = new StringBuilder("TRACE1");
        put(b, players); put(b, aiLevel); put(b, rng); put(b, timeMs); put(b, over ? 1 : 0); put(b, escapedCount);
        put(b, gateCell); put(b, gateOpen); put(b, blackoutStart); put(b, blackoutEnd);
        for (int e : edge) put(b, e);
        for (boolean l : locker) put(b, l ? 1 : 0);
        for (int k = 0; k < KEY_PARTS; k++) { put(b, keyCell[k]); put(b, keyTaken[k] ? 1 : 0); }
        put(b, shiftEdge.length);
        for (int i = 0; i < shiftEdge.length; i++) { put(b, shiftEdge[i]); put(b, shiftTimer[i]); }
        for (int i = 0; i < players; i++) {
            put(b, role[i]); put(b, cell[i]); put(b, cd[i]); put(b, run[i]); put(b, hidden[i]); put(b, state[i]);
            put(b, decoys[i]); put(b, flash[i]); put(b, battery[i]); put(b, goal[i]); put(b, human[i] ? 1 : 0);
        }
        put(b, prints.size());
        for (int[] p : prints) for (int v : p) put(b, v);
        put(b, sounds.size());
        for (int[] s : sounds) for (int v : s) put(b, v);
        return b.toString();
    }
    private static void put(StringBuilder b, long v) { b.append(',').append(v); }

    @Override public void restore(String s) {
        if (s == null || !s.startsWith("TRACE1")) throw new IllegalArgumentException("bad save");
        String[] t = s.substring(7).split(",");
        int[] pos = {0};
        players = (int) g(t, pos); aiLevel = (int) g(t, pos); rng = g(t, pos); timeMs = (int) g(t, pos); over = g(t, pos) == 1; escapedCount = (int) g(t, pos);
        gateCell = (int) g(t, pos); gateOpen = (int) g(t, pos); blackoutStart = (int) g(t, pos); blackoutEnd = (int) g(t, pos);
        edge = new int[W * H * 2]; for (int i = 0; i < edge.length; i++) edge[i] = (int) g(t, pos);
        locker = new boolean[W * H]; for (int i = 0; i < locker.length; i++) locker[i] = g(t, pos) == 1;
        keyCell = new int[KEY_PARTS]; keyTaken = new boolean[KEY_PARTS];
        for (int k = 0; k < KEY_PARTS; k++) { keyCell[k] = (int) g(t, pos); keyTaken[k] = g(t, pos) == 1; }
        int ns = (int) g(t, pos); shiftEdge = new int[ns]; shiftTimer = new int[ns];
        for (int i = 0; i < ns; i++) { shiftEdge[i] = (int) g(t, pos); shiftTimer[i] = (int) g(t, pos); }
        role = new int[players]; cell = new int[players]; cd = new int[players]; run = new int[players]; hidden = new int[players]; state = new int[players];
        decoys = new int[players]; flash = new int[players]; battery = new int[players]; goal = new int[players]; human = new boolean[players];
        for (int i = 0; i < players; i++) {
            role[i] = (int) g(t, pos); cell[i] = (int) g(t, pos); cd[i] = (int) g(t, pos); run[i] = (int) g(t, pos); hidden[i] = (int) g(t, pos); state[i] = (int) g(t, pos);
            decoys[i] = (int) g(t, pos); flash[i] = (int) g(t, pos); battery[i] = (int) g(t, pos); goal[i] = (int) g(t, pos); human[i] = g(t, pos) == 1;
        }
        prints.clear(); int np = (int) g(t, pos);
        for (int i = 0; i < np; i++) { int[] p = new int[5]; for (int j = 0; j < 5; j++) p[j] = (int) g(t, pos); prints.add(p); }
        sounds.clear(); int nz = (int) g(t, pos);
        for (int i = 0; i < nz; i++) { int[] p = new int[3]; for (int j = 0; j < 3; j++) p[j] = (int) g(t, pos); sounds.add(p); }
    }
    private static long g(String[] t, int[] pos) { return Long.parseLong(t[pos[0]++]); }

    // ---------- package-private test hooks ----------
    /** Runs the AI for a seat even if it is flagged human (used for AI-vs-AI simulations). */
    void testAiForce(int seat) { boolean h = human[seat]; human[seat] = false; aiStep(seat); human[seat] = h; }
    void testPlace(int seat, int c) { cell[seat] = c; cd[seat] = 0; }
    void testSetTime(int ms) { timeMs = ms; if (blackoutEnd <= ms) { blackoutStart = ms + 100000; blackoutEnd = blackoutStart + BLACKOUT_MS; } }
    void testForceBlackout(boolean on) { if (on) { blackoutStart = timeMs; blackoutEnd = timeMs + 100000; } else { blackoutStart = timeMs + 900000; blackoutEnd = blackoutStart + BLACKOUT_MS; } }
    int testCell(int seat) { return cell[seat]; }
    int testKeyCell(int k) { return keyCell[k]; }
    int testGateCell() { return gateCell; }
    int testLockerCell() { for (int i = 0; i < locker.length; i++) if (locker[i]) return i; return -1; }
    void testFreezeShift() { for (int i = 0; i < shiftTimer.length; i++) shiftTimer[i] = 99999999; }
    int[] testEdges() { return edge; }
    int[] testDist(int from) { return bfsDist(from); }
    void testClearDoors() { for (int i = 0; i < edge.length; i++) if (edge[i] == E_DOOR_CLOSED) edge[i] = E_OPEN; }
    int testClosedDoorDir(int c) { for (int d = 0; d < 4; d++) if (edgeState(c, d) == E_DOOR_CLOSED) return d; return -1; }
    int testOpenDir(int c) { for (int d = 0; d < 4; d++) if (edgeState(c, d) == E_OPEN) return d; return -1; }
}
