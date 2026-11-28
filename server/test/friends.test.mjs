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




const code = async (x) => (await call("GET", "/acct/invite", null, x.token))[1].code;
await t("friends: ask, accept, list shows codes only, cross-ask accepts, remove", async () => {
  const a = await acct(), b = await acct(), c = await acct(), g = (await call("POST", "/acct/guest"))[1];
  const ca = await code(a), cb = await code(b), cc = await code(c);
  assert.equal((await call("GET", "/acct/friends", null, g.token))[1].error, "needs_account");
  assert.equal((await call("POST", "/acct/friends/add", { code: ca }, a.token))[1].error, "own_code");
  assert.equal((await call("POST", "/acct/friends/add", { code: "ZZZZZZZ" }, a.token))[1].error, "bad_code");
  assert.equal((await call("POST", "/acct/friends/add", { code: cb }, a.token))[1].status, "asked");
  assert.equal((await call("POST", "/acct/friends/add", { code: cb }, a.token))[1].error, "already_asked");
  let l = (await call("GET", "/acct/friends", null, b.token))[1]; assert.deepEqual(l.incoming, [{ code: ca }]); assert.equal(l.friends.length, 0);
  assert.equal(JSON.stringify(l).includes(a.account), false, "no account ids leak");
  assert.equal((await call("POST", "/acct/friends/accept", { code: cc }, b.token))[1].error, "no_request");
  assert.equal((await call("POST", "/acct/friends/accept", { code: ca }, b.token))[1].ok, true);
  l = (await call("GET", "/acct/friends", null, a.token))[1]; assert.equal(l.friends.length, 1); assert.equal(l.friends[0].code, cb);
  assert.equal((await call("POST", "/acct/friends/add", { code: ca }, b.token))[1].error, "already_friends");
  assert.equal((await call("POST", "/acct/friends/add", { code: cc }, c.token))[1].error, "own_code");
  assert.equal((await call("POST", "/acct/friends/add", { code: cc }, b.token))[1].status, "asked");
  assert.equal((await call("POST", "/acct/friends/add", { code: cb }, c.token))[1].status, "friends");   // they had asked me: accepted
  assert.equal((await call("POST", "/acct/friends/remove", { code: cb }, a.token))[1].ok, true);
  assert.equal((await call("GET", "/acct/friends", null, a.token))[1].friends.length, 0);
  assert.equal((await call("POST", "/acct/friends/remove", { code: cb }, a.token))[1].error, "not_found");
  assert.equal((await call("GET", "/acct/friends", null, b.token))[1].friends.length, 1);
});
console.log("friends tests", n);
