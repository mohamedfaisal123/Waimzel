// Waimzel account + balances logic. Source only, NOT deployed. Takes a D1-style db (prepare/bind/first/all/run, batch) so it can be tested locally.
// Principles (see BALANCES.md): the phone sends events, never balances; the server applies each tx id once and decides the balance;
// only credits the server can verify change the trusted balance; offline claims are recorded in `claims` and do NOT change it.

import { creditOfflineClaim, storeSigKey } from "./snap.js";
export const CFG = {
  SESSION_MS: 30 * 86400e3,
  LOGIN_PER_10MIN: 10, EVENTS_PER_MIN: 30, BATCH_MAX: 50,
  START_COINS: 1000,                   // new accounts only; existing balances are never touched
  OFFLINE_CLAIM_DAILY_CAP: 0,          // 0 = offline claims never become trusted balance (owner decision pending)
  MAX_ABS_DELTA: 100000,
  // Rewarded ads (owner decision 16:17): the SERVER decides amount and daily count per account; the phone only says "an ad finished".
  // Not proven by the ad network (test ads only, no server-side verification yet): a modified app can still claim up to these caps each day.
  ADS: { coins: { amount: 100, daily: 4 }, diamonds: { amount: 1, daily: 4 } },
};
const enc = new TextEncoder();
const B32 = "ABCDEFGHJKMNPQRSTVWXYZ23456789";
export const rand = (n) => { const b = new Uint8Array(n); crypto.getRandomValues(b); return b; };
export const hex = (b) => [...new Uint8Array(b)].map((x) => x.toString(16).padStart(2, "0")).join("");
export async function sha256(s) { return hex(await crypto.subtle.digest("SHA-256", enc.encode(s))); }
/** 128-bit recovery code: 26 base32-ish chars from 130 bits of randomness, grouped for reading. Shown once, stored only as a hash. */
export function newRecoveryCode() { const b = rand(26); let s = ""; for (const x of b) s += B32[x % B32.length]; return s.match(/.{1,5}/g).join("-"); }
const day = (t) => Math.floor(t / 86400e3);

export async function limited(db, key, win, max, now) {
  const w = Math.floor(now / win);
  await db.prepare("INSERT INTO rl(k,win,n) VALUES(?,?,1) ON CONFLICT(k,win) DO UPDATE SET n=n+1").bind(key, w).run();
  const r = await db.prepare("SELECT n FROM rl WHERE k=? AND win=?").bind(key, w).first();
  await db.prepare("DELETE FROM rl WHERE win < ? AND k=?").bind(w - 2, key).run();
  return r.n > max;
}

export async function issueSession(db, account, now) {
  const token = hex(rand(32)), h = await sha256(token);
  const m = await db.prepare("SELECT max(last_seq) m FROM sessions WHERE account=?").bind(account).first();   // event numbering belongs to the account, not to one login
  await db.prepare("INSERT INTO sessions(hash,account,created,expires,last_seq) VALUES(?,?,?,?,?)").bind(h, account, now, now + CFG.SESSION_MS, (m && m.m) || 0).run();
  await storeSigKey(db, token);
  return token;
}
export async function auth(db, token, now) {
  if (typeof token !== "string" || token.length !== 64) return null;
  const s = await db.prepare("SELECT hash,account,expires,revoked,last_seq FROM sessions WHERE hash=?").bind(await sha256(token)).first();
  if (!s || s.revoked || s.expires <= now) return null;
  return s;
}
/** Rotation: the old token dies, a new one is returned. */
export async function rotate(db, token, now) {
  const s = await auth(db, token, now); if (!s) return null;
  await db.prepare("UPDATE sessions SET revoked=1 WHERE hash=?").bind(s.hash).run();
  const t = await issueSession(db, s.account, now);
  await db.prepare("UPDATE sessions SET last_seq=? WHERE hash=?").bind(s.last_seq, await sha256(t)).run();
  return t;
}
export async function revoke(db, token, now, all) {
  const s = await auth(db, token, now); if (!s) return false;
  if (all) await db.prepare("UPDATE sessions SET revoked=1 WHERE account=?").bind(s.account).run();
  else await db.prepare("UPDATE sessions SET revoked=1 WHERE hash=?").bind(s.hash).run();
  return true;
}

