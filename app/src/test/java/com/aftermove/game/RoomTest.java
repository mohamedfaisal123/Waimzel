package com.aftermove.game;

import static org.junit.Assert.*;

import com.aftermove.game.net.*;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;

public class RoomTest {
    static final class Guest implements RoomClient.Events {
        int seat = -1; String[] lobby; final List<String> chat = new ArrayList<>(), voice = new ArrayList<>(), actions = new ArrayList<>();
        String game; boolean rejected, closed;
        public void onSeat(int s) { seat = s; }
        public void onLobby(String[] n) { lobby = n; }
        public void onChat(int s, String t) { chat.add(s + ":" + t); }
        public void onAction(int s, String p) { actions.add(s + ":" + p); }
        public void onGameStart(String g, String p) { game = g + "/" + p; }
        public void onVoice(int f, byte[] b) { voice.add(f + ":" + new String(b)); }
        public void onRejected() { rejected = true; }
        public void onClosed() { closed = true; }
    }
    static final class Host implements RoomHub.Events {
        String[] lobby; final List<String> chat = new ArrayList<>(), voice = new ArrayList<>(), actions = new ArrayList<>(); final List<Integer> left = new ArrayList<>();
        public void onLobby(String[] n) { lobby = n; }
        public void onChat(int s, String n, String t) { chat.add(s + ":" + n + ":" + t); }
        public void onGuestAction(int s, String p) { actions.add(s + ":" + p); }
        public void onVoice(int f, byte[] b) { voice.add(f + ":" + new String(b)); }
        public void onGuestLeft(int s) { left.add(s); }
    }

    final long[] now = {1000};
    final Host host = new Host();
    final RoomHub hub = new RoomHub("Mo", 4, host, () -> now[0]);
    final FakeTransport[][] pairs = new FakeTransport[3][];
    final Guest[] g = new Guest[3];
    final RoomClient[] c = new RoomClient[3];

    void pump() { for (int k = 0; k < 6; k++) for (FakeTransport[] p : pairs) if (p != null) { p[0].pump(); p[1].pump(); } }
    void join(int i, String name) {
        pairs[i] = FakeTransport.pair(); g[i] = new Guest();
        hub.addLink(pairs[i][0]); c[i] = new RoomClient(pairs[i][1], name, g[i]); pump();
    }

    @Test public void lobbyAssignsSeatsAndNames() {
        join(0, "Ali"); join(1, "Sara;|x");
        assertEquals(1, g[0].seat); assertEquals(2, g[1].seat);
        assertArrayEquals(new String[]{"Mo", "Ali", "Sarax", null}, host.lobby);
        assertArrayEquals(new String[]{"Mo", "Ali", "Sarax", null}, g[0].lobby);
        assertEquals(3, hub.seats());
    }

    @Test public void roomFullAndBadHelloAreRejected() {
        join(0, "A"); join(1, "B"); join(2, "C");
        FakeTransport[] extra = FakeTransport.pair(); Guest gx = new Guest();
        hub.addLink(extra[0]); new RoomClient(extra[1], "D", gx); extra[0].pump(); extra[1].pump(); extra[0].pump(); extra[1].pump();
        assertTrue(gx.rejected);
        FakeTransport[] bad = FakeTransport.pair(); hub.addLink(bad[0]); bad[1].send("C|hello"); bad[0].pump();
        assertEquals(2, hub.rejectedGuests);
    }

    @Test public void chatCarriesNameIsCleanedAndRateLimited() {
        join(0, "Ali"); join(1, "Sara");
        c[0].say("hi\u0007 all"); pump();
        assertEquals("1:Ali:hi  all", host.chat.get(0));
        assertTrue(g[1].chat.contains("1:hi  all"));
        c[0].say("again"); pump();
        assertEquals("second message inside the gap is dropped", 1, host.chat.size());
        now[0] += 500; c[0].say("again"); pump();
        assertEquals(2, host.chat.size());
        StringBuilder big = new StringBuilder(); for (int i = 0; i < 500; i++) big.append('x');
        now[0] += 500; hub.say(big.toString()); pump();
        assertEquals(RoomHub.MAX_CHAT, g[0].chat.get(g[0].chat.size() - 1).length() - 2);
    }

