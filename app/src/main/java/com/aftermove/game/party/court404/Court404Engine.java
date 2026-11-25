package com.aftermove.game.party.court404;

import com.aftermove.game.party.PartyEngine;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

/**
 * COURT 404 (3..8 players, bluffing/comedy). Pure Java 8, deterministic per seed, no clock.
 * Each round: one accused, one prosecutor, optional witness (6+ players), everybody else is jury. Phases per round:
 * PROSECUTION (30 s) -> DEFENSE (30 s) -> VOTE (20 s) -> RESULT (6 s). Verdict by jury majority: innocent / guilty / not convinced.
 * Points: innocent = accused +1, guilty = prosecutor +1, not convinced = nobody; each jury bonus = +1 to that speaker.
 * Multiplayer: n rounds, every seat is accused once. Solo (exactly one human at seat 0): 2 rounds, human is accused once and prosecutor once.
 * No reward numbers (economy belongs to the integrator).
 */
public final class Court404Engine implements PartyEngine {
    public static final int MIN_PLAYERS = 3, MAX_PLAYERS = 8;
    public static final int PH_PROSECUTION = 0, PH_DEFENSE = 1, PH_VOTE = 2, PH_RESULT = 3, PH_DONE = 4;
    public static final int[] PHASE_MS = {30000, 30000, 20000, 6000};
    public static final int ROLE_JURY = 0, ROLE_ACCUSED = 1, ROLE_PROSECUTOR = 2, ROLE_WITNESS = 3;
    public static final int V_INNOCENT = 0, V_GUILTY = 1, V_UNCONVINCED = 2;
    public static final int TWIST_NONE = 0, TWIST_WORD = 1, TWIST_LETTER = 2, TWIST_BOTH = 3;
    public static final int PERS_LENIENT = 0, PERS_STRICT = 1, PERS_SKEPTIC = 2;

    private int n, rounds, round, phase = PH_DONE, remaining, stepCtr;
    private long seed;
    private boolean started, over, soloMode;
    private boolean[] human;
    private int[] pers, points;
    private int[] chargeOrder;
    private int firstAccused, soloSwap;
    // round state
    private int accused, prosecutor, witness, charge, twist, word, letter;
    private int[] accCards = new int[2], proCards = new int[2];
    private int accPlayed, proPlayed, testimony;
    private boolean prosEnded, defEnded;
    private int[] verdictVote, bonusVote;       // per seat: -1 not cast; bonusVote -2 = not cast, -1 = none
    private boolean[] cont;
    private int lastVerdict = -1;
    private int[] lastBonus = new int[2];      // bonus points awarded last round to {accused, prosecutor}
    private int[] verdictHistory;
    private int[] outcome;

    private static long mix(long a, long b) {
        long z = a * 0x9E3779B97F4A7C15L + b + 0x7F4A7C15L;
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }
    private Random rnd(long salt) { return new Random(mix(mix(seed, salt), stepCtr)); }

    @Override
    public void start(int players, boolean[] humanSeats, long seedValue) {
        if (players < MIN_PLAYERS || players > MAX_PLAYERS) throw new IllegalArgumentException("COURT 404 needs 3..8 players");
        n = players; seed = seedValue; stepCtr = 0;
        human = new boolean[n];
        int humans = 0;
        for (int i = 0; i < n; i++) { human[i] = (humanSeats != null && i < humanSeats.length) ? humanSeats[i] : i == 0; if (human[i]) humans++; }
        soloMode = humans == 1 && human[0];
        Random r = new Random(mix(seed, 1));
        rounds = soloMode ? 2 : n;
        firstAccused = r.nextInt(n); soloSwap = r.nextInt(2);
        List<Integer> l = new ArrayList<>();
        for (int i = 0; i < Court404Library.CHARGES.length; i++) l.add(i);
        java.util.Collections.shuffle(l, r);
        chargeOrder = new int[l.size()]; for (int i = 0; i < chargeOrder.length; i++) chargeOrder[i] = l.get(i);
        pers = new int[n]; for (int i = 0; i < n; i++) pers[i] = r.nextInt(3);
        points = new int[n]; verdictHistory = new int[rounds]; Arrays.fill(verdictHistory, -1);
        round = 0; over = false; outcome = null; started = true; lastVerdict = -1; Arrays.fill(lastBonus, 0);
        beginRound();
    }

