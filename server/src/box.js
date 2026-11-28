// Waimzel v0.48: reward boxes and rewarded ads are rolled and paid by the SERVER. The phone only says "open box n of kind k at level l".
// The roll uses server randomness, each box number is paid once (a repeat returns the same result), and boxes per day are capped.
import * as A from "./account.js";
import * as S from "./snap.js";
const day = (t) => Math.floor(t / 86400e3);
export const B = {
  KINDS: /^[LSWAMB]$/, MAX_LEVEL: 16, DAILY: 12,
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
  ready.add(db);
}
async function serverLevel(db, account) {
  const r = await db.prepare("SELECT data FROM snap WHERE account=?").bind(account).first();
  let p = 0; try { p = r ? JSON.parse(r.data).points || 0 : 0; } catch { p = 0; }
  return levelFor(p);
}
export async function open(db, s, body, now) {
  await ensure(db); await S.ensure(db);
  if (A.isGuest(s.account)) return { error: "needs_account" };
  const n = body.n, kind = body.kind;
  if (!Number.isInteger(n) || n < 0 || n > 1e6 || typeof kind !== "string" || !B.KINDS.test(kind)) return { error: "bad_box" };
  const prev = await db.prepare("SELECT result FROM boxlog WHERE account=? AND n=?").bind(s.account, n).first();
  if (prev) return { ok: true, repeat: true, gifts: JSON.parse(prev.result), state: await A.state(db, s.account), inventory: await S.inventory(db, s.account) };
  const d = day(now);
  const cnt = (await db.prepare("SELECT COUNT(*) c FROM boxlog WHERE account=? AND day=?").bind(s.account, d).first()).c;
  if (cnt >= B.DAILY) return { error: "cap_reached" };
  const sl = await serverLevel(db, s.account);
  const level = Math.max(1, Math.min(sl, Number.isInteger(body.level) ? body.level : 1));   // the phone cannot ask for a better tier than the level the server knows
  const q = Math.max(0, Math.min(100, Number.isInteger(body.q) ? body.q : 0)) / 100;
  const inv = await S.inventory(db, s.account);
  const used = (await db.prepare("SELECT COUNT(*) c FROM inv WHERE account=? AND src='box' AND ts>=?").bind(s.account, d * 86400e3).first()).c;
  const gifts = roll(level, q, inv, Math.max(0, S.LIM.BOX_ITEMS_DAILY - used));
  const claim = await db.prepare("INSERT OR IGNORE INTO boxlog(account,n,day,result) VALUES(?,?,?,?)").bind(s.account, n, d, JSON.stringify(gifts)).run();
  if (claim.meta.changes !== 1) return { error: "retry" };
  let i = 0;
  for (const g of gifts) {
    if (g.type === 0) await A.creditVerified(db, s.account, "coins", g.amount, "box", "box:" + n + ":c", now);
    else if (g.type === 1) await A.creditVerified(db, s.account, "diamonds", g.amount, "box", "box:" + n + ":d", now);
    else await db.prepare("INSERT OR IGNORE INTO inv(account,kind,id,src,ts) VALUES(?,?,?,?,?)").bind(s.account, g.type === 2 ? "dance" : "outfit", g.id, "box", now).run();
    i++;
  }
  return { ok: true, gifts, state: await A.state(db, s.account), inventory: await S.inventory(db, s.account) };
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
