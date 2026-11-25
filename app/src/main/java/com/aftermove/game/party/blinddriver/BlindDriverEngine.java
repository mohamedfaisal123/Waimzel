package com.aftermove.game.party.blinddriver;

import com.aftermove.game.party.PartyEngine;

/**
 * BLIND DRIVER engine, 2..4 seats, co-op, pure Java, deterministic per seed, time only via tick().
 * One seat is the Driver (steers a car on a 7x5 street grid, sees only the road next to the car), the other seats are
 * Navigators (see the whole map and send direction hints). Deliver the package to the destination before time runs out.
 * Roads can be closed or one-way, barriers appear suddenly (and vanish later), a hard crash at fast speed drops the
 * package on a neighbouring junction, and twists reverse the driver's controls or hide a quarter of the map from navigators.
 * Everyone wins together (outcome all 1) or loses together (all 0). Directions: 0 up, 1 right, 2 down, 3 left.
 * Solo play: seat 0 is the human Driver and seat 1 is a computer Navigator whose hints are right most of the time, not always.
 */
public final class BlindDriverEngine implements PartyEngine {
    public static final int COLS = 7, ROWS = 5, NODES = COLS * ROWS;
    public static final int H_EDGES = ROWS * (COLS - 1), V_EDGES = (ROWS - 1) * COLS, EDGES = H_EDGES + V_EDGES;
    public static final int STEP_MS = 50;
    public static final int LEN = 36000;                       // edge length in units
    public static final int[] UNITS_PER_MS = {20, 30, 50};     // slow 1800 ms, normal 1200 ms, fast about 750 ms per street (rounded up to 50 ms steps)
    public static final int CRASH_STALL_SLOW_MS = 500, CRASH_STALL_MS = 1500;
    public static final int BARRIER_MIN_MS = 6000, BARRIER_MAX_MS = 10000, MAX_BARRIERS = 2;
    public static final int TWIST_MS = 5000;
    public static final int NAV_ERROR_PCT = 20, NAV_ERROR_FOG_PCT = 50;
    public static final int PHASE_IDLE = 0, PHASE_LIVE = 1, PHASE_OVER = 2;
    public static final int TWIST_NONE = 0, TWIST_REVERSE = 1, TWIST_FOG = 2;
    /** Edge states. */
    public static final int E_OPEN = 0, E_CLOSED = 1, E_ONEWAY_INC = 2, E_ONEWAY_DEC = 3;  // INC = toward right/down
    private static final int[] DC = {0, 1, 0, -1}, DR = {-1, 0, 1, 0};

    private int n, driver, phase = PHASE_IDLE;
    private boolean[] human = new boolean[0];
    private long rng;
    private int acc;
    private final int[] edge = new int[EDGES];
    private int startNode, destNode, node, to, heading = -1, desired = -1, prog, speed = 1, stall;
    private boolean onEdge, braking, inCar = true;
    private int pkgNode = -1, timeLeft, timeLimit;
    private final int[] barrierId = {-1, -1}, barrierMs = {0, 0};
    private int nextBarrier, twistType, twistMs, twistQuad, nextTwist;
    private int hint = -1;
    private long lastHintKey = -1;
    private int visits, crashes, drops, resultVal;

    /** Optional, before start(): which seat drives (default 0). Navigator is the next seat. */
    private int configuredDriver;
    public void configure(int driverSeat) { configuredDriver = Math.max(0, driverSeat); }

    // ---------- PRNG ----------
    private int nextInt(int bound) {
        rng ^= rng >>> 12; rng ^= rng << 25; rng ^= rng >>> 27;
        return (int) (((rng * 0x2545F4914F6CDD1DL) >>> 33) % bound);
    }

