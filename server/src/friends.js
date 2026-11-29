// Waimzel v0.46: friends. A friend is found by invite code (the public handle); account ids are never sent to other players.
// Request -> accept. Max friends and pending are capped. Guests cannot use it.
import { auth, isGuest, limited } from "./account.js";
import { mine } from "./invite.js";
import { namesOf } from "./profile.js";
export const FR = { MAX_FRIENDS: 50, MAX_PENDING_OUT: 20 };
let ready = new WeakSet();
async function ensure(db) {
  if (ready.has(db)) return;
  await db.prepare("CREATE TABLE IF NOT EXISTS friends (a TEXT NOT NULL, b TEXT NOT NULL, status TEXT NOT NULL, ts INTEGER NOT NULL, PRIMARY KEY (a, b))").bind().run();   // a asked b
  ready.add(db);
}
async function who(db, token, now) {
  const s = await auth(db, token, now); if (!s) return { error: "unauthorized" };
  if (isGuest(s.account)) return { error: "needs_account" };
  await ensure(db); return { account: s.account };
}
const codeOf = async (db, id) => { const r = await db.prepare("SELECT code FROM invites WHERE account=?").bind(id).first(); return r ? r.code : ""; };
async function count(db, account, status) {
  return (await db.prepare("SELECT COUNT(*) n FROM friends WHERE (a=? OR b=?) AND status=?").bind(account, account, status).first()).n;
}
export async function list(db, token, now) {
  const w = await who(db, token, now); if (w.error) return w;
  await mine(db, token, now);                                   // makes sure my own code exists
  const rows = (await db.prepare("SELECT a,b,status,ts FROM friends WHERE a=? OR b=? ORDER BY ts DESC LIMIT 200").bind(w.account, w.account).all()).results;
  const out = { friends: [], incoming: [], outgoing: [], mine: await codeOf(db, w.account) };
  const names = await namesOf(db, rows.map((r) => (r.a === w.account ? r.b : r.a)));
  for (const r of rows) {
    const other = r.a === w.account ? r.b : r.a, code = await codeOf(db, other); if (!code) continue;
    const nm = names[other] ? { username: names[other].username, avatar: names[other].avatar } : {};
    if (r.status === "ok") out.friends.push({ code, since: r.ts, ...nm });
    else if (r.a === w.account) out.outgoing.push({ code, ...nm }); else out.incoming.push({ code, ...nm });
  }
  return out;
}
export async function add(db, token, code, now) {
  const w = await who(db, token, now); if (w.error) return w;
  if (await limited(db, "fr:" + w.account, 3600e3, 20, now)) return { error: "rate_limited" };
  const c = typeof code === "string" ? code.toUpperCase().replace(/[^A-Z0-9]/g, "") : "";
  const t = c.length === 7 ? await db.prepare("SELECT account FROM invites WHERE code=?").bind(c).first() : null;
  if (!t) return { error: "bad_code" };
  if (t.account === w.account) return { error: "own_code" };
  const ex = await db.prepare("SELECT a,b,status FROM friends WHERE (a=? AND b=?) OR (a=? AND b=?)").bind(w.account, t.account, t.account, w.account).first();
  if (ex && ex.status === "ok") return { error: "already_friends" };
  if (ex && ex.a === t.account) {                               // they already asked me: adding them accepts
    if (await count(db, w.account, "ok") >= FR.MAX_FRIENDS) return { error: "friends_full" };
    await db.prepare("UPDATE friends SET status='ok', ts=? WHERE a=? AND b=?").bind(now, ex.a, ex.b).run(); return { ok: true, status: "friends" };
  }
  if (ex) return { error: "already_asked" };
  if ((await db.prepare("SELECT COUNT(*) n FROM friends WHERE a=? AND status='pending'").bind(w.account).first()).n >= FR.MAX_PENDING_OUT) return { error: "too_many_pending" };
  if (await count(db, w.account, "ok") >= FR.MAX_FRIENDS) return { error: "friends_full" };
  await db.prepare("INSERT INTO friends(a,b,status,ts) VALUES(?,?,'pending',?)").bind(w.account, t.account, now).run();
  return { ok: true, status: "asked" };
}
export async function accept(db, token, code, now) {
  const w = await who(db, token, now); if (w.error) return w;
  const c = typeof code === "string" ? code.toUpperCase().replace(/[^A-Z0-9]/g, "") : "";
  const t = c.length === 7 ? await db.prepare("SELECT account FROM invites WHERE code=?").bind(c).first() : null;
  if (!t) return { error: "bad_code" };
  if (await count(db, w.account, "ok") >= FR.MAX_FRIENDS) return { error: "friends_full" };
  const r = await db.prepare("UPDATE friends SET status='ok', ts=? WHERE a=? AND b=? AND status='pending'").bind(now, t.account, w.account).run();
  return r.meta.changes === 1 ? { ok: true } : { error: "no_request" };
}
/** Removes a friend, declines an incoming request or cancels an outgoing one. */
export async function remove(db, token, code, now) {
  const w = await who(db, token, now); if (w.error) return w;
  const c = typeof code === "string" ? code.toUpperCase().replace(/[^A-Z0-9]/g, "") : "";
  const t = c.length === 7 ? await db.prepare("SELECT account FROM invites WHERE code=?").bind(c).first() : null;
  if (!t) return { error: "bad_code" };
  const r = await db.prepare("DELETE FROM friends WHERE (a=? AND b=?) OR (a=? AND b=?)").bind(w.account, t.account, t.account, w.account).run();
  return r.meta.changes > 0 ? { ok: true } : { error: "not_found" };
}
