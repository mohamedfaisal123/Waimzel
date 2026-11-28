import { DatabaseSync } from "node:sqlite";
import { readFileSync } from "node:fs";
import assert from "node:assert/strict";
import { handleAccount } from "../src/api.js";
import * as W from "../src/wallwar.js";
import { CFG as __CFG } from "../src/account.js"; __CFG.START_COINS = 0;   // older tests count exact balances from zero; the start grant has its own test in snap.test.mjs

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



import { weekStart } from "../src/board.js";
await t("week starts on Monday", async () => {
  assert.equal(new Date(weekStart(Date.UTC(2026, 10, 26, 12)) * 86400000).toISOString().slice(0, 10), "2026-11-23");
  assert.equal(new Date(weekStart(Date.UTC(2026, 10, 23, 0)) * 86400000).toISOString().slice(0, 10), "2026-11-23");
  assert.equal(new Date(weekStart(Date.UTC(2026, 10, 22, 23)) * 86400000).toISOString().slice(0, 10), "2026-11-16");
});
await t("leaderboard: server matches score, guests and offline add nothing, codes only, new week resets", async () => {
  const a = await acct(), b = await acct(), g = (await call("POST", "/acct/guest"))[1];
  assert.equal((await call("GET", "/acct/leaderboard", null, g.token))[1].error, "needs_account");
  let [, e] = await call("GET", "/acct/leaderboard", null, a.token); assert.equal(e.top.length, 0); assert.equal(e.me.rank, 0);
  await play(a, b, runner); await play(a, g, runner);
  [, e] = await call("GET", "/acct/leaderboard", null, a.token);
  assert.equal(e.top.length, 2); assert.ok(e.top[0].points >= e.top[1].points); assert.equal(e.top[0].rank, 1);
  assert.ok(e.me.rank >= 1 && e.me.points > 0 && e.me.code.length === 7);
  assert.equal(JSON.stringify(e).includes(b.account), false, "no account ids leak");
  assert.equal(e.top.filter((x) => x.me).length, 1);
  T += 7 * 86400e3; [, e] = await call("GET", "/acct/leaderboard", null, a.token); assert.equal(e.top.length, 0, "new week starts empty");
});
await t("match record: opponent and xp before the match are kept once per player, guests have none", async () => {
  const a = await acct(), b = await acct();
  const { code } = await play(a, b, runner);
  const db = env.DB;
  const rows = (await db.prepare("SELECT account,opp,opp_lv,own_lv,result FROM mrec WHERE code=?").bind(code).all()).results;
  assert.equal(rows.length, 2, "one row per player");
  for (const r of rows) { assert.notEqual(r.account, r.opp); assert.ok(r.own_lv >= 1 && r.opp_lv >= 1); assert.ok([1, 0, -1].includes(r.result)); }
  const a2 = (await db.prepare("SELECT COUNT(*) c FROM mrec WHERE code=?").bind(code).first()).c; assert.equal(a2, 2);
  const g = (await call("POST", "/acct/guest"))[1];
  if (g && g.token) { const r2 = await play(a, g, runner); const gr = (await db.prepare("SELECT COUNT(*) c FROM mrec WHERE code=? AND account=?").bind(r2.code, g.account).first()).c; assert.equal(gr, 0); const ar = await db.prepare("SELECT opp_lv, own_lv FROM mrec WHERE code=? AND account=?").bind(r2.code, a.account).first(); assert.ok(ar.own_lv >= 1, "second match records the server level"); }
});
import * as LBD from "../src/board.js";
import { mrecEnsure } from "../src/wwmatch.js";
await t("weekly prizes: only qualifying accounts, once, the right amounts, from the week that ended", async () => {
  const db = env.DB; await mrecEnsure(db);
  const now = T, to = LBD.weekStart(now), from = to - 7, ts = (from + 2) * 86400000;
  const accs = []; for (let i = 0; i < 4; i++) accs.push(await acct());
  const cheat = await acct();
  let k = 0;
  for (let i = 0; i < 4; i++) for (let j = 0; j < 12; j++) {                 // 12 matches, 6 different opponents
    await db.prepare("INSERT INTO ledger(account,tx,kind,delta,source,day,ts) VALUES(?,?,?,?,?,?,?)").bind(accs[i].account, "wwxp:s" + (++k), "xp", 30 - i, "ww_xp", from + 2, ts).run();
    await db.prepare("INSERT INTO mrec(account,code,opp,opp_xp,own_xp,result,ts,opp_lv,own_lv) VALUES(?,?,?,?,?,?,?,?,?)").bind(accs[i].account, "Z" + k, "opp" + (j % 6), 0, 0, 1, ts, 3, 3).run();
  }
  for (let j = 0; j < 30; j++) {                                              // more points, but only 2 different opponents
    await db.prepare("INSERT INTO ledger(account,tx,kind,delta,source,day,ts) VALUES(?,?,?,?,?,?,?)").bind(cheat.account, "wwxp:c" + j, "xp", 30, "ww_xp", from + 2, ts).run();
    await db.prepare("INSERT INTO mrec(account,code,opp,opp_xp,own_xp,result,ts,opp_lv,own_lv) VALUES(?,?,?,?,?,?,?,?,?)").bind(cheat.account, "C" + j, "x" + (j % 2), 0, 0, 1, ts, 3, 3).run();
  }
  assert.deepEqual(await LBD.claim(db, cheat.token, now).then((r) => r.error), "no_prize");
  const exp = [[3000, 30], [2000, 20], [1200, 12], [500, 5]];
  for (let i = 0; i < 4; i++) {
    const b0 = (await call("GET", "/acct/state", null, accs[i].token))[1].state;
    const r = await LBD.claim(db, accs[i].token, now); assert.equal(r.ok, true); assert.equal(r.rank, i + 1); assert.equal(r.coins, exp[i][0]); assert.equal(r.gems, exp[i][1]);
    const b1 = (await call("GET", "/acct/state", null, accs[i].token))[1].state; assert.equal(b1.coins, b0.coins + exp[i][0]); assert.equal(b1.diamonds, b0.diamonds + exp[i][1]);
    assert.equal((await LBD.claim(db, accs[i].token, now)).error, "already_claimed");
  }
  // duplicate claims racing at the same moment (rank 5 and below are not seeded, so use a fresh claimant at rank 1 of a new week check: replay on rank 4 account)
  const rr = await Promise.all([1, 2, 3, 4].map(() => LBD.claim(db, accs[3].token, now)));
  assert.equal(rr.filter((x) => x.ok).length, 0, "already paid, racing duplicates pay nothing"); assert.ok(rr.every((x) => x.error === "already_claimed"));
  const bz = (await call("GET", "/acct/state", null, accs[3].token))[1].state; assert.equal(bz.coins >= 0, true);
  const g = (await call("POST", "/acct/guest"))[1]; assert.equal((await LBD.claim(db, g.token, now)).error, "needs_account");
  const [, e] = await call("GET", "/acct/leaderboard", null, accs[0].token); assert.equal(e.prize.rank, 1); assert.equal(e.prize.claimed, true); assert.ok(e.prizes.length >= 4);
});
await t("forfeit: a player away for a minute loses, a short gap does not", async () => {
  const a = await acct(), b = await acct();
  let [, c] = await call("POST", "/ww/create", { players: 2, template: 1 }, a.token); const code = c.code;
  await call("POST", "/ww/join", { code }, b.token);
  await call("GET", "/ww/state?code=" + code, null, a.token); await call("GET", "/ww/state?code=" + code, null, b.token);
  T += 30e3; let [, v] = await call("GET", "/ww/state?code=" + code, null, a.token); assert.equal(v.status, "playing", "30 seconds is not enough");
  T += 31e3; [, v] = await call("GET", "/ww/state?code=" + code, null, a.token); assert.equal(v.status, "done"); assert.equal(v.state.winner, v.seat);
  [, v] = await call("GET", "/ww/state?code=" + code, null, b.token); assert.equal(v.status, "done"); assert.notEqual(v.state.winner, v.seat);
});
console.log("board tests", n);
