package com.aftermove.game;

import static org.junit.Assert.*;

import com.aftermove.game.net.*;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.junit.Test;

/** FAKE frames and loopback only. No microphone, speaker or device is involved. */
public class VoiceTest {
    static short[] tone(int off) { short[] s = new short[VoiceCodec.FRAME]; for (int i = 0; i < s.length; i++) s[i] = (short) (12000 * Math.sin((i + off) * 2 * Math.PI * 440 / VoiceCodec.RATE)); return s; }

    @Test public void mulawRoundTripStaysClose() {
        for (int v = -32768; v <= 32767; v += 7) {
            short back = VoiceCodec.decodeSample(VoiceCodec.encodeSample((short) v));
            int tol = Math.max(64, Math.abs(v) / 15);
            assertTrue(v + " -> " + back, Math.abs(back - v) <= tol || Math.abs(v) > 32000);
            assertEquals("sign kept", Integer.signum(v) * Integer.signum(back) >= 0, true);
        }
        assertEquals(VoiceCodec.FRAME, VoiceCodec.encode(tone(0)).length);
    }

    @Test public void sessionCapturesOnlyWhileMicOnAndPlaysOnlyWhileSoundOn() throws Exception {
        final List<byte[]> wire = Collections.synchronizedList(new ArrayList<>());
        final List<short[]> heard = Collections.synchronizedList(new ArrayList<>());
        final int[] n = {0};
        VoiceSession.Source src = new VoiceSession.Source() {
            public void start() { }
            public int read(short[] b) { try { Thread.sleep(2); } catch (InterruptedException e) { return -1; } System.arraycopy(tone(0), 0, b, 0, b.length); return b.length; }
            public void stop() { }
        };
        VoiceSession.Sink snk = new VoiceSession.Sink() { public void start() { } public void write(short[] p) { heard.add(p); } public void stop() { } };
        VoiceSession a = new VoiceSession(src, snk, wire::add);
        a.start();
        Thread.sleep(60);
        assertEquals("mic off by default: nothing sent", 0, wire.size());
        a.setMicOn(true); Thread.sleep(80);
        assertTrue(wire.size() > 5);
        a.setMicOn(false); Thread.sleep(20); int frozen = wire.size(); Thread.sleep(60);
        assertEquals(frozen, wire.size());
        byte[] f = wire.get(0);
        a.onFrame(f); Thread.sleep(150);
        assertEquals(1, heard.size());
        short[] orig = tone(0); double err = 0; for (int i = 0; i < orig.length; i++) err += Math.abs(orig[i] - heard.get(0)[i]);
        assertTrue("decoded frame matches the tone", err / orig.length < 400);
        a.setSoundOn(false); a.onFrame(f); Thread.sleep(150);
        assertEquals("sound off: nothing played", 1, heard.size());
        a.stop();
    }

    @Test public void overloadedPlaybackDropsOldestFramesNotMemory() throws Exception {
        final Object gate = new Object(); final int[] played = {0};
        VoiceSession.Sink slow = new VoiceSession.Sink() { public void start() { } public void write(short[] p) { played[0]++; try { Thread.sleep(20); } catch (InterruptedException e) { } } public void stop() { } };
        VoiceSession.Source quiet = new VoiceSession.Source() { public void start() { } public int read(short[] b) { try { Thread.sleep(50); } catch (InterruptedException e) { return -1; } return 0; } public void stop() { } };
        VoiceSession s = new VoiceSession(quiet, slow, f -> { });
        s.start();
        byte[] f = VoiceCodec.encode(tone(0));
        for (int i = 0; i < 400; i++) s.onFrame(f);
        assertTrue("some frames dropped", s.droppedFrames() > 300);
        s.stop();
    }

    /** Whole path with fake links: guest mic, host routing rule, other guest speaker. */
    @Test public void frameTravelsGuestToHostToOtherGuestOnlyWhereChosen() throws Exception {
        final long[] now = {1000};
        final List<byte[]> atHost = new ArrayList<>(), atG2 = new ArrayList<>();
        RoomHub hub = new RoomHub("Mo", 4, new RoomHub.Events() {
            public void onLobby(String[] n) { } public void onChat(int s, String n, String t) { } public void onGuestAction(int s, String p) { }
            public void onVoice(int f, byte[] b) { atHost.add(b); } public void onGuestLeft(int s) { } }, () -> now[0]);
        FakeTransport[] p1 = FakeTransport.pair(), p2 = FakeTransport.pair();
        RoomClient.Events silent1 = new RoomClient.Events() {
            public void onSeat(int s) { } public void onLobby(String[] n) { } public void onChat(int s, String t) { } public void onAction(int s, String p) { }
            public void onGameStart(String g, String p) { } public void onVoice(int f, byte[] b) { } public void onRejected() { } public void onClosed() { } };
        RoomClient.Events ev2 = new RoomClient.Events() {
            public void onSeat(int s) { } public void onLobby(String[] n) { } public void onChat(int s, String t) { } public void onAction(int s, String p) { }
            public void onGameStart(String g, String p) { } public void onVoice(int f, byte[] b) { atG2.add(b); } public void onRejected() { } public void onClosed() { } };
        hub.addLink(p1[0]); RoomClient g1 = new RoomClient(p1[1], "A", silent1);
        hub.addLink(p2[0]); RoomClient g2 = new RoomClient(p2[1], "B", ev2);
        for (int k = 0; k < 6; k++) { p1[0].pump(); p1[1].pump(); p2[0].pump(); p2[1].pump(); }
        byte[] frame = VoiceCodec.encode(tone(0));
        g1.sendVoice(frame);
        for (int k = 0; k < 6; k++) { p1[0].pump(); p1[1].pump(); p2[0].pump(); p2[1].pump(); }
        assertTrue(atHost.isEmpty() && atG2.isEmpty());
        g1.setMic(RoomHub.TO_ALL);
        g1.sendVoice(frame);
        for (int k = 0; k < 6; k++) { p1[0].pump(); p1[1].pump(); p2[0].pump(); p2[1].pump(); }
        assertEquals(1, atHost.size()); assertEquals(1, atG2.size());
        assertArrayEquals(frame, atG2.get(0));
        assertArrayEquals(tone(0).length == 160 ? VoiceCodec.decode(frame) : null, VoiceCodec.decode(atG2.get(0)));
    }
}