    // ---------- geometry ----------
    public static int col(int node) { return node % COLS; }
    public static int row(int node) { return node / COLS; }
    public static float nodeX(int node) { return 0.08f + 0.84f * col(node) / (COLS - 1); }
    public static float nodeY(int node) { return 0.12f + 0.76f * row(node) / (ROWS - 1); }
    /** Neighbour node in direction d, or -1 outside the map. */
    public static int neighbor(int node, int d) {
        int c = col(node) + DC[d], r = row(node) + DR[d];
        return (c < 0 || c >= COLS || r < 0 || r >= ROWS) ? -1 : r * COLS + c;
    }
    /** Edge id of the street leaving node in direction d, or -1 at the map border. */
    public static int edgeId(int node, int d) {
        int c = col(node), r = row(node);
        switch (d) {
            case 1: return c < COLS - 1 ? r * (COLS - 1) + c : -1;
            case 3: return c > 0 ? r * (COLS - 1) + c - 1 : -1;
            case 2: return r < ROWS - 1 ? H_EDGES + r * COLS + c : -1;
            default: return r > 0 ? H_EDGES + (r - 1) * COLS + c : -1;
        }
    }
    /** The two end nodes of an edge: {from (left/up), to (right/down)}. */
    public static int[] edgeEnds(int id) {
        if (id < H_EDGES) { int r = id / (COLS - 1), c = id % (COLS - 1); return new int[]{r * COLS + c, r * COLS + c + 1}; }
        int k = id - H_EDGES, r = k / COLS, c = k % COLS;
        return new int[]{r * COLS + c, (r + 1) * COLS + c};
    }

    /** Is driving from node in direction d allowed by the fixed map (closed and one-way roads, border), ignoring barriers? */
    public boolean staticAllowed(int nd, int d) {
        int id = edgeId(nd, d);
        if (id < 0) return false;
        switch (edge[id]) {
            case E_CLOSED: return false;
            case E_ONEWAY_INC: return d == 1 || d == 2;
            case E_ONEWAY_DEC: return d == 3 || d == 0;
            default: return true;
        }
    }
    private boolean barrierOn(int id) { return id >= 0 && (barrierId[0] == id || barrierId[1] == id); }
    /** Is driving from node in direction d possible right now (map plus barriers)? */
    public boolean moveAllowed(int nd, int d) { return staticAllowed(nd, d) && !barrierOn(edgeId(nd, d)); }
    public int edgeState(int nd, int d) { int id = edgeId(nd, d); return id < 0 ? E_CLOSED : edge[id]; }

    private boolean stronglyConnected() {
        for (int rev = 0; rev < 2; rev++) {
            boolean[] seen = new boolean[NODES];
            int[] q = new int[NODES]; int h = 0, t = 0;
            q[t++] = 0; seen[0] = true;
            while (h < t) {
                int u = q[h++];
                for (int d = 0; d < 4; d++) {
                    int v = neighbor(u, d);
                    if (v < 0) continue;
                    boolean ok = rev == 0 ? staticAllowed(u, d) : staticAllowed(v, (d + 2) % 4);
                    if (ok && !seen[v]) { seen[v] = true; q[t++] = v; }
                }
            }
            if (t != NODES) return false;
        }
        return true;
    }

    /** Shortest static distance in streets from a to b, -1 if none. */
    public int distance(int a, int b) { return bfs(a, b, false)[0]; }

    /** BFS result {distance, first direction}. useBarriers: also respect current barriers. */
    private int[] bfs(int a, int b, boolean useBarriers) {
        if (a == b) return new int[]{0, -1};
        int[] dist = new int[NODES], first = new int[NODES], q = new int[NODES];
        java.util.Arrays.fill(dist, -1);
        int h = 0, t = 0;
        q[t++] = a; dist[a] = 0; first[a] = -1;
        while (h < t) {
            int u = q[h++];
            for (int d = 0; d < 4; d++) {
                int v = neighbor(u, d);
                if (v < 0 || dist[v] >= 0) continue;
                if (!(useBarriers ? moveAllowed(u, d) : staticAllowed(u, d))) continue;
                dist[v] = dist[u] + 1; first[v] = u == a ? d : first[u]; q[t++] = v;
                if (v == b) return new int[]{dist[v], first[v]};
            }
        }
        return new int[]{-1, -1};
    }

