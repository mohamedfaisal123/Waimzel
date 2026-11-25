package com.aftermove.game.party.casezero;

/** Action codes for {@link CaseZeroEngine#act(int, int, int)}. */
public final class CaseZeroActions {
    private CaseZeroActions() {}
    /** INVESTIGATION: show my clue to everybody (counts as done). arg ignored. */
    public static final int REVEAL = 1;
    /** INVESTIGATION / CONFRONTATION: I am done (keep my clue to myself if not revealed). arg ignored. */
    public static final int READY = 2;
    /** CONFRONTATION: ask seat {@code arg} to show its clue. Target must be another seat, not revealed, with no pending question. */
    public static final int ASK = 3;
    /** CONFRONTATION: answer a question put to me. arg 0 = show my clue, 1 = stay silent. */
    public static final int ANSWER = 4;
    /** ASSEMBLY: submit my proposed order. arg = permutation index 0..119, see {@link CaseZeroEngine#permutation(int)} (perm[pos] = event label). Once only. */
    public static final int SUBMIT_ORDER = 5;
    /** ACCUSATION: secret vote for seat {@code arg} (not myself). Once only. */
    public static final int VOTE = 6;
}
