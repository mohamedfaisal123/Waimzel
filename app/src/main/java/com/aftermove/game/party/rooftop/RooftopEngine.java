package com.aftermove.game.party.rooftop;

import com.aftermove.game.party.PartyEngine;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/**
 * ROOFTOP RUMBLE rules engine: top-down arena, mystery bag, funny weapons. 2..6 seats.
 * Integer maths only (positions in milli-tiles, 1 tile = 1000), deterministic from the seed, own saveable RNG,
 * time only through tick(dtMs). Pure Java 8. Normalized UI coordinates: x(seat) = px / (W*1000).
 */
public final class RooftopEngine implements PartyEngine {
    public static final int W = 20, H = 12, TILE = 1000;
    public static final int MIN_PLAYERS = 2, MAX_PLAYERS = 6, STAGES = 3;
    public static final int MODE_FFA = 0, MODE_2V2 = 1, MODE_TEAM = 2;
    public static final int WIN_POINTS = 3, HOLD_MS = 15000, TIME_CAP_MS = 300000, LIVES = 3;
    public static final int T_FLOOR = 0, T_VOID = 1, T_WALL = 2, T_CRATE = 3, T_TANK = 4;
    public static final int ST_ALIVE = 0, ST_FALLEN = 1, ST_OUT = 2;
    static final int RADIUS = 350, STEP_MS = 50;
    static final int SPEED = 4500, ACCEL = 1500, ACCEL_SLIP = 120;
    static final int[] DX = {0, 0, 707, 1000, 707, 0, -707, -1000, -707};
    static final int[] DY = {0, -1000, -707, 0, 707, 1000, 707, 0, -707};

    private int players, mode, stage;
    private boolean lastStanding;
    private long rng;
    private int timeMs;
    private boolean over;
    private int[] tile = new int[W * H], hp = new int[W * H];
    private boolean[] deliv = new boolean[W * H];
    private int[] spots;                  // item spot tiles
    private int[] spotItem, spotTimer;
    private int[] spawnTile = new int[6];
    private int bagTile;
    // bag
    private int bagX, bagY, bagCarrier = -1, bagRespawn, bagLockSeat = -1, bagLockMs, carryMs;
    // players
    private int[] px, py, vx, vy, kx, ky, face, intent, weapon, charges, actCd, st, respawn, lives, slow, blur, shield, safeX, safeY, slipOut, team, falls;
    private boolean[] human;
    private int[] score = new int[6];
    private final List<int[]> proj = new ArrayList<>();   // type, owner, x, y, vx, vy, phase, travelled, hitMask
    private final List<int[]> zones = new ArrayList<>();  // x, y, ttl
    private final List<String> events = new ArrayList<>();

    @Override public void start(int players, boolean[] human, long seed) { startMode(players, human, seed, MODE_FFA, (int) Math.floorMod(seed, (long) STAGES), false); }

    public void startMode(int players, boolean[] human, long seed, int mode, int stage, boolean lastStanding) {
        if (players < MIN_PLAYERS || players > MAX_PLAYERS) throw new IllegalArgumentException("players " + players);
        if (mode < 0 || mode > 2 || (mode == MODE_2V2 && players != 4)) throw new IllegalArgumentException("mode " + mode);
        if (stage < 0 || stage >= STAGES) throw new IllegalArgumentException("stage " + stage);
        this.players = players; this.mode = mode; this.stage = stage; this.lastStanding = lastStanding;
        rng = seed * 0x9E3779B97F4A7C15L + 0x7654321L;
        timeMs = 0; over = false; events.clear(); proj.clear(); zones.clear();
        this.human = new boolean[players];
        for (int i = 0; i < players; i++) this.human[i] = (human != null && i < human.length && human[i]) || i == 0;
        buildStage(stage);
        px = new int[players]; py = new int[players]; vx = new int[players]; vy = new int[players]; kx = new int[players]; ky = new int[players];
        face = new int[players]; intent = new int[players]; weapon = new int[players]; charges = new int[players]; actCd = new int[players];
        st = new int[players]; respawn = new int[players]; lives = new int[players]; slow = new int[players]; blur = new int[players];
        shield = new int[players]; safeX = new int[players]; safeY = new int[players]; slipOut = new int[players]; team = new int[players]; falls = new int[players];
        score = new int[6];
        for (int i = 0; i < players; i++) {
            team[i] = mode == MODE_FFA ? i : mode == MODE_2V2 ? i / 2 : i % 2;
            placeAtSpawn(i);
            face[i] = 3; lives[i] = LIVES; shield[i] = 0;
        }
        spotItem = new int[spots.length]; spotTimer = new int[spots.length];
        for (int i = 0; i < spots.length; i++) spotItem[i] = 1 + nextInt(6);
        bagX = (bagTile % W) * TILE + TILE / 2; bagY = (bagTile / W) * TILE + TILE / 2;
        bagCarrier = -1; bagRespawn = 1000; bagLockSeat = -1; bagLockMs = 0; carryMs = 0;
    }

    private void placeAtSpawn(int i) {
        int t = spawnTile[i];
        px[i] = (t % W) * TILE + TILE / 2; py[i] = (t / W) * TILE + TILE / 2;
        vx[i] = vy[i] = kx[i] = ky[i] = 0; intent[i] = 0;
        safeX[i] = px[i]; safeY[i] = py[i];
    }

    private long nextLong() {
        rng += 0x9E3779B97F4A7C15L;
        long z = rng;
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }
    private int nextInt(int n) { return (int) ((nextLong() >>> 1) % n); }

