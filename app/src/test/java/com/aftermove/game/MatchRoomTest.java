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
}