    private void beginRound() {
        if (soloMode) {
            boolean humanAccused = (round + soloSwap) % 2 == 0;
            accused = humanAccused ? 0 : 1; prosecutor = humanAccused ? 1 : 0;
        } else { accused = (firstAccused + round) % n; prosecutor = (accused + 1) % n; }
        witness = n >= 6 ? (accused + 2) % n : -1;
        Random r = new Random(mix(seed, 100 + round));
        charge = chargeOrder[round % chargeOrder.length];
        twist = r.nextInt(4); word = r.nextInt(Court404Library.WORDS.length); letter = r.nextInt(Court404Library.LETTERS.length);
        accCards = two(r, Court404Library.EXCUSES.length); proCards = two(r, Court404Library.EVIDENCE.length);
        accPlayed = -1; proPlayed = -1; testimony = -1; prosEnded = false; defEnded = false;
        verdictVote = new int[n]; bonusVote = new int[n]; Arrays.fill(verdictVote, -1); Arrays.fill(bonusVote, -2);
        cont = new boolean[n];
        phase = PH_PROSECUTION; remaining = PHASE_MS[PH_PROSECUTION];
    }
    private static int[] two(Random r, int size) { int a = r.nextInt(size), b; do { b = r.nextInt(size); } while (b == a); return new int[]{a, b}; }

    public int roleOf(int seat) {
        if (seat == accused) return ROLE_ACCUSED;
        if (seat == prosecutor) return ROLE_PROSECUTOR;
        if (seat == witness) return ROLE_WITNESS;
        return ROLE_JURY;
    }
    private boolean isJuror(int seat) { return roleOf(seat) == ROLE_JURY; }
    private boolean twistAppliesTo(int seat) { return (seat == accused && (twist & TWIST_WORD) != 0) || (seat == prosecutor && (twist & TWIST_LETTER) != 0); }
    private boolean bonusAvailable() { return twist != TWIST_NONE; }
    private boolean jurorDone(int s) { return verdictVote[s] >= 0 && (bonusVote[s] != -2 || !bonusAvailable()); }
    private boolean allJurorsDone() { for (int s = 0; s < n; s++) if (isJuror(s) && !jurorDone(s)) return false; return true; }
    private boolean allContinue() { for (boolean b : cont) if (!b) return false; return true; }

    @Override
    public void tick(int dtMs) {
        if (!started || over || dtMs <= 0) return;
        int dt = dtMs;
        while (dt > 0 && !over) {
            if (dt >= remaining) { dt -= remaining; advance(); } else { remaining -= dt; dt = 0; }
        }
    }
    private void advance() {
        switch (phase) {
            case PH_PROSECUTION: phase = PH_DEFENSE; remaining = PHASE_MS[PH_DEFENSE]; break;
            case PH_DEFENSE: phase = PH_VOTE; remaining = PHASE_MS[PH_VOTE]; break;
            case PH_VOTE: closeVote(); phase = PH_RESULT; remaining = PHASE_MS[PH_RESULT]; break;
            case PH_RESULT:
                round++;
                if (round >= rounds) finish(); else beginRound();
                break;
            default:
        }
    }
    private void checkEarly() {
        if (over) return;
        if (phase == PH_PROSECUTION && prosEnded) advance();
        else if (phase == PH_DEFENSE && defEnded) advance();
        else if (phase == PH_VOTE && allJurorsDone()) advance();
        else if (phase == PH_RESULT && allContinue()) advance();
    }

