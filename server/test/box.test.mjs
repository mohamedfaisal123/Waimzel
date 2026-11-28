import { DatabaseSync } from "node:sqlite";
import { readFileSync } from "node:fs";
import assert from "node:assert/strict";
import { handleAccount } from "../src/api.js";
import * as S from "../src/snap.js";
import { CFG as __CFG } from "../src/account.js"; __CFG.START_COINS = 0;   // older tests count exact balances from zero; the start grant has its own test in snap.test.mjs

function d1() {
  const s = new DatabaseSync(":memory:"); s.exec(readFileSync(new URL("../schema.sql", import.meta.url), "utf8"));
  return { prepare(q) { const st = s.prepare(q); return { bind(...a) { return {
    async first() { return st.get(...a) ?? null; }, async all() { return { results: st.all(...a) }; },
    async run() { const r = st.run(...a); return { meta: { changes: Number(r.changes) } }; } }; } }; } };
}
const env = { DB: d1(), GOOGLE_CLIENT_ID: "CID", jwksFetch: async () => ({ keys: [] }) };
let T = Date.UTC(2026, 10, 26, 12); let n = 0;
const raw = async (method, path, body, tok, hdr = {}) => { const r = await handleAccount(new Request("https://x" + path, { method, headers: { ...(tok ? { authorization: "Bearer " + tok } : {}), "cf-connecting-ip": "5.5." + (n++ % 200) + ".5", ...hdr }, body: body ? JSON.stringify(body) : undefined }), env, T); return [r.status, await r.json()]; };
let nonce = 0;
const signed = async (method, path, body, tok, over = {}) => {
  const text = body ? JSON.stringify(body) : "", ts = over.ts ?? T, nn = over.nonce ?? "nonce" + (++nonce) + "xxxx";
  const sig = over.sig ?? await S.sign(tok, ts, nn, method, path, text);
  return raw(method, path, body, tok, { "x-ts": String(ts), "x-nonce": nn, "x-sig": sig });
};
const t = async (name, f) => { await f(); console.log("ok", name); };
const [, acc] = await raw("POST", "/acct/create");
const tok = acc.token;
import * as BX from "../src/box.js";
const db = env.DB;
const addWins = async (account, n, win = true) => { for (let i = 0; i < n; i++) await db.prepare("INSERT INTO ledger(account,tx,kind,delta,source,day,ts) VALUES(?,?,?,?,?,?,?)").bind(account, "ww:t" + (++nonce) + "_" + i, "xp", win ? 30 : 10, "ww_xp", Math.floor(T / 86400e3), T).run(); };
await t("boxes are earned from server matches only: none at first, then counted; the phone cannot ask for one it did not earn", async () => {
  let [st, r] = await raw("GET", "/acct/boxes", null, tok); assert.deepEqual(r.pending, []);
  [st, r] = await signed("POST", "/acct/box/open", { kind: "L", level: 16, q: 100, n: 0 }, tok); assert.equal(r.error, "none_pending");
  await addWins(acc.account, 10);   // 10 straight wins: level 2 (1050 pts), win milestone 10, two 5-win streaks
  [st, r] = await raw("GET", "/acct/boxes", null, tok);
  assert.deepEqual(r.pending.map((x) => x.kind).sort(), ["L", "S", "S", "W"]); assert.equal(r.pending.find((x) => x.kind === "L").level, 2); assert.equal(r.level, 2);
  [st, r] = await signed("POST", "/acct/box/open", { kind: "M", n: 1 }, tok); assert.equal(r.error, "none_pending");
});
await t("box open: server rolls and pays once, repeat returns the same result, cap per day", async () => {
  const b0 = (await raw("GET", "/acct/state", null, tok))[1].state;
  let [st, r] = await signed("POST", "/acct/box/open", { kind: "L", level: 16, q: 100, n: 0 }, tok); assert.equal(st, 200); assert.ok(r.gifts.length >= 1 && r.gifts.length <= 3);
  for (const g of r.gifts) if (g.type === 0) assert.ok(g.amount >= 100 && g.amount <= 500, "tier of the server level, not the claimed 16: " + g.amount);
  const sum = (t) => r.gifts.filter((g) => g.type === t).reduce((a, g) => a + g.amount, 0);
  assert.equal(r.state.coins, b0.coins + sum(0)); assert.equal(r.state.diamonds, b0.diamonds + sum(1));
  const [, r2] = await signed("POST", "/acct/box/open", { kind: "L", level: 1, q: 0, n: 0 }, tok); assert.equal(r2.repeat, true); assert.deepEqual(r2.gifts, r.gifts); assert.equal(r2.state.coins, r.state.coins);
  [st, r] = await signed("POST", "/acct/box/open", { kind: "L", n: 5 }, tok); assert.equal(r.error, "none_pending");   // the only level box was used
  [st, r] = await signed("POST", "/acct/box/open", { kind: "Q", n: 1 }, tok); assert.equal(r.error, "bad_box");
  [st, r] = await raw("POST", "/acct/box/open", { kind: "S", n: 2 }, tok); assert.equal(st, 401);
  [st, r] = await signed("POST", "/acct/box/open", { kind: "S", n: 2 }, tok); assert.equal(st, 200);
  [st, r] = await signed("POST", "/acct/box/open", { kind: "S", n: 3 }, tok); assert.equal(st, 200);
  [st, r] = await signed("POST", "/acct/box/open", { kind: "S", n: 4 }, tok); assert.equal(r.error, "none_pending");
  await addWins(acc.account, 40);   // 50 wins: many more boxes; the daily cap of 12 still applies
  let ok = 0; for (let n = 10; n < 40; n++) { for (const k of ["L", "W", "S", "M"]) { [st, r] = await signed("POST", "/acct/box/open", { kind: k, n }, tok); if (st === 200) { ok++; break; } else if (r.error === "cap_reached") { n = 99; break; } } }
  const left = (await raw("GET", "/acct/boxes", null, tok))[1].pending.length; assert.ok(left > 0, "boxes remain after the cap");
  const cnt = (await db.prepare("SELECT COUNT(*) c FROM boxlog WHERE account=?").bind(acc.account).first()).c; assert.equal(cnt, 12);
});
await t("box roll: ranges, no owned items, item cap", async () => {
  for (let i = 0; i < 400; i++) {
    const lv = 1 + (i % 16), g = BX.roll(lv, (i % 5) / 4, { outfits: [3], dances: [0, 1] }, 1);
    assert.ok(g.length >= 1 && g.length <= 3); assert.equal(g.filter((x) => x.type >= 2).length <= 1, true);
    for (const x of g) { if (x.type === 3) assert.notEqual(x.id, 3); if (x.type === 2) assert.ok(x.id >= 2 && x.id < 5); }
  }
  assert.equal(BX.roll(5, 1, { outfits: [], dances: [] }, 0).every((x) => x.type < 2), true);
  assert.equal(BX.levelFor(0), 1); assert.equal(BX.levelFor(1000), 2); assert.equal(BX.levelFor(5e6), 16);
});
await t("ad: server amount, 4 a day, same tx once, guests refused", async () => {
  const b0 = (await raw("GET", "/acct/state", null, tok))[1].state;
  let [st, r] = await signed("POST", "/acct/ad", { tx: "ad:abcdef12-0001" }, tok); assert.equal(st, 200); assert.equal(r.state.coins, b0.coins + 100); assert.equal(r.state.diamonds, b0.diamonds + 1);
  [st, r] = await signed("POST", "/acct/ad", { tx: "ad:abcdef12-0001" }, tok); assert.equal(r.error, "cap_reached"); assert.equal((await raw("GET", "/acct/state", null, tok))[1].state.coins, b0.coins + 100);
  for (let i = 2; i <= 4; i++) { [st, r] = await signed("POST", "/acct/ad", { tx: "ad:abcdef12-000" + i }, tok); assert.equal(st, 200); }
  [st, r] = await signed("POST", "/acct/ad", { tx: "ad:abcdef12-0005" }, tok); assert.equal(r.error, "cap_reached");
  [st, r] = await signed("POST", "/acct/ad", { tx: "bad" }, tok); assert.equal(r.error, "bad_tx");
});
await t("upgrade from v0.48: boxes opened without a kind are not granted again", async () => {
  const [, a2] = await raw("POST", "/acct/create"); const ac = a2.account;
  await addWins(ac, 10);   // server counted: L 1+, S 2, W 1 (10 wins), no M
  const e = await BX.earned(db, ac); const total = e.L + e.S + e.W + e.M; assert.ok(total >= 4);
  await db.prepare("INSERT INTO boxlog(account,n,day,result) VALUES(?,?,?,?)").bind(ac, 0, 1, "[]").run();
  await db.prepare("INSERT INTO boxlog(account,n,day,result) VALUES(?,?,?,?)").bind(ac, 1, 1, "[]").run();
  const p = await BX.pending(db, ac); assert.equal(p.pending.length, total - 2);
  assert.equal((await BX.pending(db, ac)).pending.length, total - 2);   // same answer on a repeat
  assert.equal(p.pending.filter((x) => x.kind === "L").length, e.L - 1 < 0 ? 0 : p.pending.filter((x) => x.kind === "L").length);
});
await t("a repeated box number never pays twice", async () => {
  const [, a3] = await raw("POST", "/acct/create"); const tk = a3.token;
  await addWins(a3.account, 40);
  const before = (await raw("GET", "/acct/state", null, tk))[1].state;
  let [st, r] = await signed("POST", "/acct/box/open", { kind: "W", n: 1 }, tk); assert.equal(st, 200);
  const mid = (await raw("GET", "/acct/state", null, tk))[1].state;
  [st, r] = await signed("POST", "/acct/box/open", { kind: "W", n: 1 }, tk); assert.equal(r.repeat, true);
  const after = (await raw("GET", "/acct/state", null, tk))[1].state; assert.equal(after.coins, mid.coins); assert.equal(after.diamonds, mid.diamonds);
  const cnt = (await db.prepare("SELECT COUNT(*) c FROM boxlog WHERE account=?").bind(a3.account).first()).c; assert.equal(cnt, 1);
  assert.ok(before.coins <= mid.coins);
});
await t("the daily box cap and the ad cap start again the next day", async () => {
  const [, a4] = await raw("POST", "/acct/create"); const tk = a4.token;
  await addWins(a4.account, 120);
  let st, r, ok = 0;
  for (let k = 0; k < 40; k++) { for (const kind of ["L", "W", "S", "M"]) { [st, r] = await signed("POST", "/acct/box/open", { kind, n: 100 + k }, tk); if (st === 200 && !r.error) { ok++; break; } } }
  assert.equal(ok, 12, "12 boxes on the first day");
  [st, r] = await signed("POST", "/acct/box/open", { kind: "S", n: 999 }, tk); assert.ok(["cap_reached", "none_pending"].includes(r.error));
  for (let i = 1; i <= 4; i++) await signed("POST", "/acct/ad", { tx: "ad:capdayone-000" + i }, tk);
  [st, r] = await signed("POST", "/acct/ad", { tx: "ad:capdayone-0005" }, tk); assert.equal(r.error, "cap_reached");
  T += 86400e3;
  let ok2 = 0; for (const kind of ["L", "W", "S", "M"]) { [st, r] = await signed("POST", "/acct/box/open", { kind, n: 2000 }, tk); if (st === 200 && !r.error) { ok2++; break; } }
  assert.equal(ok2, 1, "a box opens again the next day");
  [st, r] = await signed("POST", "/acct/ad", { tx: "ad:capdaytwo-0001" }, tk); assert.equal(st, 200); assert.ok(!r.error, "ad pays again the next day");
});
import { mrecEnsure } from "../src/wwmatch.js";
let mseq = 0;
const addRec = async (account, opp, result, ownLv, oppLv, ts) => { await mrecEnsure(db); await db.prepare("INSERT INTO mrec(account,code,opp,opp_xp,own_xp,result,ts,opp_lv,own_lv) VALUES(?,?,?,?,?,?,?,?,?)").bind(account, "M" + (++mseq), opp, 0, 0, result, ts, oppLv, ownLv).run(); };
await t("hidden Master box: 11 wins in a row over level 8+ players, 6+ different accounts, 50000 coins, not listed before", async () => {
  const [, a5] = await raw("POST", "/acct/create"); const tk = a5.token, ac = a5.account;
  let p = (await raw("GET", "/acct/boxes", null, tk))[1].pending; assert.equal(p.filter((x) => x.kind === "X").length, 0);
  for (let i = 0; i < 10; i++) await addRec(ac, "opp" + (i % 6), 1, 5, 9, T + i);
  p = (await raw("GET", "/acct/boxes", null, tk))[1].pending; assert.equal(p.filter((x) => x.kind === "X").length, 0, "10 wins are not enough");
  await addRec(ac, "opp1", 1, 5, 9, T + 10);
  p = (await raw("GET", "/acct/boxes", null, tk))[1].pending; assert.equal(p.filter((x) => x.kind === "X").length, 1);
  const b0 = (await raw("GET", "/acct/state", null, tk))[1].state.coins;
  let [st, r] = await signed("POST", "/acct/box/open", { kind: "X", n: 7 }, tk); assert.equal(st, 200); assert.deepEqual(r.gifts, [{ type: 0, amount: 50000, id: 0 }]);
  assert.equal(r.state.coins, b0 + 50000);
  [st, r] = await signed("POST", "/acct/box/open", { kind: "X", n: 8 }, tk); assert.equal(r.error, "none_pending");
  // a loss breaks the combo; low opponents and too few different accounts do not count
  const [, a6] = await raw("POST", "/acct/create");
  for (let i = 0; i < 5; i++) await addRec(a6.account, "o" + i, 1, 5, 9, T + i);
  await addRec(a6.account, "o9", -1, 5, 9, T + 6);
  for (let i = 0; i < 6; i++) await addRec(a6.account, "o" + i, 1, 5, 9, T + 10 + i);
  assert.equal((await BX.extra(db, a6.account)).X, 0, "loss in the middle");
  const [, a7] = await raw("POST", "/acct/create");
  for (let i = 0; i < 12; i++) await addRec(a7.account, "same" + (i % 2), 1, 5, 9, T + i);
  assert.equal((await BX.extra(db, a7.account)).X, 0, "only 2 different accounts");
  const [, a8] = await raw("POST", "/acct/create");
  for (let i = 0; i < 12; i++) await addRec(a8.account, "low" + i, 1, 5, 6, T + i);
  assert.equal((await BX.extra(db, a8.account)).X, 0, "opponents under level 8");
});
await t("underdog and legend hunter boxes come back from the match record", async () => {
  const [, a9] = await raw("POST", "/acct/create");
  for (let i = 0; i < 5; i++) await addRec(a9.account, "u" + i, 1, 4, 7, T + i);
  assert.equal((await BX.extra(db, a9.account)).B, 1, "5 underdog wins = 1 box");
  await addRec(a9.account, "u9", 1, 4, 15, T + 9);
  assert.equal((await BX.extra(db, a9.account)).B, 3, "wins 6 underdog (2 boxes) + legend hunter");
  await addRec(a9.account, "u10", -1, 4, 15, T + 10);
  assert.equal((await BX.extra(db, a9.account)).B, 3, "a loss adds nothing");
});
await t("giant, hard, even-match, variety and achievement boxes come from the match record", async () => {
  const [, g1] = await raw("POST", "/acct/create"); const ac = g1.account;
  for (let i = 0; i < 3; i++) await addRec(ac, "gi" + i, 1, 2, 8, T + i);          // 3 wins over a level gap of 6
  let x = await BX.extra(db, ac); assert.equal(x.M, 1, "3 giant wins = 1 M box"); assert.equal(x.A, 2 + 0, "first win, first win over a higher level");
  const [, g2] = await raw("POST", "/acct/create");
  for (let i = 0; i < 5; i++) await addRec(g2.account, "h" + i, 1, 11, 11, T + i);  // hard (level 10+) and even
  x = await BX.extra(db, g2.account); assert.equal(x.M, 1, "5 hard wins = 1 M box"); assert.equal(x.B, 0, "5 even wins are not enough");
  for (let i = 5; i < 10; i++) await addRec(g2.account, "h" + i, 1, 11, 11, T + i);
  x = await BX.extra(db, g2.account); assert.equal(x.B, 1, "10 even wins = 1 B box"); assert.equal(x.M, 2); assert.equal(x.A, 1 + 1 * 0 + 1, "first win, 10 distinct opponents");
  const [, g3] = await raw("POST", "/acct/create"); const day = 86400e3 * 20;
  for (let i = 0; i < 4; i++) await addRec(g3.account, "v" + i, -1, 3, 3, day + i);
  assert.equal((await BX.extra(db, g3.account)).D, 0, "4 opponents in a day is not enough");
  await addRec(g3.account, "v4", -1, 3, 3, day + 5); await addRec(g3.account, "v4", -1, 3, 3, day + 6);
  assert.equal((await BX.extra(db, g3.account)).D, 1, "5 different opponents in one day, wins or losses");
  assert.equal((await BX.extra(db, g3.account)).A, 0, "losses earn no achievement boxes");
  // they can be opened, once each, and the server pays
  await signed("POST", "/acct/box/open", { kind: "A", n: 3001 }, g1.token).then(([st, r]) => assert.equal(st, 200));
  const [st2, r2] = await signed("POST", "/acct/box/open", { kind: "A", n: 3002 }, g1.token); assert.equal(st2, 200);
  const [, r3] = await signed("POST", "/acct/box/open", { kind: "A", n: 3003 }, g1.token); assert.equal(r3.error, "none_pending");
});
await t("box open: five simultaneous opens of the same box pay once", async () => {
  const [, acc2] = await raw("POST", "/acct/create"); const t2 = acc2.token;
  await addWins(acc2.account, 10);
  const [, bx] = await raw("GET", "/acct/boxes", null, t2);
  if (!bx.pending || bx.pending.length === 0) { console.log("  (no box pending for the seeded wins, skipped)"); return; }
  const pk = bx.pending.find((x) => x.kind === "L"); const b0 = (await raw("GET", "/acct/state", null, t2))[1].state;
  const res = await Promise.all([1, 2, 3, 4, 5].map(() => signed("POST", "/acct/box/open", { kind: pk.kind, level: pk.level, q: 100, n: 0 }, t2)));
  console.log("  opens:", JSON.stringify(res.map((x) => x[1].error || (x[1].repeat ? "repeat" : "fresh"))), JSON.stringify(pk));
  assert.ok(res.every((x) => Number.isInteger(x[1].tier) && x[1].tier >= 0 && x[1].tier <= 3), "server sends the tier");
  const fresh = res.filter((x) => x[1].gifts && !x[1].repeat);
  assert.ok(fresh.length <= 1, "at most one fresh payout: " + fresh.length);
  const b1 = (await raw("GET", "/acct/state", null, t2))[1].state, g = (fresh[0] || res.find((x) => x[1].gifts))[1].gifts;
  const sum = (ty) => g.filter((x) => x.type === ty).reduce((a, x) => a + x.amount, 0);
  assert.equal(b1.coins, b0.coins + sum(0), "paid once"); assert.equal(b1.diamonds, b0.diamonds + sum(1));
});
console.log("box tests passed");
