import { DatabaseSync } from "node:sqlite";
import { readFileSync } from "node:fs";
import assert from "node:assert/strict";
import { handleAccount } from "../src/api.js";
function d1() {
  const s = new DatabaseSync(":memory:"); s.exec(readFileSync(new URL("../schema.sql", import.meta.url), "utf8"));
  return { prepare(q) { const st = s.prepare(q); return { bind(...a) { return {
    async first() { return st.get(...a) ?? null; }, async all() { return { results: st.all(...a) }; },
    async run() { const r = st.run(...a); return { meta: { changes: Number(r.changes) } }; } }; } }; }, raw: s };
}
const env = { DB: d1(), GOOGLE_CLIENT_ID: "CID", jwksFetch: async () => ({ keys: [] }) };
const T0 = Date.UTC(2026, 10, 26, 12);
const call = async (m, p, b, t) => { const r = await handleAccount(new Request("https://x" + p, { method: m, headers: { ...(t ? { authorization: "Bearer " + t } : {}), "content-type": "application/json" }, body: b ? JSON.stringify(b) : undefined }), env, T0); return [r.status, await r.json()]; };
let [st, c] = await call("POST", "/acct/create"); assert.equal(st, 200);
[st] = await call("POST", "/acct/delete", {}, c.token); assert.equal(st, 400);                 // needs the confirm word
[st] = await call("GET", "/acct/state", null, c.token); assert.equal(st, 200);
[st, c.d] = await call("POST", "/acct/delete", { confirm: "DELETE" }, c.token); assert.equal(st, 200); assert.equal(c.d.deleted, true);
[st] = await call("GET", "/acct/state", null, c.token); assert.equal(st, 401);                  // token dead
[st] = await call("POST", "/acct/login", { recoveryCode: c.recoveryCode }); assert.notEqual(st, 200);   // recovery code dead
assert.equal(env.DB.raw.prepare("SELECT count(*) n FROM accounts").get().n, 0);
[st] = await call("POST", "/acct/delete", { confirm: "DELETE" }, c.token); assert.equal(st, 401);
console.log("delete tests passed");