    private void closeVote() {
        int[] c = new int[3];
        for (int s = 0; s < n; s++) if (isJuror(s) && verdictVote[s] >= 0) c[verdictVote[s]]++;
        int best = -1, max = 0; boolean tie = false;
        for (int v = 0; v < 3; v++) { if (c[v] > max) { max = c[v]; best = v; tie = false; } else if (c[v] == max && max > 0) tie = true; }
        lastVerdict = (max == 0 || tie) ? V_UNCONVINCED : best;
        verdictHistory[round] = lastVerdict;
        if (lastVerdict == V_INNOCENT) points[accused]++; else if (lastVerdict == V_GUILTY) points[prosecutor]++;
        lastBonus[0] = 0; lastBonus[1] = 0;
        for (int s = 0; s < n; s++) {
            if (!isJuror(s)) continue;
            if (bonusVote[s] == accused) { points[accused]++; lastBonus[0]++; }
            else if (bonusVote[s] == prosecutor) { points[prosecutor]++; lastBonus[1]++; }
        }
    }
    private void finish() {
        over = true; phase = PH_DONE; remaining = 0;
        int max = 0; for (int p : points) max = Math.max(max, p);
        int top = 0; for (int p : points) if (p == max) top++;
        outcome = new int[n];
        for (int i = 0; i < n; i++) outcome[i] = points[i] == max ? (top == 1 ? 1 : 2) : 0;
    }

    @Override
    public boolean act(int seat, int action, int arg) {
        if (!started || over || seat < 0 || seat >= n) return false;
        switch (action) {
            case Court404Actions.PLAY_CARD:
                if (arg != 0 && arg != 1) return false;
                if (phase == PH_PROSECUTION && seat == prosecutor && proPlayed < 0) proPlayed = arg;
                else if (phase == PH_DEFENSE && seat == accused && accPlayed < 0) accPlayed = arg;
                else return false;
                break;
            case Court404Actions.END_SPEECH:
                if (phase == PH_PROSECUTION && seat == prosecutor) prosEnded = true;
                else if (phase == PH_DEFENSE && seat == accused) defEnded = true;
                else return false;
                break;
            case Court404Actions.TESTIFY:
                if (seat != witness || testimony >= 0 || (phase != PH_PROSECUTION && phase != PH_DEFENSE) || (arg != 0 && arg != 1)) return false;
                testimony = arg; break;
            case Court404Actions.VOTE:
                if (phase != PH_VOTE || !isJuror(seat) || verdictVote[seat] >= 0 || arg < 0 || arg > 2) return false;
                verdictVote[seat] = arg; break;
            case Court404Actions.BONUS:
                if (phase != PH_VOTE || !isJuror(seat) || bonusVote[seat] != -2) return false;
                if (arg == -1) { bonusVote[seat] = -1; break; }
                if (!bonusAvailable() || (arg != accused && arg != prosecutor) || !twistAppliesTo(arg)) return false;
                bonusVote[seat] = arg; break;
            case Court404Actions.CONTINUE:
                if (phase != PH_RESULT || cont[seat]) return false;
                cont[seat] = true; break;
            default: return false;
        }
        checkEarly();
        return true;
    }

    // ---- AI
    private int weightOfPlayed(boolean acc) {
        if (acc) return accPlayed < 0 ? 0 : Court404Library.EXCUSE_W[accCards[accPlayed]];
        return proPlayed < 0 ? 0 : Court404Library.EVIDENCE_W[proCards[proPlayed]];
    }
    @Override
    public void aiStep(int seat) {
        if (!started || over || seat < 0 || seat >= n) return;
        stepCtr++;
        Random r = rnd(seat * 17L + phase);
        switch (phase) {
            case PH_PROSECUTION: case PH_DEFENSE: {
                boolean pros = phase == PH_PROSECUTION;
                if (seat == (pros ? prosecutor : accused)) {
                    boolean played = pros ? proPlayed >= 0 : accPlayed >= 0;
                    if (!played) {
                        int[] cards = pros ? proCards : accCards; int[] w = pros ? Court404Library.EVIDENCE_W : Court404Library.EXCUSE_W;
                        int best = w[cards[0]] >= w[cards[1]] ? 0 : 1;
                        act(seat, Court404Actions.PLAY_CARD, r.nextDouble() < 0.7 ? best : 1 - best);
                    } else act(seat, Court404Actions.END_SPEECH, 0);
                } else if (seat == witness && testimony < 0) {
                    act(seat, Court404Actions.TESTIFY, r.nextInt(2));
                }
                return;
            }
            case PH_VOTE: {
                if (!isJuror(seat)) return;
                if (verdictVote[seat] < 0) { act(seat, Court404Actions.VOTE, aiVerdict(seat, r)); return; }
                if (bonusVote[seat] == -2) {
                    int target = -1;
                    double best = -1;
                    for (int t : new int[]{accused, prosecutor}) {
                        if (!twistAppliesTo(t)) continue;
                        int w = weightOfPlayed(t == accused);
                        double p = Math.min(0.9, 0.2 + 0.15 * w);
                        double roll = r.nextDouble();
                        if (roll < p && p > best) { best = p; target = t; }
                    }
                    act(seat, Court404Actions.BONUS, target);
                }
                return;
            }
            case PH_RESULT: act(seat, Court404Actions.CONTINUE, 0); return;
            default:
        }
    }
    private int aiVerdict(int seat, Random r) {
        int d = weightOfPlayed(true) - weightOfPlayed(false) + (r.nextInt(3) - 1);
        if (testimony == 0) d += 1; else if (testimony == 1) d -= 1;
        if (pers[seat] == PERS_LENIENT) d += 1; else if (pers[seat] == PERS_STRICT) d -= 1;
        if (pers[seat] == PERS_SKEPTIC && Math.abs(d) <= 1) return V_UNCONVINCED;
        return d > 0 ? V_INNOCENT : d < 0 ? V_GUILTY : V_UNCONVINCED;
    }

