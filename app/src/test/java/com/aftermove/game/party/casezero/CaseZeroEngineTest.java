package com.aftermove.game.party.casezero;

import static org.junit.Assert.*;
import static com.aftermove.game.party.casezero.CaseZeroActions.*;

import java.util.*;
import org.junit.Test;

public class CaseZeroEngineTest {
    static boolean[] allAi(int n) { return new boolean[n]; }
    static boolean[] humanAt0(int n) { boolean[] h = new boolean[n]; h[0] = true; return h; }
    static CaseZeroEngine game(int n, long seed) { CaseZeroEngine e = new CaseZeroEngine(); e.start(n, allAi(n), seed); return e; }

    static void playAi(CaseZeroEngine e) {
        int guard = 0;
        while (!e.isOver()) {
            for (int s = 0; s < e.players(); s++) e.aiStep(s);
            if (++guard > 2000) { e.tick(1000); }
            assertTrue("did not terminate", guard < 5000);
        }
    }
    static int permIdxWithCorrect(int[] truth, int k) {
        int[] p = truth.clone();
        // swap pairs to break exactly (5-k) positions when possible
        int[] pos = {0, 1, 2, 3, 4};
        int broken = 0;
        for (int i = 0; i + 1 < 5 && broken < 5 - k; i += 2) {
            if (broken + 2 <= 5 - k) { int t = p[i]; p[i] = p[i + 1]; p[i + 1] = t; broken += 2; }
        }
        if (broken < 5 - k) { // need 3-cycle for odd breakage (5-k = 3 -> cycle positions 2,3,4)
            p = truth.clone(); int t = p[2]; p[2] = p[3]; p[3] = p[4]; p[4] = t; broken = 3;
            if (5 - k == 3) return CaseZeroEngine.permutationIndex(p);
            throw new IllegalStateException();
        }
        return CaseZeroEngine.permutationIndex(p);
    }
    static int correct(int[] a, int[] b) { int c = 0; for (int i = 0; i < 5; i++) if (a[i] == b[i]) c++; return c; }
    static void allSubmit(CaseZeroEngine e, int idx) { for (int s = 0; s < e.players(); s++) assertTrue(e.act(s, SUBMIT_ORDER, idx)); }
    static void toAssembly(CaseZeroEngine e) { e.tick(CaseZeroEngine.PHASE_MS[0]); e.tick(CaseZeroEngine.PHASE_MS[1]); assertEquals(CaseZeroEngine.PH_ASSEMBLY, e.phase()); }

