// Server-run WALL WAR matches. The server holds the board, checks every move with the ported rules, and alone decides the winner.
// Seats belong to ACCOUNTS (session token), not to room codes: a code only says which match to join, it never authorizes a move.
// Rewards are credited only here, only for a match the server saw finish, with per-account daily cap and a per-pair cap against two accounts farming each other.
import * as W from "./wallwar.js";
import * as BX from "./box.js";
import { auth, creditCapped, creditVerified, isGuest, rand, CFG } from "./account.js";

export const WW = { WELCOME: 200,
  FORFEIT_MS: 60e3,                 // a player away for one full minute loses the match to the player who is still there (2-player matches)
  XP_COMPLETE: 10, XP_WIN: 20, XP_DRAW: 5,   // experience for a witnessed online match (computer, Bluetooth and offline games give none)
  COMPLETE: 20, WIN: 15, DRAW: 8,   // same values as assets/economy.json "wallwar" played against people
  MIN_TURNS: 8,                     // a match shorter than this earns nothing (provisional)
  DAILY_REWARDED: 10,               // rewarded matches per account per server day (provisional, owner can change)
  PAIR_DAILY: 3,                    // rewarded matches per pair of accounts per server day (provisional)
  EXPIRE_MS: 3600e3, CREATE_PER_HOUR: 10, MOVES_PER_MIN: 120,
};
const B32 = "ABCDEFGHJKMNPQRSTVWXYZ23456789";
const day = (now) => Math.floor(now / 86400e3);
const newCode = () => { const b = rand(6); let s = ""; for (const x of b) s += B32[x % B32.length]; return s; };
async function limited(db, key, win, max, now) {
  const w = Math.floor(now / win);
  await db.prepare("INSERT INTO rl(k,win,n) VALUES(?,?,1) ON CONFLICT(k,win) DO UPDATE SET n=n+1").bind(key, w).run();
  const r = await db.prepare("SELECT n FROM rl WHERE k=? AND win=?").bind(key, w).first();
  return r.n > max;
}
const seatOf = async (db, code, account) => { const r = await db.prepare("SELECT seat FROM mseats WHERE code=? AND account=?").bind(code, account).first(); return r ? r.seat : -1; };
// ---- Session recovery (v0.42): the match lives on the server and seats belong to accounts, so a phone that drops or is force-closed just asks for its active match and reads the same board.
// Presence: every authenticated view or move marks the seat as seen. A gap longer than DROP_GAP_MS is logged as a drop and a return. RECONNECT_MS is how long the other side shows RECONNECTING.
// Nothing is forfeited or paid because of a drop: the result and reward still come only from the server settling the finished match once.
export const REC = { DROP_GAP_MS: 6e3, RECONNECT_MS: 30e3, FINAL_KEEP_MS: 600e3 };
let presReady = new WeakSet();
async function presEnsure(db) {
  if (presReady.has(db)) return;
  await db.prepare("CREATE TABLE IF NOT EXISTS mpres (code TEXT NOT NULL, seat INTEGER NOT NULL, seen INTEGER NOT NULL, acked INTEGER NOT NULL DEFAULT 0, PRIMARY KEY (code, seat))").bind().run();
  await db.prepare("CREATE TABLE IF NOT EXISTS mlog (id INTEGER PRIMARY KEY AUTOINCREMENT, code TEXT NOT NULL, seat INTEGER NOT NULL, ev TEXT NOT NULL, gap INTEGER NOT NULL, ts INTEGER NOT NULL)").bind().run();
  presReady.add(db);
}
async function touch(db, code, seat, now) {
  await presEnsure(db);
  const p = await db.prepare("SELECT seen FROM mpres WHERE code=? AND seat=?").bind(code, seat).first();
  if (p && now - p.seen > REC.DROP_GAP_MS) {
    await db.prepare("INSERT INTO mlog(code,seat,ev,gap,ts) VALUES(?,?,?,?,?)").bind(code, seat, "drop", 0, p.seen).run();
    await db.prepare("INSERT INTO mlog(code,seat,ev,gap,ts) VALUES(?,?,?,?,?)").bind(code, seat, "return", now - p.seen, now).run();
  }
  await db.prepare("INSERT INTO mpres(code,seat,seen) VALUES(?,?,?) ON CONFLICT(code,seat) DO UPDATE SET seen=excluded.seen").bind(code, seat, now).run();
}
const validCode = (c) => typeof c === "string" && /^[A-Z0-9]{6}$/.test(c);

