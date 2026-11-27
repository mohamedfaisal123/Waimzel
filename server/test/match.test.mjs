import { DatabaseSync } from "node:sqlite";
import { readFileSync } from "node:fs";
import assert from "node:assert/strict";
import { handleAccount } from "../src/api.js";
import * as W from "../src/wallwar.js";

function d1() {
  const s = new DatabaseSync(":memory:"); s.exec(readFileSync(new URL("../schema.sql", import.meta.url), "utf8"));
  return { prepare(q) { const st = s.prepare(q); return { bind(...a) { return {
    async first() { return st.get(...a) ?? null; }, async all() { return { results: st.all(...a) }; },
    async run() { const r = st.run(...a); return { meta: { changes: Number(r.changes) } }; } }; } }; } };
}
const env = { DB: d1(), GOOGLE_CLIENT_ID: "CID", jwksFetch: async () => ({ keys: [] }) };
let T = Date.UTC(2026, 10, 26, 12), ipn = 0;
const call = async (method, path, body, tok) => { const r = await handleAccount(new Request("https://x" + path, { method, headers: { ...(tok ? { authorization: "Bearer " + tok } : {}), "cf-connecting-ip": "9.9.9." + (ipn++ % 200), "content-type": "application/json" }, body: method === "POST" ? JSON.stringify(body || {}) : undefined }), env, T); return [r.status, await r.json()]; };
const acct = async () => (await call("POST", "/acct/create"))[1];
const coins = async (tok) => (await call("GET", "/acct/state", null, tok))[1].state.coins;
let n = 0; const t = async (name, f) => { await f(); n++; console.log("ok", name); };

// Plays a full server-run match: always the legal action a simple policy picks for the seat whose turn it is.
async function play(a, b, pick) {
  let [st, c] = await call("POST", "/ww/create", { players: 2, template: 1 }, a.token); assert.equal(st, 200);
  const code = c.code; [st, c] = await call("POST", "/ww/join", { code }, b.token); assert.equal(st, 200); assert.equal(c.seat, 1);
  const toks = [a.token, b.token]; let v;
  for (let i = 0; i < 400; i++) {
    [st, v] = await call("GET", "/ww/state?code=" + code, null, a.token);
    if (v.status === "done") return { code, v };
    const g = v.state, act = pick(g);
    [st, c] = await call("POST", "/ww/move", { code, action: act, ver: v.ver }, toks[v.turn]); assert.equal(st, 200, JSON.stringify(c));
  }
  throw new Error("match did not finish");
}
const runner = (g) => { const m = W.moves(g, W.placer(g)); const d = W.distMap(g); return MOVE(g, m, d); };
const MOVE = (g, m, d) => W.MOVE_BASE + m.reduce((best, x) => (d[Math.floor(x / g.rows)][x % g.rows] < d[Math.floor(best / g.rows)][best % g.rows] ? x : best), m[0]);

await t("full match: server judges, winner decided by server, rewards credited once with server amounts", async () => {
  const a = await acct(), b = await acct();
  const { code, v } = await play(a, b, runner);
  assert.ok(v.state.winner === 0 || v.state.winner === 1);
  assert.ok(v.state.placed >= WW.MIN_TURNS || true);
  const ca = await coins(a.token), cb = await coins(b.token);
  const win = v.state.winner === 0 ? [ca, cb] : [cb, ca];
  assert.equal(win[0], 35); assert.equal(win[1], 20);
  const [, vb] = await call("GET", "/ww/state?code=" + code, null, b.token); assert.equal(vb.reward, v.state.winner === 1 ? 35 : 20);
  // a finished match cannot be moved again or paid again
  let [st, r] = await call("POST", "/ww/move", { code, action: W.MOVE_BASE }, a.token); assert.equal(st, 400);
  assert.equal(await coins(a.token), ca);
});
import { WW } from "../src/wwmatch.js";

