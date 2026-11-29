// HTTP routes for accounts. Source only, NOT deployed. env: DB (D1), GOOGLE_CLIENT_ID (web client id, audience), optional jwksFetch for tests.
import * as A from "./account.js";
import * as M from "./wwmatch.js";
import * as S from "./snap.js";
import * as BX from "./box.js";
import * as DY from "./daily.js";
import * as IV from "./invite.js";
import * as FRD from "./friends.js";
import * as PRF from "./profile.js";
import * as LBD from "./board.js";
import * as TSK from "./tasks.js";

const JWKS_URL = "https://www.googleapis.com/oauth2/v3/certs";
const json = (o, status = 200) => new Response(JSON.stringify(o), { status, headers: { "content-type": "application/json", "cache-control": "no-store" } });
const bearer = (req) => { const h = req.headers.get("authorization") || ""; return h.startsWith("Bearer ") ? h.slice(7) : ""; };
const ipOf = (req) => req.headers.get("cf-connecting-ip") || "unknown";

async function jwks(env) {
  if (env.jwksFetch) return env.jwksFetch();
  const cache = caches.default, key = new Request(JWKS_URL);
  let r = await cache.match(key);
  if (!r) { r = await fetch(JWKS_URL); if (!r.ok) throw new Error("jwks"); const c = new Response(r.body, r); c.headers.set("cache-control", "public, max-age=3600"); await cache.put(key, c.clone()); r = c; }
  return r.json();
}