export async function create(db, token, players, template, now) {
  const s = await auth(db, token, now); if (!s) return { error: "unauthorized" };
  if (await limited(db, "wwc:" + s.account, 3600e3, WW.CREATE_PER_HOUR, now)) return { error: "rate_limited" };
  let g; try { g = W.newGame(players, template); } catch { return { error: "bad_game" }; }
  for (let i = 0; i < 5; i++) {
    const code = newCode();
    const ins = await db.prepare("INSERT OR IGNORE INTO matches(code,players,template,status,state,ver,created,updated) VALUES(?,?,?,?,?,?,?,?)").bind(code, players, template, "open", JSON.stringify(g), 0, now, now).run();
    if (ins.meta.changes !== 1) continue;
    await db.prepare("INSERT INTO mseats(code,seat,account) VALUES(?,?,?)").bind(code, 0, s.account).run();
    return { code, seat: 0 };
  }
  return { error: "busy" };
}

export async function join(db, token, code, now) {
  const s = await auth(db, token, now); if (!s) return { error: "unauthorized" };
  if (!validCode(code)) return { error: "bad_code" };
  if (await limited(db, "wwj:" + s.account, 60e3, 20, now)) return { error: "rate_limited" };
  const m = await db.prepare("SELECT players,status,created FROM matches WHERE code=?").bind(code).first();
  if (!m || m.status !== "open" || now - m.created > WW.EXPIRE_MS) return { error: "not_open" };
  if ((await seatOf(db, code, s.account)) >= 0) return { error: "already_seated" };
  const n = (await db.prepare("SELECT COUNT(*) c FROM mseats WHERE code=?").bind(code).first()).c;
  if (n >= m.players) return { error: "full" };
  try { await db.prepare("INSERT INTO mseats(code,seat,account) VALUES(?,?,?)").bind(code, n, s.account).run(); } catch { return { error: "busy" }; }   // PK (code,seat): a racing join loses
  if (n + 1 === m.players) await db.prepare("UPDATE matches SET status='playing', ver=ver+1, updated=? WHERE code=? AND status='open'").bind(now, code).run();
  return { code, seat: n };
}

export async function view(db, token, code, now, ack) {
  const s = await auth(db, token, now); if (!s) return { error: "unauthorized" };
  if (!validCode(code)) return { error: "bad_code" };
  const seat = await seatOf(db, code, s.account); if (seat < 0) return { error: "not_seated" };   // only seated accounts can read a match
  const m = await db.prepare("SELECT players,status,state,ver,updated FROM matches WHERE code=?").bind(code).first();
  const n = (await db.prepare("SELECT COUNT(*) c FROM mseats WHERE code=?").bind(code).first()).c;
  let status = m.status; if (status !== "done" && now - m.updated > WW.EXPIRE_MS) status = "expired";
  const st = JSON.parse(m.state);
  await touch(db, code, seat, now);
  let m2 = m;
  if (status === "playing" && m.players === 2) {                 // forfeit: the other player has been away for a full minute
    const o = await db.prepare("SELECT seen FROM mpres WHERE code=? AND seat<>?").bind(code, seat).first();
    if (o && now - o.seen > WW.FORFEIT_MS) {
      st.winner = seat;
      const up = await db.prepare("UPDATE matches SET state=?, ver=ver+1, updated=?, status='done' WHERE code=? AND ver=? AND status='playing'").bind(JSON.stringify(st), now, code, m.ver).run();
      if (up.meta.changes === 1) { status = "done"; m2 = { ...m, ver: m.ver + 1 }; await settle(db, code, st, now); }
    }
  }
  const out = { code, seat, status, players: m2.players, seated: n, ver: m2.ver, state: st, turn: status === "playing" ? W.placer(st) : -1 };
  if (status === "playing") {
    const others = (await db.prepare("SELECT p.seat seat, p.seen seen FROM mpres p WHERE p.code=? AND p.seat<>?").bind(code, seat).all()).results;
    out.others = others.map((o) => { const ms = now - o.seen; return { seat: o.seat, away: ms > REC.DROP_GAP_MS, reconnecting: ms > REC.DROP_GAP_MS && ms <= REC.RECONNECT_MS, awayMs: ms > REC.DROP_GAP_MS ? ms : 0 }; });
    out.reconnectMs = REC.RECONNECT_MS;
  }
  if (ack && status === "done") await db.prepare("UPDATE mpres SET acked=1 WHERE code=? AND seat=?").bind(code, seat).run();
  if (status === "done") { const r = await db.prepare("SELECT delta FROM ledger WHERE account=? AND tx=?").bind(s.account, "ww:" + code).first(); out.reward = r ? r.delta : 0; }
  return out;
}