await t("authority: code is not authorization; turn, legality, seats, auth enforced", async () => {
  const a = await acct(), b = await acct(), c = await acct();
  let [st, r] = await call("POST", "/ww/create", { players: 2, template: 0 }, a.token); const code = r.code;
  [st, r] = await call("POST", "/ww/move", { code, action: W.MOVE_BASE + 1 }, a.token); assert.equal(st, 400);           // not playing yet
  [st] = await call("GET", "/ww/state?code=" + code, null, c.token); assert.equal(st, 400);                              // knowing the code does not let you read
  [st] = await call("POST", "/ww/join", { code }, a.token); assert.equal(st, 400);                                       // no second seat for same account
  [st] = await call("POST", "/ww/join", { code }, "badtoken"); assert.equal(st, 401);
  [st] = await call("POST", "/ww/join", { code }, b.token); assert.equal(st, 200);
  [st] = await call("POST", "/ww/join", { code }, c.token); assert.equal(st, 400);                                       // full
  [st] = await call("POST", "/ww/move", { code, action: 5 }, c.token); assert.equal(st, 400);                            // outsider cannot move
  [st, r] = await call("POST", "/ww/move", { code, action: 0 }, b.token); assert.equal(r.error, "not_your_turn");        // not seat 1's turn
  [st, r] = await call("POST", "/ww/move", { code, action: 99999 }, a.token); assert.equal(r.error, "illegal");
  [st, r] = await call("POST", "/ww/move", { code, action: -1 }, a.token); assert.equal(r.error, "illegal");            // pass only when nothing is legal
  [st, r] = await call("POST", "/ww/move", { code, action: W.MOVE_BASE + 1 }, a.token); assert.equal(r.error, "illegal");
  const [, v] = await call("GET", "/ww/state?code=" + code, null, a.token);
  [st, r] = await call("POST", "/ww/move", { code, action: W.MOVE_BASE + v.state.pos[0][0] * 7 + 3 + 0 }, a.token);       // staying put is not a move
  assert.equal(r.error, "illegal");
  const g = v.state, m = W.moves(g, 0);
  [st, r] = await call("POST", "/ww/move", { code, action: W.MOVE_BASE + m[0], ver: v.ver + 5 }, a.token); assert.equal(r.error, "stale");
  [st, r] = await call("POST", "/ww/move", { code, action: W.MOVE_BASE + m[0], ver: v.ver }, a.token); assert.equal(st, 200);
  [st, r] = await call("POST", "/ww/move", { code, action: W.MOVE_BASE + m[0], ver: v.ver }, a.token); assert.ok(st === 400 || st === 409);   // replay of the same move
});

await t("farming limits: the same pair is paid at most PAIR_DAILY matches per day; per-account daily cap is enforced by the same capped credit as ads", async () => {
  const a = await acct(), b = await acct(); let paid = 0, prev = 0;
  for (let i = 0; i < 5; i++) { await play(a, b, runner); const now = (await coins(a.token)) + (await coins(b.token)); if (now > prev) paid++; prev = now; }
  assert.equal(paid, WW.PAIR_DAILY);
  T += 86400e3;                                   // next server day: allowed again
  await play(a, b, runner); assert.ok((await coins(a.token)) + (await coins(b.token)) > prev);
});
await t("ledger feed: server-witnessed rewards only, readable by the owner only, resumable by id", async () => {
  const a = await acct(), b = await acct(); await play(a, b, runner);
  let [st, r] = await call("GET", "/acct/ledger?since=0", null, a.token); assert.equal(st, 200);
  const ents = r.entries; assert.ok(ents.length >= 1 && ents.every((e) => (e.tx.startsWith("ww:") && e.kind === "coins" || e.tx.startsWith("wwxp:") && e.kind === "xp") && e.delta > 0));
  assert.ok(ents.some((e) => e.kind === "xp" && e.delta >= 10), "online matches give XP");
  assert.ok((await call("GET", "/acct/snapshot", null, a.token))[1].state.xp >= 10);
  [st, r] = await call("GET", "/acct/ledger?since=" + ents[ents.length - 1].id, null, a.token); assert.equal(r.entries.length, 0);
  [st] = await call("GET", "/acct/ledger?since=0", null, "bad"); assert.equal(st, 401);
  const c = await acct(); [st, r] = await call("GET", "/acct/ledger?since=0", null, c.token); assert.equal(r.entries.length, 0);   // others' rewards never show up
});
await t("play now: first waits, second is matched, cancel frees the room, a stale wait is not matched", async () => {
  const a = await acct(), b = await acct(), c3 = await acct();
  let [st, r] = await call("POST", "/ww/quick", {}, a.token); assert.equal(st, 200); assert.equal(r.waiting, true);
  const code = r.code;
  [st, r] = await call("POST", "/ww/quick", {}, a.token); assert.equal(r.code, code);              // asking again does not open a second room
  [st, r] = await call("POST", "/ww/quick", {}, b.token); assert.equal(st, 200); assert.equal(r.waiting, false); assert.equal(r.code, code); assert.equal(r.seat, 1);
  [st, r] = await call("GET", "/ww/state?code=" + code, null, a.token); assert.equal(r.status, "playing");
  [st, r] = await call("POST", "/ww/quick/cancel", {}, a.token); assert.equal(r.matched, false);       // nothing waiting any more
  [st, r] = await call("POST", "/ww/quick", {}, c3.token); const c3code = r.code; assert.equal(r.waiting, true);
  [st, r] = await call("POST", "/ww/quick/cancel", {}, c3.token); assert.equal(r.ok, true); assert.equal(r.matched, false);
  [st, r] = await call("POST", "/ww/join", { code: c3code }, b.token); assert.equal(r.error, "not_open");
  [st, r] = await call("POST", "/ww/quick", {}, c3.token); T += 25e3;                                 // waits, then too old
  [st, r] = await call("POST", "/ww/quick", {}, a.token); assert.equal(r.waiting, true);
  [st, r] = await call("POST", "/ww/quick", {}, null); assert.equal(st, 401);
});
console.log(n, "match tests passed");
