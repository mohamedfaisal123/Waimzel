package com.aftermove.game.party.court404;

import static org.junit.Assert.*;
import static com.aftermove.game.party.court404.Court404Actions.*;

import java.util.*;
import org.junit.Test;

public class Court404EngineTest {
    static final int P = Court404Engine.PH_PROSECUTION, D = Court404Engine.PH_DEFENSE, V = Court404Engine.PH_VOTE, R = Court404Engine.PH_RESULT;
    static Court404Engine game(int n, long seed) { Court404Engine e = new Court404Engine(); e.start(n, new boolean[n], seed); return e; }
    static Court404Engine solo(int n, long seed) { Court404Engine e = new Court404Engine(); boolean[] h = new boolean[n]; h[0] = true; e.start(n, h, seed); return e; }
    static void playAi(Court404Engine e) {
        int guard = 0;
        while (!e.isOver()) { for (int s = 0; s < e.players(); s++) e.aiStep(s); assertTrue("no termination", ++guard < 5000); }
    }
    static List<Integer> jurors(Court404Engine e) { List<Integer> l = new ArrayList<>(); for (int s = 0; s < e.players(); s++) if (e.roleOf(s) == Court404Engine.ROLE_JURY) l.add(s); return l; }
    static void toVote(Court404Engine e) { e.tick(30000); e.tick(30000); assertEquals(V, e.phase()); }
    /** all jurors vote v and skip bonus; round goes to RESULT */
    static void everyoneVotes(Court404Engine e, int v) { for (int j : jurors(e)) { assertTrue(e.act(j, BONUS, -1)); assertTrue(e.act(j, VOTE, v)); } }
    static void finishRound(Court404Engine e, int v) { toVote(e); everyoneVotes(e, v); assertEquals(R, e.phase()); e.tick(6000); }

