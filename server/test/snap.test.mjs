import { DatabaseSync } from "node:sqlite";
import { readFileSync } from "node:fs";
import assert from "node:assert/strict";
import { handleAccount } from "../src/api.js";
import * as S from "../src/snap.js";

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
await t("signed request required: missing, wrong key, wrong body, old timestamp, replay", async () => {
  let [st, r] = await raw("POST", "/acct/snapshot", { rev: 0, data: { points: 10 } }, tok); assert.equal(st, 401); assert.equal(r.error, "bad_signature");
  [st, r] = await signed("POST", "/acct/snapshot", { rev: 0, data: { points: 10 } }, tok, { sig: "00".repeat(32) }); assert.equal(st, 401);
  const text = JSON.stringify({ rev: 0, data: { points: 10 } }), sig = await S.sign(tok, T, "fixednonce1", "POST", "/acct/snapshot", text);
  [st, r] = await raw("POST", "/acct/snapshot", { rev: 0, data: { points: 99999 } }, tok, { "x-ts": String(T), "x-nonce": "fixednonce1", "x-sig": sig }); assert.equal(st, 401);   // body edited after signing
  [st, r] = await signed("POST", "/acct/snapshot", { rev: 0, data: { points: 10 } }, tok, { ts: T - 10 * 60e3 }); assert.equal(st, 401);
  [st, r] = await raw("POST", "/acct/snapshot", { rev: 0, data: { points: 10 } }, tok, { "x-ts": String(T), "x-nonce": "fixednonce1", "x-sig": sig }); assert.equal(st, 200);
  [st, r] = await raw("POST", "/acct/snapshot", { rev: 1, data: { points: 10 } }, tok, { "x-ts": String(T), "x-nonce": "fixednonce1", "x-sig": await S.sign(tok, T, "fixednonce1", "POST", "/acct/snapshot", JSON.stringify({ rev: 1, data: { points: 10 } })) });
  assert.equal(st, 401); assert.equal(r.error, "replay");                                    // same nonce twice
});
await t("snapshot: revision check, restore on another phone, bad values refused", async () => {
  let [st, r] = await signed("POST", "/acct/snapshot", { rev: 0, data: { points: 20 } }, tok); assert.equal(st, 409); assert.equal(r.snapshot.rev, 1);   // stale: the server copy comes back
  [st, r] = await signed("POST", "/acct/snapshot", { rev: 1, data: { points: 500, nick: "Mo", boxes: "L:3:80", level: 2 } }, tok); assert.equal(st, 200); assert.equal(r.rev, 2);
  [st, r] = await raw("POST", "/acct/login", { recoveryCode: acc.recoveryCode }); const tok2 = r.token;       // another phone
  [st, r] = await raw("GET", "/acct/snapshot", null, tok2); assert.equal(r.data.points, 500); assert.equal(r.data.nick, "Mo"); assert.equal(r.rev, 2);
  [st, r] = await signed("POST", "/acct/snapshot", { rev: 2, data: { points: -5 } }, tok2); assert.equal(st, 400);
  [st, r] = await signed("POST", "/acct/snapshot", { rev: 2, data: { worn: 14 } }, tok2); assert.equal(st, 400);   // wearing an outfit not owned
  [st, r] = await signed("POST", "/acct/snapshot", { rev: 2, data: { coins: 999999 } }, tok2); assert.equal(st, 200);
  [st, r] = await raw("GET", "/acct/snapshot", null, tok2); assert.equal(r.data.coins, undefined); assert.equal(r.state.coins, 0);   // balances are never taken from a snapshot
});
await t("xp can only rise by the daily cap", async () => {
  let [st, r] = await raw("GET", "/acct/snapshot", null, tok); const rev = r.rev;
  [st, r] = await signed("POST", "/acct/snapshot", { rev, data: { points: 500 + S.LIM.XP_DAILY_CAP + 1 } }, tok); assert.equal(r.error, "xp_cap");
  [st, r] = await signed("POST", "/acct/snapshot", { rev, data: { points: 500 + 1000 } }, tok); assert.equal(st, 200);
});
await t("buying: server price, never below zero, once, then wearable", async () => {
  let [st, r] = await signed("POST", "/acct/buy", { id: 7 }, tok); assert.equal(st, 402);                       // 80000 coins, has 0
  [st, r] = await signed("POST", "/acct/buy", { id: 1 }, tok); assert.equal(r.error, "not_for_sale");           // free starter outfit
  [st, r] = await signed("POST", "/acct/buy", { id: 99 }, tok); assert.equal(r.error, "not_for_sale");
  await env.DB.prepare("UPDATE accounts SET coins=1000").bind().run();
  [st, r] = await signed("POST", "/acct/buy", { id: 3, price: 1 }, tok); assert.equal(st, 200); assert.equal(r.state.coins, 200); assert.deepEqual(r.inventory.outfits, [3]);   // client price ignored
  [st, r] = await signed("POST", "/acct/buy", { id: 3 }, tok); assert.equal(r.already, true); assert.equal(r.state.coins, 200);
  [st, r] = await signed("POST", "/acct/buy", { id: 4 }, tok); assert.equal(st, 402);
  [st, r] = await raw("GET", "/acct/snapshot", null, tok); const rev = r.rev;
  [st, r] = await signed("POST", "/acct/snapshot", { rev, data: { worn: 3 } }, tok); assert.equal(st, 200);
});
await t("box items: a few per day, then the cap", async () => {
  let [st, r] = await signed("POST", "/acct/box-item", { kind: "dance", id: 0 }, tok); assert.equal(st, 200);
  [st, r] = await signed("POST", "/acct/box-item", { kind: "dance", id: 1 }, tok); [st, r] = await signed("POST", "/acct/box-item", { kind: "dance", id: 2 }, tok);
  [st, r] = await signed("POST", "/acct/box-item", { kind: "dance", id: 3 }, tok); assert.equal(r.error, "cap_reached");
  [st, r] = await signed("POST", "/acct/box-item", { kind: "dance", id: 9 }, tok); assert.equal(r.error, "bad_item");
  T += 86400e3; [st, r] = await signed("POST", "/acct/box-item", { kind: "dance", id: 3 }, tok); assert.equal(st, 200);   // next day
});
await t("offline claims: balance only up to the daily cap, a client balance is never accepted", async () => {
  const ev = (seq, tx, kind, delta) => ({ seq, tx, kind, delta, source: "match" });
  let [st, r] = await raw("GET", "/acct/state", null, tok); const last = r.lastSeq, before = r.state.coins;
  [st, r] = await raw("POST", "/acct/events", { events: [ev(last + 1, "m-a", "coins", 1000), ev(last + 2, "m-b", "coins", 1000), ev(last + 3, "m-c", "diamonds", 9)] }, tok);
  assert.deepEqual(r.results.map((x) => x.status), ["capped_claim", "capped_claim", "capped_claim"]);
  assert.equal(r.state.coins, before + 1500); assert.equal(r.state.diamonds, 5);
  [st, r] = await raw("POST", "/acct/events", { events: [ev(last + 4, "m-d", "coins", 500)] }, tok); assert.equal(r.results[0].status, "unverified_claim");   // cap used up today
  [st, r] = await raw("POST", "/acct/events", { events: [{ seq: last + 5, tx: "x", kind: "coins", delta: 100000, source: "balance" }] }, tok); assert.equal(r.results[0].status, "unverified_claim");   // unknown source
});
await t("events can be made signed-only for the new app", async () => {
  env.REQUIRE_SIG_EVENTS = "1";
  let [st, r] = await raw("GET", "/acct/state", null, tok); const last = r.lastSeq;
  [st, r] = await raw("POST", "/acct/events", { events: [{ seq: last + 1, tx: "z1", kind: "coins", delta: 5, source: "match" }] }, tok); assert.equal(st, 401);
  [st, r] = await signed("POST", "/acct/events", { events: [{ seq: last + 1, tx: "z1", kind: "coins", delta: 5, source: "match" }] }, tok); assert.equal(st, 200);
  env.REQUIRE_SIG_EVENTS = "0";
});
console.log("snapshot tests passed");
