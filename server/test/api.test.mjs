import { LIM } from "../src/snap.js";
LIM.OFFLINE_DAILY.coins = 0; LIM.OFFLINE_DAILY.diamonds = 0;   // these tests cover the strict mode (offline claims never become balance)
import { DatabaseSync } from "node:sqlite";
import { readFileSync } from "node:fs";
import assert from "node:assert/strict";
import { handleAccount } from "../src/api.js";
import { CFG as __CFG } from "../src/account.js"; __CFG.START_COINS = 0;   // older tests count exact balances from zero; the start grant has its own test in snap.test.mjs

function d1() {
  const s = new DatabaseSync(":memory:"); s.exec(readFileSync(new URL("../schema.sql", import.meta.url), "utf8"));
  return { prepare(q) { const st = s.prepare(q); return { bind(...a) { return {
    async first() { return st.get(...a) ?? null; }, async all() { return { results: st.all(...a) }; },
    async run() { const r = st.run(...a); return { meta: { changes: Number(r.changes) } }; } }; } }; } };
}
const env = { DB: d1(), GOOGLE_CLIENT_ID: "CID", jwksFetch: async () => ({ keys: [] }) };
const T0 = Date.UTC(2026, 10, 26, 12);
const call = async (method, path, body, tok) => { const r = await handleAccount(new Request("https://x" + path, { method, headers: { ...(tok ? { authorization: "Bearer " + tok } : {}), "cf-connecting-ip": "5.5.5.5" }, body: body ? JSON.stringify(body) : undefined }), env, T0); return [r.status, await r.json()]; };

let [st, c] = await call("POST", "/acct/create"); assert.equal(st, 200); assert.ok(c.token && c.recoveryCode);
[st] = await call("GET", "/acct/state"); assert.equal(st, 401);
[st, c.s] = await call("GET", "/acct/state", null, c.token); assert.equal(st, 200); assert.equal(c.s.state.coins, 0);
[st, c.e] = await call("POST", "/acct/events", { events: [{ seq: 1, tx: "m1", kind: "coins", delta: 500, source: "match" }] }, c.token);
assert.equal(c.e.results[0].status, "unverified_claim"); assert.equal(c.e.state.coins, 0);
[st, c.g] = await call("POST", "/acct/google", { idToken: "a.b.c" }); assert.equal(st, 401);
[st, c.r] = await call("POST", "/acct/rotate", {}, c.token); assert.equal(st, 200);
[st] = await call("GET", "/acct/state", null, c.token); assert.equal(st, 401);          // old token dead after rotation
[st, c.v] = await call("POST", "/acct/revoke", { all: true }, c.r.token); assert.equal(c.v.revoked, true);
[st] = await call("GET", "/acct/state", null, c.r.token); assert.equal(st, 401);
[st, c.l] = await call("POST", "/acct/login", { recoveryCode: c.recoveryCode }); assert.equal(st, 200);
[st] = await call("POST", "/acct/nope", {}, c.l.token); assert.equal(st, 404);
assert.equal(await handleAccount(new Request("https://x/ws/ABC"), env, T0), null);
console.log("api tests passed");
