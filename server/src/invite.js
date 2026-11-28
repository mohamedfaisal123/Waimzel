// Waimzel v0.45: invite code and link. Mechanics only. Reward amounts are config and stay 0 until the owner approves them: nothing is paid while they are 0.
import { sha256, auth, isGuest, creditVerified, limited } from "./account.js";
export const INV = {
  INVITER_COINS: 0, INVITEE_COINS: 0,    // owner decision pending: 0 means no payout
  WINDOW_MS: 7 * 86400e3,                // an invite can be used only by an account created in the last 7 days
  MAX_PER_INVITER: 20,
};
const B32 = "ABCDEFGHJKMNPQRSTVWXYZ23456789";
let ready = new WeakSet();
async function ensure(db) {
  if (ready.has(db)) return;
  await db.prepare("CREATE TABLE IF NOT EXISTS invites (account TEXT PRIMARY KEY, code TEXT UNIQUE NOT NULL)").bind().run();
  await db.prepare("CREATE TABLE IF NOT EXISTS invite_uses (invitee TEXT PRIMARY KEY, inviter TEXT NOT NULL, ts INTEGER NOT NULL)").bind().run();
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
  const n = (await db.prepare("SELECT COUNT(*) n FROM invite_uses WHERE inviter=?").bind(s.account).first()).n;
  return { code, joined: n, reward: { inviter: INV.INVITER_COINS, invitee: INV.INVITEE_COINS } };
}
export async function redeem(db, token, code, now) {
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
  const ins = await db.prepare("INSERT OR IGNORE INTO invite_uses(invitee,inviter,ts) VALUES(?,?,?)").bind(s.account, inv.account, now).run();
  if (ins.meta.changes !== 1) return { error: "already_used" };
  let paid = 0;
  if (INV.INVITEE_COINS > 0 && await creditVerified(db, s.account, "coins", INV.INVITEE_COINS, "invite", "inv-in", now)) paid = INV.INVITEE_COINS;
  if (INV.INVITER_COINS > 0) await creditVerified(db, inv.account, "coins", INV.INVITER_COINS, "invite", "inv-out:" + s.account, now);
  return { ok: true, paid };
}
