package com.aftermove.game.party.bombtag;

import com.aftermove.game.party.PartyEngine;

/**
 * BOMB TAG engine, 2..10 seats, pure Java, deterministic per seed (own savable PRNG), time only via tick().
 * Modes: LAST_MAN (exploded seat is out, last one standing wins), POINTS (exploded seat loses a point, fixed number
 * of rounds), TEAM (two teams, seats split by parity, exploded seat is out, a team with nobody left loses).
 * Call {@link #configure(int, int)} before start() to pick a mode; default is LAST_MAN.
 * Coordinates are normalized 0..1. Exact fuse time is hidden; the UI gets only {@link #tickIntervalMs()}.
 */
public final class BombTagEngine implements PartyEngine {
    public static final int MIN_PLAYERS = 2, MAX_PLAYERS = 10;
    public static final int MODE_LAST_MAN = 0, MODE_POINTS = 1, MODE_TEAM = 2;
    public static final int FUSE_MIN_MS = 5000, FUSE_MAX_MS = 15000;
    public static final int FAST_FUSE_FLOOR_MS = 2500;
    public static final int PASS_COOLDOWN_MS = 300, ROUND_PAUSE_MS = 1500;
    public static final int DEFAULT_ROUNDS = 5;
    public static final int TICK_SLOW_MS = 800, TICK_FAST_MS = 120;
    public static final int PHASE_IDLE = 0, PHASE_LIVE = 1, PHASE_PAUSE = 2, PHASE_OVER = 3;
    /** Hidden bomb kinds. NORMAL and FAKE look the same; FAST is visibly different. */
    public static final int BOMB_NORMAL = 0, BOMB_FAKE = 1, BOMB_FAST = 2;

    private int mode = MODE_LAST_MAN, rounds = DEFAULT_ROUNDS;
    private int n, phase = PHASE_IDLE, holder, dir = 1, lastFrom = -1;
    private boolean[] human = new boolean[0], alive = new boolean[0];
    private int[] score = new int[0], result = new int[0];
    private long rng;
    private int fuseMs, fuseTotalMs, bombType, cooldownMs, pauseMs;
    private boolean reversedThisHold;
    private int roundsPlayed, lastExploded = -1, lastBombType = -1, passes, fizzles;

    // ---- setup ----
    /** Choose mode and, for POINTS, number of rounds (1..99). Ignored values are clamped. Only valid before start(). */
    public void configure(int mode, int pointsRounds) {
        this.mode = (mode < 0 || mode > 2) ? MODE_LAST_MAN : mode;
        this.rounds = Math.max(1, Math.min(99, pointsRounds));
    }

    @Override public void start(int players, boolean[] humanSeats, long seed) {
        if (players < MIN_PLAYERS || players > MAX_PLAYERS) throw new IllegalArgumentException("players 2..10");
        n = players;
        human = new boolean[n];
        if (humanSeats == null) human[0] = true;
        else for (int i = 0; i < n && i < humanSeats.length; i++) human[i] = humanSeats[i];
        alive = new boolean[n];
        java.util.Arrays.fill(alive, true);
        score = new int[n];
        result = new int[n];
        rng = seed * 0x9E3779B97F4A7C15L + 0x1234567L;
        if (rng == 0) rng = 1;
        roundsPlayed = 0; lastExploded = -1; lastBombType = -1; passes = 0; fizzles = 0;
        startRound();
    }

    // ---- PRNG (xorshift64*, state is one long so it can be saved) ----
    private int nextInt(int bound) {
        rng ^= rng >>> 12; rng ^= rng << 25; rng ^= rng >>> 27;
        long v = (rng * 0x2545F4914F6CDD1DL) >>> 33;
        return (int) (v % bound);
    }

    private int drawFuse() { return FUSE_MIN_MS + nextInt(FUSE_MAX_MS - FUSE_MIN_MS + 1); }

