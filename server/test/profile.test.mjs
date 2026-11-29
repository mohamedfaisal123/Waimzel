import { DatabaseSync } from "node:sqlite";
import { readFileSync } from "node:fs";
import assert from "node:assert/strict";
import { handleAccount } from "../src/api.js";
import * as W from "../src/wallwar.js";
import { CFG as __CFG } from "../src/account.js"; __CFG.START_COINS = 0;   // older tests count exact balances from zero; the start grant has its own test in snap.test.mjs

function d1() {
  const s = new DatabaseSync(":memory:"); s.exec(readFileSync(new URL("../schema.sql", import.meta.url), "utf8"));
  return { prepare(q) { const st = s.prepare(q); return { bind(...a) { return {
    async first() { return st.get(...a) ?? null; }, async all() { return { results: st.all(...a) }; },
    async run() { const r = st.run(...a); return { meta: { changes: Number(r.changes) } }; } }; } }; } };
}
const env = { DB: d1(), GOOGLE_CLIENT_ID: "CID", jwksFetch: async () => ({ keys: [] }) };
let T = Date.UTC(2026, 10, 26, 12), ipn = 0;
const call = async (method, path, body, tok) => { const r = await handleAccount(new Request("https://x" + path, { method, headers: { ...(tok ? { authorization: "Bearer " + tok } : {}), "cf-connecting-ip": "9.9.9." + (ipn++ % 200), "content-type": "application/json" }, body: method === "POST" ? JSON.stringify(body || {}) : undefined }), env, T); return [r.status, await r.json()]; };
const acct = async () => (await call("POST", "/acct/create"))[1];
const coins = async (tok) => (await call("GET", "/acct/state", null, tok))[1].state.coins;
let n = 0; const t = async (name, f) => { await f(); n++; console.log("ok", name); };

const guest = async () => (await call("POST", "/acct/guest"))[1];
await t("profile: set name and avatar, read back, unique ignoring case", async () => {
  const a = await acct(), b = await acct();
  let [st, r] = await call("GET", "/acct/profile", null, a.token); assert.equal(st, 200); assert.equal(r.username, ""); assert.equal(r.avatar, 0); assert.ok(r.code);
  [st, r] = await call("POST", "/acct/profile", { username: "Mo_Faisal", avatar: 3 }, a.token); assert.equal(st, 200); assert.equal(r.username, "Mo_Faisal");
  [st, r] = await call("GET", "/acct/profile", null, a.token); assert.equal(r.username, "Mo_Faisal"); assert.equal(r.avatar, 3);
  [st, r] = await call("POST", "/acct/profile", { username: "mo_faisal" }, b.token); assert.equal(st, 409 === st ? st : 400); assert.equal(r.error, "name_taken");
  [st, r] = await call("POST", "/acct/profile", { username: "ab" }, b.token); assert.equal(r.error, "bad_name");
  [st, r] = await call("POST", "/acct/profile", { username: "bad name!" }, b.token); assert.equal(r.error, "bad_name");
  [st, r] = await call("POST", "/acct/profile", { username: "Okname", avatar: 99 }, b.token); assert.equal(r.error, "bad_avatar");
  [st, r] = await call("POST", "/acct/profile", { avatar: 2 }, b.token); assert.equal(r.error, "bad_name");   // no name yet
  [st, r] = await call("POST", "/acct/profile", { username: "Mo_Faisal", avatar: 5 }, a.token); assert.equal(r.ok, true);   // own name again is fine
});
await t("profile: guests have none, public view hides ids and email", async () => {
  const g = await guest(); const [st, r] = await call("GET", "/acct/profile", null, g.token); assert.equal(r.error, "needs_account");
  const a = await acct(), b = await acct();
  await call("POST", "/acct/profile", { username: "Viewer_One", avatar: 1 }, a.token); await call("POST", "/acct/profile", { username: "Target_Two", avatar: 7 }, b.token);
  let [s2, p] = await call("GET", "/acct/player?name=target_two", null, a.token); assert.equal(s2, 200);
  assert.equal(p.username, "Target_Two"); assert.equal(p.avatar, 7); assert.equal(p.relation, "none"); assert.equal(p.self, false);
  assert.deepEqual(Object.keys(p).sort(), ["avatar", "friends", "relation", "self", "since", "username", "xp"]);
  [s2, p] = await call("GET", "/acct/player?name=nobody_here", null, a.token); assert.equal(p.error, "no_player");
  [s2, p] = await call("GET", "/acct/player?name=viewer_one", null, a.token); assert.equal(p.self, true);
});
await t("profile: search by prefix, never returns me", async () => {
  const a = await acct(), b = await acct(), c = await acct();
  await call("POST", "/acct/profile", { username: "Zed_Alpha" }, a.token); await call("POST", "/acct/profile", { username: "Zed_Beta" }, b.token); await call("POST", "/acct/profile", { username: "Other" }, c.token);
  let [st, r] = await call("GET", "/acct/search?q=zed", null, a.token); assert.deepEqual(r.players.map((x) => x.username), ["Zed_Beta"]);
  [st, r] = await call("GET", "/acct/search?q=z", null, a.token); assert.deepEqual(r.players, []);
});
await t("friends by username: add by name, list shows names", async () => {
  const a = await acct(), b = await acct();
  await call("POST", "/acct/profile", { username: "Friend_A", avatar: 4 }, a.token); await call("POST", "/acct/profile", { username: "Friend_B", avatar: 9 }, b.token);
  let [st, r] = await call("POST", "/acct/friends/add", { name: "friend_b" }, a.token); assert.equal(st, 200); assert.equal(r.status, "asked");
  [st, r] = await call("GET", "/acct/friends", null, b.token); assert.equal(r.incoming[0].username, "Friend_A"); assert.equal(r.incoming[0].avatar, 4);
  [st, r] = await call("POST", "/acct/friends/add", { name: "friend_a" }, b.token); assert.equal(r.status, "friends");
  [st, r] = await call("GET", "/acct/friends", null, a.token); assert.equal(r.friends[0].username, "Friend_B");
  [st, r] = await call("GET", "/acct/player?name=friend_b", null, a.token); assert.equal(r.relation, "friends"); assert.equal(r.friends, 1);
  [st, r] = await call("POST", "/acct/friends/add", { name: "no_such_player" }, a.token); assert.equal(r.error, "bad_code");
});
await t("profile: deleting the account frees the username", async () => {
  const a = await acct(), b = await acct();
  await call("POST", "/acct/profile", { username: "Gone_Soon" }, a.token);
  assert.equal((await call("POST", "/acct/delete", { confirm: "DELETE" }, a.token))[0], 200);
  const [st, r] = await call("POST", "/acct/profile", { username: "gone_soon" }, b.token); assert.equal(r.ok, true);
});
console.log("profile tests", n);
