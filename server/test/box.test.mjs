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
await t("box open: server rolls and pays once, repeat returns the same result, tier is limited by the server level", async () => {
  const b0 = (await raw("GET", "/acct/state", null, tok))[1].state;
  let [st, r] = await signed("POST", "/acct/box/open", { kind: "L", level: 16, q: 100, n: 0 }, tok); assert.equal(st, 200); assert.ok(r.gifts.length >= 1 && r.gifts.length <= 3);
  for (const g of r.gifts) if (g.type === 0) assert.ok(g.amount >= 100 && g.amount <= 500, "level 1 server tier, not the claimed 16: " + g.amount);
  const sum = (t) => r.gifts.filter((g) => g.type === t).reduce((a, g) => a + g.amount, 0);
  assert.equal(r.state.coins, b0.coins + sum(0)); assert.equal(r.state.diamonds, b0.diamonds + sum(1));
  const [, r2] = await signed("POST", "/acct/box/open", { kind: "L", level: 1, q: 0, n: 0 }, tok); assert.equal(r2.repeat, true); assert.deepEqual(r2.gifts, r.gifts); assert.equal(r2.state.coins, r.state.coins);
  [st, r] = await signed("POST", "/acct/box/open", { kind: "X", n: 1 }, tok); assert.equal(r.error, "bad_box");
  [st, r] = await raw("POST", "/acct/box/open", { kind: "L", n: 2 }, tok); assert.equal(st, 401);
  for (let i = 1; i < 12; i++) { [st, r] = await signed("POST", "/acct/box/open", { kind: "S", level: 1, q: 0, n: 10 + i }, tok); assert.equal(st, 200); }
  [st, r] = await signed("POST", "/acct/box/open", { kind: "S", level: 1, q: 0, n: 99 }, tok); assert.equal(r.error, "cap_reached");   // 12 boxes a day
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
console.log("box tests passed");