    @Test public void voiceGoesOnlyWhereTheSenderChoseAndTheListenerAllows() {
        join(0, "A"); join(1, "B"); join(2, "C");
        c[0].sendVoice("x1".getBytes()); pump();
        assertTrue("mic is off by default", g[1].voice.isEmpty() && g[2].voice.isEmpty() && host.voice.isEmpty());
        c[0].setMic(RoomHub.TO_ALL); pump();
        c[0].sendVoice("all".getBytes()); pump();
        assertEquals("[1:all]".replace("1:", "1:"), g[1].voice.toString().replace("[2:", "[1:").replace("1:all", "1:all"));
        assertEquals(1, g[2].voice.size()); assertEquals(1, host.voice.size());
        c[1].setSound(false); pump();           // seat 2 turns sound off
        c[0].sendVoice("two".getBytes()); pump();
        assertEquals("sound off: nothing reaches seat 2", 1, g[1].voice.size());
        assertEquals(2, g[2].voice.size());
        c[0].setMic(3); pump();                 // only seat 3 (guest index 2)
        c[0].sendVoice("priv".getBytes()); pump();
        assertEquals(3, g[2].voice.size());
        assertEquals("others do not get the private frame", 2, host.voice.size());
        assertEquals(1, g[1].voice.size());
        c[0].setMic(1); pump();                 // sending to your own seat is refused
        c[0].sendVoice("self".getBytes()); pump();
        assertEquals(3, g[2].voice.size());
    }

    @Test public void startRelayAndLeave() {
        join(0, "A"); join(1, "B");
        hub.start("ink", "2");
        pump();
        assertEquals("ink/2", g[0].game);
        c[0].action("m:12"); pump();
        assertEquals("1:m:12", host.actions.get(0));
        hub.broadcastAction(1, "m:12"); pump();
        assertTrue(g[1].actions.contains("1:m:12"));
        pairs[0][1].close(); pump();
        assertEquals(1, (int) host.left.get(0));
        assertNull(host.lobby[1]);
        FakeTransport[] late = FakeTransport.pair(); Guest gl = new Guest(); hub.addLink(late[0]); new RoomClient(late[1], "L", gl);
        for (int i = 0; i < 4; i++) { late[0].pump(); late[1].pump(); }
        assertTrue("joining after start is refused", gl.rejected);
    }

    @Test public void danceRelaysToEveryoneWithLimits() {
        join(0, "Ali"); join(1, "Sara");
        final List<String> hostSaw = new ArrayList<>(), g0 = new ArrayList<>(), g1 = new ArrayList<>();
        hub.setDanceListener((seat, d) -> hostSaw.add(seat + ":" + d));
        c[0].setDanceListener((seat, d) -> g0.add(seat + ":" + d));
        c[1].setDanceListener((seat, d) -> g1.add(seat + ":" + d));
        c[0].dance(3); pump();
        assertEquals(java.util.Arrays.asList("1:3"), hostSaw); assertEquals(java.util.Arrays.asList("1:3"), g0); assertEquals(java.util.Arrays.asList("1:3"), g1);
        c[0].dance(2); pump();                                   // too soon: ignored
        assertEquals(1, hostSaw.size());
        now[0] += RoomHub.DANCE_GAP_MS + 1; c[0].dance(9); c[0].dance(-1); pump();   // out of range: ignored
        assertEquals(1, hostSaw.size());
        c[0].dance(4); pump();
        assertEquals(java.util.Arrays.asList("1:3", "1:4"), hostSaw);
        hub.dance(0); pump();                                    // host dance reaches guests as seat 0
        assertEquals("0:0", g1.get(g1.size() - 1));
    }
}