export async function move(db, token, code, action, ver, now) {
  const s = await auth(db, token, now); if (!s) return { error: "unauthorized" };
  if (!validCode(code)) return { error: "bad_code" };
  if (await limited(db, "wwm:" + s.account, 60e3, WW.MOVES_PER_MIN, now)) return { error: "rate_limited" };
  const seat = await seatOf(db, code, s.account); if (seat < 0) return { error: "not_seated" };
  await touch(db, code, seat, now);
  const m = await db.prepare("SELECT status,state,ver,updated FROM matches WHERE code=?").bind(code).first();
  if (m.status !== "playing") return { error: "not_playing" };
  if (now - m.updated > WW.EXPIRE_MS) return { error: "expired" };
  if (ver !== undefined && ver !== m.ver) return { error: "stale" };
  const st = JSON.parse(m.state);
  if (W.placer(st) !== seat) return { error: "not_your_turn" };
  try { W.place(st, action); } catch { return { error: "illegal" }; }
  const done = st.winner >= 0;
  const up = await db.prepare("UPDATE matches SET state=?, ver=ver+1, updated=?, status=? WHERE code=? AND ver=? AND status='playing'").bind(JSON.stringify(st), now, done ? "done" : "playing", code, m.ver).run();
  if (up.meta.changes !== 1) return { error: "stale" };       // another request won the race for this turn
  if (done) await settle(db, code, st, now);
  return { ok: true, ver: m.ver + 1, winner: st.winner };
}

let mrecReady = new WeakSet();
export async function mrecEnsure(db) {
  if (mrecReady.has(db)) return;
  await db.prepare("CREATE TABLE IF NOT EXISTS mrec (account TEXT NOT NULL, code TEXT NOT NULL, opp TEXT NOT NULL, opp_xp INTEGER NOT NULL, own_xp INTEGER NOT NULL, result INTEGER NOT NULL, ts INTEGER NOT NULL, PRIMARY KEY (account, code))").bind().run();
  try { await db.prepare("ALTER TABLE mrec ADD COLUMN opp_lv INTEGER NOT NULL DEFAULT 0").bind().run(); } catch { /* already there */ }
  try { await db.prepare("ALTER TABLE mrec ADD COLUMN own_lv INTEGER NOT NULL DEFAULT 0").bind().run(); } catch { /* already there */ }
  mrecReady.add(db);
}

/** Credits each seat once for a finished match. Called only after the server itself applied the final move. */
async function settle(db, code, st, now) {
  const flag = await db.prepare("UPDATE matches SET settled=1 WHERE code=? AND settled=0").bind(code).run();
  if (flag.meta.changes !== 1) return;
  if (st.placed < WW.MIN_TURNS) return;
  const seats = (await db.prepare("SELECT seat,account FROM mseats WHERE code=? ORDER BY seat").bind(code).all()).results;
  const d = day(now), ids = seats.map((x) => x.account).sort();
  for (let i = 0; i < ids.length; i++) for (let j = i + 1; j < ids.length; j++) {            // pair cap: the same two accounts cannot farm each other
    const p = await db.prepare("SELECT n FROM pairs WHERE day=? AND a=? AND b=?").bind(d, ids[i], ids[j]).first();
    if (p && p.n >= WW.PAIR_DAILY) return;
  }
  for (let i = 0; i < ids.length; i++) for (let j = i + 1; j < ids.length; j++)
    await db.prepare("INSERT INTO pairs(day,a,b,n) VALUES(?,?,?,1) ON CONFLICT(day,a,b) DO UPDATE SET n=n+1").bind(d, ids[i], ids[j]).run();
  await mrecEnsure(db);
  const lvs = {}; for (const x of seats) lvs[x.account] = (await BX.earned(db, x.account)).level;
  for (const x of seats) {
    if (isGuest(x.account)) continue;                            // guests play for fun and earn nothing
    // Record who the opponent was and the server levels of both sides BEFORE this match. Underdog, legend hunter and the hidden Master box read it.
    for (const o of seats) if (o.account !== x.account) await db.prepare("INSERT OR IGNORE INTO mrec(account,code,opp,opp_xp,own_xp,result,ts,opp_lv,own_lv) VALUES(?,?,?,?,?,?,?,?,?)").bind(x.account, code, o.account, 0, 0, st.winner === x.seat ? 1 : st.winner === W.DRAW ? 0 : -1, now, lvs[o.account], lvs[x.account]).run();
    const first = !(await db.prepare("SELECT 1 x FROM ledger WHERE account=? AND source='ww_match'").bind(x.account).first());
    const amount = WW.COMPLETE + (st.winner === x.seat ? WW.WIN : st.winner === W.DRAW ? WW.DRAW : 0);
    const paid = await creditCapped(db, x.account, "coins", { amount, daily: WW.DAILY_REWARDED }, "ww_match", "ww:" + code, now);
    if (paid && first && WW.WELCOME > 0) await creditVerified(db, x.account, "coins", WW.WELCOME, "welcome", "welcome", now);   // once per account, first completed match after registration
    if (paid) {                                                  // XP rides on the same caps as the coins, one ledger row per match
      const xp = WW.XP_COMPLETE + (st.winner === x.seat ? WW.XP_WIN : st.winner === W.DRAW ? WW.XP_DRAW : 0);
      const ins = await db.prepare("INSERT OR IGNORE INTO ledger(account,tx,kind,delta,source,day,ts) VALUES(?,?,?,?,?,?,?)").bind(x.account, "wwxp:" + code, "xp", xp, "ww_xp", day(now), now).run();
      if (ins.meta.changes === 1) await db.prepare("UPDATE accounts SET xp=xp+?, ver=ver+1 WHERE id=?").bind(xp, x.account).run();
    }
  }
}

