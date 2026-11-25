package com.aftermove.game.party.bombtag;

/** Action codes for {@link BombTagEngine#act(int, int, int)}. */
public final class BombTagActions {
    private BombTagActions() {}
    /** Holder passes the bomb to seat {@code arg}. */
    public static final int PASS = 1;
    /** Holder passes to the next living seat in the current direction (arg ignored). */
    public static final int PASS_NEXT = 2;
    /** Holder reverses the pass direction (once per time holding the bomb, arg ignored). */
    public static final int REVERSE = 3;
}
