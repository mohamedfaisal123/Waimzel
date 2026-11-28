// Waimzel v0.48: reward boxes and rewarded ads are rolled and paid by the SERVER. The phone only says "open box n of kind k at level l".
// The roll uses server randomness, each box number is paid once (a repeat returns the same result), boxes per day are capped, and a box can only be opened when the server counted it as earned.
import * as A from "./account.js";
import * as S from "./snap.js";
import { mrecEnsure } from "./wwmatch.js";
const day = (t) => Math.floor(t / 86400e3);
/** Celebration tier decided by the server from what it actually paid: 3 Master box or 20000+ worth, 2 an outfit or dance or 5000+, 1 500+, else 0. (type 0 = coins, 1 = gems, anything else is an item.) */
export function tierOf(kind, gifts) {
  let worth = 0, item = false;
  for (const g of gifts) { if (g.type === 0) worth += g.amount; else if (g.type === 1) worth += g.amount * 100; else item = true; }
  return kind === "X" || worth >= 20000 ? 3 : item || worth >= 5000 ? 2 : worth >= 500 ? 1 : 0;
}

export const B = {
  KINDS: /^[LSWAMBXD]$/, MASTER_COINS: 50000, MASTER_STREAK: 11, MASTER_MIN_OPP_LEVEL: 8, MASTER_MIN_DISTINCT: 6, MASTER_GAP_MS: 30 * 86400e3,
  GIANT_GAP: 5, GIANT_PER_BOX: 3, HARD_OPP_MIN: 10, HARD_PER_BOX: 5, EVEN_PER_BOX: 10, VARIETY_OPPONENTS: 5, ACH_DISTINCT: [10, 25, 50, 100],
  UNDERDOG_GAP: 3, UNDERDOG_PER_BOX: 3, LEGEND_OWN_MAX: 5, LEGEND_OPP_MIN: 14, MAX_LEVEL: 16, DAILY: 12,
  COINS: [[100, 500], [300, 1200], [800, 2500], [1500, 4000], [2500, 5000]],
  GEMS: [[1, 3], [1, 5], [2, 8], [3, 12], [5, 15]],
  OUTFIT_MAX: [1500, 5000, 12000, 40000, Infinity],
  NEED: [1000, 1000, 1500, 2200, 3200, 4800, 7000, 10000, 15000, 23000, 35000, 55000, 90000, 160000, 320000],
};
const tier = (l) => (l <= 3 ? 0 : l <= 6 ? 1 : l <= 9 ? 2 : l <= 12 ? 3 : 4);
export function levelFor(pts) { let l = 1, t = 0; while (l < 16 && pts >= t + B.NEED[l - 1]) { t += B.NEED[l - 1]; l++; } return l; }
const ri = (n) => { const b = new Uint32Array(1); crypto.getRandomValues(b); return b[0] % n; };
const rf = () => { const b = new Uint32Array(1); crypto.getRandomValues(b); return b[0] / 4294967296; };
const between = (lo, hi) => lo + ri(hi - lo + 1);
const amt = (range, q) => between(range[0] + Math.round((range[1] - range[0]) * 0.6 * q), range[1]);
const rareChance = (l) => 0.06 + 0.02 * (Math.max(1, l) - 1);

/** Pure roll: owned = {outfits:[], dances:[]}. Returns [{type:0 coin|1 gem|2 dance|3 outfit, amount, id}]. */
export function roll(level, q, owned, itemsLeft) {
  const t = tier(level), pn = rf(), n = pn < 0.62 ? 1 : pn < 0.90 ? 2 : 3;
  const kinds = [0, 1, 2, 3], out = [], rare = Math.min(0.6, rareChance(level) * (1 + q));
  const dances = []; for (let i = 0; i < S.DANCES; i++) if (!owned.dances.includes(i)) dances.push(i);
  const outfits = [];
  for (let id = 1; id <= 21; id++) {
    if (owned.outfits.includes(id) || S.STARTER.has(id)) continue;
    const dia = !!S.OUTFIT_DIAMONDS[id], price = dia ? Infinity : (S.OUTFIT_COINS[id] || 0);
    if (!dia && price <= 0) continue;
    if (dia ? t === 4 : price <= B.OUTFIT_MAX[t]) outfits.push(id);
  }
  let items = itemsLeft;
  while (out.length < n && kinds.length) {
    const w = [kinds.includes(0) ? 1 : 0, kinds.includes(1) ? 0.6 : 0, kinds.includes(2) && dances.length && items > 0 ? rare : 0, kinds.includes(3) && outfits.length && items > 0 ? rare : 0];
    const sum = w[0] + w[1] + w[2] + w[3]; if (sum <= 0) break;
    if (w[0] + w[1] <= 0 && rf() >= Math.min(1, 3 * rare)) break;
    let x = rf() * sum, k = 0; while (k < 3 && x >= w[k]) { x -= w[k]; k++; }
    kinds.splice(kinds.indexOf(k), 1);
    if (k === 0) out.push({ type: 0, amount: amt(B.COINS[t], q), id: 0 });
    else if (k === 1) out.push({ type: 1, amount: amt(B.GEMS[t], q), id: 0 });
    else if (k === 2) { const id = dances.splice(ri(dances.length), 1)[0]; items--; out.push({ type: 2, amount: 0, id }); }
    else { const id = outfits.splice(ri(outfits.length), 1)[0]; items--; out.push({ type: 3, amount: 0, id }); }
  }
  if (!out.length) out.push({ type: 0, amount: amt(B.COINS[t], q), id: 0 });
  return out;
}

