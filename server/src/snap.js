// Waimzel v0.38: account data kept on the server, balances protected. Source only until deployed.
// Layers (see BALANCES.md): 1) coins and diamonds are computed by the server from validated events only (account.js).
// 2) Items (outfits, dances) live in `inv`, written only by the server: a purchase at the SERVER price, or a capped box grant.
// 3) Progress that carries no buying power (xp points, stats, worn outfit, queued boxes) is a snapshot with a revision number; xp can only rise by a daily cap.
// 4) Mutating calls carry an HMAC over method, path, body, time and a one-time nonce, so a captured or edited request is rejected.
import * as A from "./account.js";

export const LIM = {
  SNAP_MAX_BYTES: 8000, XP_DAILY_CAP: 20000,     // points a player can add to the snapshot per server day
  BOX_ITEMS_DAILY: 3,                            // outfit or dance grants from reward boxes per account per day
  OFFLINE_DAILY: { coins: 0, diamonds: 0 },       // owner decision (Telegram 26667278): games the server did not run pay nothing
  SIG_WINDOW_MS: 5 * 60e3, SNAP_PER_MIN: 20,
};
export const OUTFIT_COINS = { 0: 800, 3: 800, 4: 1200, 5: 1500, 7: 80000, 8: 12000, 9: 2500, 10: 20000, 11: 3000, 12: 4000, 13: 25000, 14: 40000, 15: 5000, 16: 8000, 17: 60000, 18: 6000, 19: 100000 };
export const OUTFIT_DIAMONDS = { 20: 300, 21: 600 };
export const STARTER = new Set([1, 2, 6]);
export const DANCES = 5;
const day = (t) => Math.floor(t / 86400e3);
const enc = new TextEncoder();

const ready = new WeakSet();
export async function ensure(db) {
  if (ready.has(db)) return;
  await db.prepare("CREATE TABLE IF NOT EXISTS snap (account TEXT PRIMARY KEY, data TEXT NOT NULL, rev INTEGER NOT NULL, updated INTEGER NOT NULL, xp_day INTEGER NOT NULL DEFAULT 0, xp_added INTEGER NOT NULL DEFAULT 0)").bind().run();
  await db.prepare("CREATE TABLE IF NOT EXISTS inv (account TEXT NOT NULL, kind TEXT NOT NULL, id INTEGER NOT NULL, src TEXT NOT NULL, ts INTEGER NOT NULL, PRIMARY KEY (account, kind, id))").bind().run();
  await db.prepare("CREATE TABLE IF NOT EXISTS reports (id INTEGER PRIMARY KEY AUTOINCREMENT, reporter TEXT NOT NULL, room TEXT NOT NULL, seat INTEGER NOT NULL, name TEXT NOT NULL, reason TEXT NOT NULL, ts INTEGER NOT NULL)").bind().run();
  await db.prepare("CREATE TABLE IF NOT EXISTS nonces (account TEXT NOT NULL, n TEXT NOT NULL, exp INTEGER NOT NULL, PRIMARY KEY (account, n))").bind().run();
  try { await db.prepare("ALTER TABLE sessions ADD COLUMN sigkey TEXT").bind().run(); } catch { /* already there */ }
  ready.add(db);
}

/** The signing key of a session: derived from the token, so the phone computes it itself and the server stores it when the token is issued. */
export async function sigKeyOf(token) { return A.sha256("sig:" + token); }
export async function storeSigKey(db, token) { await ensure(db); await db.prepare("UPDATE sessions SET sigkey=? WHERE hash=?").bind(await sigKeyOf(token), await A.sha256(token)).run(); }

async function hmacHex(keyHex, msg) {
  const k = await crypto.subtle.importKey("raw", enc.encode(keyHex), { name: "HMAC", hash: "SHA-256" }, false, ["sign"]);
  return A.hex(await crypto.subtle.sign("HMAC", k, enc.encode(msg)));
}
/** What the phone signs: ts.nonce.METHOD.path.sha256(body). Exported so the Android side and tests build the same string. */
export async function signString(ts, nonce, method, path, bodyText) { return `${ts}.${nonce}.${method}.${path}.${await A.sha256(bodyText || "")}`; }
export async function sign(token, ts, nonce, method, path, bodyText) { return hmacHex(await sigKeyOf(token), await signString(ts, nonce, method, path, bodyText)); }
const same = (a, b) => { if (typeof a !== "string" || a.length !== b.length) return false; let d = 0; for (let i = 0; i < a.length; i++) d |= a.charCodeAt(i) ^ b.charCodeAt(i); return d === 0; };

