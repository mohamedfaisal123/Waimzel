import { DatabaseSync } from "node:sqlite";
import { readFileSync } from "node:fs";
import assert from "node:assert/strict";
import * as A from "../src/account.js";
import { handleAccount } from "../src/api.js";
import { CFG as __CFG } from "../src/account.js"; __CFG.START_COINS = 0;   // older tests count exact balances from zero; the start grant has its own test in snap.test.mjs
function d1() {
  const s = new DatabaseSync(":memory:"); s.exec(readFileSync(new URL("../schema.sql", import.meta.url), "utf8"));
  return { prepare(q) { const st = s.prepare(q); return { run: async () => { const r = st.run(); return { meta: { changes: Number(r.changes) } }; }, bind(...a) { return {
    async first() { return st.get(...a) ?? null; }, async all() { return { results: st.all(...a) }; },
    async run() { const r = st.run(...a); return { meta: { changes: Number(r.changes) } }; } }; } }; } };
}
const T0 = Date.UTC(2026, 10, 26, 12), IP = "1.2.3.4";
let n = 0; const t = async (name, f) => { await f(); n++; console.log("ok", name); };
const db = d1(); const sent = []; const env = { DB: db, mailFetch: async (to, s, text) => { sent.push({ to, text }); return true; } };
const last = () => sent[sent.length - 1].text.match(/\d{6}/)[0];
const reg = await A.registerEmail(db, "p@example.com", "first pass 1", IP, T0);
await t("no mail key: unavailable, nothing sent", async () => {
  assert.equal((await A.sendVerify(db, {}, reg.token, IP, T0)).error, "mail_unavailable");
  assert.equal((await A.sendReset(db, {}, "p@example.com", IP, T0)).error, "mail_unavailable");
  assert.equal(A.mailAvailable({}), false); assert.equal(A.mailAvailable(env), true);
});
await t("verify: wrong code fails, right code verifies, code is single use", async () => {
  assert.equal((await A.emailStatus(db, reg.token, T0)).verified, false);
  assert.ok((await A.sendVerify(db, env, reg.token, IP, T0)).ok);
  assert.equal((await A.confirmVerify(db, reg.token, "000000" === last() ? "111111" : "000000", T0 + 1000)).error, "bad_code");
  const c = last();
  assert.ok((await A.confirmVerify(db, reg.token, c, T0 + 2000)).verified);
  assert.equal((await A.confirmVerify(db, reg.token, c, T0 + 3000)).error, "bad_code");
  assert.equal((await A.emailStatus(db, reg.token, T0)).verified, true);
});
await t("code expires after 15 minutes and locks after 5 wrong tries", async () => {
  await A.sendReset(db, env, "p@example.com", IP, T0);
  assert.equal((await A.confirmReset(db, "p@example.com", last(), "new pass 123", IP, T0 + 16 * 60e3)).error, "bad_code");
  await A.sendReset(db, env, "p@example.com", "5.5.5.5", T0 + 20 * 60e3);
  const good = last(), bad = good === "123456" ? "654321" : "123456";
  for (let i = 0; i < 5; i++) await A.confirmReset(db, "p@example.com", bad, "new pass 123", IP, T0 + 20 * 60e3 + i);
  assert.equal((await A.confirmReset(db, "p@example.com", good, "new pass 123", IP, T0 + 20 * 60e3 + 9)).error, "bad_code");
});
await t("reset: old password stops, new works, old sessions die, unknown email sends nothing", async () => {
  const before = sent.length;
  assert.ok((await A.sendReset(db, env, "nobody@example.com", "6.6.6.6", T0 + 30 * 60e3)).ok);
  assert.equal(sent.length, before);
  await A.sendReset(db, env, "p@example.com", "7.7.7.7", T0 + 40 * 60e3);
  const r = await A.confirmReset(db, "p@example.com", last(), "new pass 123", IP, T0 + 41 * 60e3);
  assert.ok(r.token && r.account === reg.account);
  assert.equal(await A.auth(db, reg.token, T0 + 42 * 60e3), null);
  assert.equal((await A.signInEmail(db, "p@example.com", "first pass 1", IP, T0 + 43 * 60e3)).error, "bad_login");
  assert.ok((await A.signInEmail(db, "p@example.com", "new pass 123", IP, T0 + 44 * 60e3)).token);
});
await t("HTTP routes answer 503 without a key and 200 status", async () => {
  const q = (p, m, b) => handleAccount(new Request("https://x" + p, { method: m, body: b ? JSON.stringify(b) : undefined }), { DB: db }, T0 + 50 * 60e3);
  assert.equal((await (await q("/acct/mail/status", "GET")).json()).available, false);
  assert.equal((await q("/acct/email/reset/send", "POST", { email: "p@example.com" })).status, 503);
});
console.log(n, "passed");
