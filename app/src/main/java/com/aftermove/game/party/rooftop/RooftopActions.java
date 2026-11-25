package com.aftermove.game.party.rooftop;

/** Action codes for {@link RooftopEngine#act(int, int, int)}. */
public final class RooftopActions {
    private RooftopActions() {}
    /** arg 0 = stop, 1..8 = N, NE, E, SE, S, SW, W, NW. Sets a persistent movement intent and the facing direction. */
    public static final int MOVE = 1;
    /** arg 1..8 = turn to face without moving (aim for weapons). */
    public static final int FACE = 2;
    /** Use the held weapon toward the facing direction. arg ignored. */
    public static final int USE = 3;

    public static final int W_NONE = 0, W_SLIPPER = 1, W_FAN = 2, W_WATER_BOMB = 3, W_PILLOW = 4, W_MOP = 5, W_BALLOON = 6;
}