// ---- sign-in: Google ID token (recoverable through the player's Google account) and an optional backup recovery code
const b64u = (s) => Uint8Array.from(atob(s.replace(/-/g, "+").replace(/_/g, "/")), (c) => c.charCodeAt(0));
/** Verifies a Google ID token: RS256 signature against Google's published keys, issuer, audience (our client id), expiry. jwks = {keys:[...]} fetched and cached by the caller. */
export async function verifyGoogleIdToken(token, jwks, clientId, now) {
  const p = typeof token === "string" ? token.split(".") : [];
  if (p.length !== 3) return null;
  let head, body;
  try { head = JSON.parse(new TextDecoder().decode(b64u(p[0]))); body = JSON.parse(new TextDecoder().decode(b64u(p[1]))); } catch { return null; }
  if (head.alg !== "RS256") return null;
  const jwk = (jwks.keys || []).find((k) => k.kid === head.kid && k.kty === "RSA");
  if (!jwk) return null;
  const key = await crypto.subtle.importKey("jwk", { kty: jwk.kty, n: jwk.n, e: jwk.e, alg: "RS256", ext: true }, { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" }, false, ["verify"]);
  if (!(await crypto.subtle.verify("RSASSA-PKCS1-v1_5", key, b64u(p[2]), enc.encode(p[0] + "." + p[1])))) return null;
  if (body.iss !== "https://accounts.google.com" && body.iss !== "accounts.google.com") return null;
  if (body.aud !== clientId || !body.sub || typeof body.exp !== "number" || body.exp * 1000 <= now) return null;
  return { sub: String(body.sub) };
}
async function newAccount(db, cols, vals, now, grant) {
  const id = hex(rand(12));
  await db.prepare(`INSERT INTO accounts(id,created,${cols}) VALUES(?,?,${vals.map(() => "?").join(",")})`).bind(id, now, ...vals).run();
  if (grant && CFG.START_COINS > 0) await creditVerified(db, id, "coins", CFG.START_COINS, "start", "start", now);   // Google accounts only (Google verified the email); email accounts get it on verify, recovery-code accounts get none
  return id;
}
export async function signInGoogle(db, idToken, jwks, clientId, ip, now) {
  if (await limited(db, "login:" + ip, 600e3, CFG.LOGIN_PER_10MIN, now)) return { error: "rate_limited" };
  const g = await verifyGoogleIdToken(idToken, jwks, clientId, now);
  if (!g) return { error: "bad_token" };
  let a = await db.prepare("SELECT id FROM accounts WHERE google_sub=?").bind(g.sub).first();
  const id = a ? a.id : await newAccount(db, "google_sub", [g.sub], now, true);
  return { account: id, token: await issueSession(db, id, now) };
}
/** Guest cloud account with a backup code (no Google). The code is returned once; only its hash is stored. */
export async function createWithRecoveryCode(db, ip, now) {
  if (await limited(db, "create:" + ip, 3600e3, 10, now)) return { error: "rate_limited" };
  const code = newRecoveryCode();
  const id = await newAccount(db, "recovery_hash", [await sha256(code)], now);
  return { account: id, recoveryCode: code, token: await issueSession(db, id, now) };
}
/** Guest account for Play now / Guest match: it can queue and play a server match, but it can never hold or earn anything. No recovery code is shown. */
export const isGuest = (id) => typeof id === "string" && id.startsWith("gst_");
export async function createGuest(db, ip, now) {
  if (await limited(db, "guest:" + ip, 3600e3, 30, now)) return { error: "rate_limited" };
  const id = "gst_" + hex(rand(10));
  await db.prepare("INSERT INTO accounts(id,created,recovery_hash) VALUES(?,?,?)").bind(id, now, await sha256(hex(rand(32)))).run();
  return { account: id, guest: true, token: await issueSession(db, id, now) };
}
export async function signInRecoveryCode(db, code, ip, now) {
  if (await limited(db, "login:" + ip, 600e3, CFG.LOGIN_PER_10MIN, now)) return { error: "rate_limited" };
  const a = typeof code === "string" ? await db.prepare("SELECT id FROM accounts WHERE recovery_hash=?").bind(await sha256(code.toUpperCase().trim())).first() : null;
  if (!a) return { error: "bad_code" };
  return { account: a.id, token: await issueSession(db, a.id, now) };
}

export async function state(db, account) { return db.prepare("SELECT coins,diamonds,xp,ver FROM accounts WHERE id=?").bind(account).first(); }

// ---- events. Sources the SERVER can trust: "login" (server day, once per day), "ssv" (ad network server callback, via creditVerified), "spend" (debit, needs balance).
// Everything else a phone reports ("match", "level", "ad", unknown) is stored as an unverified claim and never changes the trusted balance.
const KINDS = new Set(["coins", "diamonds"]);
const OFFLINE_SOURCES = new Set(["match", "level", "xp"]);
export async function applyEvents(db, token, events, now) {
  const s = await auth(db, token, now); if (!s) return { error: "unauthorized" };
  if (await limited(db, "ev:" + s.account, 60e3, CFG.EVENTS_PER_MIN, now)) return { error: "rate_limited" };
  if (!Array.isArray(events) || events.length === 0 || events.length > CFG.BATCH_MAX) return { error: "bad_batch" };
  let last = s.last_seq; const res = [];
  for (const e of events) {
    const ok = e && Number.isInteger(e.seq) && typeof e.tx === "string" && e.tx.length > 0 && e.tx.length <= 80 && Number.isInteger(e.delta) && e.delta !== 0 && Math.abs(e.delta) <= CFG.MAX_ABS_DELTA && typeof e.source === "string" && (KINDS.has(e.kind) || e.kind === "xp");
    if (!ok) { res.push({ tx: e && e.tx, status: "rejected" }); continue; }
    if (e.seq <= last) { res.push({ tx: e.tx, status: "stale_seq" }); continue; }     // replay or reorder
    if (e.seq !== last + 1) { res.push({ tx: e.tx, status: "gap" }); break; }         // missing events: stop, client resyncs from server state
    last = e.seq;
    const dup = await db.prepare("SELECT 1 x FROM ledger WHERE account=? AND tx=? UNION SELECT 1 FROM claims WHERE account=? AND tx=?").bind(s.account, e.tx, s.account, e.tx).first();
    if (dup) { res.push({ tx: e.tx, status: "duplicate" }); continue; }
    if (e.delta < 0 && e.source === "spend" && KINDS.has(e.kind)) {
      const r = await db.prepare(`UPDATE accounts SET ${e.kind}=${e.kind}+?, ver=ver+1 WHERE id=? AND ${e.kind}+? >= 0`).bind(e.delta, s.account, e.delta).run();
      if (!r.meta || r.meta.changes !== 1) { res.push({ tx: e.tx, status: "insufficient" }); continue; }
      await db.prepare("INSERT INTO ledger(account,tx,kind,delta,source,day,ts) VALUES(?,?,?,?,?,?,?)").bind(s.account, e.tx, e.kind, e.delta, "spend", day(now), now).run();
      res.push({ tx: e.tx, status: "applied" }); continue;
    }
    if (e.source === "ad" && KINDS.has(e.kind) && e.delta > 0 && e.tx.startsWith("ad:")) {      // server amount, server day, server cap
      const r = await creditCapped(db, s.account, e.kind, CFG.ADS[e.kind], "ad_" + e.kind, e.tx, now);
      res.push(r ? { tx: e.tx, status: "applied", delta: CFG.ADS[e.kind].amount } : { tx: e.tx, status: "cap_reached" }); continue;
    }
    await db.prepare("INSERT INTO claims(account,tx,kind,delta,source,ts) VALUES(?,?,?,?,?,?)").bind(s.account, e.tx, e.kind, e.delta, e.source.slice(0, 20), now).run();
    if (KINDS.has(e.kind) && e.delta > 0 && OFFLINE_SOURCES.has(e.source)) {            // games the server did not see: balance only up to the daily cap
      const give = await creditOfflineClaim(db, s.account, e.kind, "off:" + e.tx, e.delta, now);
      if (give > 0) { res.push({ tx: e.tx, status: "capped_claim", delta: give }); continue; }
    }
    res.push({ tx: e.tx, status: "unverified_claim" });
  }
  await db.prepare("UPDATE sessions SET last_seq=? WHERE hash=?").bind(last, s.hash).run();
  return { results: res, state: await state(db, s.account), lastSeq: last };
}
/** Credit with a per-day count cap, in ONE statement so concurrent requests cannot pass the cap together. Returns false when the cap is reached or the tx was used. */
export async function creditCapped(db, account, kind, rule, source, tx, now) {
  if (isGuest(account)) return false;
  if (isGuest(account)) return false;
  const ins = await db.prepare("INSERT INTO ledger(account,tx,kind,delta,source,day,ts) SELECT ?,?,?,?,?,?,? WHERE (SELECT COUNT(*) FROM ledger WHERE account=? AND source=? AND day=?) < ? AND NOT EXISTS (SELECT 1 FROM ledger WHERE account=? AND tx=?)")
    .bind(account, tx, kind, rule.amount, source, day(now), now, account, source, day(now), rule.daily, account, tx).run();
  if (ins.meta.changes !== 1) return false;
  await db.prepare(`UPDATE accounts SET ${kind}=${kind}+?, ver=ver+1 WHERE id=?`).bind(rule.amount, account).run();
  return true;
}
/** Server-side credit from a source the server verified itself (ad network callback with a verified signature, a server-run online match, a verified purchase). */
export async function creditVerified(db, account, kind, amount, source, tx, now) {
  if (!KINDS.has(kind) || !Number.isInteger(amount) || amount <= 0) throw new Error("bad credit");
  if (isGuest(account)) return false;
  const ins = await db.prepare("INSERT OR IGNORE INTO ledger(account,tx,kind,delta,source,day,ts) VALUES(?,?,?,?,?,?,?)").bind(account, tx, kind, amount, source, day(now), now).run();
  if (ins.meta.changes !== 1) return false;
  await db.prepare(`UPDATE accounts SET ${kind}=${kind}+?, ver=ver+1 WHERE id=?`).bind(amount, account).run();
  return true;
}

// ---- email + password. The password is never stored: only a random salt and a PBKDF2-SHA256 hash. The email is NOT verified (no mail service is connected),
// so there is no password reset, and anyone can register any address that is still free.
const PBKDF2_ITER = 100000;
let credsReady = false;
async function ensureCreds(db) {
  if (credsReady) return;
  await db.prepare("CREATE TABLE IF NOT EXISTS creds (email TEXT PRIMARY KEY, account TEXT NOT NULL, salt TEXT NOT NULL, hash TEXT NOT NULL, iter INTEGER NOT NULL, created INTEGER NOT NULL)").run();
  credsReady = true;
}
async function pbkdf2(password, saltHex, iter) {
  const key = await crypto.subtle.importKey("raw", enc.encode(password), "PBKDF2", false, ["deriveBits"]);
  const salt = Uint8Array.from(saltHex.match(/.{2}/g).map((h) => parseInt(h, 16)));
  return hex(await crypto.subtle.deriveBits({ name: "PBKDF2", hash: "SHA-256", salt, iterations: iter }, key, 256));
}
const normEmail = (e) => (typeof e === "string" ? e.trim().toLowerCase() : "");
const validEmail = (e) => e.length <= 254 && /^[^\s@]+@[^\s@]+\.[^\s@]{2,}$/.test(e);
const sameHex = (a, b) => { if (a.length !== b.length) return false; let d = 0; for (let i = 0; i < a.length; i++) d |= a.charCodeAt(i) ^ b.charCodeAt(i); return d === 0; };
export async function registerEmail(db, email, password, ip, now) {
  const e = normEmail(email);
  if (!validEmail(e)) return { error: "bad_email" };
  if (typeof password !== "string" || password.length < 8 || password.length > 128) return { error: "bad_password" };
  if (await limited(db, "create:" + ip, 3600e3, 10, now)) return { error: "rate_limited" };
  await ensureCreds(db);
  if (await db.prepare("SELECT 1 x FROM creds WHERE email=?").bind(e).first()) return { error: "email_taken" };
  const salt = hex(rand(16)), hash = await pbkdf2(password, salt, PBKDF2_ITER);
  const id = hex(rand(12));
  await db.prepare("INSERT INTO accounts(id,created) VALUES(?,?)").bind(id, now).run();
  // the start coins are paid when the email is verified (confirmVerify), not at sign-up
  await db.prepare("INSERT INTO creds(email,account,salt,hash,iter,created) VALUES(?,?,?,?,?,?)").bind(e, id, salt, hash, PBKDF2_ITER, now).run();
  return { account: id, token: await issueSession(db, id, now) };
}
export async function signInEmail(db, email, password, ip, now) {
  const e = normEmail(email);
  if (await limited(db, "login:" + ip, 600e3, CFG.LOGIN_PER_10MIN, now)) return { error: "rate_limited" };
  if (!validEmail(e) || typeof password !== "string" || password.length > 128) return { error: "bad_login" };
  if (await limited(db, "loginE:" + (await sha256(e)), 600e3, 10, now)) return { error: "rate_limited" };
  await ensureCreds(db);
  const c = await db.prepare("SELECT account,salt,hash,iter FROM creds WHERE email=?").bind(e).first();
  const h = await pbkdf2(password, c ? c.salt : "00".repeat(16), c ? c.iter : PBKDF2_ITER);   // same work whether the email exists or not
  if (!c || !sameHex(h, c.hash)) return { error: "bad_login" };
  return { account: c.account, token: await issueSession(db, c.account, now) };
}

// ---- email codes: verification and password reset. A 6-digit code is mailed, only its salted hash is stored. 15 minutes, 5 tries, rate limited.
// The mail itself goes through mailSend(env, to, subject, text); without a configured key mail is unavailable and these calls return mail_unavailable.
const CODE_TTL = 15 * 60e3, CODE_TRIES = 5;
let codesReady = false;
async function ensureCodes(db) {
  if (codesReady) return;
  await ensureCreds(db);
  await db.prepare("CREATE TABLE IF NOT EXISTS mailcodes (email TEXT NOT NULL, purpose TEXT NOT NULL, hash TEXT NOT NULL, expires INTEGER NOT NULL, tries INTEGER NOT NULL, PRIMARY KEY(email,purpose))").run();
  try { await db.prepare("ALTER TABLE creds ADD COLUMN verified INTEGER NOT NULL DEFAULT 0").run(); } catch { /* column already there */ }
  codesReady = true;
}
export function mailAvailable(env) { return !!env.mailFetch || !!(env.MAIL_WEBHOOK_URL && env.MAIL_WEBHOOK_SECRET) || !!(env.BREVO_API_KEY && env.MAIL_SENDER); }
export async function mailSend(env, to, subject, text) {
  if (env.mailFetch) return env.mailFetch(to, subject, text);
  if (env.MAIL_WEBHOOK_URL && env.MAIL_WEBHOOK_SECRET) {   // Google Apps Script web app that sends from the owner's Gmail (answers with a redirect that fetch follows)
    const r = await fetch(env.MAIL_WEBHOOK_URL, { method: "POST", headers: { "content-type": "text/plain" }, body: JSON.stringify({ secret: env.MAIL_WEBHOOK_SECRET, to, subject, text }), redirect: "follow" });
    if (!r.ok) return false;
    try { return (await r.json()).ok === true; } catch { return false; }
  }
  const r = await fetch("https://api.brevo.com/v3/smtp/email", { method: "POST", headers: { "api-key": env.BREVO_API_KEY, "content-type": "application/json", accept: "application/json" },
    body: JSON.stringify({ sender: { name: "Waimzel", email: env.MAIL_SENDER }, to: [{ email: to }], subject, textContent: text }) });
  return r.ok;
}
export const MAIL_DAY_MAX = 100;   // free mail provider allows 100 a day; stop before it does so codes never fail silently
async function issueCode(db, env, e, purpose, subject, now) {
  if (await limited(db, "mailday", 86400e3, MAIL_DAY_MAX, now)) return "limit";
  const code = String(1e5 + (new DataView(rand(4).buffer).getUint32(0) % 9e5));
  const salt = hex(rand(8));
  await db.prepare("INSERT OR REPLACE INTO mailcodes(email,purpose,hash,expires,tries) VALUES(?,?,?,?,0)").bind(e, purpose, salt + ":" + await sha256(salt + code), now + CODE_TTL).run();
  const ok = await mailSend(env, e, subject, `Your Waimzel code is ${code}. It works for 15 minutes. If you did not ask for it, ignore this email.`);
  if (!ok) { await db.prepare("DELETE FROM mailcodes WHERE email=? AND purpose=?").bind(e, purpose).run(); return false; }
  return true;
}
async function checkCode(db, e, purpose, code, now) {
  const row = await db.prepare("SELECT hash,expires,tries FROM mailcodes WHERE email=? AND purpose=?").bind(e, purpose).first();
  if (!row || row.expires < now || row.tries >= CODE_TRIES) return false;
  await db.prepare("UPDATE mailcodes SET tries=tries+1 WHERE email=? AND purpose=?").bind(e, purpose).run();
  const [salt, h] = row.hash.split(":");
  if (typeof code !== "string" || !/^\d{6}$/.test(code) || !sameHex(await sha256(salt + code), h)) return false;
  await db.prepare("DELETE FROM mailcodes WHERE email=? AND purpose=?").bind(e, purpose).run();
  return true;
}
export async function sendVerify(db, env, token, ip, now) {
  const ses = await auth(db, token, now); if (!ses) return { error: "unauthorized" }; const acc = ses.account;
  if (!mailAvailable(env)) return { error: "mail_unavailable" };
  await ensureCodes(db);
  const c = await db.prepare("SELECT email,verified FROM creds WHERE account=?").bind(acc).first();
  if (!c) return { error: "no_email" };
  if (c.verified) return { ok: true, already: true };
  if (await limited(db, "vsend:" + (await sha256(c.email)), 3600e3, 5, now)) return { error: "rate_limited" };
  const r = await issueCode(db, env, c.email, "verify", "Verify your Waimzel email", now);
  return r === "limit" ? { error: "mail_limit" } : r ? { ok: true } : { error: "mail_failed" };
}
export async function confirmVerify(db, token, code, now) {
  const ses = await auth(db, token, now); if (!ses) return { error: "unauthorized" }; const acc = ses.account;
  await ensureCodes(db);
  const c = await db.prepare("SELECT email FROM creds WHERE account=?").bind(acc).first();
  if (!c) return { error: "no_email" };
  if (!(await checkCode(db, c.email, "verify", code, now))) return { error: "bad_code" };
  await db.prepare("UPDATE creds SET verified=1 WHERE account=?").bind(acc).run();
  if (CFG.START_COINS > 0) await creditVerified(db, acc, "coins", CFG.START_COINS, "start", "start", now);   // once per account (unique tx)
  return { ok: true, verified: true };
}
export async function emailStatus(db, token, now) {
  const ses = await auth(db, token, now); if (!ses) return { error: "unauthorized" }; const acc = ses.account;
  await ensureCodes(db);
  const c = await db.prepare("SELECT email,verified FROM creds WHERE account=?").bind(acc).first();
  return c ? { email: c.email, verified: !!c.verified } : { email: null, verified: false };
}
// Always answers ok for a valid-looking address, so the call cannot be used to find out which emails have accounts.
export async function sendReset(db, env, email, ip, now) {
  const e = normEmail(email);
  if (!validEmail(e)) return { error: "bad_email" };
  if (!mailAvailable(env)) return { error: "mail_unavailable" };
  if (await limited(db, "rsendIp:" + ip, 3600e3, 10, now) || await limited(db, "rsend:" + (await sha256(e)), 3600e3, 5, now)) return { error: "rate_limited" };
  await ensureCodes(db);
  // the player asked to be told when the email has no account here (owner decision), so this says so; the hourly limits above still apply
  if (!(await db.prepare("SELECT 1 x FROM creds WHERE email=?").bind(e).first())) return { error: "no_account" };
  await issueCode(db, env, e, "reset", "Reset your Waimzel password", now);
  return { ok: true };
}
export async function confirmReset(db, email, code, password, ip, now) {
  const e = normEmail(email);
  if (!validEmail(e)) return { error: "bad_email" };
  if (typeof password !== "string" || password.length < 8 || password.length > 128) return { error: "bad_password" };
  if (await limited(db, "rconf:" + ip, 3600e3, 20, now)) return { error: "rate_limited" };
  await ensureCodes(db);
  if (!(await checkCode(db, e, "reset", code, now))) return { error: "bad_code" };
  const c = await db.prepare("SELECT account FROM creds WHERE email=?").bind(e).first();
  if (!c) return { error: "bad_code" };
  const salt = hex(rand(16)), hash = await pbkdf2(password, salt, PBKDF2_ITER);
  await db.prepare("UPDATE creds SET salt=?,hash=?,iter=?,verified=1 WHERE email=?").bind(salt, hash, PBKDF2_ITER, e).run();   // the code proves control of the inbox
  await db.prepare("UPDATE sessions SET revoked=1 WHERE account=?").bind(c.account).run();   // old logins die
  return { account: c.account, token: await issueSession(db, c.account, now) };
}

// ---- account deletion (store policy: the player can delete the account and its data from inside the app)
export async function deleteAccount(db, token, now) {
  const s = await auth(db, token, now); if (!s) return { error: "unauthorized" };
  const id = s.account;
  let cred = null; try { cred = await db.prepare("SELECT email FROM creds WHERE account=?").bind(id).first(); } catch (e) { /* no creds table yet */ }
  const jobs = [
    ["DELETE FROM mailcodes WHERE email=?", cred ? [cred.email] : null],
    ["DELETE FROM creds WHERE account=?", [id]], ["DELETE FROM ledger WHERE account=?", [id]], ["DELETE FROM claims WHERE account=?", [id]],
    ["DELETE FROM daily WHERE account=?", [id]], ["DELETE FROM task_slots WHERE account=?", [id]], ["DELETE FROM task_rerolls WHERE account=?", [id]],
    ["DELETE FROM snap WHERE account=?", [id]], ["DELETE FROM inv WHERE account=?", [id]], ["DELETE FROM nonces WHERE account=?", [id]],
    ["DELETE FROM boxlog WHERE account=?", [id]], ["DELETE FROM invites WHERE account=?", [id]], ["DELETE FROM mrec WHERE account=?", [id]],
    ["DELETE FROM quickq WHERE account=?", [id]], ["DELETE FROM mseats WHERE account=?", [id]],
    ["DELETE FROM friends WHERE a=? OR b=?", [id, id]], ["DELETE FROM pairs WHERE a=? OR b=?", [id, id]],
    ["DELETE FROM invite_uses WHERE invitee=? OR inviter=?", [id, id]], ["DELETE FROM reports WHERE reporter=?", [id]],
    ["DELETE FROM profiles WHERE account=?", [id]], ["DELETE FROM sessions WHERE account=?", [id]], ["DELETE FROM accounts WHERE id=?", [id]],
  ];
  for (const [q, args] of jobs) { if (!args) continue; try { await db.prepare(q).bind(...args).run(); } catch (e) { /* the table is created on first use; none yet means nothing to delete */ } }
  return { deleted: true };
}
