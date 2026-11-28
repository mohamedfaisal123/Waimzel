// 30-day economy simulation for the Tasks section (not a unit test). Simulation only: modelled players, not real ones.
import { taskFor, T, range } from "../src/tasks.js";
const rnd = (() => { let s = 20261128; return () => (s = (s * 1664525 + 1013904223) >>> 0) / 4294967296; })();
const LADDER = [60, 80, 100, 120, 150, 180, 300], MATCH_COINS = (w) => 20 + (w ? 15 : 0), CAP = 10;
const PLAYERS = { "casual (2 matches, 3 days a week, 50% wins)": { days: 3 / 7, m: 2, win: 0.5 }, "regular (5 matches a day, 55% wins)": { days: 1, m: 5, win: 0.55 }, "heavy (12 matches a day, 60% wins, 10 count)": { days: 1, m: 12, win: 0.6 } };
const DAYS = 30, START = Date.UTC(2026, 11, 1), out = [];
const rows = [];
for (const [name, p] of Object.entries(PLAYERS)) {
  const N = 40; let tot = { coins: 0, gems: 0, taskCoins: 0, matchCoins: 0, ladder: 0, d800: [], daily: 0 };
  let tasksDone = { daily: 0, weekly: 0, monthly: 0 }, offered = { daily: 0, weekly: 0, monthly: 0 };
  for (let a = 0; a < N; a++) {
    const acct = "sim" + a; let streakDay = 0, ladderStreak = 0, lastPlay = -9, firstTaskDay = null, got800 = null, bal = 0;
    const prog = {}; const claimed = new Set();
    const hist = []; // per day sequence of results
    for (let d = 0; d < DAYS; d++) {
      const now = START + d * 86400e3, plays = rnd() < p.days; let seq = [];
      if (plays) { const m = Math.min(CAP, p.m); for (let i = 0; i < m; i++) seq.push(rnd() < p.win); }
      hist.push({ now, seq, login: plays });
      if (plays) { ladderStreak = lastPlay === d - 1 ? ladderStreak + 1 : 1; lastPlay = d; tot.ladder += LADDER[(ladderStreak - 1) % 7]; bal += LADDER[(ladderStreak - 1) % 7]; tot.coins += LADDER[(ladderStreak - 1) % 7]; }
      for (const w of seq) { const c = MATCH_COINS(w); tot.matchCoins += c; tot.coins += c; bal += c; }
      // claim every finished task at the end of the day (a player who taps Claim)
      for (const per of ["daily", "weekly", "monthly"]) {
        const r = range(per, now);
        for (let slot = 0; slot < T.COUNT[per]; slot++) {
          const t = await taskFor(acct, per, r.key, slot, 0), id = r.key + ":" + slot; if (!offered[per + id]) { offered[per + id] = 1; offered[per]++; }
          if (claimed.has(id)) continue;
          const days = hist.filter((h) => dayOfNow(h.now) >= r.from && dayOfNow(h.now) < r.to);
          let have = 0, all = days.flatMap((h) => h.seq);
          if (t.type === "play") have = all.length; else if (t.type === "win") have = all.filter(Boolean).length; else if (t.type === "login") have = days.filter((h) => h.login).length;
          else if (t.type === "opponents") have = Math.min(all.length, 40);   // matchmaking gives a new opponent almost every match; the pair cap (3 a day) limits repeats
          else if (t.type === "streak") { let b = 0, run = 0; for (const x of all) { run = x ? run + 1 : 0; b = Math.max(b, run); } have = b; }
          if (have >= t.need) { claimed.add(id); tasksDone[per]++; tot.coins += t.coins; tot.gems += t.gems; tot.taskCoins += t.coins; bal += t.coins; tot[per] = (tot[per] || 0) + t.coins; tot[per + "G"] = (tot[per + "G"] || 0) + t.gems; }
        }
      }
      if (got800 === null && bal >= 800) got800 = d + 1;
    }
    tot.d800.push(got800 ?? 99);
  }
  const avg = (x) => (x / N).toFixed(0);
  rows.push({ name, coins: avg(tot.coins), gems: (tot.gems / N).toFixed(1), taskCoins: avg(tot.taskCoins), matchCoins: avg(tot.matchCoins), ladder: avg(tot.ladder), dailyTaskCoinsPerDay: ((tot.daily||0) / N / DAYS).toFixed(0), done: Object.fromEntries(Object.keys(tasksDone).map((k) => [k, (tasksDone[k] / N).toFixed(1)])), perTab: { daily: [avg(tot.daily || 0), ((tot.dailyG || 0) / N).toFixed(0)], weekly: [avg(tot.weekly || 0), ((tot.weeklyG || 0) / N).toFixed(0)], monthly: [avg(tot.monthly || 0), ((tot.monthlyG || 0) / N).toFixed(0)] }, daysToTopOutfit: ((100000 / (tot.coins / DAYS / N))).toFixed(0), day800: (tot.d800.reduce((s, x) => s + x, 0) / N).toFixed(1) });
}
function dayOfNow(t) { return Math.floor(t / 86400e3); }
console.log(JSON.stringify(rows, null, 1));
