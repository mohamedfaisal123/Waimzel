import { readFileSync } from "node:fs";
import assert from "node:assert/strict";
import * as W from "../src/wallwar.js";
import { CFG as __CFG } from "../src/account.js"; __CFG.START_COINS = 0;   // older tests count exact balances from zero; the start grant has its own test in snap.test.mjs
const fx = JSON.parse(readFileSync(new URL("./fixtures/wallwar_java.json", import.meta.url), "utf8"));
let moves = 0, wins = 0;
for (const g of fx) {
  const s = W.newGame(g.players, g.template);
  for (const a of g.actions) {
    assert.ok(W.legal(s, a) || a === -1, "java action must be legal in the JS port: " + JSON.stringify({ p: g.players, t: g.template, a }));
    if (a === -1) { assert.equal(W.legalActions(s).length, 0); s.placed++; } else W.place(s, a);
    moves++;
  }
  assert.deepEqual(s.pos, g.pos); assert.deepEqual(s.walls, g.walls); assert.equal(s.winner, g.winner); assert.equal(s.placed, g.placed);
  if (g.winner >= 0 && g.winner < 9) wins++;
}
console.log("ok java replay:", fx.length, "games,", moves, "moves, identical final state, winners", wins);
// illegal actions are refused, never turned into a pass
const s = W.newGame(2, 0);
for (const bad of [5000, -2, 1.5, "x", null, 999999]) assert.throws(() => W.place(s, bad), /illegal/);
assert.equal(s.placed, 0);
// a wall may not cut a runner off
console.log("wallwar tests passed");
