package com.aftermove.game.net;

import com.aftermove.game.Game;
import java.util.Random;

/**
 * AFTERMOVE over a room, 2 to 4 players. Seats 0..humans-1 are phones (host = 0), the rest are host-run computers.
 * Host-authoritative: guests send "d,n" (or "-1,0" for pass); the host checks it and broadcasts "d,n,turn,hash"; every phone applies it and compares the hash.
 * Mismatch sets {@link #desync} (no resync yet). A phone leaving mid-game is not handled.
 */
public final class MatchRoomSession {
    public interface Listener { void onState(Game.State s); void onRejected(String why); default void onHostLeft() { } }

    private final Listener ev; private final boolean host; private final RoomHub hub; private final RoomClient client;
    public final int humans, players, mySeat; private final int[] cpuLevels; private final Random rng;
    private Game.State state;
    public boolean desync; public int resyncs;
    private final java.util.ArrayList<String> log = new java.util.ArrayList<>();
    private int template, firstSeat;
    private void requestResync() { if (!host) client.action("Q"); }
    private final boolean[] gone = new boolean[4];
    private int levelOf(int seat) { return seat < humans ? 2 : cpuLevels[seat - humans]; }
    private boolean isComputer(int seat) { return seat >= humans || gone[seat]; }
    public void seatLeft(int seat) { if (!host || seat <= 0 || seat >= humans || gone[seat]) return; gone[seat] = true; ev.onState(state); }

    private MatchRoomSession(RoomHub hub, RoomClient client, int humans, int players, int mySeat, int[] cpu, long seed, Listener ev) {
        this.hub = hub; this.client = client; this.host = hub != null; this.humans = humans; this.players = players;
        this.mySeat = mySeat; this.cpuLevels = cpu; this.rng = new Random(seed); this.ev = ev;
    }

    public static MatchRoomSession host(RoomHub hub, int humans, int[] cpuLevels, int template, long seed, Listener ev) {
        int players = humans + cpuLevels.length;
        if (players < 2 || players > 4) throw new IllegalArgumentException("2 to 4 players");
        MatchRoomSession s = new MatchRoomSession(hub, null, humans, players, 0, cpuLevels, seed, ev);
        int first = s.rng.nextInt(players); s.template = template; s.firstSeat = first;
        s.state = Game.newGame(template, players, first); Game.startTurn(s.state);
        hub.setActionListener(s::onGuestAction); hub.setLeaveListener(s::seatLeft);
        hub.start("aftermove", template + "," + players + "," + humans + "," + first);
        ev.onState(s.state);
        return s;
    }

    public static MatchRoomSession guest(RoomClient client, String param, Listener ev) {
        String[] a = param.split(",");
        int template = Integer.parseInt(a[0]), players = Integer.parseInt(a[1]), humans = Integer.parseInt(a[2]), first = Integer.parseInt(a[3]);
        MatchRoomSession s = new MatchRoomSession(null, client, humans, players, client.seat, new int[0], 0, ev);
        s.template = template; s.firstSeat = first;
        s.state = Game.newGame(template, players, first); Game.startTurn(s.state);
        client.setActionListener(s::onBroadcast); client.setClosedListener(() -> { if (s.state.winner < 0) ev.onHostLeft(); });
        ev.onState(s.state);
        return s;
    }

    public Game.State state() { return state; }

    public void local(Game.Move m) {
        if (state.winner >= 0 || state.turn != mySeat) { ev.onRejected("not your turn"); return; }
        if (host) applyAndBroadcast(mySeat, m); else client.action(enc(m));
    }

    public boolean computersTurn() { return host && state.winner < 0 && isComputer(state.turn); }

    public boolean hostTick() {
        if (!computersTurn()) return false;
        int p = state.turn;
        applyAndBroadcast(p, Game.choose(state.copy(), levelOf(p), rng));
        return true;
    }

    private static String enc(Game.Move m) { return m == null ? "-1,0" : m.d + "," + m.n; }

    private void onGuestAction(int seat, String payload) {
        if (payload.equals("Q")) { hub.broadcastAction(0, "R:" + String.join(";", log)); return; }
        try {
            String[] a = payload.split(",");
            int d = Integer.parseInt(a[0]);
            Game.Move m = d < 0 ? null : new Game.Move(d, Integer.parseInt(a[1]));
            if (seat >= humans || gone[seat] || state.winner >= 0 || state.turn != seat) { ev.onRejected("foreign move"); return; }
            applyAndBroadcast(seat, m);
        } catch (RuntimeException e) { ev.onRejected("bad action"); }
    }

    private void applyAndBroadcast(int seat, Game.Move m) {
        if (!MatchLink.legal(state, seat, m)) { ev.onRejected("illegal move"); return; }
        Game.endTurn(state, seat, m);
        if (state.winner < 0) Game.startTurn(state);
        log.add(enc(m));
        hub.broadcastAction(seat, enc(m) + "," + MatchLink.hash(state));
        ev.onState(state);
    }

    private void onBroadcast(int seat, String payload) {
        if (payload.startsWith("R:")) {
            try {
                Game.State s = Game.newGame(template, players, firstSeat); Game.startTurn(s);
                String body = payload.substring(2);
                if (!body.isEmpty()) for (String x : body.split(";")) {
                    String[] a = x.split(",");
                    int d = Integer.parseInt(a[0]);
                    Game.endTurn(s, s.turn, d < 0 ? null : new Game.Move(d, Integer.parseInt(a[1])));
                    if (s.winner < 0) Game.startTurn(s);
                }
                state = s; desync = false; resyncs++; ev.onState(state);
            } catch (RuntimeException e) { ev.onRejected("bad resync"); }
            return;
        }
        try {
            String[] a = payload.split(",");
            int d = Integer.parseInt(a[0]), h = Integer.parseInt(a[2]);
            Game.Move m = d < 0 ? null : new Game.Move(d, Integer.parseInt(a[1]));
            if (state.turn != seat || !MatchLink.legal(state, seat, m)) { desync = true; ev.onRejected("out of sync"); requestResync(); return; }
            Game.endTurn(state, seat, m);
            if (state.winner < 0) Game.startTurn(state);
            if (MatchLink.hash(state) != h) { desync = true; ev.onRejected("out of sync"); requestResync(); }
            ev.onState(state);
        } catch (RuntimeException e) { ev.onRejected("bad broadcast"); }
    }
}
