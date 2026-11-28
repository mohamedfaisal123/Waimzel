// Waimzel v0.47: weekly leaderboard. Score = XP the SERVER credited for server-run matches this week (ledger source ww_xp), so offline, bot and Bluetooth games add nothing.
// The week runs Monday to Sunday (UTC days). Other players are shown by invite code only.
import { auth, isGuest, creditVerified } from "./account.js";
import { mrecEnsure } from "./wwmatch.js";
import { mine, codeFor } from "./invite.js";
import { isGuest as guest } from "./account.js";
// Weekly prizes (paid by the server, once, for the week that just ended). Balanced against the economy: a top-3 week is about one to one and a half weeks of normal income.
// To qualify an account needs at least 10 server matches that week against at least 5 different accounts; ranks only count qualifying accounts.
export const LB = { TOP: 20, MIN_MATCHES: 10, MIN_OPPONENTS: 5,
  PRIZES: [{ to: 1, coins: 3000, gems: 30 }, { to: 2, coins: 2000, gems: 20 }, { to: 3, coins: 1200, gems: 12 }, { to: 10, coins: 500, gems: 5 }, { to: 20, coins: 200, gems: 0 }] };
export const prizeFor = (rank) => { for (const p of LB.PRIZES) if (rank >= 1 && rank <= p.to) return { coins: p.coins, gems: p.gems }; return { coins: 0, gems: 0 }; };
async function qualifies(db, account, from, to) {
  await mrecEnsure(db);
  const r = await db.prepare("SELECT COUNT(*) n, COUNT(DISTINCT opp) o FROM mrec WHERE account=? AND ts>=? AND ts<?").bind(account, from * 86400000, to * 86400000).first();
  return r.n >= LB.MIN_MATCHES && r.o >= LB.MIN_OPPONENTS;
}
/** Last week's result for this account: {week, rank, coins, gems, claimed}. rank 0 means no prize. */
export async function lastWeek(db, account, now) {
  const to = weekStart(now), from = to - 7;
  const rows = (await db.prepare("SELECT account, SUM(delta) pts FROM ledger WHERE source='ww_xp' AND day>=? AND day<? GROUP BY account HAVING SUM(delta)>0 ORDER BY pts DESC, account LIMIT 200").bind(from, to).all()).results;
  let rank = 0, pos = 0;
  for (const r of rows) { if (guest(r.account) || !(await qualifies(db, r.account, from, to))) continue; pos++; if (r.account === account) { rank = pos; break; } if (pos >= 20) break; }
  const p = rank ? prizeFor(rank) : { coins: 0, gems: 0 };
  const done = await db.prepare("SELECT 1 x FROM ledger WHERE account=? AND tx=?").bind(account, "lb:" + from).first();
  return { week: from * 86400000, rank: p.coins || p.gems ? rank : 0, coins: p.coins, gems: p.gems, claimed: !!done };
}
export async function claim(db, token, now) {
  const s = await auth(db, token, now); if (!s) return { error: "unauthorized" };
  if (isGuest(s.account)) return { error: "needs_account" };
  const w = await lastWeek(db, s.account, now);
  if (!w.rank) return { error: "no_prize" };
  if (w.claimed) return { error: "already_claimed" };
  const key = "lb:" + (weekStart(now) - 7);
  if (w.coins > 0) await creditVerified(db, s.account, "coins", w.coins, "lb_coins", key, now);
  if (w.gems > 0) await creditVerified(db, s.account, "diamonds", w.gems, "lb_gems", key + ":g", now);
  return { ok: true, rank: w.rank, coins: w.coins, gems: w.gems };
}
const dayOf = (now) => Math.floor(now / 86400000);
export const weekStart = (now) => { const d = dayOf(now); return d - ((d + 3) % 7); };   // day 0 (1970-01-01) was a Thursday
export async function weekly(db, token, now) {
  const s = await auth(db, token, now); if (!s) return { error: "unauthorized" };
  if (isGuest(s.account)) return { error: "needs_account" };
  const from = weekStart(now), to = from + 7;
  await mine(db, token, now);                                      // my own code must exist so I can appear
  const rows = (await db.prepare("SELECT account, SUM(delta) pts FROM ledger WHERE source='ww_xp' AND day>=? AND day<? GROUP BY account HAVING SUM(delta)>0 ORDER BY pts DESC, account LIMIT 200").bind(from, to).all()).results;
  const top = [];
  let myRank = 0, myPts = 0;
  for (let i = 0; i < rows.length; i++) {
    const r = rows[i];
    if (r.account === s.account) { myRank = i + 1; myPts = r.pts; }
    if (top.length < LB.TOP) { const c = guest(r.account) ? null : await codeFor(db, r.account); if (c) top.push({ rank: i + 1, code: c, points: r.pts, me: r.account === s.account }); }
  }
  const mc = await db.prepare("SELECT code FROM invites WHERE account=?").bind(s.account).first();
  const prize = await lastWeek(db, s.account, now);
  return { prizes: LB.PRIZES, minMatches: LB.MIN_MATCHES, minOpponents: LB.MIN_OPPONENTS, prize, top, me: { code: mc ? mc.code : "", rank: myRank, points: myPts }, weekStart: from * 86400000, weekEnd: to * 86400000 };
}
