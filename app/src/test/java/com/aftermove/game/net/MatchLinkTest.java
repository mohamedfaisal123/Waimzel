package com.aftermove.game.net;

import static org.junit.Assert.*;

import com.aftermove.game.Game;
import java.util.List;
import java.util.Random;
import org.junit.Test;

public class MatchLinkTest {
    static final class Rec implements MatchLink.Events {
        int states, rejected, closed; String lastWhy;
        public void onState(Game.State s) { states++; }
        public void onRejected(String w) { rejected++; lastWhy = w; }
        public void onClosed() { closed++; }
    }

    static void pump(FakeTransport a, FakeTransport b) { for (int i = 0; i < 50 && (a.pump() + b.pump()) > 0; i++) { } }

    @Test public void twoPhonesPlayAFullMatchAndStayInSync() {
        FakeTransport[] p = FakeTransport.pair();
        Rec rh = new Rec(), rg = new Rec();
        MatchLink host = new MatchLink(p[0], true, 0, rh), guest = new MatchLink(p[1], false, 1, rg);
        pump(p[0], p[1]);
        host.start(2, 2, 0);
        pump(p[0], p[1]);
        Random r = new Random(4);
        int guard = 0;
        while (host.state().winner < 0 && guard++ < 500) {
            Game.State s = host.state();
            List<Game.Move> ms = Game.moves(s, s.turn);
            Game.Move m = ms.get(r.nextInt(ms.size()));
            (s.turn == 0 ? host : guest).play(m);
            pump(p[0], p[1]);
            assertArrayEquals("states equal after every turn", host.state().toArray(), guest.state().toArray());
        }
        assertTrue(host.state().winner >= 0);
        assertEquals(0, guest.resyncs);
        assertEquals(0, rh.rejected + rg.rejected);
    }

    @Test public void guestCannotMoveOutOfTurnAndHostRejectsForgedSeat() {
        FakeTransport[] p = FakeTransport.pair();
        Rec rh = new Rec(), rg = new Rec();
        MatchLink host = new MatchLink(p[0], true, 0, rh), guest = new MatchLink(p[1], false, 1, rg);
        pump(p[0], p[1]);
        host.start(0, 2, 0);          // host (seat 0) moves first
        pump(p[0], p[1]);
        guest.play(new Game.Move(0, 1));
        assertEquals("not your turn", rg.lastWhy);
        // forged line claiming seat 0 from the guest
        p[1].send("M|0," + host.state().n + ",0,1");
        pump(p[0], p[1]);
        assertEquals(1, rh.rejected);
        assertEquals(0, host.state().n);
    }

    @Test public void hashMismatchTriggersResync() {
        FakeTransport[] p = FakeTransport.pair();
        MatchLink host = new MatchLink(p[0], true, 0, new Rec()), guest = new MatchLink(p[1], false, 1, new Rec());
        pump(p[0], p[1]);
        host.start(3, 2, 0); pump(p[0], p[1]);
        guest.state().score[1] = 3;   // corrupt guest state (simulates a missed or garbled message)
        host.play(Game.moves(host.state(), 0).get(1)); pump(p[0], p[1]);
        assertEquals(1, guest.resyncs);
        assertArrayEquals(host.state().toArray(), guest.state().toArray());
    }

    @Test public void disconnectIsReported() {
        FakeTransport[] p = FakeTransport.pair();
        Rec rh = new Rec();
        new MatchLink(p[0], true, 0, rh); new MatchLink(p[1], false, 1, new Rec());
        p[1].close();
        assertEquals(1, rh.closed);
    }

    @Test public void garbageLinesDoNotCrash() {
        FakeTransport[] p = FakeTransport.pair();
        Rec rh = new Rec();
        MatchLink host = new MatchLink(p[0], true, 0, rh); new MatchLink(p[1], false, 1, new Rec());
        host.start(0, 2, 0);
        for (String g : new String[]{"", "M|x", "M|1,0,9,9", "R|1,2", "Z|1", "A|a,b"}) p[1].send(g);
        pump(p[0], p[1]);
        assertEquals(0, host.state().n);
    }
}
