package com.aftermove.game.net;

import com.aftermove.game.InkGame;
import java.util.List;

/**
 * Host-authoritative INK WAR session over a Transport (2 players: host seat 0, guest seat 1).
 * Lines: H|v  S|first  W|turnIndex,seat,action (wall index, 1000+tile move, -1 pass)  A|turnIndex,hash. No state resync yet: a hash mismatch closes the link.
 */
public final class InkLink {
    public interface Events { void onState(InkGame.State s, List<InkGame.Step> steps); void onRejected(String why); void onClosed(); }
    private final Transport t; private final boolean host; private final int mySeat; private final Events ev;
    private InkGame.State state; private int turnIndex;

    public InkLink(Transport t, boolean host, Events ev) {
        this.t = t; this.host = host; this.mySeat = host ? 0 : 1; this.ev = ev;
        t.setListener(new Transport.Listener() {
            public void onLine(String l) { handle(l); }
            public void onClosed() { InkLink.this.ev.onClosed(); }
        });
        t.send("H|1");
    }
    public InkGame.State state() { return state; }
    public void close() { t.close(); }
    /** The other phone's level, sent by it as "P|level" (-1 until it arrives or when the other app is older). */
    public volatile int oppLevel = -1;
    public void sendLevel(int level) { t.send("P|" + level); }

    public void start(int first) {
        state = InkGame.newGame(2); state.first = first; turnIndex = 0;
        t.send("S|" + first);
        ev.onState(state, null);
    }

    /** This phone draws (idx) or skips (-1) on its turn. */
    public void place(int idx) {
        if (state == null || state.winner >= 0 || state.placer() != mySeat) { ev.onRejected("not your turn"); return; }
        if (host) applyAndSend(mySeat, idx); else t.send("W|" + turnIndex + "," + mySeat + "," + idx);
    }
    /** Host only: nothing else to do for computers in this 2-phone mode. */

    private void applyAndSend(int seat, int idx) {
        if (state.placer() != seat || !InkGame.legal(state, idx)) { ev.onRejected("illegal action"); return; }
        List<InkGame.Step> steps = InkGame.place(state, idx);
        t.send("W|" + turnIndex + "," + seat + "," + idx);
        t.send("A|" + turnIndex + "," + hash(state));
        turnIndex++;
        ev.onState(state, steps);
    }

    static int hash(InkGame.State s) {
        int h = s.placed * 31 + s.winner;
        for (int[] r : s.h) h = h * 31 + java.util.Arrays.hashCode(r);
        for (int[] r : s.v) h = h * 31 + java.util.Arrays.hashCode(r);
        for (int i = 0; i < s.players; i++) h = h * 31 + s.pos[i][0] * 7 + s.pos[i][1] + s.walls[i] * 101;
        return h;
    }

    private void handle(String line) {
        try {
            String[] p = line.split("\\|", 2);
            switch (p[0]) {
                case "S": if (!host) { state = InkGame.newGame(2); state.first = Integer.parseInt(p[1]); turnIndex = 0; ev.onState(state, null); } break;
                case "W": {
                    String[] a = p[1].split(",");
                    int ti = Integer.parseInt(a[0]), seat = Integer.parseInt(a[1]), idx = Integer.parseInt(a[2]);
                    if (state == null || ti != turnIndex) { ev.onRejected("stale"); return; }
                    if (host) { if (seat == 1) applyAndSend(1, idx); else ev.onRejected("forged seat"); }
                    else {
                        if (state.placer() != seat || !InkGame.legal(state, idx)) { ev.onRejected("illegal"); t.close(); return; }
                        List<InkGame.Step> steps = InkGame.place(state, idx); turnIndex++; ev.onState(state, steps);
                    }
                    break;
                }
                case "A": {
                    if (host || state == null) return;
                    String[] a = p[1].split(",");
                    if (Integer.parseInt(a[0]) == turnIndex - 1 && Integer.parseInt(a[1]) != hash(state)) { ev.onRejected("out of sync"); t.close(); }
                    break;
                }
                case "P": { int lv = Integer.parseInt(p[1].trim()); oppLevel = lv >= 1 && lv <= 99 ? lv : -1; break; }
                default: break;
            }
        } catch (RuntimeException e) { ev.onRejected("bad line"); }
    }
}
