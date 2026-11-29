// Accounts-only Worker entry (no rooms). Same logic as the full Worker's /acct routes. env: DB (D1 binding).
import { handleAccount } from "./api.js";
import { BUILD } from "./version.js";
export default {
  async fetch(req, env) {
    // The Google Web client id is public (it is the audience the server checks), so it can live in the code. env can override it.
    const r = await handleAccount(req, { ...env, GOOGLE_CLIENT_ID: env.GOOGLE_CLIENT_ID || "288472066568-13jteeqmfkeegl626ha1dmestobjjovf.apps.googleusercontent.com", MAIL_SENDER: env.MAIL_SENDER || "waimzelgame@gmail.com" });
    if (r) return r;
    const u = new URL(req.url);
    if (u.pathname === "/health") return new Response(JSON.stringify({ ok: true, version: BUILD.version, commit: BUILD.commit }), { headers: { "content-type": "application/json" } });
    return new Response(JSON.stringify({ error: "not_found" }), { status: 404, headers: { "content-type": "application/json" } });
  },
};
