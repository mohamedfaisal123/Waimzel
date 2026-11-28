// Waimzel v0.41: daily reward ladder with streak, daily tasks, monthly season. All amounts, days and counts are decided here.
// Tasks and season points come only from matches the SERVER ran (ledger source ww_xp); offline, bot and Bluetooth games add nothing.
import * as A from "./account.js";
export const D = {
  LADDER: [60, 80, 100, 120, 150, 180, 300],
  TASKS: { play1: { need: 1, coins: 40 }, play3: { need: 3, coins: 80 }, win1: { need: 1, coins: 60 } },
  SEASON_TIERS: [{ pts: 1500, coins: 4000 }, { pts: 600, coins: 1500 }, { pts: 200, coins: 500 }],
};
const day = (t) => Math.floor(t / 86400e3);
const monthOf = (t) => { const d = new Date(t); return d.getUTCFullYear() * 12 + d.getUTCMonth(); };
const monthStartDay = (m) => day(Date.UTC(Math.floor(m / 12), m % 12, 1));
const ready = new WeakSet();
async function ensure(db) {
  if (ready.has(db)) return;
  await db.prepare("CREATE TABLE IF NOT EXISTS daily (account TEXT PRIMARY KEY, streak INTEGER NOT NULL, last_day INTEGER NOT NULL)").bind().run();
  ready.add(db);
}
async function matchesToday(db, account, d) {
  const r = await db.prepare("SELECT COUNT(*) n, SUM(CASE WHEN delta>=30 THEN 1 ELSE 0 END) w FROM ledger WHERE account=? AND source='ww_xp' AND day=?").bind(account, d).first();
  return { played: r?.n || 0, won: r?.w || 0 };
}
async function seasonPoints(db, account, m) {
  const a = monthStartDay(m), b = monthStartDay(m + 1);
  const r = await db.prepare("SELECT COALESCE(SUM(delta),0) p FROM ledger WHERE account=? AND source='ww_xp' AND day>=? AND day<?").bind(account, a, b).first();
  return r?.p || 0;
}
const tier = (p) => D.SEASON_TIERS.find((t) => p >= t.pts) || null;

export async function status(db, account, now) {
  await ensure(db);
  const d = day(now), row = await db.prepare("SELECT streak, last_day FROM daily WHERE account=?").bind(account).first();
  const alive = row && row.last_day >= d - 1;
  const streak = alive ? row.streak : 0, claimed = !!row && row.last_day === d;
  const nextIdx = claimed ? streak % 7 : streak % 7;      // index of the ladder step the next claim pays
  const { played, won } = await matchesToday(db, account, d);
  const prog = { play1: played, play3: played, win1: won };
  const tasks = [];
  for (const [id, t] of Object.entries(D.TASKS)) {
    const done = await db.prepare("SELECT 1 x FROM ledger WHERE account=? AND tx=?").bind(account, "task:" + id + ":" + d).first();
    tasks.push({ id, need: t.need, have: Math.min(prog[id], t.need), coins: t.coins, claimed: !!done });
  }
  const m = monthOf(now), pts = await seasonPoints(db, account, m), prev = await seasonPoints(db, account, m - 1);
  const pt = tier(prev), got = pt && await db.prepare("SELECT 1 x FROM ledger WHERE account=? AND tx=?").bind(account, "season:" + (m - 1)).first();
  return { day: d, streak, claimed, nextCoins: D.LADDER[nextIdx], ladder: D.LADDER, tasks,
    season: { month: m, points: pts, tiers: D.SEASON_TIERS, endsInDays: monthStartDay(m + 1) - d, prevReward: pt && !got ? pt.coins : 0 } };
}

export async function claimDaily(db, s, now) {
  await ensure(db);
  const d = day(now), row = await db.prepare("SELECT streak, last_day FROM daily WHERE account=?").bind(s.account).first();
  if (row && row.last_day === d) return { error: "already_today" };
  const streak = row && row.last_day === d - 1 ? row.streak + 1 : 1;
  const coins = D.LADDER[(streak - 1) % 7];
  await db.prepare("INSERT INTO daily(account,streak,last_day) VALUES(?,?,?) ON CONFLICT(account) DO UPDATE SET streak=excluded.streak, last_day=excluded.last_day WHERE last_day<excluded.last_day").bind(s.account, streak, d).run();
  const chk = await db.prepare("SELECT last_day FROM daily WHERE account=?").bind(s.account).first();
  if (!chk || chk.last_day !== d) return { error: "already_today" };
  await A.creditVerified(db, s.account, "coins", coins, "daily", "dly:" + d, now);
  return { ok: true, streak, coins };
}

export async function claimTask(db, s, id, now) {
  await ensure(db);
  const t = D.TASKS[id]; if (!t) return { error: "bad_task" };
  const d = day(now), { played, won } = await matchesToday(db, s.account, d);
  if ((id === "win1" ? won : played) < t.need) return { error: "not_done" };
  const tx = "task:" + id + ":" + d;
  if (await db.prepare("SELECT 1 x FROM ledger WHERE account=? AND tx=?").bind(s.account, tx).first()) return { error: "already_today" };
  await A.creditVerified(db, s.account, "coins", t.coins, "task", tx, now);
  return { ok: true, coins: t.coins };
}

export async function claimSeason(db, s, now) {
  await ensure(db);
  const m = monthOf(now) - 1, pt = tier(await seasonPoints(db, s.account, m));
  if (!pt) return { error: "no_reward" };
  const tx = "season:" + m;
  if (await db.prepare("SELECT 1 x FROM ledger WHERE account=? AND tx=?").bind(s.account, tx).first()) return { error: "already_claimed" };
  await A.creditVerified(db, s.account, "coins", pt.coins, "season", tx, now);
  return { ok: true, coins: pt.coins };
}
