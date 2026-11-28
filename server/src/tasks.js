// Waimzel v0.47: Tasks section. Three tabs: daily (5 tasks, renew every day), weekly (5, every Monday), monthly (4, on the 1st). UTC days.
// Progress is counted from the ledger rows the SERVER wrote for server-run matches (ww_xp) and from the daily-login claim, so computer, bluetooth and offline games add nothing.
// Claim is done by the player, once per task (ledger tx), coins and gems from the server ledger. One free reroll per day swaps one unclaimed task for another.
import * as A from "./account.js";
import { sha256 } from "./account.js";

// Task types. "wallwar" and "variety" (try different games) are not offered yet: Wall War is the only server-run game, so they would be the same as "play" or could never finish.
export const T = {
  // need = ladder of levels, from easy to hard; label key is the type
  TYPES: {
    play:      { daily: [2, 3, 5],  weekly: [10, 15, 20], monthly: [40, 60] },
    win:       { daily: [1, 2],     weekly: [5, 8],       monthly: [20, 30] },
    opponents: { daily: [2],        weekly: [4, 6],       monthly: [12, 20] },
    streak:    { daily: [2],        weekly: [3],          monthly: [5] },
    login:     { daily: [1],        weekly: [4, 6],       monthly: [15, 20] },
  },
  COUNT: { daily: 5, weekly: 5, monthly: 4 },
  COINS: { daily: [100, 180], weekly: [700, 1200], monthly: [3000, 5000] },
  GEMS:  { daily: [0, 2],     weekly: [5, 12],     monthly: [15, 30] },
  REROLLS_PER_DAY: 1,
};
const PERIODS = ["daily", "weekly", "monthly"];
const dayOf = (t) => Math.floor(t / 86400e3);
const weekStart = (d) => d - ((d + 3) % 7);                       // Monday; day 0 was a Thursday
const monthRange = (t) => { const x = new Date(t), a = Date.UTC(x.getUTCFullYear(), x.getUTCMonth(), 1), b = Date.UTC(x.getUTCFullYear(), x.getUTCMonth() + 1, 1); return [dayOf(a), dayOf(b), x.getUTCFullYear() * 12 + x.getUTCMonth()]; };
export function range(period, now) {
  const d = dayOf(now);
  if (period === "daily") return { from: d, to: d + 1, key: "d" + d };
  if (period === "weekly") { const w = weekStart(d); return { from: w, to: w + 7, key: "w" + w }; }
  const [a, b, m] = monthRange(now); return { from: a, to: b, key: "m" + m };
}
let ready = new WeakSet();
async function ensure(db) {
  if (ready.has(db)) return;
  await db.prepare("CREATE TABLE IF NOT EXISTS task_slots (account TEXT NOT NULL, pkey TEXT NOT NULL, slot INTEGER NOT NULL, salt INTEGER NOT NULL DEFAULT 0, PRIMARY KEY (account, pkey, slot))").bind().run();
  await db.prepare("CREATE TABLE IF NOT EXISTS task_rerolls (account TEXT NOT NULL, day INTEGER NOT NULL, n INTEGER NOT NULL, PRIMARY KEY (account, day))").bind().run();
  ready.add(db);
}
const u32 = async (s) => parseInt((await sha256(s)).slice(0, 8), 16);

/** The task for a slot: deterministic from account, period, slot and reroll salt, so it never changes under the player. */
export async function taskFor(account, period, pkey, slot, salt) {
  const types = Object.keys(T.TYPES), n = T.COUNT[period];
  const order = [...types].sort((x, y) => 0);                   // stable base order
  // each slot gets its own type: a seeded shuffle of the types decides which type goes to which slot; extra slots reuse types with a harder or easier level
  const seed = await u32(`${account}|${pkey}|shuf`);
  const shuffled = order.map((t, i) => ({ t, k: (seed * (i + 7) + i * 2654435761) >>> 0 })).sort((a, b) => a.k - b.k).map((x) => x.t);
  const type = salt === 0 ? shuffled[slot % shuffled.length] : types[(await u32(`${account}|${pkey}|${slot}|${salt}|type`)) % types.length];
  const lv = T.TYPES[type][period], li = (await u32(`${account}|${pkey}|${slot}|${salt}|lv`)) % lv.length;
  const rank = lv.length === 1 ? 0.5 : li / (lv.length - 1), uc = (await u32(`${account}|${pkey}|${slot}|${salt}|c`)) / 4294967296, ug = (await u32(`${account}|${pkey}|${slot}|${salt}|g`)) / 4294967296;
  const [cl, ch] = T.COINS[period], [gl, gh] = T.GEMS[period], f = (r, u) => 0.5 * r + 0.5 * u;
  const coins = cl + Math.floor((ch - cl) * f(rank, uc)), gems = gl + Math.floor((gh - gl + 0.999) * f(rank, ug));
  return { type, need: lv[li], coins, gems: Math.min(gh, gems) };
}

