// Waimzel v0.45: invite code and link. Mechanics only. Reward amounts are config and stay 0 until the owner approves them: nothing is paid while they are 0.
import { sha256, auth, isGuest, creditVerified, limited } from "./account.js";
export const INV = {
  INVITER_COINS: 1000, INVITER_GEMS: 10, INVITEE_COINS: 500, INVITEE_GEMS: 5,   // owner decision: inviter 1000 coins + 10 gems, invitee 500 coins + 5 gems (0 = no payout)
  MAX_REWARDED: 10,                      // rewarded friends per inviter (more can still join, they just pay nothing)
  IP_DAYS: 7,                            // a network (hashed IP) can earn one invite reward per 7 days
  WINDOW_MS: 48 * 3600e3,                // a code can be entered only within 48 hours of ACCOUNT creation (server clock); the phone has no say
  MAX_PER_INVITER: 20,
};
const B32 = "ABCDEFGHJKMNPQRSTVWXYZ23456789";
let ready = new WeakSet();
async function ensure(db) {
  if (ready.has(db)) return;
  await db.prepare("CREATE TABLE IF NOT EXISTS invites (account TEXT PRIMARY KEY, code TEXT UNIQUE NOT NULL)").bind().run();
  await db.prepare("CREATE TABLE IF NOT EXISTS invite_uses (invitee TEXT PRIMARY KEY, inviter TEXT NOT NULL, ts INTEGER NOT NULL)").bind().run();
  for (const col of ["ip TEXT", "paid INTEGER NOT NULL DEFAULT 0"]) { try { await db.prepare("ALTER TABLE invite_uses ADD COLUMN " + col).bind().run(); } catch (e) { } }
  ready.add(db);
}
export async function codeFor(db, account) {
  const have = await db.prepare("SELECT code FROM invites WHERE account=?").bind(account).first(); if (have) return have.code;
  const h = await sha256("invite|" + account);
  for (let salt = 0; salt < 8; salt++) {
    const hh = salt ? await sha256(h + salt) : h; let c = "";
    for (let i = 0; i < 7; i++) c += B32[parseInt(hh.substr(i * 2, 2), 16) % B32.length];
    const r = await db.prepare("INSERT OR IGNORE INTO invites(account,code) VALUES(?,?)").bind(account, c).run();
    if (r.meta.changes === 1) return c;
  }
  return null;
}
export async function mine(db, token, now) {
  const s = await auth(db, token, now); if (!s) return { error: "unauthorized" };
  if (isGuest(s.account)) return { error: "needs_account" };
  await ensure(db);
  const code = await codeFor(db, s.account); if (!code) return { error: "busy" };
  await settle(db, s.account, now);
  const n = (await db.prepare("SELECT COUNT(*) n FROM invite_uses WHERE inviter=?").bind(s.account).first()).n;
  const paid = (await db.prepare("SELECT COUNT(*) n FROM invite_uses WHERE inviter=? AND paid=1").bind(s.account).first()).n;
  const me = await db.prepare("SELECT created FROM accounts WHERE id=?").bind(s.account).first();
  const used = await db.prepare("SELECT 1 x FROM invite_uses WHERE invitee=?").bind(s.account).first();
  const canRedeem = !!me && now - me.created <= INV.WINDOW_MS && !used;   // the app shows "I have a code" only while this is true
  return { code, canRedeem, redeemUntil: me ? me.created + INV.WINDOW_MS : 0, joined: n, rewarded: paid, maxRewarded: INV.MAX_REWARDED, reward: { inviter: INV.INVITER_COINS, inviterGems: INV.INVITER_GEMS, invitee: INV.INVITEE_COINS, inviteeGems: INV.INVITEE_GEMS } };
}
export async function redeem(db, token, code, now, ip) {
  const s = await auth(db, token, now); if (!s) return { error: "unauthorized" };
  if (isGuest(s.account)) return { error: "needs_account" };
  await ensure(db);
  if (await limited(db, "inv:" + s.account, 3600e3, 5, now)) return { error: "rate_limited" };
  const c = typeof code === "string" ? code.toUpperCase().replace(/[^A-Z0-9]/g, "") : "";
  const inv = c.length === 7 ? await db.prepare("SELECT account FROM invites WHERE code=?").bind(c).first() : null;
  if (!inv) return { error: "bad_code" };
  if (inv.account === s.account) return { error: "own_code" };
  const me = await db.prepare("SELECT created FROM accounts WHERE id=?").bind(s.account).first();
  if (!me || now - me.created > INV.WINDOW_MS) return { error: "too_late" };
  const cnt = (await db.prepare("SELECT COUNT(*) n FROM invite_uses WHERE inviter=?").bind(inv.account).first()).n;
  if (cnt >= INV.MAX_PER_INVITER) return { error: "inviter_full" };
  const ins = await db.prepare("INSERT OR IGNORE INTO invite_uses(invitee,inviter,ts,ip,paid) VALUES(?,?,?,?,0)").bind(s.account, inv.account, now, await sha256("ip|" + (ip || "")) ).run();
  if (ins.meta.changes !== 1) return { error: "already_used" };
  return { ok: true, paid: 0, pending: true };      // the reward comes after the first server match
}
/** Pays pending invite rewards that are now earned. Safe to call often: each use is paid once (paid flag + ledger tx). */
export async function settle(db, account, now) {
  await ensure(db);
  const rows = (await db.prepare("SELECT invitee,inviter,ts,ip FROM invite_uses WHERE paid=0 AND (invitee=? OR inviter=?) LIMIT 20").bind(account, account).all()).results;
  for (const u of rows) {
    const m = await db.prepare("SELECT substr(tx,6) code FROM ledger WHERE account=? AND source='ww_xp' AND ts>=? ORDER BY ts LIMIT 5").bind(u.invitee, u.ts).all();
    let ok = false;
    for (const r of m.results) { const o = await db.prepare("SELECT 1 x FROM mseats WHERE code=? AND account=?").bind(r.code, u.inviter).first(); if (!o) { ok = true; break; } }   // a match against the inviter does not count
    if (!ok) continue;
    const cnt = (await db.prepare("SELECT COUNT(*) n FROM invite_uses WHERE inviter=? AND paid=1").bind(u.inviter).first()).n;
    const sameNet = u.ip ? await db.prepare("SELECT 1 x FROM invite_uses WHERE ip=? AND paid=1 AND ts>? AND invitee<>?").bind(u.ip, now - INV.IP_DAYS * 86400e3, u.invitee).first() : null;
    const flag = cnt >= INV.MAX_REWARDED || sameNet ? 2 : 1;       // 2 = joined but no reward (limit or same network)
    const up = await db.prepare("UPDATE invite_uses SET paid=? WHERE invitee=? AND paid=0").bind(flag, u.invitee).run();
    if (up.meta.changes !== 1 || flag !== 1) continue;
    const pay = async (acct, kind, n, tx) => { if (n > 0) await creditVerified(db, acct, kind, n, "invite", tx, now); };
    await pay(u.invitee, "coins", INV.INVITEE_COINS, "inv-in:c"); await pay(u.invitee, "diamonds", INV.INVITEE_GEMS, "inv-in:g");
    await pay(u.inviter, "coins", INV.INVITER_COINS, "inv-out:c:" + u.invitee); await pay(u.inviter, "diamonds", INV.INVITER_GEMS, "inv-out:g:" + u.invitee);
  }
}