export async function handleAccount(req, env, now = Date.now()) {
  const url = new URL(req.url), db = env.DB;
  if (url.pathname.startsWith("/ww/")) return handleMatch(req, env, now);
  if (!url.pathname.startsWith("/acct/")) return null;
  if (req.method !== "POST" && req.method !== "GET") return json({ error: "method" }, 405);
  let body = {}, bodyText = "";
  if (req.method === "POST") { const t = await req.text(); bodyText = t; if (t.length > 20000) return json({ error: "too_large" }, 413); try { body = t ? JSON.parse(t) : {}; } catch { return json({ error: "bad_json" }, 400); } }
  const ip = ipOf(req), path = url.pathname;
  const fail = (r) => json({ error: r.error }, (r.error === "rate_limited" || r.error === "mail_limit") ? 429 : r.error === "unauthorized" ? 401 : 400);
  if (req.method === "POST" && path === "/acct/google") {
    if (!env.GOOGLE_CLIENT_ID) return json({ error: "not_configured" }, 503);
    const r = await A.signInGoogle(db, body.idToken, await jwks(env), env.GOOGLE_CLIENT_ID, ip, now);
    return r.error ? json({ error: r.error }, r.error === "rate_limited" ? 429 : 401) : json(r);
  }
  if (req.method === "POST" && path === "/acct/email/register") { const r = await A.registerEmail(db, body.email, body.password, ip, now); return r.error ? json({ error: r.error }, r.error === "rate_limited" ? 429 : r.error === "email_taken" ? 409 : 400) : json(r); }
  const mailErr = (r) => json({ error: r.error }, r.error === "rate_limited" ? 429 : r.error === "unauthorized" ? 401 : r.error === "mail_unavailable" ? 503 : r.error === "mail_failed" ? 502 : r.error === "no_account" ? 404 : 400);
  if (req.method === "GET" && path === "/acct/mail/status") return json({ available: A.mailAvailable(env) });
  if (req.method === "GET" && path === "/acct/email/status") { const r = await A.emailStatus(db, bearer(req), now); return r.error ? mailErr(r) : json(r); }
  if (req.method === "POST" && path === "/acct/email/verify/send") { const r = await A.sendVerify(db, env, bearer(req), ip, now); return r.error ? mailErr(r) : json(r); }
  if (req.method === "POST" && path === "/acct/email/verify") { const r = await A.confirmVerify(db, bearer(req), body.code, now); return r.error ? mailErr(r) : json(r); }
  if (req.method === "POST" && path === "/acct/email/reset/send") { const r = await A.sendReset(db, env, body.email, ip, now); return r.error ? mailErr(r) : json(r); }
  if (req.method === "POST" && path === "/acct/email/reset") { const r = await A.confirmReset(db, body.email, body.code, body.password, ip, now); return r.error ? mailErr(r) : json(r); }
  if (req.method === "POST" && path === "/acct/email/login") { const r = await A.signInEmail(db, body.email, body.password, ip, now); return r.error ? json({ error: r.error }, r.error === "rate_limited" ? 429 : 401) : json(r); }
  if (req.method === "POST" && path === "/acct/guest") { const r = await A.createGuest(db, ip, now); return r.error ? fail(r) : json(r); }
  if (req.method === "POST" && path === "/acct/create") { const r = await A.createWithRecoveryCode(db, ip, now); return r.error ? fail(r) : json(r); }
  if (req.method === "POST" && path === "/acct/login") { const r = await A.signInRecoveryCode(db, body.recoveryCode, ip, now); return r.error ? json({ error: r.error }, r.error === "rate_limited" ? 429 : 401) : json(r); }
  const s = await A.auth(db, bearer(req), now);
  if (!s) return json({ error: "unauthorized" }, 401);
  if (req.method === "GET" && path === "/acct/state") { await IV.settle(db, s.account, now); }
  if (req.method === "GET" && path === "/acct/state") return json({ state: await A.state(db, s.account), lastSeq: s.last_seq });
  if (req.method === "GET" && path === "/acct/ledger") {          // credits the SERVER itself made (witnessed matches); the phone applies each once by tx id
    const since = Math.max(0, parseInt(new URL(req.url).searchParams.get("since") || "0", 10) || 0);
    const rows = (await db.prepare("SELECT rowid AS id, tx, kind, delta FROM ledger WHERE account=? AND source IN ('ww_match','ww_xp') AND delta>0 AND rowid>? ORDER BY rowid LIMIT 100").bind(s.account, since).all()).results;
    return json({ entries: rows });
  }
  // Signed requests: every call that changes data carries x-ts, x-nonce and x-sig (HMAC over method, path, body). Events stay open to older app versions until REQUIRE_SIG_EVENTS=1.
  const rawBody = bodyText;
  const mustSign = path === "/acct/snapshot" && req.method === "POST" || path === "/acct/buy" || path === "/acct/box-item" || path === "/acct/box/open" || path === "/acct/ad" || path === "/acct/report" || path === "/acct/daily/claim" || path === "/acct/task/claim" || path === "/acct/season/claim" || path === "/acct/leaderboard/claim" || path === "/acct/tasks/claim" || path === "/acct/tasks/reroll" || (path === "/acct/events" && env.REQUIRE_SIG_EVENTS === "1");
  if (mustSign) { const bad = await S.checkSignature(db, s, req.headers, req.method, path, rawBody, now); if (bad) return json({ error: bad }, 401); }
  const sErr = (r) => json(r, r.error === "rate_limited" ? 429 : r.error === "stale" ? 409 : r.error === "insufficient" ? 402 : 400);
  if (req.method === "GET" && path === "/acct/snapshot") return json(await S.getSnapshot(db, s.account));
  if (req.method === "POST" && path === "/acct/snapshot") { const r = await S.putSnapshot(db, s, body.rev, body.data, now); return r.error ? sErr(r) : json(r); }
  if (req.method === "POST" && path === "/acct/buy") { const r = await S.buyOutfit(db, s, body.id, now); return r.error ? sErr(r) : json(r); }
  if (req.method === "POST" && path === "/acct/box-item") { const r = await S.boxItem(db, s, body.kind, body.id, now); return r.error ? sErr(r) : json(r); }
  if (req.method === "POST" && path === "/acct/box/open") { const r = await BX.open(db, s, body, now); return r.error ? sErr(r) : json(r); }
  if (req.method === "GET" && path === "/acct/boxes") return A.isGuest(s.account) ? json({ pending: [], level: 1 }) : json(await BX.pending(db, s.account));
  if (req.method === "POST" && path === "/acct/ad") { const r = await BX.ad(db, s, body, now); return r.error ? sErr(r) : json(r); }
  if (req.method === "POST" && path === "/acct/report") { const r = await S.report(db, s, body, now); return r.error ? sErr(r) : json(r); }
  if (req.method === "GET" && path === "/acct/invite") { const r = await IV.mine(db, bearer(req), now); return r.error ? fail(r) : json(r); }
  if (req.method === "POST" && path === "/acct/invite/redeem") { const r = await IV.redeem(db, bearer(req), body.code, now, ip); return r.error ? fail(r) : json(r); }
  if (req.method === "GET" && path === "/acct/friends") { const r = await FRD.list(db, bearer(req), now); return r.error ? fail(r) : json(r); }
  if (req.method === "GET" && path === "/acct/profile") { const r = await PRF.mineProfile(db, bearer(req), now); return r.error ? fail(r) : json(r); }
  if (req.method === "POST" && path === "/acct/profile") { const r = await PRF.setProfile(db, bearer(req), body, now); return r.error ? fail(r) : json(r); }
  if (req.method === "GET" && path === "/acct/player") { const r = await PRF.player(db, bearer(req), url.searchParams.get("name"), now); return r.error ? fail(r) : json(r); }
  if (req.method === "GET" && path === "/acct/search") { const r = await PRF.search(db, bearer(req), url.searchParams.get("q"), now); return r.error ? fail(r) : json(r); }
  if (req.method === "POST" && path === "/acct/friends/add") { const r = await FRD.add(db, bearer(req), body.name ? await PRF.codeOfName(db, body.name) : body.code, now); return r.error ? fail(r) : json(r); }
  if (req.method === "POST" && path === "/acct/friends/accept") { const r = await FRD.accept(db, bearer(req), body.code, now); return r.error ? fail(r) : json(r); }
  if (req.method === "POST" && path === "/acct/friends/remove") { const r = await FRD.remove(db, bearer(req), body.code, now); return r.error ? fail(r) : json(r); }
  if (req.method === "POST" && path === "/acct/leaderboard/claim") { const r = await LBD.claim(db, bearer(req), now); return r.error ? sErr(r) : json(r); }
  if (req.method === "GET" && path === "/acct/leaderboard") { const r = await LBD.weekly(db, bearer(req), now); return r.error ? fail(r) : json(r); }
  if (path.startsWith("/acct/tasks") && A.isGuest(s.account)) return json({ error: "needs_account" }, 400);
  if (req.method === "GET" && path === "/acct/tasks") return json(await TSK.status(db, s.account, now));
  if (req.method === "POST" && path === "/acct/tasks/claim") { const r = await TSK.claim(db, s, body.period, body.slot, now); return r.error ? fail(r) : json(r); }
  if (req.method === "POST" && path === "/acct/tasks/reroll") { const r = await TSK.reroll(db, s, body.period, body.slot, now); return r.error ? fail(r) : json(r); }
  if (req.method === "GET" && path === "/acct/daily") return json(await DY.status(db, s.account, now));
  if (req.method === "POST" && path === "/acct/daily/claim") { const r = await DY.claimDaily(db, s, now); return r.error ? sErr(r) : json(r); }
  if (req.method === "POST" && path === "/acct/task/claim") { const r = await DY.claimTask(db, s, body.id, now); return r.error ? sErr(r) : json(r); }
  if (req.method === "POST" && path === "/acct/season/claim") { const r = await DY.claimSeason(db, s, now); return r.error ? sErr(r) : json(r); }
  if (req.method === "POST" && path === "/acct/events") { const r = await A.applyEvents(db, bearer(req), body.events, now); return r.error ? fail(r) : json(r); }
  if (req.method === "POST" && path === "/acct/rotate") return json({ token: await A.rotate(db, bearer(req), now) });
  if (req.method === "POST" && path === "/acct/delete") { if (body.confirm !== "DELETE") return json({ error: "confirm_required" }, 400); const r = await A.deleteAccount(db, bearer(req), now); return r.error ? fail(r) : json(r); }
  if (req.method === "POST" && path === "/acct/revoke") return json({ revoked: await A.revoke(db, bearer(req), now, body.all === true) });
  return json({ error: "not_found" }, 404);
}

