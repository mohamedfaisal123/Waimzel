package com.aftermove.game.net;

import com.aftermove.game.Game;
import java.util.ArrayList;
import java.util.List;

/**
 * Host-authoritative AFTERMOVE session over any Transport. The host owns the rules and every seat that is a computer.
 * Guests send "move" lines for their own seat on their own turn; the host validates, applies, and broadcasts the
 * result; every side checks a state hash after each turn and the guest resyncs from the host on mismatch.
 * The state is always kept after the echo of the player to move (same as the local game), so move legality matches what the player saw.
 * Wire format (one line each): H|version  S|template,players,first,seatsCsv  M|seat,turn,d,n  A|turn,hash  R|stateCsv  X
 */
public final class MatchLink {
    public static final int VERSION = 1;
    public interface Events { void onState(Game.State s); void onRejected(String why); void onClosed(); }

    private final Transport t;
    private final boolean host;
    private final Events ev;
    private Game.State state;
    private int mySeat;
    public int resyncs;

    public MatchLink(Transport t, boolean host, int mySeat, Events ev) {
        this.t = t; this.host = host; this.mySeat = mySeat; this.ev = ev;
        t.setListener(new Transport.Listener() {
            @Override public void onLine(String l) { handle(l); }
            @Override public void onClosed() { MatchLink.this.ev.onClosed(); }
        });
        t.send("H|" + VERSION);
    }

    public Game.State state() { return state; }
    public void close() { t.close(); }
    /** The other phone's level, sent by it as "P|level" (-1 until it arrives or when the other app is older). */
    public volatile int oppLevel = -1;
    public void sendLevel(int level) { t.send("P|" + level); }

    /** Host: start the match and tell the guest. */
    public void start(int template, int players, int first) {
        state = Game.newGame(template, players, first);
        Game.startTurn(state);
        t.send("S|" + template + "," + players + "," + first);
        ev.onState(state);
    }

    /** This phone plays its seat. Guests ask the host; the host applies directly. */
    public void play(Game.Move m) {
        if (state == null || state.winner >= 0 || state.turn != mySeat) { ev.onRejected("not your turn"); return; }
        if (host) applyAndBroadcast(state.turn, m); else t.send("M|" + mySeat + "," + state.n + "," + (m == null ? -1 : m.d) + "," + (m == null ? 0 : m.n));
    }

    /** Host only: a computer seat moves. */
    public void playComputer(Game.Move m) { if (host && state != null && state.winner < 0) applyAndBroadcast(state.turn, m); }

    private void applyAndBroadcast(int seat, Game.Move m) {
        if (!legal(state, seat, m)) { ev.onRejected("illegal move"); return; }
        Game.endTurn(state, seat, m);
        if (state.winner < 0) Game.startTurn(state);
        t.send("M|" + seat + "," + (state.n - 1) + "," + (m == null ? -1 : m.d) + "," + (m == null ? 0 : m.n));
        t.send("A|" + state.n + "," + hash(state));
        ev.onState(state);
    }

    static boolean legal(Game.State s, int seat, Game.Move m) {
        if (s.turn != seat) return false;
        return Game.moves(s, seat).contains(m);
    }

    public static int hash(Game.State s) {
        return java.util.Arrays.hashCode(s.toArray());
    }

    private void handle(String line) {
        try {
            String[] p = line.split("\\|", 2);
            switch (p[0]) {
                case "H": if (Integer.parseInt(p[1]) != VERSION) { ev.onRejected("version"); t.close(); } break;
                case "S": {
                    if (host) return;
                    String[] a = p[1].split(",");
                    state = Game.newGame(Integer.parseInt(a[0]), Integer.parseInt(a[1]), Integer.parseInt(a[2]));
                    Game.startTurn(state);
                    ev.onState(state); break;
                }
                case "M": {
                    String[] a = p[1].split(",");
                    int seat = Integer.parseInt(a[0]), turn = Integer.parseInt(a[1]), d = Integer.parseInt(a[2]), n = Integer.parseInt(a[3]);
                    Game.Move m = d < 0 ? null : new Game.Move(d, n);
                    if (state == null) return;
                    if (host) {                           // guest request
                        if (seat != mySeat && turn == state.n) applyAndBroadcast(seat, m); else ev.onRejected("stale or foreign move");
                    } else {                               // host broadcast
                        if (turn != state.n || !legal(state, seat, m)) { t.send("Q"); return; }
                        Game.endTurn(state, seat, m); if (state.winner < 0) Game.startTurn(state); ev.onState(state);
                    }
                    break;
                }
                case "A": {
                    if (host || state == null) return;
                    String[] a = p[1].split(",");
                    if (Integer.parseInt(a[0]) != state.n || Integer.parseInt(a[1]) != hash(state)) t.send("Q");
                    break;
                }
                case "Q": if (host && state != null) t.send("R|" + join(state.toArray())); break;
                case "R": {
                    if (host) return;
                    String[] a = p[1].split(",");
                    int[] arr = new int[a.length];
                    for (int i = 0; i < a.length; i++) arr[i] = Integer.parseInt(a[i]);
                    Game.State s = Game.State.fromArray(arr);
                    if (s != null) { state = s; resyncs++; ev.onState(state); }
                    break;
                }
                case "P": { int lv = Integer.parseInt(p[1].trim()); oppLevel = lv >= 1 && lv <= 99 ? lv : -1; break; }
                default: break;
            }
        } catch (RuntimeException e) { ev.onRejected("bad line"); }
    }

    private static String join(int[] a) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < a.length; i++) sb.append(i == 0 ? "" : ",").append(a[i]);
        return sb.toString();
    }
}
