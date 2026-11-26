// Waimzel account + balances logic. Source only, NOT deployed. Takes a D1-style db (prepare/bind/first/all/run, batch) so it can be tested locally.
// Principles (see BALANCES.md): the phone sends events, never balances; the server applies each tx id once and decides the balance;
// only credits the server can verify change the trusted balance; offline claims are recorded in `claims` and do NOT change it.

export const CFG = {
  SESSION_MS: 30 * 86400e3,
  LOGIN_PER_10MIN: 10, EVENTS_PER_MIN: 30, BATCH_MAX: 50,
  DAILY_LOGIN_COINS: 50,               // provisional, mirrors the app default; the app's RewardConfig stays the product source
  OFFLINE_CLAIM_DAILY_CAP: 0,          // 0 = offline claims never become trusted balance (owner decision pending)
  MAX_ABS_DELTA: 100000,
  // Rewarded ads (owner decision 16:17): the SERVER decides amount and daily count per account; the phone only says "an ad finished".
  // Not proven by the ad network (test ads only, no server-side verification yet): a modified app can still claim up to these caps each day.
  ADS: { coins: { amount: 200, daily: 4 }, diamonds: { amount: 10, daily: 2 } },
};
const enc = new TextEncoder();
const B32 = "ABCDEFGHJKMNPQRSTVWXYZ23456789";
export const rand = (n) => { const b = new Uint8Array(n); crypto.getRandomValues(b); return b; };
export const hex = (b) => [...new Uint8Array(b)].map((x) => x.toString(16).padStart(2, "0")).join("");
export async function sha256(s) { return hex(await crypto.subtle.digest("SHA-256", enc.encode(s))); }
/** 128-bit recovery code: 26 base32-ish chars from 130 bits of randomness, grouped for reading. Shown once, stored only as a hash. */
export function newRecoveryCode() { const b = rand(26); let s = ""; for (const x of b) s += B32[x % B32.length]; return s.match(/.{1,5}/g).join("-"); }
const day = (t) => Math.floor(t / 86400e3);

async function limited(db, key, win, max, now) {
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
async function newAccount(db, cols, vals, now) {
  const id = hex(rand(12));
  await db.prepare(`INSERT INTO accounts(id,created,${cols}) VALUES(?,?,${vals.map(() => "?").join(",")})`).bind(id, now, ...vals).run();
  return id;
}
export async function signInGoogle(db, idToken, jwks, clientId, ip, now) {
  if (await limited(db, "login:" + ip, 600e3, CFG.LOGIN_PER_10MIN, now)) return { error: "rate_limited" };
  const g = await verifyGoogleIdToken(idToken, jwks, clientId, now);
  if (!g) return { error: "bad_token" };
  let a = await db.prepare("SELECT id FROM accounts WHERE google_sub=?").bind(g.sub).first();
  const id = a ? a.id : await newAccount(db, "google_sub", [g.sub], now);
  return { account: id, token: await issueSession(db, id, now) };
}
/** Guest cloud account with a backup code (no Google). The code is returned once; only its hash is stored. */
export async function createWithRecoveryCode(db, ip, now) {
  if (await limited(db, "create:" + ip, 3600e3, 10, now)) return { error: "rate_limited" };
  const code = newRecoveryCode();
  const id = await newAccount(db, "recovery_hash", [await sha256(code)], now);
  return { account: id, recoveryCode: code, token: await issueSession(db, id, now) };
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
    if (e.source === "login" && e.kind === "coins" && e.tx === "login:" + day(now)) {      // the server's own day decides, the amount is the server's
      const had = await db.prepare("SELECT 1 x FROM ledger WHERE account=? AND source='login' AND day=?").bind(s.account, day(now)).first();
      if (had) { res.push({ tx: e.tx, status: "already_today" }); continue; }
      await creditVerified(db, s.account, "coins", CFG.DAILY_LOGIN_COINS, "login", e.tx, now);
      res.push({ tx: e.tx, status: "applied", delta: CFG.DAILY_LOGIN_COINS }); continue;
    }
    if (e.source === "ad" && KINDS.has(e.kind) && e.delta > 0 && e.tx.startsWith("ad:")) {      // server amount, server day, server cap
      const r = await creditCapped(db, s.account, e.kind, CFG.ADS[e.kind], "ad_" + e.kind, e.tx, now);
      res.push(r ? { tx: e.tx, status: "applied", delta: CFG.ADS[e.kind].amount } : { tx: e.tx, status: "cap_reached" }); continue;
    }
    await db.prepare("INSERT INTO claims(account,tx,kind,delta,source,ts) VALUES(?,?,?,?,?,?)").bind(s.account, e.tx, e.kind, e.delta, e.source.slice(0, 20), now).run();
    res.push({ tx: e.tx, status: "unverified_claim" });
  }
  await db.prepare("UPDATE sessions SET last_seq=? WHERE hash=?").bind(last, s.hash).run();
  return { results: res, state: await state(db, s.account), lastSeq: last };
}
/** Credit with a per-day count cap, in ONE statement so concurrent requests cannot pass the cap together. Returns false when the cap is reached or the tx was used. */
export async function creditCapped(db, account, kind, rule, source, tx, now) {
  const ins = await db.prepare("INSERT INTO ledger(account,tx,kind,delta,source,day,ts) SELECT ?,?,?,?,?,?,? WHERE (SELECT COUNT(*) FROM ledger WHERE account=? AND source=? AND day=?) < ? AND NOT EXISTS (SELECT 1 FROM ledger WHERE account=? AND tx=?)")
    .bind(account, tx, kind, rule.amount, source, day(now), now, account, source, day(now), rule.daily, account, tx).run();
  if (ins.meta.changes !== 1) return false;
  await db.prepare(`UPDATE accounts SET ${kind}=${kind}+?, ver=ver+1 WHERE id=?`).bind(rule.amount, account).run();
  return true;
}
/** Server-side credit from a source the server verified itself (ad network callback with a verified signature, a server-run online match, a verified purchase). */
export async function creditVerified(db, account, kind, amount, source, tx, now) {
  if (!KINDS.has(kind) || !Number.isInteger(amount) || amount <= 0) throw new Error("bad credit");
  const ins = await db.prepare("INSERT OR IGNORE INTO ledger(account,tx,kind,delta,source,day,ts) VALUES(?,?,?,?,?,?,?)").bind(account, tx, kind, amount, source, day(now), now).run();
  if (ins.meta.changes !== 1) return false;
  await db.prepare(`UPDATE accounts SET ${kind}=${kind}+?, ver=ver+1 WHERE id=?`).bind(amount, account).run();
  return true;
}