/** Server-run WALL WAR: create, join, state, move. Seats belong to accounts; the room code only names the match. */
async function handleMatch(req, env, now) {
  const url = new URL(req.url), db = env.DB, path = url.pathname;
  let body = {};
  if (req.method === "POST") { const t = await req.text(); if (t.length > 5000) return json({ error: "too_large" }, 413); try { body = t ? JSON.parse(t) : {}; } catch { return json({ error: "bad_json" }, 400); } }
  else if (req.method !== "GET") return json({ error: "method" }, 405);
  const out = (r) => json(r, r.error ? (r.error === "unauthorized" ? 401 : r.error === "rate_limited" ? 429 : r.error === "stale" ? 409 : 400) : 200);
  const tok = bearer(req);
  if (req.method === "POST" && path === "/ww/create") return out(await M.create(db, tok, body.players, body.template ?? 0, now));
  if (req.method === "POST" && path === "/ww/quick") return out(await M.quick(db, tok, now));
  if (req.method === "POST" && path === "/ww/quick/cancel") return out(await M.quickCancel(db, tok, now));
  if (req.method === "GET" && path === "/ww/active") return out(await M.active(db, tok, now));
  if (req.method === "GET" && path === "/ww/droplog") return out(await M.dropLog(db, tok, url.searchParams.get("code"), now));
  if (req.method === "POST" && path === "/ww/join") return out(await M.join(db, tok, body.code, now));
  if (req.method === "POST" && path === "/ww/move") return out(await M.move(db, tok, body.code, body.action, body.ver, now));
  if (req.method === "GET" && path === "/ww/state") return out(await M.view(db, tok, url.searchParams.get("code"), now, url.searchParams.get("ack") === "1"));
  return json({ error: "not_found" }, 404);
}