    @Test public void roleAndClueInvariants() {
        for (int n = 4; n <= 10; n++) for (long seed = 0; seed < 40; seed++) {
            CaseZeroEngine e = game(n, seed);
            int[] truth = e.rawTruth();
            int w = 0, d = 0, f = 0;
            Set<String> witnessClues = new HashSet<>();
            for (int s = 0; s < n; s++) {
                int[] c = e.clueOf(s);
                switch (e.roleOf(s)) {
                    case CaseZeroEngine.ROLE_WITNESS: w++; assertTrue(CaseZeroEngine.satisfies(c, truth)); assertNotEquals(CaseZeroEngine.CLUE_SEQ, c[0]); assertTrue("distinct", witnessClues.add(Arrays.toString(c))); break;
                    case CaseZeroEngine.ROLE_DETECTIVE: d++; assertEquals(CaseZeroEngine.CLUE_SEQ, c[0]); assertTrue(CaseZeroEngine.satisfies(c, truth)); break;
                    default: f++; assertFalse("forger clue is false", CaseZeroEngine.satisfies(c, truth));
                }
            }
            assertEquals(n - 2, w); assertEquals(1, d); assertEquals(1, f);
            assertEquals(CaseZeroEngine.PH_INVESTIGATION, e.phase());
        }
    }
    @Test public void forgerClueDiffersFromATrueClueByOneDetail() {
        for (long seed = 0; seed < 60; seed++) {
            CaseZeroEngine e = game(6, seed);
            int[] c = e.clueOf(e.rawForger());
            int[] t = e.rawTruth();
            // find a true clue of the same type differing in exactly one of the two data fields
            boolean found = false;
            List<int[]> trues = new ArrayList<>();
            for (int p = 0; p < 5; p++) trues.add(new int[]{0, t[p], p, -1});
            for (int p = 0; p < 4; p++) trues.add(new int[]{1, t[p], t[p + 1], -1});
            for (int[] x : trues) if (x[0] == c[0] && ((x[1] == c[1]) != (x[2] == c[2]))) found = true;
            assertTrue(found);
        }
    }
    @Test public void detectiveFragmentIsConsecutiveTrueTriple() {
        CaseZeroEngine e = game(5, 3);
        int[] c = e.clueOf(e.rawDetective()); int[] t = e.rawTruth();
        int idx = -1; for (int i = 0; i < 5; i++) if (t[i] == c[1]) idx = i;
        assertTrue(idx <= 2); assertEquals(t[idx + 1], c[2]); assertEquals(t[idx + 2], c[3]);
    }
    @Test public void playerCountBounds() {
        for (int n : new int[]{0, 2, 3, 11}) { try { new CaseZeroEngine().start(n, allAi(Math.max(n, 1)), 1); fail("n=" + n); } catch (IllegalArgumentException ok) { } }
    }
    @Test public void soloHumanIsDetective() {
        for (int n = 4; n <= 10; n++) for (long seed = 0; seed < 20; seed++) { CaseZeroEngine e = new CaseZeroEngine(); e.start(n, humanAt0(n), seed); assertEquals(CaseZeroEngine.ROLE_DETECTIVE, e.roleOf(0)); assertTrue(e.isHuman(0)); assertFalse(e.isHuman(1)); }
    }
    @Test public void eventLabelsMapToTexts() {
        CaseZeroEngine e = game(4, 9);
        Set<String> s = new HashSet<>(); for (int l = 0; l < 5; l++) { s.add(e.eventAr(l)); assertFalse(e.eventEn(l).isEmpty()); }
        assertEquals(5, s.size()); assertFalse(e.titleAr().isEmpty());
        // truth order must list library events chronologically
        int[] t = e.rawTruth(); for (int p = 0; p < 5; p++) assertEquals(CaseLibrary.eventAr(e.caseIndex(), p), e.eventAr(t[p]));
    }
    @Test public void investigationRevealKeepAndOnce() {
        CaseZeroEngine e = game(5, 1);
        assertFalse(e.act(0, ANSWER, 0)); assertFalse(e.act(0, SUBMIT_ORDER, 0)); assertFalse(e.act(0, VOTE, 1)); assertFalse(e.act(0, ASK, 1));
        assertTrue(e.act(0, REVEAL, 0)); assertTrue(e.isRevealed(0)); assertArrayEquals(e.clueOf(0), e.revealedClue(0));
        assertFalse(e.act(0, REVEAL, 0)); assertFalse(e.act(0, READY, 0));
        assertTrue(e.act(1, READY, 0)); assertFalse(e.isRevealed(1)); assertNull(e.revealedClue(1));
        assertFalse(e.act(-1, READY, 0)); assertFalse(e.act(5, READY, 0)); assertFalse(e.act(2, 99, 0));
    }
    @Test public void everyoneReadyEndsInvestigationEarly() {
        CaseZeroEngine e = game(4, 2);
        for (int s = 0; s < 4; s++) { assertEquals(CaseZeroEngine.PH_INVESTIGATION, e.phase()); e.act(s, s % 2 == 0 ? REVEAL : READY, 0); }
        assertEquals(CaseZeroEngine.PH_CONFRONTATION, e.phase());
    }
    @Test public void askAnswerRules() {
        CaseZeroEngine e = game(5, 4);
        e.tick(CaseZeroEngine.PHASE_MS[0]);
        assertEquals(CaseZeroEngine.PH_CONFRONTATION, e.phase());
        assertFalse(e.act(0, ASK, 0)); assertFalse(e.act(0, ASK, 9)); assertFalse(e.act(0, ANSWER, 0));
        assertTrue(e.act(0, ASK, 1)); assertEquals(0, e.pendingAsker(1));
        assertFalse(e.act(2, ASK, 1));               // already has pending question
        assertFalse(e.act(1, ANSWER, 2));            // bad arg
        assertTrue(e.act(1, ANSWER, 1)); assertEquals(-1, e.pendingAsker(1)); assertFalse(e.isRevealed(1));  // silent
        assertTrue(e.act(0, ASK, 1)); assertTrue(e.act(1, ANSWER, 0)); assertTrue(e.isRevealed(1));
        assertFalse(e.act(2, ASK, 1));               // revealed targets cannot be asked
        assertEquals(2, e.asksUsed(0)); assertFalse(e.act(0, ASK, 2)); // MAX_ASKS
    }
    @Test public void timeoutAdvancesAllPhasesAndForgerWinsWithoutVotes() {
        CaseZeroEngine e = game(6, 5);
        e.tick(CaseZeroEngine.PHASE_MS[0]); assertEquals(CaseZeroEngine.PH_CONFRONTATION, e.phase());
        e.tick(CaseZeroEngine.PHASE_MS[1] - 1); assertEquals(CaseZeroEngine.PH_CONFRONTATION, e.phase()); assertEquals(1, e.phaseRemainingMs());
        e.tick(1); assertEquals(CaseZeroEngine.PH_ASSEMBLY, e.phase()); assertNull(e.groupOrder());
        e.tick(CaseZeroEngine.PHASE_MS[2]); assertEquals(CaseZeroEngine.PH_ACCUSATION, e.phase()); assertNotNull(e.groupOrder());
        assertEquals(-2, e.accusedSeat()); assertNull(e.truthOrder());
        e.tick(CaseZeroEngine.PHASE_MS[3]); assertTrue(e.isOver());
        int f = e.forgerSeat(); int[] o = e.outcome();
        for (int s = 0; s < 6; s++) assertEquals(s == f ? 1 : 0, o[s]);
        assertFalse(e.act(0, VOTE, 1));   // no more actions
    }
    @Test public void hugeTickFinishesGame() { CaseZeroEngine e = game(8, 6); e.tick(10_000_000); assertTrue(e.isOver()); }
    @Test(expected = IllegalStateException.class) public void outcomeBeforeOverThrows() { game(4, 1).outcome(); }