    // ---------- start ----------
    @Override public void start(int players, boolean[] humanSeats, long seed) {
        if (players < 2 || players > 4) throw new IllegalArgumentException("players 2..4");
        n = players;
        driver = configuredDriver % n;
        human = new boolean[n];
        if (humanSeats == null) human[driver] = true;
        else for (int i = 0; i < n && i < humanSeats.length; i++) human[i] = humanSeats[i];
        rng = seed * 0x9E3779B97F4A7C15L + 0x7654321L;
        if (rng == 0) rng = 1;
        boolean ok = false;
        for (int attempt = 0; attempt < 60 && !ok; attempt++) {
            for (int i = 0; i < EDGES; i++) {
                int roll = nextInt(100);
                edge[i] = roll < 16 ? E_CLOSED : roll < 34 ? (nextInt(2) == 0 ? E_ONEWAY_INC : E_ONEWAY_DEC) : E_OPEN;
            }
            ok = stronglyConnected();
        }
        if (!ok) java.util.Arrays.fill(edge, E_OPEN);
        startNode = nextInt(NODES);
        int best = -1, bestD = -1;
        int cands = 0;
        for (int v = 0; v < NODES; v++) { int d = distance(startNode, v); if (d >= 6) cands++; if (d > bestD) { bestD = d; best = v; } }
        if (cands > 0) {
            int k = nextInt(cands);
            for (int v = 0; v < NODES; v++) if (distance(startNode, v) >= 6 && k-- == 0) { destNode = v; break; }
        } else destNode = best;
        timeLimit = timeLeft = distance(startNode, destNode) * 2400 + 10000;
        node = startNode; onEdge = false; to = -1; heading = -1; desired = -1; braking = false; prog = 0; speed = 1; stall = 0;
        inCar = true; pkgNode = -1;
        barrierId[0] = barrierId[1] = -1; barrierMs[0] = barrierMs[1] = 0;
        nextBarrier = 4000 + nextInt(4001);
        twistType = TWIST_NONE; twistMs = 0; twistQuad = 0; nextTwist = 10000 + nextInt(6001);
        hint = -1; lastHintKey = -1; visits = 0; crashes = 0; drops = 0; resultVal = 0; acc = 0;
        phase = PHASE_LIVE;
    }

    // ---------- time ----------
    @Override public void tick(int dtMs) {
        if (dtMs <= 0) return;
        acc += dtMs;
        while (acc >= STEP_MS && phase == PHASE_LIVE) { acc -= STEP_MS; step(); }
        if (phase == PHASE_OVER) acc = 0;
    }

    private void step() {
        timeLeft -= STEP_MS;
        updateEvents();
        if (stall > 0) stall = Math.max(0, stall - STEP_MS);
        else if (onEdge) {
            prog += UNITS_PER_MS[speed] * STEP_MS;
            if (prog >= LEN) arrive();
        } else decide();
        if (phase == PHASE_LIVE && timeLeft <= 0) { timeLeft = 0; phase = PHASE_OVER; resultVal = 0; }
    }

    private void updateEvents() {
        for (int i = 0; i < 2; i++) if (barrierId[i] >= 0) { barrierMs[i] -= STEP_MS; if (barrierMs[i] <= 0) { barrierId[i] = -1; barrierMs[i] = 0; } }
        if (barrierCount() < MAX_BARRIERS) {
            nextBarrier -= STEP_MS;
            if (nextBarrier <= 0) { spawnBarrier(); nextBarrier = 4000 + nextInt(4001); }
        }
        if (twistType != TWIST_NONE) {
            twistMs -= STEP_MS;
            if (twistMs <= 0) { twistType = TWIST_NONE; twistMs = 0; nextTwist = 10000 + nextInt(6001); }
        } else {
            nextTwist -= STEP_MS;
            if (nextTwist <= 0) { twistType = nextInt(2) == 0 ? TWIST_REVERSE : TWIST_FOG; twistMs = TWIST_MS; twistQuad = nextInt(4); }
        }
    }

