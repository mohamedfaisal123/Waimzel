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



import { INV } from "../src/invite.js";
const gems = async (tok) => (await call("GET", "/acct/state", null, tok))[1].state.diamonds;
await t("invite: code stable, refusals, reward only after the invitee finishes a server match, paid once with gems", async () => {
  const a = await acct(), b = await acct(), g = (await call("POST", "/acct/guest"))[1];
  const [, m1] = await call("GET", "/acct/invite", null, a.token), [, m2] = await call("GET", "/acct/invite", null, a.token);
  assert.equal(m1.code.length, 7); assert.equal(m1.code, m2.code); assert.equal(m1.reward.inviter, 1000); assert.equal(m1.reward.inviterGems, 10);
  assert.equal((await call("GET", "/acct/invite", null, g.token))[1].error, "needs_account");
  assert.equal((await call("POST", "/acct/invite/redeem", { code: m1.code }, a.token))[1].error, "own_code");
  assert.equal((await call("POST", "/acct/invite/redeem", { code: "ZZZZZZZ" }, b.token))[1].error, "bad_code");
  const cb = await coins(b.token), ca = await coins(a.token), gb = await gems(b.token), ga = await gems(a.token);
  const [, r] = await call("POST", "/acct/invite/redeem", { code: m1.code.toLowerCase() }, b.token); assert.equal(r.ok, true); assert.equal(r.paid, 0);
  assert.equal((await call("POST", "/acct/invite/redeem", { code: m1.code }, b.token))[1].error, "already_used");
  assert.equal(await coins(b.token), cb, "nothing before a match"); assert.equal(await coins(a.token), ca);
  const c = await acct(); await play(b, c, runner);                         // b plays a real match against someone else
  const [, st] = await call("GET", "/acct/invite", null, a.token); assert.equal(st.rewarded, 1);
  assert.ok(await coins(a.token) >= ca + 1000 && await gems(a.token) === ga + 10, "inviter paid");
  assert.ok(await coins(b.token) >= cb + 500 + 20 - 20 && await gems(b.token) === gb + 5, "invitee paid");
  const ca2 = await coins(a.token); await call("GET", "/acct/invite", null, a.token); await call("GET", "/acct/state", null, a.token); assert.equal(await coins(a.token), ca2, "never paid twice");
});
await t("invite: a match against the inviter does not unlock the reward; same network gets one reward per week; reward cap", async () => {
  const a = await acct(), b = await acct(), c = await acct(), d = await acct(), e = await acct();
  const code = (await call("GET", "/acct/invite", null, a.token))[1].code;
  await call("POST", "/acct/invite/redeem", { code }, b.token);
  const ga = await gems(a.token); await play(a, b, runner); await call("GET", "/acct/invite", null, a.token);
  assert.equal(await gems(a.token), ga, "playing the inviter does not count");
  await play(b, c, runner); await call("GET", "/acct/invite", null, a.token); assert.equal(await gems(a.token), ga + 10, "now it counts");
  // same network (the test helper uses rotating IPs, so force the same one by hand)
  await env.DB.prepare("UPDATE invite_uses SET ip='X' WHERE invitee=?").bind(b.account).run();
  await call("POST", "/acct/invite/redeem", { code }, d.token); await env.DB.prepare("UPDATE invite_uses SET ip='X' WHERE invitee=?").bind(d.account).run();
  await play(d, e, runner); await call("GET", "/acct/invite", null, a.token); assert.equal(await gems(a.token), ga + 10, "same network, no second reward");
  assert.equal((await env.DB.prepare("SELECT paid FROM invite_uses WHERE invitee=?").bind(d.account).first()).paid, 2);
});
await t("invite: late account refused", async () => {
  const a = await acct(), b = await acct(); const code = (await call("GET", "/acct/invite", null, a.token))[1].code;
  T += 8 * 86400e3; assert.equal((await call("POST", "/acct/invite/redeem", { code }, b.token))[1].error, "too_late");
});
await t("invite: 48 hours from account creation on the server, status flag follows", async () => {
  const a = await acct(); const code = (await call("GET", "/acct/invite", null, a.token))[1].code;
  const b = await acct(), c = await acct();
  assert.equal((await call("GET", "/acct/invite", null, b.token))[1].canRedeem, true);
  T += 47 * 3600e3;
  assert.equal((await call("GET", "/acct/invite", null, b.token))[1].canRedeem, true);
  assert.equal((await call("POST", "/acct/invite/redeem", { code, firstRun: 1 }, b.token))[1].ok, true, "47h: accepted, client time ignored");
  assert.equal((await call("GET", "/acct/invite", null, b.token))[1].canRedeem, false, "used: no more option");
  T += 2 * 3600e3;   // c is now 49h old
  assert.equal((await call("GET", "/acct/invite", null, c.token))[1].canRedeem, false);
  assert.equal((await call("POST", "/acct/invite/redeem", { code }, c.token))[1].error, "too_late");
  const d = await acct(); assert.equal((await call("GET", "/acct/invite", null, d.token))[1].canRedeem, true);
});
console.log("invite tests", n);
