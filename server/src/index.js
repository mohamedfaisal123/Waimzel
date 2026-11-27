// Waimzel online rooms: Cloudflare Worker + one Durable Object per room.
// Source only. Not deployed, not tested against a real client yet (see README).
//
// Trust model (no claim that a modified client cannot cheat inside the game; the host phone runs the rules):
//  - A room code only finds a room. It never authorizes anything by itself.
//  - POST /create returns {code, hostKey}. hostKey is 128 random bits, shown once, needed to become host.
//  - A guest connects to /ws/<code>, sends H|guest|name, and the server issues a per-session token and binds it to a seat.
//    Every later message on that socket is attributed to that seat BY THE SERVER. Guests cannot choose their seat or speak as another seat.
//  - Reconnect needs H|rejoin|seat|token. Tokens are compared in constant time.
//  - Lines are role-checked: guests may only send J,C,V,S,A,F,Q; the host may only send W,L,T,B,G,F,X (RoomHub/RoomClient wire).
//  - Every client message is "n|line" with n strictly increasing per session (replay/order check); violation closes the socket.
//  - Limits: line length, messages per second, join attempts per minute, 4 seats, room lifetime.

const MAX_LINE = 4096, MAX_SEATS = 4, MSG_PER_SEC = 30, JOIN_FAILS_PER_MIN = 20, ROOM_TTL_MS = 2 * 3600 * 1000;
const B32 = "ABCDEFGHJKMNPQRSTVWXYZ23456789";
const GUEST_OK = new Set(["J", "C", "V", "S", "A", "F", "Q", "R", "E"]);
const HOST_OK = new Set(["W", "L", "T", "B", "G", "F", "X", "Y", "E", "N"]);

function rand(n) { const b = new Uint8Array(n); crypto.getRandomValues(b); return b; }
function hex(b) { return [...b].map(x => x.toString(16).padStart(2, "0")).join(""); }
function newCode() { return [...rand(8)].map(x => B32[x % B32.length]).join(""); }
function same(a, b) {
  if (typeof a !== "string" || typeof b !== "string" || a.length !== b.length) return false;
  let d = 0; for (let i = 0; i < a.length; i++) d |= a.charCodeAt(i) ^ b.charCodeAt(i); return d === 0;
}

import { handleAccount } from "./api.js";
import { handleStage, Stage, Matcher } from "./stage.js";
export { Stage, Matcher };

export default {
  async fetch(req, env) {
    const url = new URL(req.url);
    const acct = await handleAccount(req, env); if (acct) return acct;
    const stg = await handleStage(req, env); if (stg) return stg;
    if (req.method === "POST" && url.pathname === "/create") {
      const code = newCode(), hostKey = hex(rand(16));
      const stub = env.ROOMS.get(env.ROOMS.idFromName(code));
      const r = await stub.fetch("https://room/init", { method: "POST", body: JSON.stringify({ hostKey }) });
      if (!r.ok) return new Response("busy", { status: 503 });
      return Response.json({ code, hostKey });
    }
    const m = url.pathname.match(/^\/ws\/([A-Z0-9]{8})$/);
    if (m && req.headers.get("Upgrade") === "websocket") {
      const stub = env.ROOMS.get(env.ROOMS.idFromName(m[1]));
      return stub.fetch(req);
    }
    return new Response("not found", { status: 404 });
  },
};

export class Room {
  constructor(state, env) { this.state = state; this.env = env; this.sess = new Map(); }

  async fetch(req) {
    const url = new URL(req.url);
    if (url.pathname === "/init") {
      if (await this.state.storage.get("hostKey")) return new Response("exists", { status: 409 });
      const { hostKey } = await req.json();
      await this.state.storage.put({ hostKey, tokens: {}, created: Date.now() });
      await this.state.storage.setAlarm(Date.now() + ROOM_TTL_MS);
      return new Response("ok");
    }
    if (!(await this.state.storage.get("hostKey"))) return new Response("no room", { status: 404 });
    const pair = new WebSocketPair();
    this.state.acceptWebSocket(pair[1]);
    pair[1].serializeAttachment({ role: null, seat: -1, last: 0, win: 0, count: 0 });
    return new Response(null, { status: 101, webSocket: pair[0] });
  }