async function progress(db, account, type, from, to) {
  if (type === "play") return (await db.prepare("SELECT COUNT(*) n FROM ledger WHERE account=? AND source='ww_xp' AND day>=? AND day<?").bind(account, from, to).first()).n;
  if (type === "win") return (await db.prepare("SELECT COUNT(*) n FROM ledger WHERE account=? AND source='ww_xp' AND day>=? AND day<? AND delta>=30").bind(account, from, to).first()).n;
  if (type === "login") return (await db.prepare("SELECT COUNT(*) n FROM ledger WHERE account=? AND source='daily' AND day>=? AND day<?").bind(account, from, to).first()).n;
  if (type === "opponents") return (await db.prepare("SELECT COUNT(DISTINCT s.account) n FROM ledger l JOIN mseats s ON s.code=substr(l.tx,6) WHERE l.account=? AND l.source='ww_xp' AND l.day>=? AND l.day<? AND s.account<>?").bind(account, from, to, account).first()).n;
  if (type === "streak") {
    const rows = (await db.prepare("SELECT delta FROM ledger WHERE account=? AND source='ww_xp' AND day>=? AND day<? ORDER BY ts, rowid").bind(account, from, to).all()).results;
    let best = 0, run = 0; for (const r of rows) { run = r.delta >= 30 ? run + 1 : 0; best = Math.max(best, run); } return best;
  }
  return 0;
}
const txOf = (pkey, slot, salt) => `tk:${pkey}:${slot}:${salt}`;

export async function status(db, account, now) {
  await ensure(db);
  const out = { now, periods: {}, rerollsLeft: 0 };
  for (const p of PERIODS) {
    const r = range(p, now), slots = (await db.prepare("SELECT slot,salt FROM task_slots WHERE account=? AND pkey=?").bind(account, r.key).all()).results;
    const salts = {}; for (const s of slots) salts[s.slot] = s.salt;
    const tasks = [];
    for (let slot = 0; slot < T.COUNT[p]; slot++) {
      const salt = salts[slot] || 0, t = await taskFor(account, p, r.key, slot, salt);
      const have = Math.min(t.need, await progress(db, account, t.type, r.from, r.to));
      const done = await db.prepare("SELECT 1 x FROM ledger WHERE account=? AND tx=?").bind(account, txOf(r.key, slot, salt) + ":c").first();
      tasks.push({ slot, type: t.type, need: t.need, have, coins: t.coins, gems: t.gems, state: done ? "claimed" : have >= t.need ? "claim" : "progress" });
    }
    out.periods[p] = { key: r.key, endsInDays: r.to - dayOf(now), tasks };
  }
  const rr = await db.prepare("SELECT n FROM task_rerolls WHERE account=? AND day=?").bind(account, dayOf(now)).first();
  out.rerollsLeft = Math.max(0, T.REROLLS_PER_DAY - (rr ? rr.n : 0));
  return out;
}

export async function claim(db, s, period, slot, now) {
  await ensure(db);
  if (!PERIODS.includes(period) || !Number.isInteger(slot) || slot < 0 || slot >= T.COUNT[period]) return { error: "bad_task" };
  const r = range(period, now), row = await db.prepare("SELECT salt FROM task_slots WHERE account=? AND pkey=? AND slot=?").bind(s.account, r.key, slot).first(), salt = row ? row.salt : 0;
  const t = await taskFor(s.account, period, r.key, slot, salt);
  if (await progress(db, s.account, t.type, r.from, r.to) < t.need) return { error: "not_done" };
  const tx = txOf(r.key, slot, salt);
  const c = await A.creditVerified(db, s.account, "coins", t.coins, "task", tx + ":c", now);
  const g = t.gems > 0 ? await A.creditVerified(db, s.account, "diamonds", t.gems, "task", tx + ":g", now) : false;   // its own tx: a retry after a crash still delivers the gems, never twice
  if (!c && !g) return { error: "already_claimed" };
  return { ok: true, coins: c ? t.coins : 0, gems: g ? t.gems : 0 };
}

/** One free reroll per day: swaps one UNCLAIMED task of any tab for another. Progress already made in the period still counts. */
export async function reroll(db, s, period, slot, now) {
  await ensure(db);
  if (!PERIODS.includes(period) || !Number.isInteger(slot) || slot < 0 || slot >= T.COUNT[period]) return { error: "bad_task" };
  const r = range(period, now), d = dayOf(now);
  const row = await db.prepare("SELECT salt FROM task_slots WHERE account=? AND pkey=? AND slot=?").bind(s.account, r.key, slot).first(), salt = row ? row.salt : 0;
  if (await db.prepare("SELECT 1 x FROM ledger WHERE account=? AND tx=?").bind(s.account, txOf(r.key, slot, salt) + ":c").first()) return { error: "already_claimed" };
  const used = await db.prepare("INSERT INTO task_rerolls(account,day,n) VALUES(?,?,1) ON CONFLICT(account,day) DO UPDATE SET n=n+1 WHERE n<?").bind(s.account, d, T.REROLLS_PER_DAY).run();
  if (used.meta.changes !== 1) return { error: "no_reroll_left" };
  await db.prepare("INSERT INTO task_slots(account,pkey,slot,salt) VALUES(?,?,?,1) ON CONFLICT(account,pkey,slot) DO UPDATE SET salt=salt+1").bind(s.account, r.key, slot).run();
  return { ok: true };
}
