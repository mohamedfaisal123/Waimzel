package com.aftermove.game.net;

import com.aftermove.game.InkGame;
import java.util.List;
import java.util.Random;

/**
 * INK WAR over a room, 2 to 4 players. Seats 0..humans-1 are the phones in room-seat order (host = 0), the rest are computers run by the host.
 * Host-authoritative: guests send an action, the host checks it against the rules and broadcasts "action:hash" to everyone; every phone applies
 * the same action and compares the hash. A hash mismatch sets {@link #desync} (no automatic resync yet). A phone that leaves mid-game is not handled yet.
 */
public final class InkRoomSession {
    public interface Listener { void onState(InkGame.State s, List<InkGame.Step> steps); void onRejected(String why); default void onHostLeft() { } }

    private final Listener ev; private final boolean host; private final RoomHub hub; private final RoomClient client;
    public final int humans, players, mySeat; private final int[] cpuLevels; private final Random rng;
    private InkGame.State state;
    public boolean desync; public int resyncs;
    private final java.util.ArrayList<Integer> log = new java.util.ArrayList<>();
    private int firstSeat, template;
    private void requestResync() { if (!host) client.action("Q"); }
    private final boolean[] gone = new boolean[4];   // phone seats that left: the host plays them as a computer (level 2)
    private int levelOf(int seat) { return seat < humans ? 2 : cpuLevels[seat - humans]; }
    private boolean isComputer(int seat) { return seat >= humans || gone[seat]; }
    /** Host: a phone left. Its seat continues as a level-2 computer. */
    public void seatLeft(int seat) { if (!host || seat <= 0 || seat >= humans || gone[seat]) return; gone[seat] = true; ev.onState(state, null); }

    private InkRoomSession(RoomHub hub, RoomClient client, int humans, int players, int mySeat, int[] cpuLevels, long seed, Listener ev) {
        this.hub = hub; this.client = client; this.host = hub != null; this.humans = humans; this.players = players;
        this.mySeat = mySeat; this.cpuLevels = cpuLevels; this.rng = new Random(seed); this.ev = ev;
    }

    /** Host: starts the match. cpuLevels has one entry (1 to 3) per computer seat. */
    /** Board tag sent with the start line, so a phone with a different board size (older build) is told instead of silently drifting out of sync. */
    public static final String BOARD = InkGame.COLS + "x" + InkGame.ROWS;

    public static InkRoomSession host(RoomHub hub, int humans, int[] cpuLevels, long seed, Listener ev) { return host(hub, humans, cpuLevels, seed, 0, ev); }

    public static InkRoomSession host(RoomHub hub, int humans, int[] cpuLevels, long seed, int template, Listener ev) {
        int players = humans + cpuLevels.length;
        if (players < 2 || players > 4) throw new IllegalArgumentException("2 to 4 players");
        InkRoomSession s = new InkRoomSession(hub, null, humans, players, 0, cpuLevels, seed, ev);
        s.template = template; s.state = InkGame.newGame(players, template); s.state.first = s.rng.nextInt(players); s.firstSeat = s.state.first;
        hub.setActionListener(s::onGuestAction); hub.setLeaveListener(s::seatLeft);
        hub.start("ink", players + "," + humans + "," + s.state.first + "," + template + "," + BOARD);
        ev.onState(s.state, null);
        return s;
    }

    /** Guest: joins from the host's start line "players,humans,first". */
    public static InkRoomSession guest(RoomClient client, String param, Listener ev) {
        String[] a = param.split(",");
        int players = Integer.parseInt(a[0]), humans = Integer.parseInt(a[1]), first = Integer.parseInt(a[2]);
        InkRoomSession s = new InkRoomSession(null, client, humans, players, client.seat, new int[0], 0, ev);
        s.template = a.length > 3 ? Integer.parseInt(a[3]) : 0;
        s.state = InkGame.newGame(players, s.template); s.state.first = first; s.firstSeat = first;
        client.setActionListener(s::onBroadcast); client.setClosedListener(() -> { if (s.state.winner < 0) ev.onHostLeft(); });
        ev.onState(s.state, null);
        if (a.length < 5 || !BOARD.equals(a[4])) ev.onRejected("the host uses a different board size, update the app");
        return s;
    }

    public InkGame.State state() { return state; }

    /** This phone plays an action (wall index, 1000+tile, or -1 pass when nothing else is legal). */
    public void local(int action) {
        if (state.winner >= 0 || state.placer() != mySeat) { ev.onRejected("not your turn"); return; }
        if (host) applyAndBroadcast(mySeat, action); else client.action(Integer.toString(action));
    }

    /** Host: lets the computer seat whose turn it is play. Returns false when it is not a computer's turn. */
    public boolean hostTick() {
        if (!computersTurn()) return false;
        int p = state.placer();
        int a = InkGame.choose(state.copy(), levelOf(p), rng);
        applyAndBroadcast(p, a);
        return true;
    }

    public boolean computersTurn() { return host && state.winner < 0 && isComputer(state.placer()); }

    private void onGuestAction(int seat, String payload) {
        if (payload.equals("Q")) { StringBuilder sb = new StringBuilder("R:"); for (int i = 0; i < log.size(); i++) sb.append(i == 0 ? "" : ",").append(log.get(i)); hub.broadcastAction(0, sb.toString()); return; }
        try {
            int a = Integer.parseInt(payload);
            if (seat >= humans || gone[seat] || state.winner >= 0 || state.placer() != seat || !InkGame.legal(state, a)) { ev.onRejected("illegal action from seat " + seat); return; }
            applyAndBroadcast(seat, a);
        } catch (NumberFormatException e) { ev.onRejected("bad action"); }
    }

    private void applyAndBroadcast(int seat, int a) {
        if (!InkGame.legal(state, a)) { ev.onRejected("illegal action"); return; }
        List<InkGame.Step> steps = InkGame.place(state, a);
        log.add(a);
        hub.broadcastAction(seat, a + ":" + hash(state));
        ev.onState(state, steps);
    }

    private void onBroadcast(int seat, String payload) {
        if (payload.startsWith("R:")) {
            try {
                InkGame.State s = InkGame.newGame(players, template); s.first = firstSeat;
                String body = payload.substring(2);
                if (!body.isEmpty()) for (String x : body.split(",")) InkGame.place(s, Integer.parseInt(x));
                state = s; desync = false; resyncs++; ev.onState(state, null);
            } catch (RuntimeException e) { ev.onRejected("bad resync"); }
            return;
        }
        try {
            String[] p = payload.split(":");
            int a = Integer.parseInt(p[0]), h = Integer.parseInt(p[1]);
            if (state.placer() != seat) { desync = true; ev.onRejected("out of turn broadcast"); requestResync(); return; }
            List<InkGame.Step> steps = InkGame.place(state, a);
            if (hash(state) != h) { desync = true; ev.onRejected("out of sync"); requestResync(); }
            ev.onState(state, steps);
        } catch (RuntimeException e) { ev.onRejected("bad broadcast"); }
    }

    public static int hash(InkGame.State s) {
        int h = s.placed * 31 + s.winner;
        for (int[] r : s.h) h = h * 31 + java.util.Arrays.hashCode(r);
        for (int[] r : s.v) h = h * 31 + java.util.Arrays.hashCode(r);
        for (int i = 0; i < s.players; i++) h = h * 31 + s.pos[i][0] * 7 + s.pos[i][1] + s.walls[i] * 101;
        return h;
    }
}
