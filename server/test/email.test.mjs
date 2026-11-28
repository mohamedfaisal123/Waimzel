import { DatabaseSync } from "node:sqlite";
import { readFileSync } from "node:fs";
import assert from "node:assert/strict";
import * as A from "../src/account.js";
import { CFG as __CFG } from "../src/account.js"; __CFG.START_COINS = 0;   // older tests count exact balances from zero; the start grant has its own test in snap.test.mjs

function d1() {
  const s = new DatabaseSync(":memory:"); s.exec(readFileSync(new URL("../schema.sql", import.meta.url), "utf8"));
  return { prepare(q) { const st = s.prepare(q); return { run: async () => { const r = st.run(); return { meta: { changes: Number(r.changes) } }; }, bind(...a) { return {
    async first() { return st.get(...a) ?? null; }, async all() { return { results: st.all(...a) }; },
    async run() { const r = st.run(...a); return { meta: { changes: Number(r.changes) } }; } }; } }; } };
}
const T0 = Date.UTC(2026, 10, 26, 12), IP = "1.2.3.4";
let n = 0; const t = async (name, f) => { await f(); n++; console.log("ok", name); };
const db = d1();
await t("register then sign in with the same account id", async () => {
  const r = await A.registerEmail(db, "Player@Example.com", "correct horse", IP, T0);
  assert.ok(r.account && r.token);
  const l = await A.signInEmail(db, " player@example.com ", "correct horse", IP, T0 + 1000);
  assert.equal(l.account, r.account); assert.ok(l.token && l.token !== r.token);
  assert.ok(await A.auth(db, l.token, T0 + 2000));
});
await t("wrong password, unknown email, duplicate email, bad input", async () => {
  assert.equal((await A.signInEmail(db, "player@example.com", "wrong pass 1", IP, T0)).error, "bad_login");
  assert.equal((await A.signInEmail(db, "nobody@example.com", "whatever12", IP, T0)).error, "bad_login");
  assert.equal((await A.registerEmail(db, "player@example.com", "another pass1", IP, T0)).error, "email_taken");
  assert.equal((await A.registerEmail(db, "not-an-email", "longenough1", IP, T0)).error, "bad_email");
  assert.equal((await A.registerEmail(db, "a@b.co", "short", IP, T0)).error, "bad_password");
});
await t("password is not stored in clear and the hash is salted", async () => {
  await A.registerEmail(db, "two@example.com", "correct horse", "9.9.9.9", T0);
  const rows = (await db.prepare("SELECT hash,salt FROM creds").bind().all()).results;
  assert.equal(rows.length, 2); assert.notEqual(rows[0].hash, rows[1].hash);
  for (const r of rows) assert.ok(!JSON.stringify(r).includes("correct horse"));
});
await t("sign-in is rate limited per email", async () => {
  let last; for (let i = 0; i < 12; i++) last = await A.signInEmail(db, "player@example.com", "bad password" + i, "5." + i + ".1.1", T0);
  assert.equal(last.error, "rate_limited");
});
console.log(n + " passed");
