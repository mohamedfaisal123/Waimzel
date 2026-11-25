package com.aftermove.game.party.casezero;

import com.aftermove.game.party.PartyEngine;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

/**
 * CASE ZERO (4..10 players, hidden roles). Pure Java 8, deterministic per seed, no clock.
 * Roles: 1 DETECTIVE (true 3-event fragment), 1 FORGER (one clue with one altered fact), rest WITNESS (distinct true clues).
 * Phases: INVESTIGATION -> CONFRONTATION -> ASSEMBLY -> ACCUSATION -> DONE. Nobody is ever eliminated.
 * Team wins iff group order has >= 3 of 5 events right AND the forger is the single most-voted seat. Otherwise the forger wins.
 * No reward numbers here.
 */
public final class CaseZeroEngine implements PartyEngine {
    public static final int MIN_PLAYERS = 4, MAX_PLAYERS = 10, EVENTS = 5, TEAM_THRESHOLD = 3;
    public static final int PH_INVESTIGATION = 0, PH_CONFRONTATION = 1, PH_ASSEMBLY = 2, PH_ACCUSATION = 3, PH_DONE = 4;
    public static final int ROLE_WITNESS = 0, ROLE_DETECTIVE = 1, ROLE_FORGER = 2;
    public static final int PERS_TALKATIVE = 0, PERS_HESITANT = 1, PERS_DEFLECTOR = 2;
    public static final int CLUE_POS = 0, CLUE_LINK = 1, CLUE_SEQ = 2;
    public static final int[] PHASE_MS = {45000, 90000, 60000, 30000};
    public static final int MAX_ASKS = 2;

    private static final int[][] PERMS = buildPerms();
    private static int[][] buildPerms() {
        List<int[]> l = new ArrayList<>();
        gen(new int[EVENTS], new boolean[EVENTS], 0, l);
        return l.toArray(new int[0][]);
    }
    private static void gen(int[] cur, boolean[] used, int k, List<int[]> out) {
        if (k == EVENTS) { out.add(cur.clone()); return; }
        for (int i = 0; i < EVENTS; i++) if (!used[i]) { used[i] = true; cur[k] = i; gen(cur, used, k + 1, out); used[i] = false; }
    }
    /** Permutation by index 0..119 (lexicographic). perm[position] = event label. Fresh copy. */
    public static int[] permutation(int idx) { return PERMS[idx].clone(); }
    public static int permutationCount() { return PERMS.length; }
    public static int permutationIndex(int[] p) {
        for (int i = 0; i < PERMS.length; i++) if (Arrays.equals(PERMS[i], p)) return i;
        return -1;
    }

    /** Does the full order (order[pos]=label) agree with the clue? */
    public static boolean satisfies(int[] clue, int[] order) {
        int[] pos = new int[EVENTS];
        for (int p = 0; p < EVENTS; p++) pos[order[p]] = p;
        switch (clue[0]) {
            case CLUE_POS: return pos[clue[1]] == clue[2];
            case CLUE_LINK: return pos[clue[1]] + 1 == pos[clue[2]];
            default: return pos[clue[1]] + 1 == pos[clue[2]] && pos[clue[2]] + 1 == pos[clue[3]];
        }
    }
    /** True when no possible order satisfies both clues. */
    public static boolean contradicts(int[] a, int[] b) {
        for (int[] p : PERMS) if (satisfies(a, p) && satisfies(b, p)) return false;
        return true;
    }

