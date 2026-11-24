package com.aftermove.game;

import static org.junit.Assert.*;

import com.aftermove.game.net.*;
import java.util.List;
import java.util.Random;
import org.junit.Test;

public class MatchRoomTest {
    static final class L implements MatchRoomSession.Listener {
        String last = "";
        public void onState(Game.State s) { }
        public void onRejected(String why) { last = why; }
    }

    private void play(int guests, int cpus, long seed) {
        InkRoomTest.Sink sink = new InkRoomTest.Sink();
        RoomHub hub = new RoomHub("H", 4, sink, System::currentTimeMillis);
        FakeTransport[][] pr = new FakeTransport[guests][];
        RoomClient[] cl = new RoomClient[guests];
        for (int i = 0; i < guests; i++) { pr[i] = FakeTransport.pair(); hub.addLink(pr[i][0]); cl[i] = new RoomClient(pr[i][1], "G" + i, sink); }
        InkRoomTest.pump(pr);
        int humans = 1 + guests;
        int[] lv = new int[cpus]; for (int i = 0; i < cpus; i++) lv[i] = 1 + i % 3;
        MatchRoomSession host = MatchRoomSession.host(hub, humans, lv, 0, seed, new L());
        InkRoomTest.pump(pr);
        MatchRoomSession[] gs = new MatchRoomSession[guests];
        for (int i = 0; i < guests; i++) gs[i] = MatchRoomSession.guest(cl[i], "0," + host.players + "," + humans + "," + host.state().turn, new L());
        Random r = new Random(seed);
        for (int t = 0; t < 600 && host.state().winner < 0; t++) {
            int p = host.state().turn;
            if (host.computersTurn()) host.hostTick();
            else {
                List<Game.Move> ms = Game.moves(host.state(), p);
                Game.Move m = ms.isEmpty() ? null : ms.get(r.nextInt(ms.size()));
                if (p == 0) host.local(m); else gs[p - 1].local(m);
            }
            InkRoomTest.pump(pr);
            for (int i = 0; i < guests; i++) {
                assertEquals(host.state().n, gs[i].state().n);
                assertEquals(host.state().winner, gs[i].state().winner);
                assertFalse("desync", gs[i].desync);
            }
        }
        assertTrue(host.state().winner >= 0);
    }

    @Test public void twoPhones() { play(1, 0, 1); }
    @Test public void threePhones() { play(2, 0, 2); }
    @Test public void fourPhones() { play(3, 0, 3); }
    @Test public void onePhonePlusTwoComputers() { play(1, 2, 4); }
    @Test public void hostAloneWithThreeComputers() { play(0, 3, 5); }

    @Test public void guestLeavingMidGameIsTakenOverByAComputerAndGameFinishes() {
        InkRoomTest.Sink sink = new InkRoomTest.Sink();
        RoomHub hub = new RoomHub("H", 4, sink, System::currentTimeMillis);
        FakeTransport[][] pr = new FakeTransport[2][]; RoomClient[] cl = new RoomClient[2];
        for (int i = 0; i < 2; i++) { pr[i] = FakeTransport.pair(); hub.addLink(pr[i][0]); cl[i] = new RoomClient(pr[i][1], "G" + i, sink); }
        InkRoomTest.pump(pr);
        MatchRoomSession host = MatchRoomSession.host(hub, 3, new int[0], 0, 12, new L());
        InkRoomTest.pump(pr);
        MatchRoomSession g2 = MatchRoomSession.guest(cl[1], "0,3,3," + host.state().turn, new L());
        Random r = new Random(12);
        boolean left = false;
        for (int t = 0; t < 600 && host.state().winner < 0; t++) {
            if (t == 6 && !left) { pr[0][1].close(); InkRoomTest.pump(pr); left = true; }
            int p = host.state().turn;
            if (host.computersTurn()) host.hostTick();
            else {
                assertFalse(left && p == 1);
                List<Game.Move> ms = Game.moves(host.state(), p);
                Game.Move m = ms.isEmpty() ? null : ms.get(r.nextInt(ms.size()));
                if (p == 0) host.local(m); else g2.local(m);
            }
            InkRoomTest.pump(pr);
            assertEquals(host.state().n, g2.state().n);
            assertFalse(g2.desync);
        }
        assertTrue(left); assertTrue(host.state().winner >= 0);
    }

    @Test public void corruptedGuestStateIsRepairedByResync() {
        InkRoomTest.Sink sink = new InkRoomTest.Sink();
        RoomHub hub = new RoomHub("H", 4, sink, System::currentTimeMillis);
        FakeTransport[] pr = FakeTransport.pair(); hub.addLink(pr[0]); RoomClient c = new RoomClient(pr[1], "G", sink);
        FakeTransport[][] all = {pr};
        InkRoomTest.pump(all);
        MatchRoomSession host = MatchRoomSession.host(hub, 2, new int[0], 0, 22, new L());
        InkRoomTest.pump(all);
        MatchRoomSession g = MatchRoomSession.guest(c, "0,2,2," + host.state().turn, new L());
        Random r = new Random(22);
        for (int t = 0; t < 600 && host.state().winner < 0; t++) {
            if (t == 5) g.state().score[0] += 4;
            int p = host.state().turn;
            List<Game.Move> ms = Game.moves(host.state(), p);
            Game.Move m = ms.isEmpty() ? null : ms.get(r.nextInt(ms.size()));
            if (p == 0) host.local(m); else g.local(m);
            InkRoomTest.pump(all);
        }
        assertTrue(g.resyncs >= 1);
        assertFalse(g.desync);
        assertEquals(MatchLink.hash(host.state()), MatchLink.hash(g.state()));
    }
}
