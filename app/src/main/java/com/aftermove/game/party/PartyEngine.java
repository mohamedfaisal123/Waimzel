package com.aftermove.game.party;

/** Contract every new-game engine implements. Pure Java 8, no android.* imports, no static mutable state,
 *  fully deterministic for a given seed (all randomness from the java.util.Random passed in). Time is
 *  advanced only through tick(dtMs); never read the system clock. */
public interface PartyEngine {
    /** @param players 2..N seats; seat 0 is the human, other seats are computer unless human[i] true.
     *  @param seed all randomness derives from this. */
    void start(int players, boolean[] human, long seed);
    /** Advance simulated time. */
    void tick(int dtMs);
    /** Seat acts. action codes are defined per game in the game's Actions class (document them). */
    boolean act(int seat, int action, int arg);
    /** Computer move for a computer seat, called by UI at its own pace; must be legal. */
    void aiStep(int seat);
    boolean isOver();
    /** Per seat: 1 = win, 0 = loss, 2 = draw; only valid when isOver(). */
    int[] outcome();
    /** Plain text snapshot for save/resume. restore(save()) must give an identical state. */
    String save();
    void restore(String s);
}