    // ---- state
    private int n;
    private long seed;
    private boolean[] human;
    private int caseIdx;
    private int[] lib = new int[EVENTS];       // lib[label] = chronological index of the library event shown under that label
    private int[] truth = new int[EVENTS];     // truth[pos] = label
    private int[] role, pers, askCount, pending, orders, votes;
    private int[][] clue;
    private int alteredDetail;                 // forger clue: 0 = position/first event changed, 1 = second element changed
    private boolean[] ready, revealed;
    private int phase = PH_DONE, remaining, stepCtr;
    private int[] groupOrder;                  // perm index of group order, -1 before assembly closes
    private int groupOrderIdx = -1, correct = -1, accused = -1;
    private boolean over, started;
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
        if (players < MIN_PLAYERS || players > MAX_PLAYERS) throw new IllegalArgumentException("CASE ZERO needs 4..10 players");
        n = players; seed = seedValue; stepCtr = 0;
        human = new boolean[n];
        int humans = 0;
        for (int i = 0; i < n; i++) { human[i] = (humanSeats != null && i < humanSeats.length) ? humanSeats[i] : i == 0; if (human[i]) humans++; }
        Random r = new Random(mix(seed, 1));
        caseIdx = r.nextInt(CaseLibrary.CASES);
        List<Integer> l = new ArrayList<>();
        for (int i = 0; i < EVENTS; i++) l.add(i);
        java.util.Collections.shuffle(l, r);
        for (int lab = 0; lab < EVENTS; lab++) lib[lab] = l.get(lab);
        for (int lab = 0; lab < EVENTS; lab++) truth[lib[lab]] = lab;
        role = new int[n]; pers = new int[n]; askCount = new int[n]; pending = new int[n]; orders = new int[n]; votes = new int[n];
        clue = new int[n][]; ready = new boolean[n]; revealed = new boolean[n];
        // roles: solo (exactly one human, seat 0) = human is the detective
        int det, forger;
        if (humans == 1 && human[0]) det = 0; else det = r.nextInt(n);
        do { forger = r.nextInt(n); } while (forger == det);
        role[det] = ROLE_DETECTIVE; role[forger] = ROLE_FORGER;
        // clue pool: 5 position clues + 4 adjacent-link clues, all true
        List<int[]> pool = new ArrayList<>();
        for (int p = 0; p < EVENTS; p++) pool.add(new int[]{CLUE_POS, truth[p], p, -1});
        for (int p = 0; p + 1 < EVENTS; p++) pool.add(new int[]{CLUE_LINK, truth[p], truth[p + 1], -1});
        java.util.Collections.shuffle(pool, r);
        int s = r.nextInt(3);
        clue[det] = new int[]{CLUE_SEQ, truth[s], truth[s + 1], truth[s + 2]};
        int k = 0;
        for (int i = 0; i < n; i++) if (role[i] == ROLE_WITNESS) clue[i] = pool.get(k++);
        clue[forger] = alter(pool.get(k), r);
        for (int i = 0; i < n; i++) { pers[i] = r.nextInt(3); pending[i] = -1; orders[i] = -1; votes[i] = -1; }
        groupOrderIdx = -1; correct = -1; accused = -1; over = false; outcome = null; started = true;
        enter(PH_INVESTIGATION);
    }

    private int[] alter(int[] base, Random r) {
        int[] c = base.clone();
        for (int tries = 0; tries < 200; tries++) {
            c = base.clone();
            if (base[0] == CLUE_POS) {
                if (r.nextBoolean()) { alteredDetail = 0; c[2] = r.nextInt(EVENTS); }            // other position
                else { alteredDetail = 1; c[1] = r.nextInt(EVENTS); }                            // other event
            } else {
                if (r.nextBoolean()) { alteredDetail = 0; c[1] = r.nextInt(EVENTS); }
                else { alteredDetail = 1; c[2] = r.nextInt(EVENTS); }
            }
            if (c[0] == CLUE_LINK && c[1] == c[2]) continue;
            if (!satisfies(c, truth) && !Arrays.equals(c, base)) return c;
        }
        throw new IllegalStateException("cannot alter clue");
    }

    private void enter(int ph) {
        phase = ph;
        remaining = ph < PH_DONE ? PHASE_MS[ph] : 0;
        if (ph == PH_INVESTIGATION || ph == PH_CONFRONTATION) Arrays.fill(ready, false);
    }

    // ---- time
    @Override
    public void tick(int dtMs) {
        if (!started || over || dtMs <= 0) return;
        int dt = dtMs;
        while (dt > 0 && !over) {
            if (dt >= remaining) { dt -= remaining; advance(); } else { remaining -= dt; dt = 0; }
        }
    }

    private boolean allDone(boolean[] f) { for (boolean b : f) if (!b) return false; return true; }
    private boolean allSet(int[] a) { for (int v : a) if (v < 0) return false; return true; }

    private void advance() {
        if (phase == PH_INVESTIGATION) enter(PH_CONFRONTATION);
        else if (phase == PH_CONFRONTATION) enter(PH_ASSEMBLY);
        else if (phase == PH_ASSEMBLY) { closeAssembly(); enter(PH_ACCUSATION); }
        else if (phase == PH_ACCUSATION) { closeAccusation(); }
    }
    private void checkEarly() {
        if (over) return;
        if ((phase == PH_INVESTIGATION || phase == PH_CONFRONTATION) && allDone(ready)) advance();
        else if (phase == PH_ASSEMBLY && allSet(orders)) advance();
        else if (phase == PH_ACCUSATION && allSet(votes)) advance();
    }

    /** Group order = the submitted order agreeing most (summed matching positions) with all submissions; ties -> lowest index. None submitted -> index 0. */
    private void closeAssembly() {
        int best = -1, bestScore = -1;
        boolean any = false;
        for (int o : orders) if (o >= 0) any = true;
        if (!any) best = 0;
        else {
            for (int cand = 0; cand < n; cand++) {
                if (orders[cand] < 0) continue;
                int sc = 0;
                for (int o : orders) if (o >= 0) for (int p = 0; p < EVENTS; p++) if (PERMS[o][p] == PERMS[orders[cand]][p]) sc++;
                if (sc > bestScore || (sc == bestScore && orders[cand] < best)) { bestScore = sc; best = orders[cand]; }
            }
        }
        groupOrderIdx = best;
        correct = 0;
        for (int p = 0; p < EVENTS; p++) if (PERMS[best][p] == truth[p]) correct++;
    }

    private void closeAccusation() {
        int[] cnt = new int[n];
        for (int v : votes) if (v >= 0) cnt[v]++;
        int max = 0, who = -1; boolean tie = false;
        for (int i = 0; i < n; i++) {
            if (cnt[i] > max) { max = cnt[i]; who = i; tie = false; } else if (cnt[i] == max && max > 0) tie = true;
        }
        accused = (max > 0 && !tie) ? who : -1;
        boolean teamWins = correct >= TEAM_THRESHOLD && accused >= 0 && role[accused] == ROLE_FORGER;
        outcome = new int[n];
        for (int i = 0; i < n; i++) outcome[i] = (role[i] == ROLE_FORGER) ? (teamWins ? 0 : 1) : (teamWins ? 1 : 0);
        over = true; phase = PH_DONE; remaining = 0;
    }

    // ---- actions
    @Override
    public boolean act(int seat, int action, int arg) {
        if (!started || over || seat < 0 || seat >= n) return false;
        switch (action) {
            case CaseZeroActions.REVEAL:
                if (phase != PH_INVESTIGATION || ready[seat]) return false;
                revealed[seat] = true; ready[seat] = true; break;
            case CaseZeroActions.READY:
                if ((phase != PH_INVESTIGATION && phase != PH_CONFRONTATION) || ready[seat]) return false;
                ready[seat] = true; break;
            case CaseZeroActions.ASK:
                if (phase != PH_CONFRONTATION || arg < 0 || arg >= n || arg == seat || revealed[arg] || pending[arg] >= 0 || askCount[seat] >= MAX_ASKS) return false;
                pending[arg] = seat; askCount[seat]++; break;
            case CaseZeroActions.ANSWER:
                if (phase != PH_CONFRONTATION || pending[seat] < 0 || (arg != 0 && arg != 1)) return false;
                if (arg == 0) revealed[seat] = true;
                pending[seat] = -1; break;
            case CaseZeroActions.SUBMIT_ORDER:
                if (phase != PH_ASSEMBLY || orders[seat] >= 0 || arg < 0 || arg >= PERMS.length) return false;
                orders[seat] = arg; break;
            case CaseZeroActions.VOTE:
                if (phase != PH_ACCUSATION || votes[seat] >= 0 || arg < 0 || arg >= n || arg == seat) return false;
                votes[seat] = arg; break;
            default: return false;
        }
        checkEarly();
        return true;
    }

    // ---- AI
    @Override
    public void aiStep(int seat) {
        if (!started || over || seat < 0 || seat >= n) return;
        stepCtr++;
        Random r = rnd(seat * 31L + phase);
        switch (phase) {
            case PH_INVESTIGATION: {
                if (ready[seat]) return;
                double p = pers[seat] == PERS_TALKATIVE ? 1.0 : pers[seat] == PERS_HESITANT ? 0.35 : 0.6;
                if (role[seat] == ROLE_DETECTIVE) p = 0.9;
                if (role[seat] == ROLE_FORGER) p = Math.min(p, 0.7);
                if (r.nextDouble() < p) act(seat, CaseZeroActions.REVEAL, 0); else act(seat, CaseZeroActions.READY, 0);
                return;
            }
            case PH_CONFRONTATION: {
                if (pending[seat] >= 0) {
                    double p = pers[seat] == PERS_TALKATIVE ? 1.0 : pers[seat] == PERS_HESITANT ? 0.5 : 0.4;
                    act(seat, CaseZeroActions.ANSWER, r.nextDouble() < p ? 0 : 1);
                    return;
                }
                if (ready[seat]) return;
                if (askCount[seat] < MAX_ASKS && r.nextDouble() < (pers[seat] == PERS_TALKATIVE ? 0.8 : 0.45)) {
                    List<Integer> c = new ArrayList<>();
                    for (int t = 0; t < n; t++) if (t != seat && !revealed[t] && pending[t] < 0) c.add(t);
                    if (!c.isEmpty()) { act(seat, CaseZeroActions.ASK, c.get(r.nextInt(c.size()))); return; }
                }
                act(seat, CaseZeroActions.READY, 0);
                return;
            }
            case PH_ASSEMBLY: {
                if (orders[seat] >= 0) return;
                act(seat, CaseZeroActions.SUBMIT_ORDER, aiOrder(seat, r));
                return;
            }
            case PH_ACCUSATION: {
                if (votes[seat] >= 0) return;
                act(seat, CaseZeroActions.VOTE, aiVote(seat, r));
                return;
            }
            default:
        }
    }

    private double[] suspicion(int voter, Random r) {
        double[] s = new double[n];
        for (int j = 0; j < n; j++) {
            if (j == voter) { s[j] = -1e9; continue; }
            double v = 0;
            if (revealed[j]) {
                if (contradicts(clue[voter], clue[j])) v += role[voter] == ROLE_DETECTIVE ? 6 : 3;
                for (int k = 0; k < n; k++) if (k != j && k != voter && revealed[k] && contradicts(clue[j], clue[k])) v += 1;
            } else v += 1.5;
            s[j] = v + r.nextDouble() * 0.01;
        }
        return s;
    }
    private int argmax(double[] a) { int b = 0; for (int i = 1; i < a.length; i++) if (a[i] > a[b]) b = i; return b; }

    private int aiVote(int seat, Random r) {
        if (role[seat] == ROLE_FORGER || (pers[seat] == PERS_DEFLECTOR && r.nextDouble() < 0.6)) {
            int t; do { t = r.nextInt(n); } while (t == seat);
            return t;
        }
        return argmax(suspicion(seat, r));
    }

    private int aiOrder(int seat, Random r) {
        int suspect = (role[seat] == ROLE_FORGER) ? -1 : argmax(suspicion(seat, r));
        double ownW = role[seat] == ROLE_DETECTIVE ? 4 : 3;
        int best = 0; double bestSc = -1;
        for (int i = 0; i < PERMS.length; i++) {
            double sc = satisfies(clue[seat], PERMS[i]) ? ownW : 0;
            for (int j = 0; j < n; j++) if (j != seat && j != suspect && revealed[j] && satisfies(clue[j], PERMS[i])) sc += 1;
            sc += r.nextDouble() * 0.01;
            if (sc > bestSc) { bestSc = sc; best = i; }
        }
        return best;
    }

    // ---- getters (UI must only show the human's own clue/role until isOver())
    public int players() { return n; }
    public int phase() { return phase; }
    public int phaseRemainingMs() { return remaining; }
    public int roleOf(int seat) { return role[seat]; }
    public int personality(int seat) { return pers[seat]; }
    public int caseIndex() { return caseIdx; }
    public String titleAr() { return CaseLibrary.titleAr(caseIdx); }
    public String titleEn() { return CaseLibrary.titleEn(caseIdx); }
    public String eventAr(int label) { return CaseLibrary.eventAr(caseIdx, lib[label]); }
    public String eventEn(int label) { return CaseLibrary.eventEn(caseIdx, lib[label]); }
    /** The seat's own clue {type,a,b,c} (unused = -1). Show only to that seat unless {@link #isRevealed}. */
    public int[] clueOf(int seat) { return clue[seat].clone(); }
    public boolean isRevealed(int seat) { return revealed[seat]; }
    public int[] revealedClue(int seat) { return revealed[seat] ? clue[seat].clone() : null; }
    public boolean isReady(int seat) { return ready[seat]; }
    /** Seat that asked {@code target} a still-unanswered question, or -1. */
    public int pendingAsker(int target) { return pending[target]; }
    public int asksUsed(int seat) { return askCount[seat]; }
    public boolean hasSubmittedOrder(int seat) { return orders[seat] >= 0; }
    public boolean hasVoted(int seat) { return votes[seat] >= 0; }
    public boolean isHuman(int seat) { return human[seat]; }
    /** Arabic description of a clue. */
    public String describeClueAr(int[] c) {
        switch (c[0]) {
            case CLUE_POS: return "«" + eventAr(c[1]) + "» حصل في الخطوة رقم " + (c[2] + 1);
            case CLUE_LINK: return "«" + eventAr(c[1]) + "» حصل مباشرة قبل «" + eventAr(c[2]) + "»";
            default: return "التسلسل: «" + eventAr(c[1]) + "» ثم «" + eventAr(c[2]) + "» ثم «" + eventAr(c[3]) + "»";
        }
    }
    /** After assembly closes: the group's order (perm[pos]=label), else null. */
    public int[] groupOrder() { return groupOrderIdx < 0 ? null : PERMS[groupOrderIdx].clone(); }
    /** After assembly closes: how many of the 5 positions the group got right, else -1. */
    public int correctCount() { return correct; }
    /** Only valid when over: the single most-voted seat, or -1 for none/tie. Else -2. */
    public int accusedSeat() { return over ? accused : -2; }
    /** Only when over, else -1. */
    public int forgerSeat() { if (!over) return -1; for (int i = 0; i < n; i++) if (role[i] == ROLE_FORGER) return i; return -1; }
    /** Only when over, else null: true order (perm[pos]=label). */
    public int[] truthOrder() { return over ? truth.clone() : null; }
    /** Per-seat vote targets, only when over (else null). */
    public int[] votesCast() { return over ? votes.clone() : null; }
    int[] rawTruth() { return truth.clone(); }
    int rawForger() { for (int i = 0; i < n; i++) if (role[i] == ROLE_FORGER) return i; return -1; }
    int rawDetective() { for (int i = 0; i < n; i++) if (role[i] == ROLE_DETECTIVE) return i; return -1; }
    int rawAlteredDetail() { return alteredDetail; }

    @Override public boolean isOver() { return over; }
    @Override public int[] outcome() { if (!over) throw new IllegalStateException("not over"); return outcome.clone(); }

    // ---- save / restore (single line, key=value;)
    private static String ia(int[] a) { StringBuilder b = new StringBuilder(); for (int i = 0; i < a.length; i++) { if (i > 0) b.append(','); b.append(a[i]); } return b.toString(); }
    private static String ba(boolean[] a) { StringBuilder b = new StringBuilder(); for (boolean x : a) b.append(x ? '1' : '0'); return b.toString(); }
    private static int[] pa(String s) { if (s.isEmpty()) return new int[0]; String[] p = s.split(","); int[] r = new int[p.length]; for (int i = 0; i < p.length; i++) r[i] = Integer.parseInt(p[i]); return r; }
    private static boolean[] pb(String s) { boolean[] r = new boolean[s.length()]; for (int i = 0; i < r.length; i++) r[i] = s.charAt(i) == '1'; return r; }

    @Override
    public String save() {
        StringBuilder b = new StringBuilder("CZ1;");
        b.append("n=").append(n).append(";seed=").append(seed).append(";human=").append(ba(human)).append(";case=").append(caseIdx)
         .append(";lib=").append(ia(lib)).append(";truth=").append(ia(truth)).append(";role=").append(ia(role)).append(";pers=").append(ia(pers))
         .append(";asks=").append(ia(askCount)).append(";pend=").append(ia(pending)).append(";orders=").append(ia(orders)).append(";votes=").append(ia(votes));
        for (int i = 0; i < n; i++) b.append(";clue").append(i).append('=').append(ia(clue[i]));
        b.append(";alt=").append(alteredDetail).append(";ready=").append(ba(ready)).append(";rev=").append(ba(revealed))
         .append(";phase=").append(phase).append(";rem=").append(remaining).append(";step=").append(stepCtr)
         .append(";grp=").append(groupOrderIdx).append(";corr=").append(correct).append(";acc=").append(accused).append(";over=").append(over ? 1 : 0)
         .append(";out=").append(outcome == null ? "" : ia(outcome));
        return b.toString();
    }

    @Override
    public void restore(String s) {
        String[] parts = s.split(";");
        if (!parts[0].equals("CZ1")) throw new IllegalArgumentException("bad save");
        java.util.Map<String, String> m = new java.util.HashMap<>();
        for (int i = 1; i < parts.length; i++) { int e = parts[i].indexOf('='); m.put(parts[i].substring(0, e), parts[i].substring(e + 1)); }
        n = Integer.parseInt(m.get("n")); seed = Long.parseLong(m.get("seed")); human = pb(m.get("human")); caseIdx = Integer.parseInt(m.get("case"));
        lib = pa(m.get("lib")); truth = pa(m.get("truth")); role = pa(m.get("role")); pers = pa(m.get("pers")); askCount = pa(m.get("asks"));
        pending = pa(m.get("pend")); orders = pa(m.get("orders")); votes = pa(m.get("votes"));
        clue = new int[n][]; for (int i = 0; i < n; i++) clue[i] = pa(m.get("clue" + i));
        alteredDetail = Integer.parseInt(m.get("alt")); ready = pb(m.get("ready")); revealed = pb(m.get("rev"));
        phase = Integer.parseInt(m.get("phase")); remaining = Integer.parseInt(m.get("rem")); stepCtr = Integer.parseInt(m.get("step"));
        groupOrderIdx = Integer.parseInt(m.get("grp")); correct = Integer.parseInt(m.get("corr")); accused = Integer.parseInt(m.get("acc"));
        over = m.get("over").equals("1"); String o = m.get("out"); outcome = (o == null || o.isEmpty()) ? null : pa(o);
        started = true;
    }
}
