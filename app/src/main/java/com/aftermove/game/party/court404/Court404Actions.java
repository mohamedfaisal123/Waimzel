package com.aftermove.game.party.court404;

/** Action codes for {@link Court404Engine#act(int, int, int)}. */
public final class Court404Actions {
    private Court404Actions() {}
    /** Speaker (prosecutor in PROSECUTION, accused in DEFENSE): put one of my 2 secret cards on the table. arg = slot 0 or 1. Once per round. */
    public static final int PLAY_CARD = 1;
    /** Speaker: finish my speech early. arg ignored. */
    public static final int END_SPEECH = 2;
    /** Witness, during a speech phase: speak for a side. arg 0 = for the accused, 1 = for the prosecutor. Once per round. */
    public static final int TESTIFY = 3;
    /** Juror, VOTE phase: arg 0 = innocent, 1 = guilty, 2 = not convinced by either side. Once per round. */
    public static final int VOTE = 4;
    /** Juror, VOTE phase: give one bonus point to a speaker whose twist (forced word / banned letter) applies, or arg -1 for no bonus. Once per round. */
    public static final int BONUS = 5;
    /** RESULT phase: I am done reading the result. arg ignored. */
    public static final int CONTINUE = 6;
}