    private void spawnBarrier() {
        int cur = onEdge ? edgeId(node, heading) : -1;
        int[] c = new int[EDGES]; int m = 0;
        for (int id = 0; id < EDGES; id++) if (edge[id] != E_CLOSED && id != cur && !barrierOn(id)) c[m++] = id;
        if (m == 0) return;
        int id = c[nextInt(m)];
        int slot = barrierId[0] < 0 ? 0 : 1;
        barrierId[slot] = id; barrierMs[slot] = BARRIER_MIN_MS + nextInt(BARRIER_MAX_MS - BARRIER_MIN_MS + 1);
    }

    private void arrive() {
        node = to; onEdge = false; to = -1; prog = 0; visits++;
        if (!inCar && node == pkgNode) { inCar = true; pkgNode = -1; }
        if (inCar && node == destNode) { phase = PHASE_OVER; resultVal = 1; heading = -1; return; }
        decide();
        hint = -1;
    }

    private void decide() {
        int d;
        if (desired >= 0) { d = desired; desired = -1; braking = false; }
        else if (braking) { braking = false; heading = -1; return; }
        else if (heading < 0) return;
        else d = heading;
        if (moveAllowed(node, d)) { heading = d; onEdge = true; to = neighbor(node, d); prog = 0; }
        else crash();
    }

    private void crash() {
        crashes++;
        heading = -1;
        stall = speed == 0 ? CRASH_STALL_SLOW_MS : CRASH_STALL_MS;
        if (speed == 2 && inCar) {
            int[] c = new int[4]; int m = 0;
            for (int d = 0; d < 4; d++) if (staticAllowed(node, d)) c[m++] = d;
            if (m > 0) { pkgNode = neighbor(node, c[nextInt(m)]); inCar = false; drops++; }
        }
    }

    private int barrierCount() { return (barrierId[0] >= 0 ? 1 : 0) + (barrierId[1] >= 0 ? 1 : 0); }

    // ---------- actions ----------
    @Override public boolean act(int seat, int action, int arg) {
        if (phase != PHASE_LIVE || seat < 0 || seat >= n) return false;
        boolean isDriver = seat == driver;
        switch (action) {
            case BlindDriverActions.TURN:
                if (!isDriver || arg < 0 || arg > 3) return false;
                desired = twistType == TWIST_REVERSE ? (arg + 2) % 4 : arg; braking = false; return true;
            case BlindDriverActions.SPEED:
                if (!isDriver || arg < 0 || arg > 2) return false;
                speed = arg; return true;
            case BlindDriverActions.STOP:
                if (!isDriver) return false;
                desired = -1; braking = true; return true;
            case BlindDriverActions.HINT:
                if (isDriver || arg < -1 || arg > 3) return false;
                hint = arg; return true;
            default: return false;
        }
    }

    // ---------- computer seats ----------
    @Override public void aiStep(int seat) {
        if (phase != PHASE_LIVE || seat < 0 || seat >= n || human[seat]) return;
        if (seat == driver) aiDrive(seat); else if (seat == navigatorSeat()) aiNavigate(seat);
    }

    private int upcoming() { return onEdge ? to : node; }

    private void aiNavigate(int seat) {
        int u = upcoming();
        long key = ((long) visits * 64 + crashes) * 64 + u;
        if (key == lastHintKey) return;
        lastHintKey = key;
        int target = inCar ? destNode : pkgNode;
        int[] r = bfs(u, target, true);
        if (r[0] < 0) r = bfs(u, target, false);
        int err = fogHides(u) ? NAV_ERROR_FOG_PCT : NAV_ERROR_PCT;
        hint = nextInt(100) < err ? nextInt(4) : r[1];
    }