    @Test public void teamWinsWithTruthAndForgerVote() {
        for (int n = 4; n <= 10; n++) {
            CaseZeroEngine e = game(n, 100 + n);
            toAssembly(e);
            allSubmit(e, CaseZeroEngine.permutationIndex(e.rawTruth()));
            assertEquals(CaseZeroEngine.PH_ACCUSATION, e.phase()); assertEquals(5, e.correctCount());
            int f = e.rawForger();
            for (int s = 0; s < n; s++) { int tgt = s == f ? (f + 1) % n : f; assertTrue(e.act(s, VOTE, tgt)); }
            assertTrue(e.isOver()); assertEquals(f, e.accusedSeat()); assertEquals(f, e.forgerSeat()); assertArrayEquals(e.rawTruth(), e.truthOrder());
            int[] o = e.outcome(); for (int s = 0; s < n; s++) assertEquals(s == f ? 0 : 1, o[s]);
        }
    }
    @Test public void forgerWinsIfInnocentAccused() {
        CaseZeroEngine e = game(6, 8); toAssembly(e);
        allSubmit(e, CaseZeroEngine.permutationIndex(e.rawTruth()));
        int f = e.rawForger(); int inn = (f + 1) % 6;
        for (int s = 0; s < 6; s++) e.act(s, VOTE, s == inn ? f : inn);
        assertTrue(e.isOver()); assertEquals(inn, e.accusedSeat());
        assertEquals(1, e.outcome()[f]);
    }
    @Test public void forgerWinsOnVoteTie() {
        CaseZeroEngine e = game(4, 9); toAssembly(e);
        allSubmit(e, CaseZeroEngine.permutationIndex(e.rawTruth()));
        int f = e.rawForger(); int a = (f + 1) % 4, b = (f + 2) % 4, c = (f + 3) % 4;
        e.act(a, VOTE, f); e.act(b, VOTE, f); e.act(f, VOTE, a); e.act(c, VOTE, a);
        assertTrue(e.isOver()); assertEquals(-1, e.accusedSeat()); assertEquals(1, e.outcome()[f]);
    }
    @Test public void forgerWinsWhenOrderBelowThreshold() {
        CaseZeroEngine e = game(7, 11); toAssembly(e);
        int[] t = e.rawTruth();
        int bad = permIdxWithCorrect(t, 2);
        assertEquals(2, correct(CaseZeroEngine.permutation(bad), t));
        allSubmit(e, bad);
        assertEquals(2, e.correctCount());
        int f = e.rawForger();
        for (int s = 0; s < 7; s++) e.act(s, VOTE, s == f ? (f + 1) % 7 : f);
        assertTrue(e.isOver()); assertEquals(f, e.accusedSeat()); assertEquals(1, e.outcome()[f]);
    }
    @Test public void thresholdBoundaryThreeCorrectStillCounts() {
        CaseZeroEngine e = game(7, 12); toAssembly(e);
        int[] t = e.rawTruth(); int ok = permIdxWithCorrect(t, 3);
        assertEquals(3, correct(CaseZeroEngine.permutation(ok), t));
        allSubmit(e, ok);
        assertEquals(3, e.correctCount()); int f = e.rawForger();
        for (int s = 0; s < 7; s++) e.act(s, VOTE, s == f ? (f + 1) % 7 : f);
        assertEquals(0, e.outcome()[f]);
    }
    @Test public void groupOrderIsMedoidOfSubmissions() {
        CaseZeroEngine e = game(5, 13); toAssembly(e);
        int[] t = e.rawTruth(); int good = CaseZeroEngine.permutationIndex(t); int bad = permIdxWithCorrect(t, 2);
        e.act(0, SUBMIT_ORDER, good); e.act(1, SUBMIT_ORDER, good); e.act(2, SUBMIT_ORDER, good); e.act(3, SUBMIT_ORDER, bad);
        assertFalse(e.act(0, SUBMIT_ORDER, bad));             // once only
        assertFalse(e.act(4, SUBMIT_ORDER, 120));              // out of range
        e.tick(CaseZeroEngine.PHASE_MS[2]);
        assertArrayEquals(t, e.groupOrder());
    }
    @Test public void noEliminationEverySeatCanActEveryPhase() {
        CaseZeroEngine e = game(6, 14);
        for (int s = 0; s < 6; s++) assertTrue(e.act(s, READY, 0));
        for (int s = 0; s < 6; s++) assertTrue(e.act(s, READY, 0));
        assertEquals(CaseZeroEngine.PH_ASSEMBLY, e.phase());
        for (int s = 0; s < 6; s++) assertTrue(e.act(s, SUBMIT_ORDER, s));
        for (int s = 0; s < 6; s++) assertTrue(e.act(s, VOTE, (s + 1) % 6));
        assertTrue(e.isOver());
    }
    @Test public void votingRules() {
        CaseZeroEngine e = game(4, 15); toAssembly(e); allSubmit(e, 0);
        assertFalse(e.act(0, VOTE, 0)); assertFalse(e.act(0, VOTE, 4)); assertFalse(e.act(0, VOTE, -1));
        assertTrue(e.act(0, VOTE, 1)); assertFalse(e.act(0, VOTE, 2)); assertTrue(e.hasVoted(0));
    }
    @Test public void contradictionHelper() {
        int[] a = {0, 0, 0, -1}, b = {0, 1, 0, -1}, c = {0, 0, 2, -1}, d = {1, 0, 1, -1}, f = {1, 1, 0, -1};
        assertTrue(CaseZeroEngine.contradicts(a, b));   // two events at position 0
        assertTrue(CaseZeroEngine.contradicts(a, c));   // one event at two positions
        assertFalse(CaseZeroEngine.contradicts(a, d));
        assertTrue(CaseZeroEngine.contradicts(d, f));   // 0 before 1 and 1 before 0
        assertEquals(120, CaseZeroEngine.permutationCount());
        for (int i = 0; i < 120; i++) assertEquals(i, CaseZeroEngine.permutationIndex(CaseZeroEngine.permutation(i)));
    }
    @Test public void describeClueAr() {
        CaseZeroEngine e = game(4, 3);
        for (int s = 0; s < 4; s++) assertTrue(e.describeClueAr(e.clueOf(s)).length() > 10);
    }

