package com.aftermove.game.party.trace;

/** Action codes for {@link TraceEngine#act(int, int, int)}. */
public final class TraceActions {
    private TraceActions() {}
    /** arg = direction 0 up, 1 right, 2 down, 3 left. One cell per call; blocked by the seat's move cooldown. */
    public static final int MOVE = 1;
    /** arg 1 = run (loud: leaves footprints, fast), 0 = walk (quiet, slow). Runners only. Free action. */
    public static final int SET_RUN = 2;
    /** Runner standing on a locker cell hides in it. */
    public static final int HIDE = 3;
    /** Runner leaves the locker. */
    public static final int UNHIDE = 4;
    /** Runner uses a fake-footprint device (2 charges). */
    public static final int DECOY = 5;
    /** Hunter flashlight, arg 1 on / 0 off. Drains the battery while on. */
    public static final int FLASHLIGHT = 6;
    /** Hunter opens the locker it stands on; catches a hidden runner inside. */
    public static final int SEARCH = 7;
}