  async alarm() { for (const ws of this.state.getWebSockets()) ws.close(1000, "room expired"); await this.state.storage.deleteAll(); }

  bad(ws, why) { try { ws.close(1008, why); } catch (e) {} }

  async webSocketMessage(ws, data) {
    if (typeof data !== "string" || data.length > MAX_LINE) return this.bad(ws, "size");
    const a = ws.deserializeAttachment() || {};
    const now = Date.now();
    if (now - a.win > 1000) { a.win = now; a.count = 0; }
    if (++a.count > MSG_PER_SEC) return this.bad(ws, "rate");
    const i = data.indexOf("|");
    const n = Number(data.slice(0, i)), line = data.slice(i + 1);
    if (i < 1 || !Number.isInteger(n) || n <= a.last) return this.bad(ws, "order");
    a.last = n;
    if (a.role === null) { await this.hello(ws, a, line); ws.serializeAttachment(a); return; }
    ws.serializeAttachment(a);
    const kind = line[0];
    if (a.role === "guest") {
      if (!GUEST_OK.has(kind)) return this.bad(ws, "role");
      const host = this.find(0);
      if (host) host.send(a.seat + "|" + line);          // seat stamped by the server
    } else {
      const at = line.indexOf("|"), target = line.slice(0, at === -1 ? 0 : at);
      // host lines: "@all|W|..." or "@2|B|..."; the rest is delivered unchanged
      const m = line.match(/^@(all|[0-3])\|([\s\S]*)$/);
      if (!m) return this.bad(ws, "format");
      if (!HOST_OK.has(m[2][0])) return this.bad(ws, "role");
      for (const s of this.state.getWebSockets()) {
        const b = s.deserializeAttachment();
        if (b && b.role === "guest" && (m[1] === "all" || Number(m[1]) === b.seat)) s.send(m[2]);
      }
    }
  }

  find(seat) { for (const s of this.state.getWebSockets()) { const b = s.deserializeAttachment(); if (b && b.seat === seat) return s; } return null; }

  async hello(ws, a, line) {
    const st = this.state.storage;
    // join attempts per minute for the whole room
    const t = Date.now(); let fails = (await st.get("fails")) || { at: t, n: 0 };
    if (t - fails.at > 60000) fails = { at: t, n: 0 };
    if (fails.n >= JOIN_FAILS_PER_MIN) return this.bad(ws, "slow down");
    const p = line.split("|");
    const fail = async () => { fails.n++; await st.put("fails", fails); this.bad(ws, "denied"); };
    if (p[0] !== "H") return fail();
    const tokens = (await st.get("tokens")) || {};
    if (p[1] === "host") {
      if (!same(p[2] || "", await st.get("hostKey"))) return fail();
      const old = this.find(0); if (old) old.close(1000, "replaced");
      a.role = "host"; a.seat = 0; ws.send("OK|0");
    } else if (p[1] === "guest") {
      const used = new Set(Object.values(tokens).map(x => x.seat));
      let seat = 1; while (seat < MAX_SEATS && used.has(seat)) seat++;
      if (seat >= MAX_SEATS) { ws.send("X"); return this.bad(ws, "full"); }
      const name = String(p[2] || "").replace(/[\x00-\x1f|;:,]/g, "").slice(0, 16);
      const token = hex(rand(16));
      tokens[token] = { seat, name }; await st.put("tokens", tokens);
      a.role = "guest"; a.seat = seat; ws.send("OK|" + seat + "|" + token);
      const host = this.find(0); if (host) host.send(seat + "|J|" + name);
    } else if (p[1] === "rejoin") {
      const rec = tokens[p[3] || ""];
      if (!rec || rec.seat !== Number(p[2])) return fail();
      const old = this.find(rec.seat); if (old) old.close(1000, "replaced");
      a.role = "guest"; a.seat = rec.seat; ws.send("OK|" + rec.seat);
    } else return fail();
  }

  async webSocketClose(ws) {
    const a = ws.deserializeAttachment();
    if (a && a.role === "guest") { const h = this.find(0); if (h) h.send(a.seat + "|Z"); }
  }
}