/** Verifies x-ts, x-nonce and x-sig for a session. Each nonce works once. Returns null when fine or an error code. */
export async function checkSignature(db, session, headers, method, path, bodyText, now) {
  await ensure(db);
  const ts = parseInt(headers.get("x-ts") || "", 10), nonce = headers.get("x-nonce") || "", sig = headers.get("x-sig") || "";
  if (!Number.isFinite(ts) || Math.abs(now - ts) > LIM.SIG_WINDOW_MS || nonce.length < 8 || nonce.length > 64 || !/^[0-9a-zA-Z_-]+$/.test(nonce)) return "bad_signature";
  const row = await db.prepare("SELECT sigkey FROM sessions WHERE hash=?").bind(session.hash).first();
  if (!row || !row.sigkey) return "bad_signature";
  const want = await hmacHex(row.sigkey, await signString(ts, nonce, method, path, bodyText));
  if (!same(sig, want)) return "bad_signature";
  const ins = await db.prepare("INSERT OR IGNORE INTO nonces(account,n,exp) VALUES(?,?,?)").bind(session.account, nonce, now + 2 * LIM.SIG_WINDOW_MS).run();
  if (ins.meta.changes !== 1) return "replay";
  await db.prepare("DELETE FROM nonces WHERE account=? AND exp < ?").bind(session.account, now).run();
  return null;
}

// ---- inventory
export async function inventory(db, account) {
  await ensure(db);
  const rows = (await db.prepare("SELECT kind,id FROM inv WHERE account=? ORDER BY kind,id").bind(account).all()).results;
  return { outfits: rows.filter((r) => r.kind === "outfit").map((r) => r.id), dances: rows.filter((r) => r.kind === "dance").map((r) => r.id) };
}
/** Buys an outfit at the SERVER price. One statement debits (never below zero), then the item is written. Idempotent per account and item. */
export async function buyOutfit(db, session, id, now) {
  await ensure(db);
  if (!Number.isInteger(id) || id < 0 || id > 21 || STARTER.has(id)) return { error: "not_for_sale" };
  const dia = OUTFIT_DIAMONDS[id], coins = OUTFIT_COINS[id];
  if (!dia && !coins) return { error: "not_for_sale" };
  if (await db.prepare("SELECT 1 x FROM inv WHERE account=? AND kind='outfit' AND id=?").bind(session.account, id).first()) return { ok: true, already: true, state: await A.state(db, session.account) };
  const kind = dia ? "diamonds" : "coins", cost = dia || coins, tx = "outfit:" + id;
  const r = await db.prepare(`UPDATE accounts SET ${kind}=${kind}-?, ver=ver+1 WHERE id=? AND ${kind}>=?`).bind(cost, session.account, cost).run();
  if (r.meta.changes !== 1) return { error: "insufficient" };
  await db.prepare("INSERT OR IGNORE INTO ledger(account,tx,kind,delta,source,day,ts) VALUES(?,?,?,?,?,?,?)").bind(session.account, tx, kind, -cost, "spend", day(now), now).run();
  await db.prepare("INSERT OR IGNORE INTO inv(account,kind,id,src,ts) VALUES(?,?,?,?,?)").bind(session.account, "outfit", id, "buy", now).run();
  return { ok: true, state: await A.state(db, session.account), inventory: await inventory(db, session.account) };
}
/** A reward box gave an item. The roll happens on the phone, so the server only accepts a few per day. */
export async function boxItem(db, session, kind, id, now) {
  await ensure(db);
  const okId = kind === "outfit" ? Number.isInteger(id) && id >= 0 && id <= 21 : kind === "dance" ? Number.isInteger(id) && id >= 0 && id < DANCES : false;
  if (!okId) return { error: "bad_item" };
  if (await db.prepare("SELECT 1 x FROM inv WHERE account=? AND kind=? AND id=?").bind(session.account, kind, id).first()) return { ok: true, already: true };
  const ins = await db.prepare("INSERT INTO inv(account,kind,id,src,ts) SELECT ?,?,?,?,? WHERE (SELECT COUNT(*) FROM inv WHERE account=? AND src='box' AND ts>=?) < ?")
    .bind(session.account, kind, id, "box", now, session.account, day(now) * 86400e3, LIM.BOX_ITEMS_DAILY).run();
  if (ins.meta.changes !== 1) return { error: "cap_reached" };
  return { ok: true, inventory: await inventory(db, session.account) };
}

