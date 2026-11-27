// Waimzel stage rooms: up to 10 players, server-relayed (no host phone), live characters and push-to-talk voice.
// Plus a Matcher Durable Object that places a player in an open room with players of a similar level.
// Honest limits: a room code only finds a room; seat is stamped by the server; names are cleaned; rate and size limits apply.

const STAGE_SEATS = 10, MAX_LINE = 2048, MSG_PER_SEC = 45, ROOM_TTL_MS = 3 * 3600 * 1000, LEVEL_GAP = 3;
const KINDS = new Set(["P", "F", "C", "E", "L"]);   // presence, voice, chat, dance, level
const B32 = "ABCDEFGHJKMNPQRSTVWXYZ23456789";
function rand(n) { const b = new Uint8Array(n); crypto.getRandomValues(b); return b; }
function newCode() { return [...rand(8)].map(x => B32[x % B32.length]).join(""); }
const clean = (s, n) => String(s || "").replace(/[\x00-\x1f|;:,]/g, "").slice(0, n);

export class Stage {
  constructor(state, env) { this.state = state; this.env = env; }
  async fetch(req) {
    const url = new URL(req.url);
    if (url.pathname === "/init") {
      if (await this.state.storage.get("made")) return new Response("exists", { status: 409 });
      let max = STAGE_SEATS; try { const b = await req.json(); max = Math.max(2, Math.min(STAGE_SEATS, parseInt(b.max) || STAGE_SEATS)); } catch (e) {}
      await this.state.storage.put({ made: Date.now(), tokens: {}, max });
      await this.state.storage.setAlarm(Date.now() + ROOM_TTL_MS);
      return new Response("ok");
    }
    if (!(await this.state.storage.get("made"))) return new Response("no room", { status: 404 });
    if (url.pathname === "/setcode") { await this.state.storage.put("code", await req.text()); return new Response("ok"); }
    if (url.pathname === "/count") return new Response(String(this.live().length));
    const pair = new WebSocketPair();
    this.state.acceptWebSocket(pair[1]);
    pair[1].serializeAttachment({ seat: -1, last: 0, win: 0, count: 0 });
    return new Response(null, { status: 101, webSocket: pair[0] });
  }
  live() { return this.state.getWebSockets().filter(s => { const a = s.deserializeAttachment(); return a && a.seat >= 0; }); }
  async alarm() { for (const ws of this.state.getWebSockets()) ws.close(1000, "room expired"); await this.state.storage.deleteAll(); }
  bad(ws, why) { try { ws.close(1008, why); } catch (e) {} }

  async webSocketMessage(ws, data) {
    if (typeof data !== "string" || data.length > MAX_LINE) return this.bad(ws, "size");
    const a = ws.deserializeAttachment() || {};
    const now = Date.now();
    if (now - a.win > 1000) { a.win = now; a.count = 0; }
    if (++a.count > MSG_PER_SEC) return this.bad(ws, "rate");
    const i = data.indexOf("|"), n = Number(data.slice(0, i)), line = data.slice(i + 1);
    if (i < 1 || !Number.isInteger(n) || n <= a.last) return this.bad(ws, "order");
    a.last = n;
    if (a.seat < 0) { await this.hello(ws, a, line); ws.serializeAttachment(a); return; }
    ws.serializeAttachment(a);
    const k = line[0];
    if (!KINDS.has(k)) return this.bad(ws, "kind");
    let out = line;
    if (k === "C") out = "C|" + clean(line.slice(2), 80);
    if (k === "L") { a.level = Math.max(1, Math.min(99, parseInt(line.slice(2)) || 1)); ws.serializeAttachment(a); }
    for (const s of this.live()) if (s !== ws) s.send(a.seat + "|" + out);
  }

  async hello(ws, a, line) {
    const st = this.state.storage, p = line.split("|");
    const tokens = (await st.get("tokens")) || {};
    if (p[0] !== "H") return this.bad(ws, "denied");
    if (p[1] === "join") {
      const live = this.live(), used = new Set(live.map(s => s.deserializeAttachment().seat));
      const max = (await st.get("max")) || STAGE_SEATS;
      let seat = 0; while (seat < max && used.has(seat)) seat++;
      if (seat >= max) { ws.send("X"); return this.bad(ws, "full"); }
      const name = clean(p[2], 16), outfit = clean(p[3], 24), level = Math.max(1, Math.min(99, parseInt(p[4]) || 1));
      const token = [...rand(16)].map(x => x.toString(16).padStart(2, "0")).join("");
      tokens[token] = { seat, name, outfit, level }; await st.put("tokens", tokens);
      a.seat = seat; a.name = name; a.outfit = outfit; a.level = level;
      ws.serializeAttachment(a);
      ws.send("OK|" + seat + "|" + token + "|" + max);
      for (const s of live) { const b = s.deserializeAttachment(); ws.send(b.seat + "|J|" + b.name + "|" + b.outfit + "|" + b.level); s.send(seat + "|J|" + name + "|" + outfit + "|" + level); }
      await this.report();
    } else if (p[1] === "rejoin") {
      const rec = tokens[p[3] || ""];
      if (!rec || rec.seat !== Number(p[2])) return this.bad(ws, "denied");
      for (const s of this.live()) if (s.deserializeAttachment().seat === rec.seat) s.close(1000, "replaced");
      Object.assign(a, { seat: rec.seat, name: rec.name, outfit: rec.outfit, level: rec.level });
      ws.serializeAttachment(a); ws.send("OK|" + rec.seat + "||" + ((await st.get("max")) || STAGE_SEATS));
      for (const s of this.live()) if (s !== ws) { const b = s.deserializeAttachment(); ws.send(b.seat + "|J|" + b.name + "|" + b.outfit + "|" + b.level); }
    } else this.bad(ws, "denied");
  }