    private void startRound() {
        int cnt = aliveCount();
        int k = nextInt(cnt), seat = -1;
        for (int i = 0; i < n; i++) if (alive[i] && k-- == 0) { seat = i; break; }
        holder = seat;
        int f = drawFuse();
        int roll = nextInt(100);
        bombType = roll < 70 ? BOMB_NORMAL : roll < 85 ? BOMB_FAKE : BOMB_FAST;
        if (bombType == BOMB_FAST) f = Math.max(FAST_FUSE_FLOOR_MS, f / 2);
        fuseMs = fuseTotalMs = f;
        dir = 1; lastFrom = -1; reversedThisHold = false;
        cooldownMs = PASS_COOLDOWN_MS; pauseMs = 0;
        phase = PHASE_LIVE;
    }

    private int aliveCount() { int c = 0; for (boolean a : alive) if (a) c++; return c; }
    private int teamAlive(int t) { int c = 0; for (int i = 0; i < n; i++) if (alive[i] && i % 2 == t) c++; return c; }
    public static int teamOf(int seat) { return seat % 2; }

    // ---- time ----
    @Override public void tick(int dtMs) {
        int dt = dtMs;
        while (dt > 0 && (phase == PHASE_LIVE || phase == PHASE_PAUSE)) {
            if (phase == PHASE_LIVE) {
                int step = Math.min(dt, fuseMs);
                fuseMs -= step; dt -= step;
                cooldownMs = Math.max(0, cooldownMs - step);
                if (fuseMs == 0) fuseEnds();
            } else {
                int step = Math.min(dt, pauseMs);
                pauseMs -= step; dt -= step;
                if (pauseMs == 0) startRound();
            }
        }
    }

    private void fuseEnds() {
        if (bombType == BOMB_FAKE) {           // fizzles, holder survives, fresh real fuse
            fizzles++;
            bombType = BOMB_NORMAL;
            fuseMs = fuseTotalMs = drawFuse();
            return;
        }
        lastExploded = holder;
        lastBombType = bombType;
        if (mode == MODE_POINTS) {
            score[holder]--;
            roundsPlayed++;
            if (roundsPlayed >= rounds) { finish(); return; }
        } else {
            alive[holder] = false;
            roundsPlayed++;
            if (mode == MODE_LAST_MAN ? aliveCount() <= 1 : (teamAlive(0) == 0 || teamAlive(1) == 0)) { finish(); return; }
        }
        phase = PHASE_PAUSE;
        pauseMs = ROUND_PAUSE_MS;
        fuseMs = 0;
    }

    private void finish() {
        phase = PHASE_OVER;
        fuseMs = 0;
        java.util.Arrays.fill(result, 0);
        if (mode == MODE_LAST_MAN) {
            for (int i = 0; i < n; i++) if (alive[i]) result[i] = 1;
        } else if (mode == MODE_TEAM) {
            int win = teamAlive(0) > 0 ? 0 : 1;
            for (int i = 0; i < n; i++) result[i] = teamOf(i) == win ? 1 : 0;
        } else {
            int best = Integer.MIN_VALUE, tied = 0;
            for (int s : score) best = Math.max(best, s);
            for (int s : score) if (s == best) tied++;
            for (int i = 0; i < n; i++) if (score[i] == best) result[i] = tied == n ? 2 : tied == 1 ? 1 : 2;
        }
    }

    // ---- actions ----
    @Override public boolean act(int seat, int action, int arg) {
        if (phase != PHASE_LIVE || seat != holder || seat < 0 || seat >= n || !alive[seat]) return false;
        switch (action) {
            case BombTagActions.PASS:
                if (arg < 0 || arg >= n || arg == seat || !alive[arg] || cooldownMs > 0) return false;
                doPass(arg); return true;
            case BombTagActions.PASS_NEXT: {
                if (cooldownMs > 0) return false;
                int t = nextAlive(seat, dir);
                if (t < 0) return false;
                doPass(t); return true;
            }
            case BombTagActions.REVERSE:
                if (reversedThisHold) return false;
                reversedThisHold = true; dir = -dir; return true;
            default: return false;
        }
    }