    private void aiDrive(int seat) {
        if (speed != 1) act(seat, BlindDriverActions.SPEED, 1);
        int u = upcoming();
        int d = -1;
        if (hint >= 0 && moveAllowed(u, hint)) d = hint;
        else {
            int back = heading >= 0 ? (heading + 2) % 4 : -1;
            int[] c = new int[4]; int m = 0;
            for (int k = 0; k < 4; k++) if (moveAllowed(u, k) && k != back) c[m++] = k;
            if (m == 0) for (int k = 0; k < 4; k++) if (moveAllowed(u, k)) c[m++] = k;
            if (m > 0) d = c[nextInt(m)];
        }
        if (d < 0) { act(seat, BlindDriverActions.STOP, 0); return; }
        act(seat, BlindDriverActions.TURN, twistType == TWIST_REVERSE ? (d + 2) % 4 : d);
    }

    @Override public boolean isOver() { return phase == PHASE_OVER; }
    @Override public int[] outcome() { int[] o = new int[n]; if (phase == PHASE_OVER) java.util.Arrays.fill(o, resultVal); return o; }

    // ---------- state for the UI ----------
    public int players() { return n; }
    public int phase() { return phase; }
    public int driverSeat() { return driver; }
    public int navigatorSeat() { return (driver + 1) % n; }
    /** 0 = driver, 1 = navigator. */
    public int role(int seat) { return seat == driver ? 0 : 1; }
    public boolean isHuman(int seat) { return seat >= 0 && seat < n && human[seat]; }
    public int startNode() { return startNode; }
    public int destNode() { return destNode; }
    public int carNode() { return node; }
    public boolean carOnEdge() { return onEdge; }
    public int carTo() { return onEdge ? to : -1; }
    public int carHeading() { return heading; }
    public int carSpeed() { return speed; }
    public boolean carStalled() { return stall > 0; }
    public float carX() { return onEdge ? nodeX(node) + (nodeX(to) - nodeX(node)) * prog / LEN : nodeX(node); }
    public float carY() { return onEdge ? nodeY(node) + (nodeY(to) - nodeY(node)) * prog / LEN : nodeY(node); }
    public boolean packageInCar() { return inCar; }
    /** Junction where the dropped package lies, -1 while it is in the car. */
    public int packageNode() { return pkgNode; }
    public int timeLeftMs() { return timeLeft; }
    public int timeLimitMs() { return timeLimit; }
    public int barrierEdgeId(int i) { return barrierId[i]; }
    public int barrierTimeLeftMs(int i) { return barrierMs[i]; }
    public boolean reversedControls() { return twistType == TWIST_REVERSE; }
    public boolean fogActive() { return twistType == TWIST_FOG; }
    /** Quadrant hidden from navigators: 0 top-left, 1 top-right, 2 bottom-left, 3 bottom-right. */
    public int fogQuadrant() { return twistType == TWIST_FOG ? twistQuad : -1; }
    public int twistTimeLeftMs() { return twistType == TWIST_NONE ? 0 : twistMs; }
    public boolean fogHides(int nd) {
        if (twistType != TWIST_FOG) return false;
        int qx = nodeX(nd) < 0.5f ? 0 : 1, qy = nodeY(nd) < 0.5f ? 0 : 1;
        return qy * 2 + qx == twistQuad;
    }
    /** Navigators can see a junction unless fog hides it. */
    public boolean navigatorSees(int nd) { return !fogHides(nd); }
    /** The driver sees only the car's junction (or the junction it is heading to) and the streets around it. */
    public boolean driverSees(int nd) { return nd == node || (onEdge && nd == to); }
    public int hint() { return hint; }
    public int crashCount() { return crashes; }
    public int dropCount() { return drops; }
    public int visitCount() { return visits; }