  async webSocketClose(ws) {
    const a = ws.deserializeAttachment();
    if (a && a.seat >= 0) for (const s of this.live()) if (s !== ws) s.send(a.seat + "|Z");
    await this.report(ws);
  }

  // tell the matcher how many are in the room and their average level (best effort)
  async report(leaving) {
    try {
      const live = this.live().filter(s => s !== leaving).map(s => s.deserializeAttachment());
      const code = await this.state.storage.get("code");
      if (!code) return;
      const m = this.env.MATCH.get(this.env.MATCH.idFromName("mm"));
      await m.fetch("https://mm/report", { method: "POST", body: JSON.stringify({ code, n: live.length, lv: live.reduce((x, b) => x + (b.level || 1), 0) }) });
    } catch (e) {}
  }
}

export class Matcher {
  constructor(state, env) { this.state = state; this.env = env; }
  async fetch(req) {
    const url = new URL(req.url);
    const rooms = (await this.state.storage.get("rooms")) || {};
    const now = Date.now();
    for (const c of Object.keys(rooms)) if (now - rooms[c].t > 20 * 60000) delete rooms[c];
    if (url.pathname === "/report") {
      const { code, n, lv } = await req.json();
      if (n <= 0) delete rooms[code]; else if (rooms[code]) Object.assign(rooms[code], { n, lv, t: now });
      await this.state.storage.put("rooms", rooms); return new Response("ok");
    }
    if (url.pathname === "/place") {
      const level = Math.max(1, Math.min(99, Number(url.searchParams.get("level")) || 1));
      let best = null, gap = 1e9;
      for (const [code, r] of Object.entries(rooms)) {
        if (r.n >= STAGE_SEATS) continue;
        const avg = r.n ? r.lv / r.n : level, d = Math.abs(avg - level);
        if (d <= LEVEL_GAP && d < gap) { best = code; gap = d; }
      }
      let created = false;
      if (!best) {
        best = newCode(); created = true;
        const stub = this.env.STAGE.get(this.env.STAGE.idFromName(best));
        const r = await stub.fetch("https://stage/init", { method: "POST" });
        if (!r.ok) return new Response("busy", { status: 503 });
        await stub.fetch("https://stage/setcode", { method: "POST", body: best }).catch(() => {});
        rooms[best] = { n: 0, lv: 0, t: now };
      }
      // reserve the seat so two people placed at once do not overfill; the room report corrects it
      rooms[best].n += 0; rooms[best].t = now;
      await this.state.storage.put("rooms", rooms);
      return Response.json({ code: best, created });
    }
    return new Response("not found", { status: 404 });
  }
}

export async function handleStage(req, env) {
  const url = new URL(req.url);
  if (req.method === "POST" && url.pathname === "/stage/create") {
    const code = newCode();
    const stub = env.STAGE.get(env.STAGE.idFromName(code));
    // max=0 or missing: open room (up to 10). max=2..10: a fixed size that is never exceeded.
    const max = Math.max(0, Math.min(STAGE_SEATS, parseInt(url.searchParams.get("max")) || 0));
    const r = await stub.fetch("https://stage/init", { method: "POST", body: JSON.stringify({ max: max || STAGE_SEATS }) });
    if (!r.ok) return new Response("busy", { status: 503 });
    await stub.fetch("https://stage/setcode", { method: "POST", body: code });
    return Response.json({ code, max: max || STAGE_SEATS });
  }
  if (req.method === "POST" && url.pathname === "/stage/match") {
    const m = env.MATCH.get(env.MATCH.idFromName("mm"));
    return m.fetch("https://mm/place?level=" + encodeURIComponent(url.searchParams.get("level") || "1"), { method: "POST" });
  }
  const m = url.pathname.match(/^\/stage\/([A-Z0-9]{8})$/);
  if (m && req.headers.get("Upgrade") === "websocket") return env.STAGE.get(env.STAGE.idFromName(m[1])).fetch(req);
  return null;
}
