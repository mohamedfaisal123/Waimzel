// WALL WAR rules, ported from the Android InkGame so the SERVER can run and judge online matches itself.
// Cross-checked against the Java engine by test/wallwar.test.mjs (fixture produced by the Java unit test).
// State is plain JSON: {players,template,cols,rows,h,v,pos,walls,placed,first,winner,maxWalls}. Action: wall index, MOVE_BASE + c*rows + r, or -1 pass.
export const MOVE_BASE = 1000, NEUTRAL = 5, DRAW = 9, WALL_LEN = 2, TEMPLATE_COUNT = 10;
const COLS = 11, ROWS = 7;
const TPL_WALLS = [[], [[2, 1, 3, 1]], [[3, 2, 4, 2]], [[3, 1, 4, 1], [1, 2, 1, 3]], [[4, 1, 4, 2]], [[2, 1, 2, 2], [4, 2, 5, 2]], [[3, 2, 3, 3]], [[1, 1, 2, 1], [4, 1, 4, 2]], [[2, 2, 2, 3], [4, 1, 5, 1]], [[1, 2, 1, 3], [3, 3, 4, 3]]];
const DIRS = [[0, -1], [1, 0], [0, 1], [-1, 0]];
export const wallsFor = (p) => (p <= 2 ? 10 : p === 3 ? 8 : 6);
export const maxTurns = () => 160;
const centre = (s) => [Math.floor(s.cols / 2), Math.floor(s.rows / 2)];
let RUNS = null;
export function runs() {
  if (RUNS) return RUNS; RUNS = [];
  for (let r = 1; r < ROWS; r++) for (let c = 0; c + WALL_LEN <= COLS; c++) RUNS.push({ type: 0, c, r, len: WALL_LEN });
  for (let c = 1; c < COLS; c++) for (let r = 0; r + WALL_LEN <= ROWS; r++) RUNS.push({ type: 1, c, r, len: WALL_LEN });
  return RUNS;
}
const grid = (a, b) => Array.from({ length: a }, () => new Array(b).fill(0));
export function newGame(players, template = 0) {
  if (![2, 3, 4].includes(players) || !Number.isInteger(template) || template < 0 || template >= TEMPLATE_COUNT) throw new Error("bad game");
  const s = { players, template, cols: COLS, rows: ROWS, h: grid(COLS, ROWS + 1), v: grid(COLS + 1, ROWS), pos: [], walls: [], placed: 0, first: 0, winner: -1, maxWalls: wallsFor(players) };
  const st = players === 2 ? [[0, 3], [COLS - 1, 3]] : [[0, 0], [COLS - 1, ROWS - 1], [COLS - 1, 0], [0, ROWS - 1]];
  for (let i = 0; i < players; i++) { s.pos.push(st[i].slice()); s.walls.push(s.maxWalls); }
  for (const w of TPL_WALLS[template]) for (let k = 0; k < 4; k++) {
    const c1 = (k & 1) === 0 ? w[0] : COLS - 1 - w[0], r1 = (k & 2) === 0 ? w[1] : ROWS - 1 - w[1], c2 = (k & 1) === 0 ? w[2] : COLS - 1 - w[2], r2 = (k & 2) === 0 ? w[3] : ROWS - 1 - w[3];
    if (c1 === c2) s.h[c1][Math.max(r1, r2)] = NEUTRAL; else s.v[Math.max(c1, c2)][r1] = NEUTRAL;
  }
  return s;
}
export const placer = (s) => (s.first + s.placed) % s.players;
const inside = (s, c, r) => c >= 0 && r >= 0 && c < s.cols && r < s.rows;
const blocked = (s, c1, r1, c2, r2) => (c1 === c2 ? s.h[c1][Math.max(r1, r2)] !== 0 : s.v[Math.max(c1, c2)][r1] !== 0);
const occupied = (s, c, r, except) => { for (let i = 0; i < s.players; i++) if (i !== except && s.pos[i][0] === c && s.pos[i][1] === r) return true; return false; };
export function distMap(s) {
  const [c0, r0] = centre(s), d = Array.from({ length: s.cols }, () => new Array(s.rows).fill(-1)), q = [[c0, r0]]; d[c0][r0] = 0;
  for (let i = 0; i < q.length; i++) { const p = q[i]; for (const dd of DIRS) { const c = p[0] + dd[0], r = p[1] + dd[1]; if (!inside(s, c, r) || d[c][r] >= 0 || blocked(s, p[0], p[1], c, r)) continue; d[c][r] = d[p[0]][p[1]] + 1; q.push([c, r]); } }
  return d;
}
export function moves(s, p) {
  const steps = [], jumps = [], diags = []; const c = s.pos[p][0], r = s.pos[p][1];
  for (const dd of DIRS) {
    let cc = c, rr = r, saw = false;
    for (;;) {
      const nc = cc + dd[0], nr = rr + dd[1];
      if (!inside(s, nc, nr) || blocked(s, cc, rr, nc, nr)) {
        if (saw) for (const pd of DIRS) { if (pd[0] * dd[0] + pd[1] * dd[1] !== 0) continue; const dc = cc + pd[0], dr = rr + pd[1]; if (inside(s, dc, dr) && !blocked(s, cc, rr, dc, dr) && !occupied(s, dc, dr, p)) diags.push(dc * s.rows + dr); }
        break;
      }
      if (occupied(s, nc, nr, p)) { saw = true; cc = nc; rr = nr; continue; }
      (saw ? jumps : steps).push(nc * s.rows + nr); break;
    }
  }
  return steps.length ? steps : jumps.length ? jumps : diags;
}
const shapeFree = (s, w) => { for (let i = 0; i < w.len; i++) if (w.type === 0 ? s.h[w.c + i][w.r] !== 0 : s.v[w.c][w.r + i] !== 0) return false; return true; };
const setWall = (s, w, val) => { for (let i = 0; i < w.len; i++) { if (w.type === 0) s.h[w.c + i][w.r] = val; else s.v[w.c][w.r + i] = val; } };
const crossesAtMiddle = (s, w) => {
  const m = Math.floor(w.len / 2);
  if (w.type === 0) { const c = w.c + m, r = w.r; return c >= 1 && c < s.cols && s.v[c][r - 1] !== 0 && s.v[c][r] !== 0; }
  const c = w.c, r = w.r + m; return r >= 1 && r < s.rows && s.h[c - 1][r] !== 0 && s.h[c][r] !== 0;
};
function wallLegal(s, idx) {
  const R = runs(); if (!Number.isInteger(idx) || idx < 0 || idx >= R.length) return false;
  if (s.walls[placer(s)] <= 0) return false;
  const w = R[idx]; if (!shapeFree(s, w) || crossesAtMiddle(s, w)) return false;
  setWall(s, w, placer(s) + 1); const d = distMap(s); let ok = true;
  for (let i = 0; i < s.players; i++) if (d[s.pos[i][0]][s.pos[i][1]] < 0) ok = false;
  setWall(s, w, 0); return ok;
}
export function legalActions(s) {
  const out = moves(s, placer(s)).map((m) => MOVE_BASE + m);
  for (let i = 0; i < runs().length; i++) if (wallLegal(s, i)) out.push(i);
  return out;
}
export function legal(s, a) {
  if (s.winner >= 0 || !Number.isInteger(a)) return false;
  if (a === -1) return legalActions(s).length === 0;
  if (a >= MOVE_BASE) return moves(s, placer(s)).includes(a - MOVE_BASE);
  return wallLegal(s, a);
}
/** Applies a LEGAL action for the player whose turn it is. Throws on an illegal action (the server never converts it into a pass). */
export function place(s, a) {
  if (!legal(s, a)) throw new Error("illegal");
  const who = placer(s);
  if (a >= MOVE_BASE) { const c = Math.floor((a - MOVE_BASE) / s.rows), r = (a - MOVE_BASE) % s.rows; s.pos[who] = [c, r]; const [cc, rr] = centre(s); if (c === cc && r === rr) s.winner = who; }
  else if (a >= 0) { setWall(s, runs()[a], who + 1); s.walls[who]--; }
  s.placed++;
  if (s.winner < 0 && s.placed >= maxTurns()) s.winner = closest(s);
  return s;
}
function closest(s) {
  const d = distMap(s); let best = 999, bi = -1, tie = false;
  for (let i = 0; i < s.players; i++) { const di = d[s.pos[i][0]][s.pos[i][1]]; if (di < best) { best = di; bi = i; tie = false; } else if (di === best) tie = true; }
  return tie ? DRAW : bi;
}