    private void doPass(int target) {
        lastFrom = holder; holder = target; passes++;
        cooldownMs = PASS_COOLDOWN_MS; reversedThisHold = false;
    }

    /** Next living seat after {@code from} stepping by d (+1/-1); -1 if none other than from. */
    private int nextAlive(int from, int d) {
        for (int k = 1; k < n; k++) {
            int s = ((from + d * k) % n + n) % n;
            if (alive[s]) return s;
        }
        return -1;
    }

    @Override public void aiStep(int seat) {
        if (phase != PHASE_LIVE || seat < 0 || seat >= n || human[seat] || !alive[seat] || seat != holder || cooldownMs > 0) return;
        int style = seat % 3;
        if (style == 2 && !reversedThisHold && nextInt(5) == 0) act(seat, BombTagActions.REVERSE, 0);
        int target = -1;
        if (mode == MODE_TEAM) {
            // always hand it to an opponent
            if (style == 1) {
                for (int k = 1; k < n && target < 0; k++) {
                    int s = ((seat + dir * k) % n + n) % n;
                    if (alive[s] && teamOf(s) != teamOf(seat)) target = s;
                }
            } else {
                target = randomAlive(seat, true, false);
            }
        } else if (style == 1) {
            target = nextAlive(seat, dir);
        } else {
            target = randomAlive(seat, false, true);
        }
        if (target < 0) target = nextAlive(seat, dir);
        if (target >= 0) act(seat, BombTagActions.PASS, target);
    }

    private int randomAlive(int self, boolean opponentOnly, boolean avoidLastFrom) {
        int[] c = new int[n]; int m = 0;
        for (int i = 0; i < n; i++) {
            if (i == self || !alive[i]) continue;
            if (opponentOnly && teamOf(i) == teamOf(self)) continue;
            c[m++] = i;
        }
        if (avoidLastFrom && m > 1) {
            int w = 0;
            for (int i = 0; i < m; i++) if (c[i] != lastFrom) c[w++] = c[i];
            m = w;
        }
        return m == 0 ? -1 : c[nextInt(m)];
    }

    @Override public boolean isOver() { return phase == PHASE_OVER; }
    /** 1 win, 0 loss, 2 draw (POINTS mode ties). Valid when isOver(). */
    @Override public int[] outcome() { return result.clone(); }

    // ---- state for the UI ----
    public int players() { return n; }
    public int mode() { return mode; }
    public int phase() { return phase; }
    public int holder() { return phase == PHASE_LIVE ? holder : -1; }
    public boolean isAlive(int seat) { return seat >= 0 && seat < n && alive[seat]; }
    public boolean isHuman(int seat) { return seat >= 0 && seat < n && human[seat]; }
    public int score(int seat) { return score[seat]; }
    public int direction() { return dir; }
    public int roundsPlayed() { return roundsPlayed; }
    public int roundsTotal() { return rounds; }
    public int passCount() { return passes; }
    public int fizzleCount() { return fizzles; }
    /** Seat that just got the bomb passed from, -1 at round start. */
    public int lastFrom() { return lastFrom; }
    /** Seat whose bomb exploded most recently, -1 none. */
    public int lastExploded() { return lastExploded; }
    /** BOMB_NORMAL or BOMB_FAST kind that last exploded, -1 none. */
    public int lastBombType() { return lastBombType; }
    /** The only visible bomb kind hint: true for the FAST (red) shape. Fake bombs look like normal ones. */
    public boolean bombLooksFast() { return bombType == BOMB_FAST; }
    public boolean canPass() { return phase == PHASE_LIVE && cooldownMs == 0; }
    public boolean canReverse() { return phase == PHASE_LIVE && !reversedThisHold; }
    /** Milliseconds between tick sounds: slow when the fuse is long, fast near the end. 0 when no live bomb. */
    public int tickIntervalMs() {
        if (phase != PHASE_LIVE || fuseTotalMs <= 0) return 0;
        return TICK_FAST_MS + (int) ((long) (TICK_SLOW_MS - TICK_FAST_MS) * fuseMs / fuseTotalMs);
    }
    /** Seat position on an ellipse, normalized 0..1; seat 0 at the bottom, clockwise on screen. */
    public float seatX(int seat) { return (float) (0.5 - 0.40 * Math.sin(2 * Math.PI * seat / n)); }
    public float seatY(int seat) { return (float) (0.5 + 0.38 * Math.cos(2 * Math.PI * seat / n)); }
    public float bombX() { return holder >= 0 ? seatX(holder) : 0.5f; }
    public float bombY() { return holder >= 0 ? seatY(holder) : 0.5f; }