// ---- snapshot (progress without buying power)
const NUM_KEYS = { points: 5e6, level: 99, wins: 1e6, losses: 1e6, draws: 1e6, played: 1e6, streak: 1e5, best_streak: 1e5 };
function clean(data, inv) {
  if (!data || typeof data !== "object" || Array.isArray(data)) return null;
  const out = {};
  for (const [k, max] of Object.entries(NUM_KEYS)) if (data[k] !== undefined) { if (!Number.isInteger(data[k]) || data[k] < 0 || data[k] > max) return null; out[k] = data[k]; }
  if (data.worn !== undefined) { if (!Number.isInteger(data.worn) || (data.worn !== 0 && !STARTER.has(data.worn) && !inv.outfits.includes(data.worn))) return null; out.worn = data.worn; }
  if (data.nick !== undefined) { if (typeof data.nick !== "string" || data.nick.length > 24) return null; out.nick = data.nick; }
  if (data.boxes !== undefined) { if (typeof data.boxes !== "string" || data.boxes.length > 400 || !/^[A-Z0-9:,]*$/.test(data.boxes)) return null; out.boxes = data.boxes; }
  if (data.stats !== undefined) { if (typeof data.stats !== "string" || data.stats.length > 3000) return null; out.stats = data.stats; }
  return out;
}
export async function getSnapshot(db, account) {
  await ensure(db);
  const r = await db.prepare("SELECT data,rev FROM snap WHERE account=?").bind(account).first();
  return { rev: r ? r.rev : 0, data: r ? JSON.parse(r.data) : {}, inventory: await inventory(db, account), state: await A.state(db, account) };
}
/** Optimistic write: the phone must send the revision it last saw. A mismatch returns the server copy instead of overwriting it. */
export async function putSnapshot(db, session, rev, data, now) {
  await ensure(db);
  if (await limitedSnap(db, session.account, now)) return { error: "rate_limited" };
  const inv = await inventory(db, session.account);
  const d = clean(data, inv); if (!d) return { error: "bad_snapshot" };
  if (JSON.stringify(d).length > LIM.SNAP_MAX_BYTES) return { error: "too_large" };
  const cur = await db.prepare("SELECT data,rev,xp_day,xp_added FROM snap WHERE account=?").bind(session.account).first();
  const haveRev = cur ? cur.rev : 0;
  if (!Number.isInteger(rev) || rev !== haveRev) return { error: "stale", snapshot: await getSnapshot(db, session.account) };
  const old = cur ? JSON.parse(cur.data) : {};
  let added = 0, xpDay = cur ? cur.xp_day : 0, xpAdded = cur ? cur.xp_added : 0;
  if (xpDay !== day(now)) { xpDay = day(now); xpAdded = 0; }
  if (d.points !== undefined) { const before = old.points || 0, rise = d.points - before; if (rise > 0) { added = rise; if (xpAdded + rise > LIM.XP_DAILY_CAP) return { error: "xp_cap" }; } }
  const text = JSON.stringify({ ...old, ...d });
  if (cur) await db.prepare("UPDATE snap SET data=?, rev=rev+1, updated=?, xp_day=?, xp_added=? WHERE account=? AND rev=?").bind(text, now, xpDay, xpAdded + added, session.account, haveRev).run();
  else await db.prepare("INSERT INTO snap(account,data,rev,updated,xp_day,xp_added) VALUES(?,?,1,?,?,?)").bind(session.account, text, now, xpDay, added).run();
  return { ok: true, rev: haveRev + 1 };
}
async function limitedSnap(db, account, now) {
  const w = Math.floor(now / 60e3), k = "snap:" + account;
  await db.prepare("INSERT INTO rl(k,win,n) VALUES(?,?,1) ON CONFLICT(k,win) DO UPDATE SET n=n+1").bind(k, w).run();
  const r = await db.prepare("SELECT n FROM rl WHERE k=? AND win=?").bind(k, w).first();
  return r.n > LIM.SNAP_PER_MIN;
}

/** Offline-claim handling for account.js: a claim from a game the server did not see becomes balance only up to the daily cap per kind. */
export async function creditOfflineClaim(db, account, kind, tx, delta, now) {
  const cap = LIM.OFFLINE_DAILY[kind] || 0;
  if (cap <= 0 || delta <= 0) return 0;
  const used = (await db.prepare("SELECT COALESCE(SUM(delta),0) s FROM ledger WHERE account=? AND source='offline' AND kind=? AND day=?").bind(account, kind, day(now)).first()).s;
  const give = Math.min(delta, cap - used); if (give <= 0) return 0;
  const ok = await A.creditVerified(db, account, kind, give, "offline", tx, now);
  return ok ? give : 0;
}

// ---- player reports from stage rooms (voice chat between strangers). No audio is stored: only who reported, the room code, the seat, the shown name and a fixed reason.
export const REPORTS_DAILY = 10;
const REASONS = new Set(["abuse", "voice", "name", "spam"]);
export async function report(db, session, body, now) {
  await ensure(db);
  const b = body && typeof body === "object" ? body : {};
  const room = String(b.room || "").slice(0, 12), name = String(b.name || "").slice(0, 24);
  const seat = Number.isInteger(b.seat) ? b.seat : -1;
  if (!REASONS.has(b.reason) || seat < 0 || seat > 9) return { error: "bad_report" };
  const since = day(now) * 86400e3;
  const ins = await db.prepare("INSERT INTO reports(reporter,room,seat,name,reason,ts) SELECT ?,?,?,?,?,? WHERE (SELECT COUNT(*) FROM reports WHERE reporter=? AND ts>=?) < ?")
    .bind(session.account, room, seat, name, b.reason, now, session.account, since, REPORTS_DAILY).run();
  if (ins.meta.changes !== 1) return { error: "rate_limited" };
  return { ok: true };
}
