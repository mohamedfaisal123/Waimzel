// Waimzel v0.47: weekly leaderboard. Score = XP the SERVER credited for server-run matches this week (ledger source ww_xp), so offline, bot and Bluetooth games add nothing.
// The week runs Monday to Sunday (UTC days). Other players are shown by invite code only.
import { auth, isGuest } from "./account.js";
import { mine, codeFor } from "./invite.js";
import { isGuest as guest } from "./account.js";
export const LB = { TOP: 20 };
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
  return { top, me: { code: mc ? mc.code : "", rank: myRank, points: myPts }, weekStart: from * 86400000, weekEnd: to * 86400000 };
}