    // ---- getters
    public int players() { return n; }
    public int rounds() { return rounds; }
    public int round() { return round; }
    public boolean isSolo() { return soloMode; }
    public int phase() { return phase; }
    public int phaseRemainingMs() { return remaining; }
    public int accusedSeat() { return accused; }
    public int prosecutorSeat() { return prosecutor; }
    /** -1 when the table has fewer than 6 players. */
    public int witnessSeat() { return witness; }
    public int personality(int seat) { return pers[seat]; }
    public boolean isHuman(int seat) { return human[seat]; }
    public String chargeAr() { return Court404Library.CHARGES[charge]; }
    public int twist() { return twist; }
    /** Forced word the accused must use in the defense (valid when twist has TWIST_WORD). */
    public String forcedWordAr() { return Court404Library.WORDS[word]; }
    /** Letter the prosecutor may not use (valid when twist has TWIST_LETTER). */
    public String bannedLetterAr() { return Court404Library.LETTERS[letter]; }
    /** Secret card text for the accused (slot 0/1). UI shows only to that seat. */
    public String accusedCardAr(int slot) { return Court404Library.EXCUSES[accCards[slot]]; }
    public String prosecutorCardAr(int slot) { return Court404Library.EVIDENCE[proCards[slot]]; }
    /** Played slot or -1. Once played the text is public. */
    public int accusedPlayedSlot() { return accPlayed; }
    public int prosecutorPlayedSlot() { return proPlayed; }
    /** -1 none, 0 for accused, 1 for prosecutor. */
    public int testimonySide() { return testimony; }
    public boolean hasVoted(int seat) { return verdictVote[seat] >= 0; }
    public boolean hasBonusDecision(int seat) { return bonusVote[seat] != -2; }
    public boolean hasContinued(int seat) { return cont[seat]; }
    /** Verdict of the round just closed (valid from the RESULT phase), else -1. */
    public int lastVerdict() { return (phase == PH_RESULT || phase == PH_DONE) ? lastVerdict : -1; }
    public int lastBonusToAccused() { return lastBonus[0]; }
    public int lastBonusToProsecutor() { return lastBonus[1]; }
    public int verdictOfRound(int r) { return verdictHistory[r]; }
    public int points(int seat) { return points[seat]; }
    int rawAccWeight(int slot) { return Court404Library.EXCUSE_W[accCards[slot]]; }
    int rawProWeight(int slot) { return Court404Library.EVIDENCE_W[proCards[slot]]; }

    @Override public boolean isOver() { return over; }
    @Override public int[] outcome() { if (!over) throw new IllegalStateException("not over"); return outcome.clone(); }

    // ---- save / restore
    private static String ia(int[] a) { StringBuilder b = new StringBuilder(); for (int i = 0; i < a.length; i++) { if (i > 0) b.append(','); b.append(a[i]); } return b.toString(); }
    private static String ba(boolean[] a) { StringBuilder b = new StringBuilder(); for (boolean x : a) b.append(x ? '1' : '0'); return b.toString(); }
    private static int[] pa(String s) { if (s.isEmpty()) return new int[0]; String[] p = s.split(","); int[] r = new int[p.length]; for (int i = 0; i < p.length; i++) r[i] = Integer.parseInt(p[i]); return r; }
    private static boolean[] pb(String s) { boolean[] r = new boolean[s.length()]; for (int i = 0; i < r.length; i++) r[i] = s.charAt(i) == '1'; return r; }