    @Test public void roleAssignmentInvariants() {
        for (int n = 3; n <= 8; n++) for (long seed = 0; seed < 30; seed++) {
            Court404Engine e = game(n, seed);
            for (int r = 0; r < e.rounds(); r++) {
                int acc = e.accusedSeat(), pro = e.prosecutorSeat();
                assertNotEquals(acc, pro);
                int jury = 0, wit = 0, a = 0, p = 0;
                for (int s = 0; s < n; s++) switch (e.roleOf(s)) { case 0: jury++; break; case 1: a++; break; case 2: p++; break; default: wit++; }
                assertEquals(1, a); assertEquals(1, p); assertTrue(jury >= 1); assertEquals(n >= 6 ? 1 : 0, wit);
                assertEquals(n >= 6, e.witnessSeat() >= 0);
                assertNotEquals(e.accusedCardAr(0), e.accusedCardAr(1)); assertNotEquals(e.prosecutorCardAr(0), e.prosecutorCardAr(1));
                assertFalse(e.chargeAr().isEmpty());
                if (e.rounds() > r + 1) finishRound(e, 2);
            }
        }
    }
    @Test public void playerCountBounds() {
        for (int n : new int[]{0, 1, 2, 9}) { try { new Court404Engine().start(n, new boolean[Math.max(n, 1)], 1); fail("n=" + n); } catch (IllegalArgumentException ok) { } }
    }
    @Test public void multiplayerEverySeatIsAccusedOnce() {
        for (int n = 3; n <= 8; n++) {
            Court404Engine e = game(n, 7 + n); assertEquals(n, e.rounds()); assertFalse(e.isSolo());
            Set<Integer> seen = new HashSet<>();
            for (int r = 0; r < n; r++) { assertEquals(r, e.round()); assertTrue(seen.add(e.accusedSeat())); assertEquals((e.accusedSeat() + 1) % n, e.prosecutorSeat()); finishRound(e, 2); }
            assertEquals(n, seen.size()); assertTrue(e.isOver());
        }
    }
    @Test public void soloHumanIsAccusedOnceAndProsecutorOnce() {
        for (int n = 3; n <= 8; n++) for (long seed = 0; seed < 10; seed++) {
            Court404Engine e = solo(n, seed); assertTrue(e.isSolo()); assertEquals(2, e.rounds());
            int accRounds = 0, proRounds = 0;
            for (int r = 0; r < 2; r++) {
                assertEquals(r, e.round());
                if (e.accusedSeat() == 0) accRounds++; if (e.prosecutorSeat() == 0) proRounds++;
                assertTrue(e.accusedSeat() == 0 || e.prosecutorSeat() == 0);
                finishRound(e, 2);
            }
            assertEquals(1, accRounds); assertEquals(1, proRounds); assertTrue(e.isOver());
        }
    }
    @Test public void twistsAndBannedWordsAreSane() {
        int[] seen = new int[4];
        for (long seed = 0; seed < 100; seed++) {
            Court404Engine e = game(4, seed); seen[e.twist()]++;
            if ((e.twist() & Court404Engine.TWIST_WORD) != 0) assertFalse(e.forcedWordAr().isEmpty());
            if ((e.twist() & Court404Engine.TWIST_LETTER) != 0) assertFalse(e.bannedLetterAr().isEmpty());
        }
        for (int c : seen) assertTrue(c > 5);
    }
    @Test public void speechPhasesPlayCardRulesAndEarlyEnd() {
        Court404Engine e = game(5, 3);
        int pro = e.prosecutorSeat(), acc = e.accusedSeat();
        assertEquals(P, e.phase());
        assertFalse(e.act(acc, PLAY_CARD, 0)); assertFalse(e.act(pro, PLAY_CARD, 2)); assertFalse(e.act(pro, PLAY_CARD, -1));
        assertFalse(e.act(acc, END_SPEECH, 0));
        assertTrue(e.act(pro, PLAY_CARD, 1)); assertEquals(1, e.prosecutorPlayedSlot()); assertFalse(e.act(pro, PLAY_CARD, 0));
        assertTrue(e.act(pro, END_SPEECH, 0)); assertEquals(D, e.phase());
        assertFalse(e.act(pro, PLAY_CARD, 0)); assertFalse(e.act(pro, END_SPEECH, 0));
        assertTrue(e.act(acc, PLAY_CARD, 0)); assertEquals(0, e.accusedPlayedSlot()); assertTrue(e.act(acc, END_SPEECH, 0)); assertEquals(V, e.phase());
        assertFalse(e.act(acc, VOTE, 0)); assertFalse(e.act(pro, VOTE, 0));
    }
    @Test public void thirtySecondTimers() {
        Court404Engine e = game(4, 3);
        assertEquals(30000, e.phaseRemainingMs());
        e.tick(29999); assertEquals(P, e.phase()); e.tick(1); assertEquals(D, e.phase());
        e.tick(30000); assertEquals(V, e.phase()); assertEquals(20000, e.phaseRemainingMs());
        e.tick(20000); assertEquals(R, e.phase());
        e.tick(6000); assertEquals(1, e.round()); assertEquals(P, e.phase());
    }
    @Test public void witnessTestifiesOnceDuringSpeeches() {
        Court404Engine e = game(6, 4); int w = e.witnessSeat(); assertTrue(w >= 0);
        assertFalse(e.act(w, TESTIFY, 2)); assertTrue(e.act(w, TESTIFY, 1)); assertEquals(1, e.testimonySide()); assertFalse(e.act(w, TESTIFY, 0));
        assertFalse(e.act(e.accusedSeat(), TESTIFY, 0));
        e.tick(60000); assertEquals(V, e.phase()); assertFalse(e.act(w, VOTE, 0));   // witnesses do not vote
    }
    @Test public void verdictInnocentGivesAccusedPoint() {
        Court404Engine e = game(5, 5); int acc = e.accusedSeat(); toVote(e);
        everyoneVotes(e, Court404Engine.V_INNOCENT);
        assertEquals(Court404Engine.V_INNOCENT, e.lastVerdict()); assertEquals(1, e.points(acc)); assertEquals(0, e.points(e.prosecutorSeat()));
    }
    @Test public void verdictGuiltyGivesProsecutorPoint() {
        Court404Engine e = game(5, 5); int pro = e.prosecutorSeat(); toVote(e);
        everyoneVotes(e, Court404Engine.V_GUILTY);
        assertEquals(Court404Engine.V_GUILTY, e.lastVerdict()); assertEquals(1, e.points(pro)); assertEquals(0, e.points(e.accusedSeat()));
    }
    @Test public void notConvincedGivesNobodyAndTieIsNotConvinced() {
        Court404Engine e = game(6, 6); toVote(e); List<Integer> j = jurors(e); assertEquals(3, j.size());
        e.act(j.get(0), VOTE, 2); e.act(j.get(1), VOTE, 2); e.act(j.get(2), VOTE, 0);
        for (int s : j) e.act(s, BONUS, -1);
        assertEquals(2, e.lastVerdict());
        for (int s = 0; s < 6; s++) assertEquals(0, e.points(s));
        Court404Engine t = game(4, 6); toVote(t); List<Integer> tj = jurors(t); assertEquals(2, tj.size());
        t.act(tj.get(0), VOTE, 0); t.act(tj.get(1), VOTE, 1); for (int s : tj) t.act(s, BONUS, -1);
        assertEquals(2, t.lastVerdict()); for (int s = 0; s < 4; s++) assertEquals(0, t.points(s));
    }
    @Test public void timeoutWithoutVotesIsNotConvinced() {
        Court404Engine e = game(5, 7); toVote(e); e.tick(20000);
        assertEquals(R, e.phase()); assertEquals(2, e.lastVerdict());
    }
    @Test public void bonusRulesAndPoints() {
        // find a game whose twist includes the word on the accused
        Court404Engine e = null;
        for (long seed = 0; seed < 200; seed++) { Court404Engine c = game(6, seed); if (c.twist() == Court404Engine.TWIST_WORD) { e = c; break; } }
        assertNotNull(e);
        toVote(e); List<Integer> j = jurors(e); int acc = e.accusedSeat(), pro = e.prosecutorSeat();
        assertFalse(e.act(j.get(0), BONUS, pro));          // letter twist not active, prosecutor not eligible
        assertFalse(e.act(j.get(0), BONUS, j.get(1)));      // only speakers
        assertFalse(e.act(acc, BONUS, acc));                // only jurors
        assertTrue(e.act(j.get(0), BONUS, acc)); assertFalse(e.act(j.get(0), BONUS, -1)); assertTrue(e.hasBonusDecision(j.get(0)));
        e.act(j.get(1), BONUS, acc); e.act(j.get(2), BONUS, -1);
        for (int s : j) e.act(s, VOTE, 2);
        assertEquals(R, e.phase()); assertEquals(2, e.lastBonusToAccused()); assertEquals(2, e.points(acc)); assertEquals(0, e.lastBonusToProsecutor());
    }
    @Test public void noTwistMeansNoBonusAndJurorsFinishWithVoteOnly() {
        Court404Engine e = null;
        for (long seed = 0; seed < 200; seed++) { Court404Engine c = game(4, seed); if (c.twist() == Court404Engine.TWIST_NONE) { e = c; break; } }
        assertNotNull(e); toVote(e);
        for (int j : jurors(e)) assertFalse(e.act(j, BONUS, e.accusedSeat()));
        for (int j : jurors(e)) assertTrue(e.act(j, VOTE, 0));
        assertEquals(R, e.phase());
    }
    @Test public void continueAndNextRound() {
        Court404Engine e = game(4, 8); toVote(e); everyoneVotes(e, 1);
        assertEquals(R, e.phase()); assertFalse(e.act(0, VOTE, 0));
        for (int s = 0; s < 4; s++) { assertTrue(e.act(s, CONTINUE, 0)); assertFalse(e.act(s, CONTINUE, 0)); }
        assertEquals(1, e.round()); assertEquals(P, e.phase()); assertEquals(-1, e.accusedPlayedSlot()); assertFalse(e.hasVoted(0));
        assertEquals(1, e.verdictOfRound(0) ); assertEquals(-1, e.verdictOfRound(1));
    }
    @Test public void finalOutcomeWinnerAndDrawAndAllZero() {
        // all not convinced -> everybody draw
        Court404Engine e = game(3, 9); for (int r = 0; r < 3; r++) finishRound(e, 2);
        assertTrue(e.isOver()); for (int o : e.outcome()) assertEquals(2, o);
        // guilty every round -> each prosecutor +1 -> all tied 1 point -> draw
        Court404Engine g = game(4, 9); for (int r = 0; r < 4; r++) finishRound(g, 1);
        for (int s = 0; s < 4; s++) assertEquals(1, g.points(s)); for (int o : g.outcome()) assertEquals(2, o);
        // solo: human always innocent verdict -> accused round gives human 1; prosecutor round (innocent) gives AI accused 1 -> tie draw
        // one clear winner: innocent in round 0 only
        Court404Engine w = game(3, 10); finishRound(w, 0); finishRound(w, 2); finishRound(w, 2);
        int first = -1; for (int s = 0; s < 3; s++) if (w.points(s) == 1) first = s;
        int[] o = w.outcome(); for (int s = 0; s < 3; s++) assertEquals(s == first ? 1 : 0, o[s]);
    }
    @Test public void outcomeBeforeOverThrowsAndNoActionsAfterOver() {
        Court404Engine e = game(3, 1);
        try { e.outcome(); fail(); } catch (IllegalStateException ok) { }
        e.tick(10_000_000); assertTrue(e.isOver()); assertFalse(e.act(0, CONTINUE, 0)); e.tick(100); e.aiStep(0);
    }
    @Test public void invalidSeatAndCodes() {
        Court404Engine e = game(4, 2);
        assertFalse(e.act(-1, END_SPEECH, 0)); assertFalse(e.act(4, END_SPEECH, 0)); assertFalse(e.act(0, 77, 0));
    }
    @Test public void aiPlaythrough200SeedsAlwaysTerminatesWithValidOutcome() {
        int[] verdicts = new int[3]; Set<Integer> pers = new HashSet<>();
        for (int seed = 0; seed < 200; seed++) {
            int n = 3 + seed % 6; boolean s = seed % 5 == 0;
            Court404Engine e = s ? solo(n, seed) : game(n, seed);
            for (int k = 0; k < n; k++) pers.add(e.personality(k));
            playAi(e);
            int[] o = e.outcome(); assertEquals(n, o.length);
            int max = 0; for (int k = 0; k < n; k++) max = Math.max(max, e.points(k));
            int top = 0; for (int k = 0; k < n; k++) if (e.points(k) == max) top++;
            for (int k = 0; k < n; k++) { assertTrue(o[k] >= 0 && o[k] <= 2); assertEquals(e.points(k) == max ? (top == 1 ? 1 : 2) : 0, o[k]); }
            for (int r = 0; r < e.rounds(); r++) { int v = e.verdictOfRound(r); assertTrue(v >= 0 && v <= 2); verdicts[v]++; }
        }
        for (int v : verdicts) assertTrue("verdict mix " + Arrays.toString(verdicts), v > 20);
        assertEquals(3, pers.size());
        System.out.println("COURT404 AI sweep verdicts innocent/guilty/unconvinced = " + Arrays.toString(verdicts));
    }
    @Test public void noExceptionsFor3To8Players() { for (int n = 3; n <= 8; n++) for (int seed = 0; seed < 15; seed++) { playAi(game(n, 900 + seed)); playAi(solo(n, 900 + seed)); } }
    @Test public void sameSeedSameGame() { assertEquals(game(6, 5).save(), game(6, 5).save()); assertNotEquals(game(6, 5).save(), game(6, 6).save()); }
    @Test public void saveRestoreRoundTripAtRandomMidGamePoints() {
        Random r = new Random(11);
        for (int seed = 0; seed < 60; seed++) {
            int n = 3 + seed % 6; Court404Engine a = seed % 4 == 0 ? solo(n, seed) : game(n, seed);
            int stop = r.nextInt(120);
            for (int i = 0; i < stop && !a.isOver(); i++) { a.aiStep(i % n); if (i % 13 == 0) a.tick(r.nextInt(9000)); }
            String s = a.save(); Court404Engine b = new Court404Engine(); b.restore(s); assertEquals(s, b.save());
            for (int i = 0; i < 6000 && !(a.isOver() && b.isOver()); i++) { a.aiStep(i % n); b.aiStep(i % n); if (i % 40 == 39) { a.tick(2500); b.tick(2500); } }
            assertEquals(a.save(), b.save()); assertTrue(a.isOver() && b.isOver()); assertArrayEquals(a.outcome(), b.outcome());
        }
    }
    @Test public void saveRestoreAfterOver() { Court404Engine a = game(5, 31); playAi(a); Court404Engine b = new Court404Engine(); b.restore(a.save()); assertTrue(b.isOver()); assertArrayEquals(a.outcome(), b.outcome()); }
    @Test public void strongerCardsWinMoreOftenWithAiJury() {
        // accused plays the stronger excuse vs weak evidence -> innocent verdicts should clearly exceed guilty ones
        int inn = 0, gui = 0;
        for (long seed = 0; seed < 300; seed++) {
            Court404Engine e = game(5, seed);
            int bestA = e.rawAccWeight(0) >= e.rawAccWeight(1) ? 0 : 1; int bestP = e.rawProWeight(0) >= e.rawProWeight(1) ? 0 : 1;
            int worstP = 1 - bestP;
            if (e.rawAccWeight(bestA) - e.rawProWeight(worstP) < 3) continue;
            e.act(e.prosecutorSeat(), PLAY_CARD, worstP); e.act(e.prosecutorSeat(), END_SPEECH, 0);
            e.act(e.accusedSeat(), PLAY_CARD, bestA); e.act(e.accusedSeat(), END_SPEECH, 0);
            for (int k = 0; k < 40 && e.phase() == V; k++) for (int s = 0; s < 5; s++) e.aiStep(s);
            if (e.lastVerdict() == 0) inn++; else if (e.lastVerdict() == 1) gui++;
        }
        assertTrue("inn " + inn + " gui " + gui, inn > 3 * Math.max(1, gui));
    }
}