const ready = new WeakSet();
async function ensure(db) {
  if (ready.has(db)) return;
  await db.prepare("CREATE TABLE IF NOT EXISTS boxlog (account TEXT NOT NULL, n INTEGER NOT NULL, day INTEGER NOT NULL, result TEXT NOT NULL, PRIMARY KEY (account, n))").bind().run();
  try { await db.prepare("ALTER TABLE boxlog ADD COLUMN kind TEXT NOT NULL DEFAULT ''").bind().run(); } catch { /* already there */ }
  ready.add(db);
}
// v0.49: boxes are EARNED on the server, counted from server-run matches only (ledger rows ww_xp; a win is delta>=30).
// L: one per level reached on the server curve. S: every 5 wins in a row. W: win milestones. M: every 25 matches.
// Points per server match: a win 105 (the phone's equal-level win), a loss 40 while below level 4.
export const MILESTONES = [10, 25, 50, 100, 250, 500];
export async function earned(db, account) {
  const rows = (await db.prepare("SELECT delta FROM ledger WHERE account=? AND source='ww_xp' ORDER BY rowid").bind(account).all()).results;
  let pts = 0, wins = 0, streak = 0, S = 0;
  for (const r of rows) {
    const win = r.delta >= 30; const lvl = levelFor(pts);
    if (win) { wins++; streak++; pts += 105; if (streak >= 5) { streak = 0; S++; } } else { streak = 0; if (lvl < 4) pts += 40; }
  }
  return { level: levelFor(pts), L: levelFor(pts) - 1, S, W: MILESTONES.filter((m) => wins >= m).length, M: Math.floor(rows.length / 25), played: rows.length, wins };
}
async function openedCounts(db, account, e) {
  const rows = (await db.prepare("SELECT kind, COUNT(*) c FROM boxlog WHERE account=? GROUP BY kind").bind(account).all()).results;
  const o = { L: 0, S: 0, W: 0, M: 0, B: 0, X: 0, D: 0, A: 0 }; let legacy = 0;
  for (const r of rows) { if (r.kind in o) o[r.kind] = r.c; else legacy += r.c; }
  // v0.48 opened boxes were logged without a kind. They already paid out, so they use up earned boxes first (L, W, S, M); this never grants more than the server counted.
  for (const k of ["L", "W", "S", "M"]) { const take = Math.min(legacy, Math.max(0, e[k] - o[k])); o[k] += take; legacy -= take; }
  return o;
}
// v0.51: boxes that need the opponent's level, counted from the match record (mrec, written by the server when a match finishes).
// B: one per 3 wins over someone 3+ levels higher (underdog) plus one per win by a level <=5 player over a level 14+ player (legend hunter).
// X (hidden Master box): 11 wins in a row, each over a level 8+ opponent who is not below you, against at least 6 different accounts; at most one per 30 days.
export async function extra(db, account) {
  await mrecEnsure(db);
  const rows = (await db.prepare("SELECT code, opp, result, ts, opp_lv, own_lv FROM mrec WHERE account=? AND opp_lv>0 AND own_lv>0 ORDER BY ts, code").bind(account).all()).results;
  let under = 0, legend = 0, giant = 0, hard = 0, even = 0, X = 0, run = [], lastX = -Infinity, firstWin = 0, firstUp = 0;
  const opps = new Set(), byDay = {};
  for (const r of rows) {
    opps.add(r.opp);
    const d = Math.floor(r.ts / 86400e3); (byDay[d] = byDay[d] || []).push(r.opp);
    if (r.result === 1) {
      firstWin = 1;
      if (r.opp_lv > r.own_lv) firstUp = 1;
      if (r.opp_lv - r.own_lv >= B.UNDERDOG_GAP) under++;
      if (r.opp_lv - r.own_lv >= B.GIANT_GAP) giant++;
      if (r.opp_lv >= B.HARD_OPP_MIN) hard++;
      if (Math.abs(r.opp_lv - r.own_lv) <= 1) even++;
      if (r.own_lv <= B.LEGEND_OWN_MAX && r.opp_lv >= B.LEGEND_OPP_MIN) legend++;
    }
    if (r.result === 1 && r.opp_lv >= B.MASTER_MIN_OPP_LEVEL && r.opp_lv >= r.own_lv) {
      run.push(r);
      if (run.length >= B.MASTER_STREAK) {
        const distinct = new Set(run.map((z) => z.opp)).size;
        if (distinct >= B.MASTER_MIN_DISTINCT && r.ts - lastX >= B.MASTER_GAP_MS) { X++; lastX = r.ts; }
        run = [];
      }
    } else run = [];
  }
  let D = 0; for (const d in byDay) if (byDay[d].length >= B.VARIETY_OPPONENTS && new Set(byDay[d]).size >= B.VARIETY_OPPONENTS) D++;
  const A = firstWin + firstUp + B.ACH_DISTINCT.filter((n) => opps.size >= n).length;
  return { B: Math.floor(under / B.UNDERDOG_PER_BOX) + legend + Math.floor(even / B.EVEN_PER_BOX), M: Math.floor(giant / B.GIANT_PER_BOX) + Math.floor(hard / B.HARD_PER_BOX), X, D, A };
}
/** Boxes waiting for this account: [{kind, level}] in a fixed order (levels first). */
export async function pending(db, account) {
  await ensure(db);
  const e = await earned(db, account), o = await openedCounts(db, account, e), out = [], x = await extra(db, account);
  e.M += x.M;
  for (let i = o.L; i < e.L; i++) out.push({ kind: "L", level: i + 2 });
  for (const k of ["W", "S", "M"]) for (let i = o[k]; i < e[k]; i++) out.push({ kind: k, level: e.level });
  for (let i = o.B; i < x.B; i++) out.push({ kind: "B", level: e.level });
  for (let i = o.D; i < x.D; i++) out.push({ kind: "D", level: e.level });
  for (let i = o.A; i < x.A; i++) out.push({ kind: "A", level: e.level });
  for (let i = o.X; i < x.X; i++) out.push({ kind: "X", level: e.level });   // hidden: only listed once earned
  return { pending: out, level: e.level };
}
export async function open(db, s, body, now) {
  await ensure(db); await S.ensure(db);
  if (A.isGuest(s.account)) return { error: "needs_account" };
  const n = body.n, kind = body.kind;
  if (!Number.isInteger(n) || n < 0 || n > 1e6 || typeof kind !== "string" || !B.KINDS.test(kind)) return { error: "bad_box" };
  const prev = await db.prepare("SELECT result, kind FROM boxlog WHERE account=? AND n=?").bind(s.account, n).first();
  if (prev) return { ok: true, repeat: true, tier: tierOf(prev.kind, JSON.parse(prev.result)), gifts: JSON.parse(prev.result), state: await A.state(db, s.account), inventory: await S.inventory(db, s.account) };
  const d = day(now);
  const cnt = (await db.prepare("SELECT COUNT(*) c FROM boxlog WHERE account=? AND day=?").bind(s.account, d).first()).c;
  if (cnt >= B.DAILY) return { error: "cap_reached" };
  const pd = await pending(db, s.account);
  const box = pd.pending.find((x) => x.kind === kind);
  if (!box) return { error: "none_pending" };                 // the server counts what was earned; the phone cannot ask for a box it did not earn
  const level = box.level, q = kind === "M" || kind === "D" ? 0.3 : kind === "B" ? 0.6 : 0;
  const inv = await S.inventory(db, s.account);
  const used = (await db.prepare("SELECT COUNT(*) c FROM inv WHERE account=? AND src='box' AND ts>=?").bind(s.account, d * 86400e3).first()).c;
  const gifts = kind === "X" ? [{ type: 0, amount: B.MASTER_COINS, id: 0 }] : roll(level, q, inv, Math.max(0, S.LIM.BOX_ITEMS_DAILY - used));
  const claim = await db.prepare("INSERT OR IGNORE INTO boxlog(account,n,day,result,kind) VALUES(?,?,?,?,?)").bind(s.account, n, d, JSON.stringify(gifts), kind).run();
  if (claim.meta.changes !== 1) return { error: "retry" };
  let i = 0;
  for (const g of gifts) {
    if (g.type === 0) await A.creditVerified(db, s.account, "coins", g.amount, "box", "box:" + n + ":c", now);
    else if (g.type === 1) await A.creditVerified(db, s.account, "diamonds", g.amount, "box", "box:" + n + ":d", now);
    else await db.prepare("INSERT OR IGNORE INTO inv(account,kind,id,src,ts) VALUES(?,?,?,?,?)").bind(s.account, g.type === 2 ? "dance" : "outfit", g.id, "box", now).run();
    i++;
  }
  return { ok: true, tier: tierOf(kind, gifts), gifts, state: await A.state(db, s.account), inventory: await S.inventory(db, s.account) };
}

/** One finished rewarded ad: the server picks the amounts and counts the day. */
export async function ad(db, s, body, now) {
  if (A.isGuest(s.account)) return { error: "needs_account" };
  const tx = body.tx;
  if (typeof tx !== "string" || !/^ad:[A-Za-z0-9-]{8,60}$/.test(tx)) return { error: "bad_tx" };
  const c = await A.creditCapped(db, s.account, "coins", A.CFG.ADS.coins, "ad_coins", tx, now);
  if (c) await A.creditCapped(db, s.account, "diamonds", A.CFG.ADS.diamonds, "ad_diamonds", tx + ":g", now);
  return c ? { ok: true, coins: A.CFG.ADS.coins.amount, state: await A.state(db, s.account) } : { error: "cap_reached" };
}