    @Override
    public String save() {
        StringBuilder b = new StringBuilder("C4-1;");
        b.append("n=").append(n).append(";seed=").append(seed).append(";human=").append(ba(human)).append(";solo=").append(soloMode ? 1 : 0)
         .append(";rounds=").append(rounds).append(";round=").append(round).append(";phase=").append(phase).append(";rem=").append(remaining).append(";step=").append(stepCtr)
         .append(";pers=").append(ia(pers)).append(";pts=").append(ia(points)).append(";co=").append(ia(chargeOrder)).append(";fa=").append(firstAccused).append(";ss=").append(soloSwap)
         .append(";acc=").append(accused).append(";pro=").append(prosecutor).append(";wit=").append(witness).append(";ch=").append(charge).append(";tw=").append(twist)
         .append(";wd=").append(word).append(";lt=").append(letter).append(";ac=").append(ia(accCards)).append(";pc=").append(ia(proCards))
         .append(";ap=").append(accPlayed).append(";pp=").append(proPlayed).append(";te=").append(testimony).append(";pe=").append(prosEnded ? 1 : 0).append(";de=").append(defEnded ? 1 : 0)
         .append(";vv=").append(ia(verdictVote)).append(";bv=").append(ia(bonusVote)).append(";ct=").append(ba(cont))
         .append(";lv=").append(lastVerdict).append(";lb=").append(ia(lastBonus)).append(";vh=").append(ia(verdictHistory)).append(";over=").append(over ? 1 : 0)
         .append(";out=").append(outcome == null ? "" : ia(outcome));
        return b.toString();
    }

    @Override
    public void restore(String s) {
        String[] parts = s.split(";");
        if (!parts[0].equals("C4-1")) throw new IllegalArgumentException("bad save");
        java.util.Map<String, String> m = new java.util.HashMap<>();
        for (int i = 1; i < parts.length; i++) { int e = parts[i].indexOf('='); m.put(parts[i].substring(0, e), parts[i].substring(e + 1)); }
        n = Integer.parseInt(m.get("n")); seed = Long.parseLong(m.get("seed")); human = pb(m.get("human")); soloMode = m.get("solo").equals("1");
        rounds = Integer.parseInt(m.get("rounds")); round = Integer.parseInt(m.get("round")); phase = Integer.parseInt(m.get("phase"));
        remaining = Integer.parseInt(m.get("rem")); stepCtr = Integer.parseInt(m.get("step"));
        pers = pa(m.get("pers")); points = pa(m.get("pts")); chargeOrder = pa(m.get("co")); firstAccused = Integer.parseInt(m.get("fa")); soloSwap = Integer.parseInt(m.get("ss"));
        accused = Integer.parseInt(m.get("acc")); prosecutor = Integer.parseInt(m.get("pro")); witness = Integer.parseInt(m.get("wit"));
        charge = Integer.parseInt(m.get("ch")); twist = Integer.parseInt(m.get("tw")); word = Integer.parseInt(m.get("wd")); letter = Integer.parseInt(m.get("lt"));
        accCards = pa(m.get("ac")); proCards = pa(m.get("pc")); accPlayed = Integer.parseInt(m.get("ap")); proPlayed = Integer.parseInt(m.get("pp"));
        testimony = Integer.parseInt(m.get("te")); prosEnded = m.get("pe").equals("1"); defEnded = m.get("de").equals("1");
        verdictVote = pa(m.get("vv")); bonusVote = pa(m.get("bv")); cont = pb(m.get("ct"));
        lastVerdict = Integer.parseInt(m.get("lv")); lastBonus = pa(m.get("lb")); verdictHistory = pa(m.get("vh"));
        over = m.get("over").equals("1"); String o = m.get("out"); outcome = (o == null || o.isEmpty()) ? null : pa(o);
        started = true;
    }
}