    @Test public void aiPlaythrough200SeedsAlwaysTerminatesWithValidOutcome() {
        int teamWins = 0, forgerWins = 0;
        Set<Integer> pers = new HashSet<>();
        for (int seed = 0; seed < 200; seed++) {
            int n = 4 + seed % 7;
            CaseZeroEngine e = game(n, seed);
            for (int s = 0; s < n; s++) pers.add(e.personality(s));
            playAi(e);
            int[] o = e.outcome(); assertEquals(n, o.length);
            int f = e.forgerSeat();
            for (int s = 0; s < n; s++) { assertTrue(o[s] == 0 || o[s] == 1); assertEquals(s == f ? 1 - o[(f + 1) % n] : o[(f + 1) % n], o[s]); }
            if (o[f] == 1) forgerWins++; else teamWins++;
            assertTrue(e.correctCount() >= 0 && e.correctCount() <= 5);
            assertNotNull(e.groupOrder());
        }
        assertEquals(200, teamWins + forgerWins);
        assertEquals(3, pers.size());
        assertTrue("team wins " + teamWins, teamWins > 10);
        assertTrue("forger wins " + forgerWins, forgerWins > 10);
        System.out.println("CASEZERO AI sweep: teamWins=" + teamWins + " forgerWins=" + forgerWins);
    }
    @Test public void noExceptionsFor4To10Players() {
        for (int n = 4; n <= 10; n++) for (int seed = 0; seed < 15; seed++) { playAi(game(n, 1000 + seed)); }
    }
    @Test public void aiStepIsAlwaysLegalOrNoop() {
        // aiStep must never throw and must not break invariants, also when called repeatedly on finished/unready seats
        CaseZeroEngine e = game(6, 21);
        for (int i = 0; i < 400 && !e.isOver(); i++) { e.aiStep(i % 6); if (i % 37 == 0) e.tick(5000); }
        e.aiStep(0); e.aiStep(99); e.aiStep(-1);
    }
    @Test public void sameSeedSameGame() {
        assertEquals(game(7, 77).save(), game(7, 77).save());
        assertNotEquals(game(7, 77).save(), game(7, 78).save());
    }
    @Test public void saveRestoreRoundTripAtRandomMidGamePoints() {
        Random r = new Random(5);
        for (int seed = 0; seed < 60; seed++) {
            int n = 4 + seed % 7;
            CaseZeroEngine a = game(n, seed);
            int stopAt = r.nextInt(60);
            for (int i = 0; i < stopAt && !a.isOver(); i++) { a.aiStep(i % n); if (i % 11 == 0) a.tick(r.nextInt(4000)); }
            String s = a.save();
            CaseZeroEngine b = new CaseZeroEngine(); b.restore(s);
            assertEquals(s, b.save());
            // continue both identically
            for (int i = 0; i < 4000 && !(a.isOver() && b.isOver()); i++) { a.aiStep(i % n); b.aiStep(i % n); if (i % 50 == 49) { a.tick(1500); b.tick(1500); } }
            assertEquals(a.save(), b.save());
            assertTrue(a.isOver() && b.isOver());
            assertArrayEquals(a.outcome(), b.outcome());
        }
    }
    @Test public void saveRestoreAfterOver() {
        CaseZeroEngine a = game(5, 31); playAi(a);
        CaseZeroEngine b = new CaseZeroEngine(); b.restore(a.save());
        assertTrue(b.isOver()); assertArrayEquals(a.outcome(), b.outcome()); assertEquals(a.save(), b.save());
    }
    @Test public void honestAiOrdersUseEvidence() {
        // with every clue revealed, honest AI group orders should usually beat the threshold
        int good = 0, total = 0;
        for (int seed = 0; seed < 50; seed++) {
            CaseZeroEngine e = game(8, 500 + seed);
            for (int s = 0; s < 8; s++) e.act(s, REVEAL, 0);
            for (int s = 0; s < 8; s++) e.act(s, READY, 0);
            for (int s = 0; s < 8; s++) e.aiStep(s);
            assertEquals(CaseZeroEngine.PH_ACCUSATION, e.phase());
            total++; if (e.correctCount() >= 3) good++;
        }
        assertTrue("good " + good + "/" + total, good >= total * 0.8);
    }
}