    // ---------- stages ----------
    private static int ti(int x, int y) { return y * W + x; }
    private void set(int x, int y, int type) { tile[ti(x, y)] = type; hp[ti(x, y)] = type == T_CRATE ? 2 : 0; }

    private void buildStage(int s) {
        for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) set(x, y, (x == 0 || y == 0 || x == W - 1 || y == H - 1) ? T_VOID : T_FLOOR);
        deliv = new boolean[W * H];
        int[][] sp = {{1, 1}, {18, 10}, {18, 1}, {1, 10}, {1, 5}, {18, 6}};
        for (int i = 0; i < 6; i++) spawnTile[i] = ti(sp[i][0], sp[i][1]);
        bagTile = ti(10, 6);
        int[][] tanks, crates, walls, voids, items; int[] dz;
        if (s == 0) {
            tanks = new int[][]{{6, 2}, {13, 2}, {6, 9}, {13, 9}};
            crates = new int[][]{{3, 2}, {16, 2}, {3, 9}, {16, 9}, {9, 4}, {10, 4}, {9, 7}, {10, 7}};
            walls = new int[][]{{4, 3}, {5, 3}, {4, 4}, {14, 3}, {15, 3}, {15, 4}, {4, 8}, {5, 8}, {4, 7}, {14, 8}, {15, 8}, {15, 7}};
            voids = new int[][]{};
            items = new int[][]{{4, 6}, {15, 5}, {9, 9}, {10, 2}};
            dz = new int[]{9, 1, 10, 1};
        } else if (s == 1) {
            tanks = new int[][]{{9, 2}, {10, 9}};
            crates = new int[][]{{3, 3}, {16, 3}, {3, 8}, {16, 8}, {10, 4}, {9, 7}};
            walls = new int[][]{};
            voids = new int[][]{{5, 3}, {6, 3}, {7, 3}, {5, 4}, {6, 4}, {7, 4}, {12, 3}, {13, 3}, {14, 3}, {12, 4}, {13, 4}, {14, 4},
                    {5, 7}, {6, 7}, {7, 7}, {5, 8}, {6, 8}, {7, 8}, {12, 7}, {13, 7}, {14, 7}, {12, 8}, {13, 8}, {14, 8}};
            items = new int[][]{{4, 6}, {15, 5}, {8, 2}, {11, 9}};
            dz = new int[]{9, 1, 10, 1};
        } else {
            tanks = new int[][]{{9, 2}, {10, 2}};
            crates = new int[][]{{3, 3}, {16, 3}, {3, 8}, {16, 8}, {8, 4}, {11, 8}, {7, 5}, {12, 6}};
            walls = new int[][]{{6, 2}, {6, 3}, {6, 4}, {6, 7}, {6, 8}, {6, 9}, {13, 2}, {13, 3}, {13, 4}, {13, 7}, {13, 8}, {13, 9}};
            voids = new int[][]{{3, 5}, {3, 6}, {16, 5}, {16, 6}};
            items = new int[][]{{3, 2}, {16, 9}, {8, 6}, {12, 5}};
            dz = new int[]{9, 10, 10, 10};
        }
        for (int[] p : tanks) set(p[0], p[1], T_TANK);
        for (int[] p : crates) set(p[0], p[1], T_CRATE);
        for (int[] p : walls) set(p[0], p[1], T_WALL);
        for (int[] p : voids) set(p[0], p[1], T_VOID);
        for (int i = 0; i < dz.length; i += 2) deliv[ti(dz[i], dz[i + 1])] = true;
        spots = new int[items.length];
        for (int i = 0; i < items.length; i++) spots[i] = ti(items[i][0], items[i][1]);
    }

    // ---------- helpers ----------
    private int tileAt(int x, int y) {
        int tx = Math.floorDiv(x, TILE), ty = Math.floorDiv(y, TILE);
        if (tx < 0 || ty < 0 || tx >= W || ty >= H) return T_VOID;
        return tile[ti(tx, ty)];
    }
    private boolean solidAt(int x, int y) { int t = tileAt(x, y); return t == T_WALL || t == T_TANK || t == T_CRATE; }
    private boolean blockedAt(int x, int y) {
        return solidAt(x - RADIUS, y - RADIUS) || solidAt(x + RADIUS, y - RADIUS) || solidAt(x - RADIUS, y + RADIUS) || solidAt(x + RADIUS, y + RADIUS);
    }
    private static long d2(int ax, int ay, int bx, int by) { long dx = ax - bx, dy = ay - by; return dx * dx + dy * dy; }
    private static int dist(int ax, int ay, int bx, int by) { return (int) Math.sqrt((double) d2(ax, ay, bx, by)); }
    private boolean enemy(int a, int b) { return team[a] != team[b]; }
    private boolean targetable(int s) { return st[s] == ST_ALIVE && shield[s] <= 0; }
    private boolean onSlip(int s) {
        for (int[] z : zones) if (d2(px[s], py[s], z[0], z[1]) <= 1200L * 1200L) return true;
        return false;
    }
    private void ev(String e) { events.add(e); if (events.size() > 200) events.remove(0); }

    // ---------- time ----------
    @Override public void tick(int dtMs) {
        int left = dtMs;
        while (left > 0 && !over) { int s = Math.min(left, STEP_MS); left -= s; step(s); }
    }

    private void step(int dt) {
        timeMs += dt;
        for (int i = 0; i < players; i++) {
            actCd[i] = Math.max(0, actCd[i] - dt); slow[i] = Math.max(0, slow[i] - dt); blur[i] = Math.max(0, blur[i] - dt); shield[i] = Math.max(0, shield[i] - dt);
            if (st[i] == ST_FALLEN) { respawn[i] -= dt; if (respawn[i] <= 0) { st[i] = ST_ALIVE; placeAtSpawn(i); shield[i] = 1500; ev("respawn " + i); } }
        }
        for (int k = zones.size() - 1; k >= 0; k--) { zones.get(k)[2] -= dt; if (zones.get(k)[2] <= 0) zones.remove(k); }
        for (int i = 0; i < spots.length; i++) if (spotItem[i] == 0) { spotTimer[i] -= dt; if (spotTimer[i] <= 0) spotItem[i] = 1 + nextInt(6); }
        if (bagCarrier < 0 && bagRespawn > 0) { bagRespawn -= dt; if (bagRespawn <= 0) { bagX = (bagTile % W) * TILE + TILE / 2; bagY = (bagTile / W) * TILE + TILE / 2; } }
        if (bagLockMs > 0) { bagLockMs -= dt; if (bagLockMs <= 0) bagLockSeat = -1; }
        for (int i = 0; i < players; i++) if (st[i] == ST_ALIVE) movePlayer(i, dt);
        separate();
        for (int i = 0; i < players; i++) if (st[i] == ST_ALIVE) checkFall(i);
        updateBag(dt);
        for (int i = 0; i < players; i++) if (st[i] == ST_ALIVE) pickItem(i);
        updateProjectiles(dt);
        checkEnd();
    }

    private void movePlayer(int i, int dt) {
        boolean slip = onSlip(i);
        int tvx = 0, tvy = 0;
        if (intent[i] > 0) {
            int sp = SPEED;
            if (bagCarrier == i) sp = sp * 85 / 100;
            if (slow[i] > 0) sp = sp / 2;
            tvx = DX[intent[i]] * sp / 1000; tvy = DY[intent[i]] * sp / 1000;
        }
        int acc = slip ? ACCEL_SLIP : ACCEL;
        vx[i] += clamp(tvx - vx[i], -acc, acc); vy[i] += clamp(tvy - vy[i], -acc, acc);
        kx[i] = kx[i] * (slip ? 94 : 85) / 100; ky[i] = ky[i] * (slip ? 94 : 85) / 100;
        if (Math.abs(kx[i]) < 50) kx[i] = 0;
        if (Math.abs(ky[i]) < 50) ky[i] = 0;
        int dx = (vx[i] + kx[i]) * dt / 1000, dy = (vy[i] + ky[i]) * dt / 1000;
        int nx = px[i] + dx;
        if (!blockedAt(nx, py[i])) px[i] = nx; else { vx[i] = 0; kx[i] = 0; }
        int ny = py[i] + dy;
        if (!blockedAt(px[i], ny)) py[i] = ny; else { vy[i] = 0; ky[i] = 0; }
        if (tileAt(px[i], py[i]) == T_FLOOR) { safeX[i] = px[i]; safeY[i] = py[i]; }
    }
    private static int clamp(int v, int lo, int hi) { return v < lo ? lo : (v > hi ? hi : v); }

    private void separate() {
        for (int a = 0; a < players; a++) for (int b = a + 1; b < players; b++) {
            if (st[a] != ST_ALIVE || st[b] != ST_ALIVE) continue;
            long q = d2(px[a], py[a], px[b], py[b]);
            int min = RADIUS * 2;
            if (q >= (long) min * min) continue;
            int d = (int) Math.sqrt((double) q);
            int ox, oy;
            if (d == 0) { ox = 1; oy = 0; d = 1; } else { ox = px[a] - px[b]; oy = py[a] - py[b]; }
            int push = (min - d) / 2 + 1;
            int mx = ox * push / d, my = oy * push / d;
            if (!blockedAt(px[a] + mx, py[a])) px[a] += mx;
            if (!blockedAt(px[a], py[a] + my)) py[a] += my;
            if (!blockedAt(px[b] - mx, py[b])) px[b] -= mx;
            if (!blockedAt(px[b], py[b] - my)) py[b] -= my;
        }
    }

    private void checkFall(int i) {
        if (tileAt(px[i], py[i]) != T_VOID) return;
        st[i] = ST_FALLEN; respawn[i] = 2000; falls[i]++;
        weapon[i] = 0; charges[i] = 0; intent[i] = 0; vx[i] = vy[i] = kx[i] = ky[i] = 0; slow[i] = 0; blur[i] = 0;
        for (int k = proj.size() - 1; k >= 0; k--) if (proj.get(k)[1] == i) proj.remove(k);
        slipOut[i] = 0;
        if (bagCarrier == i) dropBag(i, safeX[i], safeY[i]);
        if (lastStanding) { lives[i]--; if (lives[i] <= 0) st[i] = ST_OUT; }
        ev("fall " + i);
    }

    private void dropBag(int by, int x, int y) {
        bagCarrier = -1; bagX = x; bagY = y; carryMs = 0; bagLockSeat = by; bagLockMs = 1000; bagRespawn = 0;
        ev("drop " + by);
    }

    private void updateBag(int dt) {
        if (bagCarrier >= 0) {
            int c = bagCarrier;
            bagX = px[c]; bagY = py[c];
            carryMs += dt;
            int t = Math.floorDiv(px[c], TILE) + Math.floorDiv(py[c], TILE) * W;
            if (deliv[t] || carryMs >= HOLD_MS) { point(c, deliv[t] ? "deliver" : "hold"); }
            return;
        }
        if (bagRespawn > 0) return;
        int best = -1; long bd = Long.MAX_VALUE;
        for (int i = 0; i < players; i++) {
            if (st[i] != ST_ALIVE || (i == bagLockSeat && bagLockMs > 0)) continue;
            long q = d2(px[i], py[i], bagX, bagY);
            if (q <= 650L * 650L && q < bd) { bd = q; best = i; }
        }
        if (best >= 0) { bagCarrier = best; carryMs = 0; ev("pick " + best); }
    }

    private void point(int seat, String how) {
        score[team[seat]]++;
        ev("point " + seat + " " + how);
        bagCarrier = -1; carryMs = 0; bagRespawn = 1500; bagLockSeat = -1; bagLockMs = 0;
        bagX = (bagTile % W) * TILE + TILE / 2; bagY = (bagTile / W) * TILE + TILE / 2;
    }

    private void pickItem(int i) {
        if (weapon[i] != 0) return;
        for (int k = 0; k < spots.length; k++) {
            if (spotItem[k] == 0) continue;
            int cx = (spots[k] % W) * TILE + TILE / 2, cy = (spots[k] / W) * TILE + TILE / 2;
            if (d2(px[i], py[i], cx, cy) <= 600L * 600L) {
                weapon[i] = spotItem[k]; charges[i] = weapon[i] == RooftopActions.W_SLIPPER || weapon[i] == RooftopActions.W_PILLOW || weapon[i] == RooftopActions.W_BALLOON ? 3 : 2;
                spotItem[k] = 0; spotTimer[k] = 8000; ev("item " + i + " " + weapon[i]);
                return;
            }
        }
    }

    private void checkEnd() {
        if (over) return;
        if (lastStanding) {
            int aliveTeams = 0, last = -1;
            boolean[] seen = new boolean[6];
            for (int i = 0; i < players; i++) if (st[i] != ST_OUT && !seen[team[i]]) { seen[team[i]] = true; aliveTeams++; last = team[i]; }
            if (aliveTeams <= 1) { over = true; return; }
        } else {
            for (int t = 0; t < 6; t++) if (score[t] >= WIN_POINTS) { over = true; return; }
        }
        if (timeMs >= TIME_CAP_MS) over = true;
    }

    // ---------- actions ----------
    @Override public boolean act(int seat, int action, int arg) {
        if (over || seat < 0 || seat >= players || st[seat] != ST_ALIVE) return false;
        switch (action) {
            case RooftopActions.MOVE:
                if (arg < 0 || arg > 8) return false;
                intent[seat] = arg; if (arg > 0) face[seat] = arg; return true;
            case RooftopActions.FACE:
                if (arg < 1 || arg > 8) return false;
                face[seat] = arg; return true;
            case RooftopActions.USE: return use(seat);
            default: return false;
        }
    }

    private void knock(int target, int dirx, int diry, int power) {
        int len = (int) Math.sqrt((double) ((long) dirx * dirx + (long) diry * diry));
        if (len == 0) return;
        kx[target] = clamp(kx[target] + dirx * power / len, -12000, 12000);
        ky[target] = clamp(ky[target] + diry * power / len, -12000, 12000);
    }
    private void knockDrop(int target) { if (bagCarrier == target) dropBag(target, px[target], py[target]); }
    private boolean inCone(int s, int t, int range, int cos1000) {
        int dx = px[t] - px[s], dy = py[t] - py[s];
        long dd = (long) dx * dx + (long) dy * dy;
        if (dd > (long) range * range) return false;
        if (dd == 0) return true;
        int d = (int) Math.sqrt((double) dd);
        long dot = (long) DX[face[s]] * dx + (long) DY[face[s]] * dy;   // |face| ~ 1000
        return dot * 1000 >= (long) cos1000 * 1000L * d;
    }

    private boolean use(int s) {
        int w = weapon[s];
        if (w == 0 || actCd[s] > 0 || charges[s] <= 0) return false;
        if (w == RooftopActions.W_SLIPPER && slipOut[s] == 1) return false;
        actCd[s] = 600;
        charges[s]--;
        switch (w) {
            case RooftopActions.W_SLIPPER:
                proj.add(new int[]{w, s, px[s], py[s], DX[face[s]] * 14, DY[face[s]] * 14, 0, 0, 0}); slipOut[s] = 1; break;
            case RooftopActions.W_WATER_BOMB:
                proj.add(new int[]{w, s, px[s], py[s], DX[face[s]] * 8, DY[face[s]] * 8, 0, 0, 0}); break;
            case RooftopActions.W_BALLOON:
                proj.add(new int[]{w, s, px[s], py[s], DX[face[s]] * 10, DY[face[s]] * 10, 0, 0, 0}); break;
            case RooftopActions.W_FAN:
                for (int t = 0; t < players; t++) {
                    if (t == s || !enemy(s, t) || !targetable(t) || !inCone(s, t, 3000, 707)) continue;
                    int d = dist(px[s], py[s], px[t], py[t]);
                    knock(t, px[t] - px[s], py[t] - py[s], 9000 * (4000 - d) / 4000);
                }
                ev("fan " + s); break;
            case RooftopActions.W_PILLOW:
                for (int t = 0; t < players; t++) {
                    if (t == s || !enemy(s, t) || !targetable(t) || !inCone(s, t, 1300, 500)) continue;
                    knock(t, px[t] - px[s], py[t] - py[s], 8000); knockDrop(t);
                }
                hitCrate(px[s] + DX[face[s]] * 8 / 10, py[s] + DY[face[s]] * 8 / 10);
                ev("pillow " + s); break;
            case RooftopActions.W_MOP:
                zones.add(new int[]{px[s] + DX[face[s]], py[s] + DY[face[s]], 6000});
                if (zones.size() > 6) zones.remove(0);
                ev("mop " + s); break;
            default: break;
        }
        if (charges[s] <= 0 && !(w == RooftopActions.W_SLIPPER)) weapon[s] = 0;
        return true;
    }

    private void hitCrate(int x, int y) {
        if (tileAt(x, y) != T_CRATE) return;
        int t = ti(Math.floorDiv(x, TILE), Math.floorDiv(y, TILE));
        hp[t]--;
        if (hp[t] <= 0) { tile[t] = T_FLOOR; ev("crate " + t); }
    }

    private void updateProjectiles(int dt) {
        for (int k = proj.size() - 1; k >= 0; k--) {
            int[] p = proj.get(k);
            int owner = p[1];
            if (p[0] == RooftopActions.W_SLIPPER && p[6] == 1) {
                int d = dist(p[2], p[3], px[owner], py[owner]);
                if (d <= 500) { proj.remove(k); slipOut[owner] = 0; if (charges[owner] <= 0) weapon[owner] = 0; continue; }
                p[4] = (int) ((long) (px[owner] - p[2]) * 14000 / d);
                p[5] = (int) ((long) (py[owner] - p[3]) * 14000 / d);
            }
            int stepx = p[4] * dt / 1000, stepy = p[5] * dt / 1000;
            int nx = p[2] + stepx, ny = p[3] + stepy;
            boolean wasSlipper = p[0] == RooftopActions.W_SLIPPER;
            if (solidAt(nx, ny) && !(wasSlipper && p[6] == 1)) {
                if (wasSlipper) {
                    hitCrate(nx, ny);
                    if (p[6] == 0) { p[6] = 1; p[8] = 0; }
                    continue;
                }
                detonate(p); proj.remove(k); continue;
            }
            p[2] = nx; p[3] = ny; p[7] += (int) Math.sqrt((double) ((long) stepx * stepx + (long) stepy * stepy));
            // hits
            boolean hit = false;
            for (int t = 0; t < players && !hit; t++) {
                if (t == owner || !enemy(owner, t) || !targetable(t)) continue;
                if (d2(p[2], p[3], px[t], py[t]) > 650L * 650L) continue;
                if (wasSlipper) {
                    if ((p[8] & (1 << t)) != 0) continue;
                    p[8] |= 1 << t;
                    knock(t, p[4], p[5], 5000); knockDrop(t); ev("slipper hit " + t);
                } else { p[2] = px[t]; p[3] = py[t]; hit = true; }
            }
            if (hit) { detonate(p); proj.remove(k); continue; }
            if (wasSlipper) {
                if (p[6] == 0 && p[7] >= 6000) { p[6] = 1; p[8] = 0; }
            } else if (p[7] >= (p[0] == RooftopActions.W_WATER_BOMB ? 5000 : 6000)) { detonate(p); proj.remove(k); }
        }
    }

    private void detonate(int[] p) {
        int owner = p[1];
        int r = p[0] == RooftopActions.W_WATER_BOMB ? 1500 : 1000;
        for (int t = 0; t < players; t++) {
            if (t == owner || !enemy(owner, t) || !targetable(t)) continue;
            if (d2(p[2], p[3], px[t], py[t]) > (long) r * r) continue;
            if (p[0] == RooftopActions.W_WATER_BOMB) slow[t] = 3000; else blur[t] = 3000;
            ev((p[0] == RooftopActions.W_WATER_BOMB ? "splash " : "blur ") + t);
        }
    }

    // ---------- AI ----------
    private boolean walkable(int t) { int k = tile[t]; return k == T_FLOOR; }

    private int[] bfs(int goalTile) {
        int[] d = new int[W * H];
        java.util.Arrays.fill(d, -1);
        ArrayDeque<Integer> q = new ArrayDeque<>();
        d[goalTile] = 0; q.add(goalTile);
        int[] ox = {0, 1, 0, -1}, oy = {-1, 0, 1, 0};
        while (!q.isEmpty()) {
            int c = q.poll(); int cx = c % W, cy = c / W;
            for (int k = 0; k < 4; k++) {
                int nx = cx + ox[k], ny = cy + oy[k];
                if (nx < 0 || ny < 0 || nx >= W || ny >= H) continue;
                int n = ti(nx, ny);
                if (d[n] >= 0 || !walkable(n)) continue;
                d[n] = d[c] + 1; q.add(n);
            }
        }
        return d;
    }

    /** Sets MOVE intent toward a world point along the walkable grid. */
    private void goTo(int seat, int tx, int ty) {
        int cur = ti(clamp(Math.floorDiv(px[seat], TILE), 0, W - 1), clamp(Math.floorDiv(py[seat], TILE), 0, H - 1));
        int goal = ti(clamp(Math.floorDiv(tx, TILE), 0, W - 1), clamp(Math.floorDiv(ty, TILE), 0, H - 1));
        int wx = tx, wy = ty;
        if (cur != goal) {
            int[] d = bfs(goal);
            int best = -1, bv = Integer.MAX_VALUE;
            int[] ox = {0, 1, 0, -1}, oy = {-1, 0, 1, 0};
            for (int k = 0; k < 4; k++) {
                int nx = cur % W + ox[k], ny = cur / W + oy[k];
                if (nx < 0 || ny < 0 || nx >= W || ny >= H) continue;
                int n = ti(nx, ny);
                if (d[n] >= 0 && d[n] < bv) { bv = d[n]; best = n; }
            }
            if (best < 0) { act(seat, RooftopActions.MOVE, 0); return; }
            wx = (best % W) * TILE + TILE / 2; wy = (best / W) * TILE + TILE / 2;
        }
        int dx = wx - px[seat], dy = wy - py[seat];
        if (Math.abs(dx) < 80 && Math.abs(dy) < 80) { act(seat, RooftopActions.MOVE, 0); return; }
        act(seat, RooftopActions.MOVE, dirOf(dx, dy));
    }

    private static int dirOf(int dx, int dy) {
        int ax = Math.abs(dx), ay = Math.abs(dy);
        if (ay * 2 < ax) return dx > 0 ? 3 : 7;
        if (ax * 2 < ay) return dy > 0 ? 5 : 1;
        if (dx > 0) return dy > 0 ? 4 : 2;
        return dy > 0 ? 6 : 8;
    }

    /** Best of the 8 directions toward (dx,dy); returns lateral error through out[0], projected distance through out[1]. */
    private static int aim(int dx, int dy, int[] out) {
        int best = 1; long bd = Long.MIN_VALUE;
        for (int d = 1; d <= 8; d++) { long dot = (long) DX[d] * dx + (long) DY[d] * dy; if (dot > bd) { bd = dot; best = d; } }
        long cross = Math.abs((long) DX[best] * dy - (long) DY[best] * dx);
        out[0] = (int) (cross / 1000); out[1] = (int) (bd / 1000);
        return best;
    }

    @Override public void aiStep(int seat) {
        if (over || seat < 0 || seat >= players || human[seat] || st[seat] != ST_ALIVE) return;
        // 1. attack if an opponent is in reach
        if (weapon[seat] != 0 && actCd[seat] <= 0 && charges[seat] > 0 && !(weapon[seat] == RooftopActions.W_SLIPPER && slipOut[seat] == 1)) {
            int bestT = -1, bestDir = 0; long bs = Long.MAX_VALUE;
            int[] out = new int[2];
            for (int t = 0; t < players; t++) {
                if (!enemy(seat, t) || !targetable(t)) continue;
                int dx = px[t] - px[seat], dy = py[t] - py[seat];
                int dir = aim(dx, dy, out);
                int range, tol;
                switch (weapon[seat]) {
                    case RooftopActions.W_PILLOW: range = 1300; tol = 1300; break;
                    case RooftopActions.W_FAN: range = 3000; tol = 1500; break;
                    case RooftopActions.W_MOP: range = 2600; tol = 900; break;
                    case RooftopActions.W_WATER_BOMB: range = 4800; tol = 800; break;
                    case RooftopActions.W_BALLOON: range = 5800; tol = 700; break;
                    default: range = 5500; tol = 450; break;
                }
                if (out[1] < 200 && weapon[seat] != RooftopActions.W_PILLOW && weapon[seat] != RooftopActions.W_FAN) continue;
                if (out[1] > range || out[0] > tol) continue;
                if (weapon[seat] == RooftopActions.W_PILLOW || weapon[seat] == RooftopActions.W_FAN) {
                    if (dist(px[seat], py[seat], px[t], py[t]) > range) continue;
                }
                long score = (t == bagCarrier ? 0 : 1000000L) + d2(px[seat], py[seat], px[t], py[t]);
                if (score < bs) { bs = score; bestT = t; bestDir = dir; }
            }
            if (bestT >= 0) {
                face[seat] = bestDir;
                if (use(seat)) { /* attacked */ }
            }
        }
        // 2. decide where to go
        int tx, ty;
        if (bagCarrier == seat) {
            int bd = Integer.MAX_VALUE, bt = -1;
            int[] d = null;
            int cur = ti(clamp(Math.floorDiv(px[seat], TILE), 0, W - 1), clamp(Math.floorDiv(py[seat], TILE), 0, H - 1));
            for (int t = 0; t < W * H; t++) if (deliv[t]) {
                int dd = Math.abs(t % W - cur % W) + Math.abs(t / W - cur / W);
                if (dd < bd) { bd = dd; bt = t; }
            }
            tx = (bt % W) * TILE + TILE / 2; ty = (bt / W) * TILE + TILE / 2;
        } else if (bagCarrier >= 0 && enemy(seat, bagCarrier)) {
            tx = px[bagCarrier]; ty = py[bagCarrier];
            if (weapon[seat] == 0) { int[] it = nearestItem(seat); if (it != null && dist(px[seat], py[seat], it[0], it[1]) < dist(px[seat], py[seat], tx, ty)) { tx = it[0]; ty = it[1]; } }
        } else if (bagCarrier >= 0) {
            tx = px[bagCarrier]; ty = py[bagCarrier];      // escort teammate
        } else {
            tx = bagX; ty = bagY;
            if (weapon[seat] == 0) {
                int[] it = nearestItem(seat);
                if (it != null && dist(px[seat], py[seat], it[0], it[1]) + 2500 < dist(px[seat], py[seat], bagX, bagY)) { tx = it[0]; ty = it[1]; }
            }
        }
        goTo(seat, tx, ty);
    }

    private int[] nearestItem(int seat) {
        int bk = -1; long bd = Long.MAX_VALUE;
        for (int k = 0; k < spots.length; k++) {
            if (spotItem[k] == 0) continue;
            int cx = (spots[k] % W) * TILE + TILE / 2, cy = (spots[k] / W) * TILE + TILE / 2;
            long q = d2(px[seat], py[seat], cx, cy);
            if (q < bd) { bd = q; bk = k; }
        }
        return bk < 0 ? null : new int[]{(spots[bk] % W) * TILE + TILE / 2, (spots[bk] / W) * TILE + TILE / 2};
    }

    // ---------- views ----------
    public int players() { return players; }
    public int stage() { return stage; }
    public int mode() { return mode; }
    public int team(int seat) { return team[seat]; }
    public int teamScore(int team) { return score[team]; }
    public int status(int seat) { return st[seat]; }
    public double x(int seat) { return px[seat] / (double) (W * TILE); }
    public double y(int seat) { return py[seat] / (double) (H * TILE); }
    public int facing(int seat) { return face[seat]; }
    public int weapon(int seat) { return weapon[seat]; }
    public int charges(int seat) { return charges[seat]; }
    public int livesLeft(int seat) { return lives[seat]; }
    public int fallCount(int seat) { return falls[seat]; }
    public boolean isSlowed(int seat) { return slow[seat] > 0; }
    /** True while the seat's own vision should be smeared (water balloon). */
    public boolean isBlurred(int seat) { return blur[seat] > 0; }
    public boolean isShielded(int seat) { return shield[seat] > 0; }
    public int respawnLeftMs(int seat) { return Math.max(0, respawn[seat]); }
    public int bagCarrier() { return bagCarrier; }
    public boolean bagOnField() { return bagCarrier < 0 && bagRespawn <= 0; }
    public double[] bagPos() { return new double[]{bagX / (double) (W * TILE), bagY / (double) (H * TILE)}; }
    public int holdLeftMs() { return bagCarrier < 0 ? HOLD_MS : Math.max(0, HOLD_MS - carryMs); }
    public int timeLeftMs() { return Math.max(0, TIME_CAP_MS - timeMs); }
    public boolean lastStanding() { return lastStanding; }
    /** Tile grid for drawing: type per tile, row-major y*W+x. Crates have 2 hit points. */
    public int tileType(int tx, int ty) { return tile[ti(tx, ty)]; }
    public int crateHp(int tx, int ty) { return hp[ti(tx, ty)]; }
    public boolean isDelivery(int tx, int ty) { return deliv[ti(tx, ty)]; }
    /** Item spots {tx, ty, weaponId or 0 when empty}. */
    public List<int[]> itemSpots() {
        List<int[]> l = new ArrayList<>();
        for (int k = 0; k < spots.length; k++) l.add(new int[]{spots[k] % W, spots[k] / W, spotItem[k]});
        return l;
    }
    /** Projectiles {weaponId, owner, x, y normalized*1e6?} -> returned as {weaponId, owner, xMilli, yMilli, phase}. */
    public List<int[]> projectiles() { List<int[]> l = new ArrayList<>(); for (int[] p : proj) l.add(new int[]{p[0], p[1], p[2], p[3], p[6]}); return l; }
    /** Slippery mop zones {xMilli, yMilli, ttlMs}; radius 1200 milli-tiles. */
    public List<int[]> slipperyZones() { List<int[]> l = new ArrayList<>(); for (int[] z : zones) l.add(z.clone()); return l; }
    /** Drains pending UI events (strings like "fall 2", "point 0 deliver"). Not part of save(). */
    public List<String> pollEvents() { List<String> l = new ArrayList<>(events); events.clear(); return l; }

    @Override public boolean isOver() { return over; }
    @Override public int[] outcome() {
        int[] o = new int[players];
        if (lastStanding) {
            for (int i = 0; i < players; i++) { boolean alive = false; for (int j = 0; j < players; j++) if (team[j] == team[i] && st[j] != ST_OUT) alive = true; o[i] = alive ? 1 : 0; }
            boolean any = false; for (int v : o) if (v == 1) any = true;
            if (!any || countOnes(o) == players) java.util.Arrays.fill(o, 2);   // everyone out or nobody out at the cap: draw
            return o;
        }
        int top = 0; for (int t = 0; t < 6; t++) top = Math.max(top, score[t]);
        int leaders = 0; boolean[] lead = new boolean[6];
        for (int t = 0; t < 6; t++) if (score[t] == top && isTeamPresent(t)) { lead[t] = true; leaders++; }
        for (int i = 0; i < players; i++) o[i] = !lead[team[i]] ? 0 : (leaders > 1 ? 2 : 1);
        return o;
    }
    private int countOnes(int[] o) { int n = 0; for (int v : o) if (v == 1) n++; return n; }
    private boolean isTeamPresent(int t) { for (int i = 0; i < players; i++) if (team[i] == t) return true; return false; }

    // ---------- save / restore ----------
    @Override public String save() {
        StringBuilder b = new StringBuilder("ROOF1");
        put(b, players); put(b, mode); put(b, stage); put(b, lastStanding ? 1 : 0); put(b, rng); put(b, timeMs); put(b, over ? 1 : 0);
        for (int i = 0; i < W * H; i++) { put(b, tile[i]); put(b, hp[i]); }
        put(b, spots.length);
        for (int k = 0; k < spots.length; k++) { put(b, spotItem[k]); put(b, spotTimer[k]); }
        put(b, bagX); put(b, bagY); put(b, bagCarrier); put(b, bagRespawn); put(b, bagLockSeat); put(b, bagLockMs); put(b, carryMs);
        for (int i = 0; i < players; i++) {
            int[] f = {px[i], py[i], vx[i], vy[i], kx[i], ky[i], face[i], intent[i], weapon[i], charges[i], actCd[i], st[i], respawn[i], lives[i], slow[i], blur[i], shield[i], safeX[i], safeY[i], slipOut[i], team[i], falls[i], human[i] ? 1 : 0};
            for (int v : f) put(b, v);
        }
        for (int t = 0; t < 6; t++) put(b, score[t]);
        put(b, proj.size()); for (int[] p : proj) for (int v : p) put(b, v);
        put(b, zones.size()); for (int[] z : zones) for (int v : z) put(b, v);
        return b.toString();
    }
    private static void put(StringBuilder b, long v) { b.append(',').append(v); }

    @Override public void restore(String s) {
        if (s == null || !s.startsWith("ROOF1")) throw new IllegalArgumentException("bad save");
        String[] t = s.substring(6).split(",");
        int[] pos = {0};
        players = (int) g(t, pos); mode = (int) g(t, pos); stage = (int) g(t, pos); lastStanding = g(t, pos) == 1; rng = g(t, pos); timeMs = (int) g(t, pos); over = g(t, pos) == 1;
        buildStage(stage);   // restores static layout (spawns, delivery, spots)
        for (int i = 0; i < W * H; i++) { tile[i] = (int) g(t, pos); hp[i] = (int) g(t, pos); }
        int ns = (int) g(t, pos);
        spotItem = new int[ns]; spotTimer = new int[ns];
        for (int k = 0; k < ns; k++) { spotItem[k] = (int) g(t, pos); spotTimer[k] = (int) g(t, pos); }
        bagX = (int) g(t, pos); bagY = (int) g(t, pos); bagCarrier = (int) g(t, pos); bagRespawn = (int) g(t, pos); bagLockSeat = (int) g(t, pos); bagLockMs = (int) g(t, pos); carryMs = (int) g(t, pos);
        px = new int[players]; py = new int[players]; vx = new int[players]; vy = new int[players]; kx = new int[players]; ky = new int[players];
        face = new int[players]; intent = new int[players]; weapon = new int[players]; charges = new int[players]; actCd = new int[players];
        st = new int[players]; respawn = new int[players]; lives = new int[players]; slow = new int[players]; blur = new int[players];
        shield = new int[players]; safeX = new int[players]; safeY = new int[players]; slipOut = new int[players]; team = new int[players]; falls = new int[players];
        human = new boolean[players];
        for (int i = 0; i < players; i++) {
            px[i] = (int) g(t, pos); py[i] = (int) g(t, pos); vx[i] = (int) g(t, pos); vy[i] = (int) g(t, pos); kx[i] = (int) g(t, pos); ky[i] = (int) g(t, pos);
            face[i] = (int) g(t, pos); intent[i] = (int) g(t, pos); weapon[i] = (int) g(t, pos); charges[i] = (int) g(t, pos); actCd[i] = (int) g(t, pos);
            st[i] = (int) g(t, pos); respawn[i] = (int) g(t, pos); lives[i] = (int) g(t, pos); slow[i] = (int) g(t, pos); blur[i] = (int) g(t, pos);
            shield[i] = (int) g(t, pos); safeX[i] = (int) g(t, pos); safeY[i] = (int) g(t, pos); slipOut[i] = (int) g(t, pos); team[i] = (int) g(t, pos); falls[i] = (int) g(t, pos);
            human[i] = g(t, pos) == 1;
        }
        score = new int[6]; for (int i = 0; i < 6; i++) score[i] = (int) g(t, pos);
        proj.clear(); int np = (int) g(t, pos);
        for (int i = 0; i < np; i++) { int[] p = new int[9]; for (int j = 0; j < 9; j++) p[j] = (int) g(t, pos); proj.add(p); }
        zones.clear(); int nz = (int) g(t, pos);
        for (int i = 0; i < nz; i++) { int[] z = new int[3]; for (int j = 0; j < 3; j++) z[j] = (int) g(t, pos); zones.add(z); }
        events.clear();
    }
    private static long g(String[] t, int[] pos) { return Long.parseLong(t[pos[0]++]); }

    // ---------- package-private test hooks ----------
    void testAiForce(int seat) { boolean h = human[seat]; human[seat] = false; aiStep(seat); human[seat] = h; }
    void testPlace(int seat, int xMilli, int yMilli) { px[seat] = xMilli; py[seat] = yMilli; vx[seat] = vy[seat] = kx[seat] = ky[seat] = 0; safeX[seat] = xMilli; safeY[seat] = yMilli; }
    void testGive(int seat, int w, int n) { weapon[seat] = w; charges[seat] = n; actCd[seat] = 0; }
    void testBagAt(int x, int y) { bagCarrier = -1; bagX = x; bagY = y; bagRespawn = 0; }
    void testGiveBag(int seat) { bagCarrier = seat; carryMs = 0; bagRespawn = 0; }
    void testShield(int seat, int ms) { shield[seat] = ms; }
    int testTile(int tx, int ty) { return tile[ti(tx, ty)]; }
    int testPx(int s) { return px[s]; }
    int testPy(int s) { return py[s]; }
    int[] testSpawn() { return spawnTile.clone(); }
    int testBagTile() { return bagTile; }
    int testKx(int s) { return kx[s]; }
    int testKy(int s) { return ky[s]; }
    int[] testBfs(int goal) { return bfs(goal); }
    int[] testSpots() { return spots.clone(); }
    boolean[] testDeliv() { return deliv.clone(); }
}