    // package-private hooks for tests only
    int fuseRemainingMs() { return fuseMs; }
    int fuseTotalMs() { return fuseTotalMs; }
    int bombKind() { return bombType; }
    void forceBomb(int kind, int fuse) { bombType = kind; fuseMs = fuseTotalMs = fuse; }
    void forceHolder(int seat) { holder = seat; }

    // ---- save / restore ----
    private static String ints(int[] a) { StringBuilder b = new StringBuilder(); for (int i = 0; i < a.length; i++) { if (i > 0) b.append(','); b.append(a[i]); } return b.toString(); }
    private static String bools(boolean[] a) { StringBuilder b = new StringBuilder(); for (boolean x : a) b.append(x ? '1' : '0'); return b.toString(); }

    @Override public String save() {
        return "BT1;" + mode + ";" + rounds + ";" + n + ";" + phase + ";" + holder + ";" + dir + ";" + lastFrom + ";"
            + bools(human) + ";" + bools(alive) + ";" + ints(score) + ";" + ints(result) + ";" + rng + ";"
            + fuseMs + ";" + fuseTotalMs + ";" + bombType + ";" + cooldownMs + ";" + pauseMs + ";"
            + (reversedThisHold ? 1 : 0) + ";" + roundsPlayed + ";" + lastExploded + ";" + lastBombType + ";" + passes + ";" + fizzles;
    }

    @Override public void restore(String s) {
        String[] p = s.split(";", -1);
        if (p.length != 24 || !p[0].equals("BT1")) throw new IllegalArgumentException("bad save");
        int i = 1;
        mode = Integer.parseInt(p[i++]); rounds = Integer.parseInt(p[i++]); n = Integer.parseInt(p[i++]);
        phase = Integer.parseInt(p[i++]); holder = Integer.parseInt(p[i++]); dir = Integer.parseInt(p[i++]);
        lastFrom = Integer.parseInt(p[i++]);
        human = parseBools(p[i++]); alive = parseBools(p[i++]); score = parseInts(p[i++]); result = parseInts(p[i++]);
        rng = Long.parseLong(p[i++]);
        fuseMs = Integer.parseInt(p[i++]); fuseTotalMs = Integer.parseInt(p[i++]); bombType = Integer.parseInt(p[i++]);
        cooldownMs = Integer.parseInt(p[i++]); pauseMs = Integer.parseInt(p[i++]);
        reversedThisHold = p[i++].equals("1");
        roundsPlayed = Integer.parseInt(p[i++]); lastExploded = Integer.parseInt(p[i++]); lastBombType = Integer.parseInt(p[i++]);
        passes = Integer.parseInt(p[i++]); fizzles = Integer.parseInt(p[i++]);
    }
    private static boolean[] parseBools(String s) { boolean[] a = new boolean[s.length()]; for (int i = 0; i < a.length; i++) a[i] = s.charAt(i) == '1'; return a; }
    private static int[] parseInts(String s) { if (s.isEmpty()) return new int[0]; String[] t = s.split(","); int[] a = new int[t.length]; for (int i = 0; i < a.length; i++) a[i] = Integer.parseInt(t[i]); return a; }
}
