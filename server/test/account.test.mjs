import { LIM } from "../src/snap.js";
LIM.OFFLINE_DAILY.coins = 0; LIM.OFFLINE_DAILY.diamonds = 0;   // these tests cover the strict mode (offline claims never become balance)
import { DatabaseSync } from "node:sqlite";
import { readFileSync } from "node:fs";
import assert from "node:assert/strict";
import * as A from "../src/account.js";
import { CFG as __CFG } from "../src/account.js"; __CFG.START_COINS = 0;   // older tests count exact balances from zero; the start grant has its own test in snap.test.mjs

// D1-shaped wrapper over node:sqlite for local tests only.
function d1() {
  const s = new DatabaseSync(":memory:"); s.exec(readFileSync(new URL("../schema.sql", import.meta.url), "utf8"));
  return { prepare(q) { const st = s.prepare(q); return { bind(...a) { return {
    async first() { return st.get(...a) ?? null; }, async all() { return { results: st.all(...a) }; },
    async run() { const r = st.run(...a); return { meta: { changes: Number(r.changes) } }; } }; } }; } };
}
const T0 = Date.UTC(2026, 10, 26, 12), IP = "1.2.3.4";
const b64u = (b) => Buffer.from(b).toString("base64url");
async function googleToken(over = {}) {
  const kp = await crypto.subtle.generateKey({ name: "RSASSA-PKCS1-v1_5", modulusLength: 2048, publicExponent: new Uint8Array([1, 0, 1]), hash: "SHA-256" }, true, ["sign", "verify"]);
  const jwk = await crypto.subtle.exportKey("jwk", kp.publicKey); jwk.kid = "k1";
  const head = b64u(JSON.stringify({ alg: "RS256", kid: "k1" }));
  const body = b64u(JSON.stringify({ iss: "https://accounts.google.com", aud: "CID", sub: "g-123", exp: T0 / 1000 + 3600, ...over }));
  const sig = b64u(await crypto.subtle.sign("RSASSA-PKCS1-v1_5", kp.privateKey, new TextEncoder().encode(head + "." + body)));
  return { tok: head + "." + body + "." + sig, jwks: { keys: [jwk] } };
}
let n = 0; const t = async (name, f) => { await f(); n++; console.log("ok", name); };

await t("google token: good, wrong audience, expired, tampered", async () => {
  const g = await googleToken();
  assert.deepEqual(await A.verifyGoogleIdToken(g.tok, g.jwks, "CID", T0), { sub: "g-123" });
  assert.equal(await A.verifyGoogleIdToken(g.tok, g.jwks, "OTHER", T0), null);
  assert.equal(await A.verifyGoogleIdToken(g.tok, g.jwks, "CID", T0 + 7200e3), null);
  const p = g.tok.split("."); p[1] = b64u(JSON.stringify({ iss: "https://accounts.google.com", aud: "CID", sub: "victim", exp: T0 / 1000 + 3600 }));
  assert.equal(await A.verifyGoogleIdToken(p.join("."), g.jwks, "CID", T0), null);
});
await t("google sign-in makes one account per Google id", async () => {
  const db = d1(), g = await googleToken();
  const a = await A.signInGoogle(db, g.tok, g.jwks, "CID", IP, T0), b = await A.signInGoogle(db, g.tok, g.jwks, "CID", IP, T0 + 1000);
  assert.equal(a.account, b.account); assert.notEqual(a.token, b.token);
});
await t("recovery code: entropy, stored hashed, wrong code fails, rate limit", async () => {
  const db = d1(), c = await A.createWithRecoveryCode(db, IP, T0);
  assert.equal(c.recoveryCode.replace(/-/g, "").length, 26);
  assert.equal(new Set([A.newRecoveryCode(), A.newRecoveryCode(), A.newRecoveryCode()]).size, 3);
  assert.equal((await db.prepare("SELECT count(*) n FROM accounts WHERE recovery_hash=?").bind(c.recoveryCode).first()).n, 0);
  assert.equal((await A.signInRecoveryCode(db, c.recoveryCode, IP, T0)).account, c.account);
  assert.equal((await A.signInRecoveryCode(db, "AAAAA-BBBBB", IP, T0)).error, "bad_code");
  let limited = false; for (let i = 0; i < 12; i++) if ((await A.signInRecoveryCode(db, "x", "9.9.9.9", T0)).error === "rate_limited") limited = true;
  assert.ok(limited);
});
await t("sessions: expiry, rotation, revocation", async () => {
  const db = d1(), c = await A.createWithRecoveryCode(db, IP, T0);
  assert.ok(await A.auth(db, c.token, T0 + 1000));
  assert.equal(await A.auth(db, c.token, T0 + A.CFG.SESSION_MS + 1), null);
  const t2 = await A.rotate(db, c.token, T0); assert.equal(await A.auth(db, c.token, T0), null); assert.ok(await A.auth(db, t2, T0));
  assert.equal(await A.auth(db, "x".repeat(64), T0), null);
  assert.ok(await A.revoke(db, t2, T0, true)); assert.equal(await A.auth(db, t2, T0), null);
});
await t("events: phone claims never change the trusted balance", async () => {
  const db = d1(), c = await A.createWithRecoveryCode(db, IP, T0);
  const r = await A.applyEvents(db, c.token, [{ seq: 1, tx: "match:1", kind: "coins", delta: 99999, source: "match" }, { seq: 2, tx: "xp:1", kind: "diamonds", delta: 5, source: "level" }], T0);
  assert.deepEqual(r.results.map((x) => x.status), ["unverified_claim", "unverified_claim"]);
  assert.equal(r.state.coins, 0); assert.equal(r.state.diamonds, 0);
});
await t("ads: server amount and daily cap per account, client amount ignored, next day resets", async () => {
  const db = d1(), c = await A.createWithRecoveryCode(db, IP, T0); let seq = 0; const ev = (tx, kind, delta) => ({ seq: ++seq, tx, kind, delta, source: "ad" });
  let r = await A.applyEvents(db, c.token, [1, 2, 3, 4, 5].map((i) => ev("ad:c" + i, "coins", 99999)), T0);
  assert.deepEqual(r.results.map((x) => x.status), ["applied", "applied", "applied", "applied", "cap_reached"]);
  assert.equal(r.state.coins, 400);
  r = await A.applyEvents(db, c.token, [1, 2, 3, 4, 5].map((i) => ev("ad:d" + i, "diamonds", 1)), T0);
  assert.deepEqual(r.results.map((x) => x.status), ["applied", "applied", "applied", "applied", "cap_reached"]); assert.equal(r.state.diamonds, 4);
  r = await A.applyEvents(db, c.token, [ev("ad:c1", "coins", 5)], T0);                    // same tx twice
  assert.equal(r.results[0].status, "duplicate"); assert.equal(r.state.coins, 400);
  r = await A.applyEvents(db, c.token, [ev("ad:c9", "coins", 5)], T0 + 86400e3);          // next server day
  assert.equal(r.results[0].status, "applied"); assert.equal(r.state.coins, 500);
  const other = await A.createWithRecoveryCode(db, IP, T0);                                // caps are per account
  r = await A.applyEvents(db, other.token, [{ seq: 1, tx: "ad:x", kind: "coins", delta: 1, source: "ad" }], T0);
  assert.equal(r.results[0].status, "applied");
});

