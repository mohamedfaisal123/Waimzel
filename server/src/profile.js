// Waimzel v0.64: player profile. A public username (unique, any case), an avatar number, and a read-only public view other players can open.
// Account ids and emails are never sent to other players. Guests have no profile. Only data that cannot be faked by a phone is shown (xp comes from the server balance row).
import { auth, isGuest, limited } from "./account.js";
import { mine } from "./invite.js";
export const PR = { MIN: 3, MAX: 16, AVATARS: 20, SEARCH_MAX: 10 };
let ready = new WeakSet();
async function ensure(db) {
  if (ready.has(db)) return;
  await db.prepare("CREATE TABLE IF NOT EXISTS profiles (account TEXT PRIMARY KEY, username TEXT NOT NULL, lname TEXT NOT NULL UNIQUE, avatar INTEGER NOT NULL DEFAULT 0, updated INTEGER NOT NULL)").bind().run();
  await db.prepare("CREATE TABLE IF NOT EXISTS friends (a TEXT NOT NULL, b TEXT NOT NULL, status TEXT NOT NULL, ts INTEGER NOT NULL, PRIMARY KEY (a, b))").bind().run();   // same table friends.js uses
  await db.prepare("CREATE TABLE IF NOT EXISTS invites (account TEXT PRIMARY KEY, code TEXT UNIQUE NOT NULL)").bind().run();
  ready.add(db);
}
async function who(db, token, now) {
  const s = await auth(db, token, now); if (!s) return { error: "unauthorized" };
  if (isGuest(s.account)) return { error: "needs_account" };
  await ensure(db); return { account: s.account };
}
export const validName = (n) => typeof n === "string" && /^[A-Za-z0-9_]{3,16}$/.test(n);
const friendCount = async (db, id) => { try { return (await db.prepare("SELECT COUNT(*) n FROM friends WHERE (a=? OR b=?) AND status='ok'").bind(id, id).first()).n; } catch { return 0; } };
async function view(db, id) {
  const p = await db.prepare("SELECT username,avatar FROM profiles WHERE account=?").bind(id).first();
  const a = await db.prepare("SELECT xp,created FROM accounts WHERE id=?").bind(id).first() || { xp: 0, created: 0 };
  return { username: p ? p.username : "", avatar: p ? p.avatar : 0, xp: a.xp || 0, since: a.created || 0, friends: await friendCount(db, id) };
}
export async function mineProfile(db, token, now) {
  const w = await who(db, token, now); if (w.error) return w;
  const v = await view(db, w.account); const m = await mine(db, token, now);
  return { ...v, code: m && m.code ? m.code : "" };
}
/** Sets the username and/or avatar. The name is unique ignoring case; a player can change it at most 5 times per day. */
export async function setProfile(db, token, body, now) {
  const w = await who(db, token, now); if (w.error) return w;
  if (await limited(db, "prof:" + w.account, 86400e3, 5, now)) return { error: "rate_limited" };
  const cur = await db.prepare("SELECT username,avatar FROM profiles WHERE account=?").bind(w.account).first();
  let name = cur ? cur.username : "", avatar = cur ? cur.avatar : 0;
  if (body && body.username !== undefined) { if (!validName(body.username)) return { error: "bad_name" }; name = body.username; }
  if (body && body.avatar !== undefined) { if (!Number.isInteger(body.avatar) || body.avatar < 0 || body.avatar >= PR.AVATARS) return { error: "bad_avatar" }; avatar = body.avatar; }
  if (!name) return { error: "bad_name" };
  const taken = await db.prepare("SELECT account FROM profiles WHERE lname=?").bind(name.toLowerCase()).first();
  if (taken && taken.account !== w.account) return { error: "name_taken" };
  if (cur) await db.prepare("UPDATE profiles SET username=?, lname=?, avatar=?, updated=? WHERE account=?").bind(name, name.toLowerCase(), avatar, now, w.account).run();
  else await db.prepare("INSERT INTO profiles(account,username,lname,avatar,updated) VALUES(?,?,?,?,?)").bind(w.account, name, name.toLowerCase(), avatar, now).run();
  await mine(db, token, now);   // makes sure the invite code exists, so friends can add this name
  return { ok: true, username: name, avatar };
}
/** Public view of another player, found by username. No ids, no email. */
export async function player(db, token, name, now) {
  const w = await who(db, token, now); if (w.error) return w;
  if (!validName(name)) return { error: "no_player" };
  const t = await db.prepare("SELECT account FROM profiles WHERE lname=?").bind(String(name).toLowerCase()).first();
  if (!t) return { error: "no_player" };
  const v = await view(db, t.account);
  const f = await db.prepare("SELECT status FROM friends WHERE (a=? AND b=?) OR (a=? AND b=?)").bind(w.account, t.account, t.account, w.account).first();
  return { ...v, self: t.account === w.account, relation: f ? (f.status === "ok" ? "friends" : "pending") : "none" };
}
export async function search(db, token, q, now) {
  const w = await who(db, token, now); if (w.error) return w;
  if (await limited(db, "psearch:" + w.account, 60e3, 30, now)) return { error: "rate_limited" };
  const s = typeof q === "string" ? q.toLowerCase().replace(/[^a-z0-9_]/g, "") : "";
  if (s.length < 2) return { players: [] };
  const rows = (await db.prepare("SELECT username,avatar FROM profiles WHERE lname LIKE ? AND account<>? ORDER BY lname LIMIT ?").bind(s + "%", w.account, PR.SEARCH_MAX).all()).results;
  return { players: rows.map((r) => ({ username: r.username, avatar: r.avatar })) };
}
/** Invite code of the player with this username (for the friend request flow that already exists). */
export async function codeOfName(db, name) {
  await ensure(db);
  if (!validName(name)) return "";
  const t = await db.prepare("SELECT i.code c FROM profiles p JOIN invites i ON i.account=p.account WHERE p.lname=?").bind(String(name).toLowerCase()).first();
  return t ? t.c : "";
}
/** Username and avatar for a list of accounts, keyed by account id. */
export async function namesOf(db, ids) {
  await ensure(db); const out = {};
  for (const id of ids) { const p = await db.prepare("SELECT username,avatar FROM profiles WHERE account=?").bind(id).first(); if (p) out[id] = p; }
  return out;
}
