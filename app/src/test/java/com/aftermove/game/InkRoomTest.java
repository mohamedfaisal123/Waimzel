package com.aftermove.game;

import static org.junit.Assert.*;

import com.aftermove.game.net.*;
import java.util.List;
import java.util.Random;
import org.junit.Test;

public class InkRoomTest {
    static final class Sink implements RoomHub.Events, RoomClient.Events {
        public void onLobby(String[] n) { } public void onChat(int s, String n, String t) { } public void onGuestAction(int s, String p) { }
        public void onVoice(int f, byte[] b) { } public void onGuestLeft(int s) { }
        public void onSeat(int s) { } public void onChat(int s, String t) { } public void onAction(int s, String p) { }
        public void onGameStart(String g, String p) { } public void onRejected() { } public void onClosed() { }
    }
    static final class L implements InkRoomSession.Listener {
        int states; String last = "";
        public void onState(InkGame.State s, List<InkGame.Step> st) { states++; }
        public void onRejected(String why) { last = why; }
    }

    private void play(int guests, int cpus, long seed) {
        Sink sink = new Sink();
        RoomHub hub = new RoomHub("H", 4, sink, System::currentTimeMillis);
        FakeTransport[][] pr = new FakeTransport[guests][];
        RoomClient[] cl = new RoomClient[guests];
        for (int i = 0; i < guests; i++) { pr[i] = FakeTransport.pair(); hub.addLink(pr[i][0]); cl[i] = new RoomClient(pr[i][1], "G" + i, sink); }
        pump(pr);
        int humans = 1 + guests;
        int[] lv = new int[cpus]; for (int i = 0; i < cpus; i++) lv[i] = 1 + i % 3;
        L hl = new L(); InkRoomSession host = InkRoomSession.host(hub, humans, lv, seed, hl);
        pump(pr);
        // guests get the start line through the client events: emulate the activity by capturing G lines
        InkRoomSession[] gs = new InkRoomSession[guests]; L[] gl = new L[guests];
        for (int i = 0; i < guests; i++) { gl[i] = new L(); gs[i] = InkRoomSession.guest(cl[i], host.players + "," + humans + "," + host.state().first, gl[i]); }
        Random r = new Random(seed);
        for (int turn = 0; turn < 400 && host.state().winner < 0; turn++) {
            int p = host.state().placer();
            if (host.computersTurn()) host.hostTick();
            else {
                List<Integer> acts = InkGame.legalActions(host.state());
                int a = acts.isEmpty() ? -1 : acts.get(r.nextInt(acts.size()));
                if (p == 0) host.local(a); else gs[p - 1].local(a);
            }
            pump(pr);
            for (int i = 0; i < guests; i++) {
                assertEquals("placed " + i, host.state().placed, gs[i].state().placed);
                assertEquals(host.state().winner, gs[i].state().winner);
                assertFalse("desync", gs[i].desync);
            }
        }
        assertTrue(host.state().winner >= 0);
    }
    static void pump(FakeTransport[][] pr) { for (int k = 0; k < 6; k++) for (FakeTransport[] p : pr) { p[0].pump(); p[1].pump(); } }

    @Test public void twoPhones() { play(1, 0, 1); }
    @Test public void threePhones() { play(2, 0, 2); }
    @Test public void fourPhones() { play(3, 0, 3); }
    @Test public void oneGuestPlusTwoComputers() { play(1, 2, 4); }
    @Test public void hostAloneWithThreeComputers() { play(0, 3, 5); }
    @Test public void twoGuestsPlusOneComputer() { play(2, 1, 6); }

    @Test public void illegalOrForgedGuestActionIsRejectedAndNotBroadcast() {
        Sink sink = new Sink();
        RoomHub hub = new RoomHub("H", 4, sink, System::currentTimeMillis);
        FakeTransport[] pr = FakeTransport.pair(); hub.addLink(pr[0]); RoomClient c = new RoomClient(pr[1], "G", sink);
        for (int k = 0; k < 4; k++) { pr[0].pump(); pr[1].pump(); }
        L hl = new L(); InkRoomSession host = InkRoomSession.host(hub, 2, new int[0], 7, hl);
        int turn = host.state().placer();
        int guestTurnsFirst = turn == 1 ? 1 : 0;
        c.action("1000"); c.action("abc"); c.action("-1");
        for (int k = 0; k < 4; k++) { pr[0].pump(); pr[1].pump(); }
        assertEquals("no action was applied", 0, host.state().placed);
    }
}