await t("events: daily login is the server's amount, once per server day; replay, gap and order checks", async () => {
  const db = d1(), c = await A.createWithRecoveryCode(db, IP, T0), d = Math.floor(T0 / 86400e3);
  let r = await A.applyEvents(db, c.token, [{ seq: 1, tx: "login:" + d, kind: "coins", delta: 5, source: "login" }], T0);
  assert.equal(r.results[0].status, "applied"); assert.equal(r.state.coins, A.CFG.DAILY_LOGIN_COINS);
  r = await A.applyEvents(db, c.token, [{ seq: 1, tx: "login:" + d, kind: "coins", delta: 5, source: "login" }], T0);
  assert.equal(r.results[0].status, "stale_seq");
  r = await A.applyEvents(db, c.token, [{ seq: 2, tx: "login:" + d, kind: "coins", delta: 5, source: "login" }], T0);
  assert.equal(r.results[0].status, "duplicate"); assert.equal(r.state.coins, A.CFG.DAILY_LOGIN_COINS);
  r = await A.applyEvents(db, c.token, [{ seq: 9, tx: "z", kind: "coins", delta: 1, source: "match" }], T0);
  assert.equal(r.results[0].status, "gap");
  r = await A.applyEvents(db, c.token, [{ seq: 3, tx: "login:" + (d + 1), kind: "coins", delta: 5, source: "login" }], T0);   // wrong day id
  assert.equal(r.results[0].status, "unverified_claim");
});
await t("events: spend needs balance, applies once, balance never negative", async () => {
  const db = d1(), c = await A.createWithRecoveryCode(db, IP, T0);
  await A.creditVerified(db, c.account, "coins", 100, "ssv", "adssv:1", T0);
  assert.equal(await A.creditVerified(db, c.account, "coins", 100, "ssv", "adssv:1", T0), false);
  let r = await A.applyEvents(db, c.token, [{ seq: 1, tx: "outfit:2", kind: "coins", delta: -800, source: "spend" }], T0);
  assert.equal(r.results[0].status, "insufficient"); assert.equal(r.state.coins, 100);
  r = await A.applyEvents(db, c.token, [{ seq: 2, tx: "outfit:3", kind: "coins", delta: -60, source: "spend" }, { seq: 3, tx: "outfit:3", kind: "coins", delta: -60, source: "spend" }], T0);
  assert.deepEqual(r.results.map((x) => x.status), ["applied", "duplicate"]); assert.equal(r.state.coins, 40);
});
await t("events: unauthorized, bad batch, rate limit", async () => {
  const db = d1(), c = await A.createWithRecoveryCode(db, IP, T0);
  assert.equal((await A.applyEvents(db, "0".repeat(64), [{}], T0)).error, "unauthorized");
  assert.equal((await A.applyEvents(db, c.token, [], T0)).error, "bad_batch");
  let lim = false; for (let i = 0; i < 40; i++) if ((await A.applyEvents(db, c.token, [{ seq: 1, tx: "t" + i, kind: "coins", delta: 1, source: "match" }], T0)).error === "rate_limited") lim = true;
  assert.ok(lim);
});
console.log(n + " tests passed");
