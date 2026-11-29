import assert from "node:assert/strict";
import w from "../src/acct_worker.js";
const r = await w.fetch(new Request("https://x/health"), {});
const j = await r.json();
assert.equal(j.ok, true); assert.ok(j.version); assert.ok(j.commit);
console.log("health tests passed", JSON.stringify(j));