// ---- Play now (v0.42): a 2-player queue. A waiting player is matched with the next one within QUICK_WAIT_MS; otherwise the phone plays a bot locally (no rewards).
export const QUICK_WAIT_MS = 20e3;
let quickReady = new WeakSet();
async function quickEnsure(db) { if (quickReady.has(db)) return; await db.prepare("CREATE TABLE IF NOT EXISTS quickq (code TEXT PRIMARY KEY, account TEXT NOT NULL, ts INTEGER NOT NULL)").bind().run(); quickReady.add(db); }
export async function quick(db, token, now) {
  const s = await auth(db, token, now); if (!s) return { error: "unauthorized" };
  await quickEnsure(db);
  const act = await active(db, token, now);                            // already in a running match (phone was closed or dropped): go back to it, never open a second one
  if (act && act.code && act.status === "playing") return { code: act.code, seat: act.seat, waiting: false, resumed: true };
  if (await limited(db, "wwq:" + s.account, 60e3, 12, now)) return { error: "rate_limited" };
  await db.prepare("DELETE FROM quickq WHERE ts<?").bind(now - QUICK_WAIT_MS).run();
  const mine = await db.prepare("SELECT code FROM quickq WHERE account=?").bind(s.account).first();   // already waiting: report the same room
  if (mine) return { code: mine.code, seat: 0, waiting: true };
  const w = await db.prepare("SELECT code FROM quickq WHERE account<>? ORDER BY ts LIMIT 1").bind(s.account).first();
  if (w) {
    const del = await db.prepare("DELETE FROM quickq WHERE code=?").bind(w.code).run();
    if (del.meta.changes === 1) { const j = await join(db, token, w.code, now); if (!j.error) return { ...j, waiting: false }; }
  }
  const c = await create(db, token, 2, 0, now); if (c.error) return c;
  await db.prepare("INSERT OR REPLACE INTO quickq(code,account,ts) VALUES(?,?,?)").bind(c.code, s.account, now).run();
  return { code: c.code, seat: 0, waiting: true };
}
export async function quickCancel(db, token, now) {
  const s = await auth(db, token, now); if (!s) return { error: "unauthorized" };
  await quickEnsure(db);
  const mine = await db.prepare("SELECT code FROM quickq WHERE account=?").bind(s.account).first();
  if (!mine) return { ok: true, matched: false };
  const del = await db.prepare("DELETE FROM quickq WHERE code=?").bind(mine.code).run();
  if (del.meta.changes === 1) { await db.prepare("UPDATE matches SET status='expired' WHERE code=? AND status='open'").bind(mine.code).run(); return { ok: true, matched: false }; }
  return { ok: true, matched: true, code: mine.code };      // someone joined in the meantime: the match is on
}

/** The match this account should be in right now: a running one, or one that finished in the last 10 minutes and whose result this account has not yet seen. Null when none. */
export async function active(db, token, now) {
  const s = await auth(db, token, now); if (!s) return { error: "unauthorized" };
  await presEnsure(db);
  const rows = (await db.prepare("SELECT m.code code, m.status status, m.updated updated, x.seat seat, COALESCE(p.acked,0) acked FROM mseats x JOIN matches m ON m.code=x.code LEFT JOIN mpres p ON p.code=x.code AND p.seat=x.seat WHERE x.account=? AND (m.status='playing' OR m.status='open' OR m.status='done') ORDER BY m.updated DESC LIMIT 5").bind(s.account).all()).results;
  for (const r of rows) {
    if (r.status === "playing" && now - r.updated <= WW.EXPIRE_MS) return { code: r.code, seat: r.seat, status: "playing" };
    if (r.status === "done" && !r.acked && now - r.updated <= REC.FINAL_KEEP_MS) return { code: r.code, seat: r.seat, status: "done" };
  }
  return { code: null };
}
/** Read-only log of drops and returns for one match, for the seat's own account (shown nowhere yet; kept for support and tests). */
export async function dropLog(db, token, code, now) {
  const s = await auth(db, token, now); if (!s) return { error: "unauthorized" };
  if (!validCode(code)) return { error: "bad_code" };
  if ((await seatOf(db, code, s.account)) < 0) return { error: "not_seated" };
  await presEnsure(db);
  return { events: (await db.prepare("SELECT seat, ev, gap, ts FROM mlog WHERE code=? ORDER BY id").bind(code).all()).results };
}