    // package-private hooks for tests
    void forceBarrier(int id, int ms) { barrierId[0] = id; barrierMs[0] = ms; }
    void forceTwist(int type, int ms, int quad) { twistType = type; twistMs = ms; twistQuad = quad; }
    void forceTimeLeft(int ms) { timeLeft = ms; }
    void setEdge(int id, int state) { edge[id] = state; }
    void placeCar(int nd) { node = nd; onEdge = false; to = -1; heading = -1; desired = -1; braking = false; stall = 0; }
    void suppressEvents() { nextBarrier = 1 << 28; nextTwist = 1 << 28; }

    // ---------- save / restore ----------
    private static String ints(int[] a) { StringBuilder b = new StringBuilder(); for (int i = 0; i < a.length; i++) { if (i > 0) b.append(','); b.append(a[i]); } return b.toString(); }
    private static int[] parseInts(String s) { if (s.isEmpty()) return new int[0]; String[] t = s.split(","); int[] a = new int[t.length]; for (int i = 0; i < a.length; i++) a[i] = Integer.parseInt(t[i]); return a; }

    @Override public String save() {
        StringBuilder h = new StringBuilder(); for (boolean b : human) h.append(b ? '1' : '0');
        Object[] f = {"BD1", n, driver, phase, h, rng, acc, ints(edge), startNode, destNode, node, onEdge ? 1 : 0, to, heading, desired,
            braking ? 1 : 0, prog, speed, stall, inCar ? 1 : 0, pkgNode, timeLeft, timeLimit, ints(barrierId), ints(barrierMs),
            nextBarrier, twistType, twistMs, twistQuad, nextTwist, hint, lastHintKey, visits, crashes, drops, resultVal};
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < f.length; i++) { if (i > 0) b.append(';'); b.append(f[i]); }
        return b.toString();
    }

    @Override public void restore(String s) {
        String[] p = s.split(";", -1);
        if (p.length != 36 || !p[0].equals("BD1")) throw new IllegalArgumentException("bad save");
        int i = 1;
        n = Integer.parseInt(p[i++]); driver = Integer.parseInt(p[i++]); phase = Integer.parseInt(p[i++]);
        String hs = p[i++]; human = new boolean[hs.length()]; for (int k = 0; k < human.length; k++) human[k] = hs.charAt(k) == '1';
        rng = Long.parseLong(p[i++]); acc = Integer.parseInt(p[i++]);
        int[] e = parseInts(p[i++]); if (e.length != EDGES) throw new IllegalArgumentException("bad save"); System.arraycopy(e, 0, edge, 0, EDGES);
        startNode = Integer.parseInt(p[i++]); destNode = Integer.parseInt(p[i++]); node = Integer.parseInt(p[i++]);
        onEdge = p[i++].equals("1"); to = Integer.parseInt(p[i++]); heading = Integer.parseInt(p[i++]); desired = Integer.parseInt(p[i++]);
        braking = p[i++].equals("1"); prog = Integer.parseInt(p[i++]); speed = Integer.parseInt(p[i++]); stall = Integer.parseInt(p[i++]);
        inCar = p[i++].equals("1"); pkgNode = Integer.parseInt(p[i++]); timeLeft = Integer.parseInt(p[i++]); timeLimit = Integer.parseInt(p[i++]);
        int[] b1 = parseInts(p[i++]), b2 = parseInts(p[i++]);
        barrierId[0] = b1[0]; barrierId[1] = b1[1]; barrierMs[0] = b2[0]; barrierMs[1] = b2[1];
        nextBarrier = Integer.parseInt(p[i++]); twistType = Integer.parseInt(p[i++]); twistMs = Integer.parseInt(p[i++]);
        twistQuad = Integer.parseInt(p[i++]); nextTwist = Integer.parseInt(p[i++]); hint = Integer.parseInt(p[i++]);
        lastHintKey = Long.parseLong(p[i++]); visits = Integer.parseInt(p[i++]); crashes = Integer.parseInt(p[i++]);
        drops = Integer.parseInt(p[i++]); resultVal = Integer.parseInt(p[i++]);
    }
}
