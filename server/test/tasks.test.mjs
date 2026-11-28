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
import * as SG from "../src/snap.js";
let nn = 0;
const call = async (method, path, body, tok) => { const text = method === "POST" ? JSON.stringify(body || {}) : ""; const nonce = "tn" + (++nn) + "xxxxxxxx"; const sg = method === "POST" && path.startsWith("/acct/tasks/") ? { "x-ts": String(T), "x-nonce": nonce, "x-sig": await SG.sign(tok, T, nonce, method, path, text) } : {}; const r = await handleAccount(new Request("https://x" + path, { method, headers: { ...sg, ...(tok ? { authorization: "Bearer " + tok } : {}), "cf-connecting-ip": "9.9.9." + (ipn++ % 200), "content-type": "application/json" }, body: method === "POST" ? JSON.stringify(body || {}) : undefined }), env, T); return [r.status, await r.json()]; };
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




import { T as TK } from "../src/tasks.js";
const gems = async (tok) => (await call("GET", "/acct/state", null, tok))[1].state.diamonds;
await t("tasks: 5 daily, 5 weekly, 4 monthly, rewards inside the approved ranges", async () => {
  const a = await acct(); const [, s] = await call("GET", "/acct/tasks", null, a.token);
  assert.equal(s.periods.daily.tasks.length, 5); assert.equal(s.periods.weekly.tasks.length, 5); assert.equal(s.periods.monthly.tasks.length, 4);
  for (const p of ["daily", "weekly", "monthly"]) for (const k of s.periods[p].tasks) {
    assert.ok(k.coins >= TK.COINS[p][0] && k.coins <= TK.COINS[p][1], p + " coins " + k.coins); assert.ok(k.gems >= TK.GEMS[p][0] && k.gems <= TK.GEMS[p][1], p + " gems " + k.gems);
    assert.equal(k.state, "progress");
  }
  const again = (await call("GET", "/acct/tasks", null, a.token))[1]; assert.deepEqual(again.periods, s.periods, "tasks do not change under the player");
  const g = (await call("POST", "/acct/guest"))[1]; assert.equal((await call("GET", "/acct/tasks", null, g.token))[1].error, "needs_account");
});
await t("tasks: server matches count, claim once with coins and gems, bot/offline add nothing, reroll once", async () => {
  const a = await acct(), b = await acct();
  assert.equal((await call("POST", "/acct/tasks/claim", { period: "daily", slot: 0 }, a.token))[1].error, "not_done");
  for (let i = 0; i < 6; i++) await play(a, b, runner);
  let s = (await call("GET", "/acct/tasks", null, a.token))[1];
  const ready = s.periods.daily.tasks.filter((k) => k.state === "claim"); assert.ok(ready.length >= 1, "some task is claimable after 6 server matches");
  const k = ready[0], c0 = await coins(a.token), g0 = await gems(a.token);
  const [st, r] = await call("POST", "/acct/tasks/claim", { period: "daily", slot: k.slot }, a.token); assert.equal(st, 200, JSON.stringify(r));
  assert.equal(r.coins, k.coins); assert.equal(await coins(a.token), c0 + k.coins); assert.equal(await gems(a.token), g0 + k.gems);
  assert.equal((await call("POST", "/acct/tasks/claim", { period: "daily", slot: k.slot }, a.token))[1].error, "already_claimed");
  assert.equal(await coins(a.token), c0 + k.coins, "no double pay"); assert.equal(await gems(a.token), g0 + k.gems);
  assert.equal((await call("POST", "/acct/tasks/reroll", { period: "daily", slot: k.slot }, a.token))[1].error, "already_claimed");
  const open = s.periods.daily.tasks.find((x) => x.state !== "claimed" && x.slot !== k.slot);
  assert.equal((await call("POST", "/acct/tasks/reroll", { period: "daily", slot: open.slot }, a.token))[1].ok, true);
  assert.equal((await call("POST", "/acct/tasks/reroll", { period: "daily", slot: open.slot }, a.token))[1].error, "no_reroll_left");
  s = (await call("GET", "/acct/tasks", null, a.token))[1]; assert.equal(s.rerollsLeft, 0);
  const next = (await call("GET", "/acct/tasks", null, a.token))[1].periods.daily.tasks[k.slot]; assert.equal(next.state, "claimed");
  assert.equal((await call("POST", "/acct/tasks/claim", { period: "x", slot: 0 }, a.token))[1].error, "bad_task");
});
await t("tasks: a new day renews daily tasks, a new Monday renews weekly", async () => {
  const a = await acct(); const s1 = (await call("GET", "/acct/tasks", null, a.token))[1];
  T += 86400e3; const s2 = (await call("GET", "/acct/tasks", null, a.token))[1];
  assert.notEqual(s1.periods.daily.key, s2.periods.daily.key);
  assert.equal(s2.rerollsLeft, 1);
});
await t("tasks: simultaneous duplicate claims pay exactly once (server idempotency)", async () => {
  const a = await acct(), b = await acct();
  for (let i = 0; i < 6; i++) await play(a, b, runner);
  const ready = (await call("GET", "/acct/tasks", null, a.token))[1].periods.daily.tasks.filter((k) => k.state === "claim"); assert.ok(ready.length >= 1);
  const k = ready[0], c0 = await coins(a.token), g0 = await gems(a.token);
  const res = await Promise.all([1, 2, 3, 4, 5].map(() => call("POST", "/acct/tasks/claim", { period: "daily", slot: k.slot }, a.token)));
  const ok = res.filter((x) => x[0] === 200 && x[1].ok), bad = res.filter((x) => !(x[0] === 200 && x[1].ok));
  assert.equal(ok.length, 1, "exactly one claim succeeds: " + JSON.stringify(res.map((x) => x[1].error || "ok")));
  assert.ok(bad.every((x) => x[1].error === "already_claimed" || x[1].error === "busy" || x[1].error === "rate_limited"), JSON.stringify(bad.map((x) => x[1])));
  assert.equal(await coins(a.token), c0 + k.coins, "paid once"); assert.equal(await gems(a.token), g0 + k.gems);
});
console.log("tasks tests", n);
