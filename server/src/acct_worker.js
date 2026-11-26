// Accounts-only Worker entry (no rooms). Same logic as the full Worker's /acct routes. env: DB (D1 binding).
import { handleAccount } from "./api.js";
export default {
  async fetch(req, env) {
    const r = await handleAccount(req, env);
    if (r) return r;
    const u = new URL(req.url);
    if (u.pathname === "/health") return new Response(JSON.stringify({ ok: true }), { headers: { "content-type": "application/json" } });
    return new Response(JSON.stringify({ error: "not_found" }), { status: 404, headers: { "content-type": "application/json" } });
  },
};
