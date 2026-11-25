package com.aftermove.game.party.blinddriver;

/** Action codes for {@link BlindDriverEngine#act(int, int, int)}. Directions: 0 up, 1 right, 2 down, 3 left. */
public final class BlindDriverActions {
    private BlindDriverActions() {}
    /** Driver only: steer to take direction {@code arg} at the next junction. Flipped while controls are reversed. */
    public static final int TURN = 1;
    /** Driver only: speed level {@code arg} 0 slow, 1 normal, 2 fast (fast crash drops the package). */
    public static final int SPEED = 2;
    /** Driver only: stop at the next junction (clears a pending turn). */
    public static final int STOP = 3;
    /** Navigator seats only: show a direction hint {@code arg} 0..3, or -1 to clear it. */
    public static final int HINT = 4;
}
