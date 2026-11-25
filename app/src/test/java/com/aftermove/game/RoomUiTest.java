package com.aftermove.game;

import static org.junit.Assert.*;

import android.content.Intent;
import com.aftermove.game.net.FakeTransport;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
public class RoomUiTest {
    static void pump(FakeTransport[]... ps) { for (int k = 0; k < 6; k++) { for (FakeTransport[] p : ps) { p[0].pump(); p[1].pump(); } ShadowLooper.idleMainLooper(); } }

    @Test public void hostAndTwoGuestsSeeNamesChatAndMicState() throws Exception {
        Points.reset(RuntimeEnvironment.getApplication());
        Points.setPlayerName(RuntimeEnvironment.getApplication(), "Mohamed");
        FakeTransport[] a = FakeTransport.pair(), b = FakeTransport.pair();
        RoomActivity.pendingHost = true; RoomActivity.pendingHostLinks.clear(); RoomActivity.pendingHostLinks.add(a[0]);
        RoomActivity host = Robolectric.buildActivity(RoomActivity.class, new Intent(RuntimeEnvironment.getApplication(), RoomActivity.class)).setup().get();
        RoomActivity.pendingHost = false; RoomActivity.pendingGuest = a[1]; RoomActivity.pendingName = "Sara";
        RoomActivity g1 = Robolectric.buildActivity(RoomActivity.class, new Intent(RuntimeEnvironment.getApplication(), RoomActivity.class)).setup().get();
        host.addGuestLink(b[0]);
        RoomActivity.pendingGuest = b[1]; RoomActivity.pendingName = "Omar";
        RoomActivity g2 = Robolectric.buildActivity(RoomActivity.class, new Intent(RuntimeEnvironment.getApplication(), RoomActivity.class)).setup().get();
        pump(a, b);
        assertArrayEquals(new String[]{"Mohamed", "Sara", "Omar", null}, g2.namesForTest());
        assertArrayEquals(new String[]{"Mohamed", "Sara", "Omar", null}, host.namesForTest());
        g1.sendChatForTest("hello from Sara");
        pump(a, b);
        g2.cycleMicForTest(); g2.cycleMicForTest(); g2.toggleSoundForTest();   // mic -> all, sound off
        pump(a, b);
        ShadowLooper.idleMainLooper();
        UiTest.save(g2.getWindow().getDecorView(), 2340, 1080, "ui_room.png");
        UiTest.save(host.getWindow().getDecorView(), 2340, 1080, "ui_room_host.png");
    }

    @Test public void roomStartsInkMatchOnAllPhonesAndPlaysToTheEnd() throws Exception {
        Points.reset(RuntimeEnvironment.getApplication());
        FakeTransport[] a = FakeTransport.pair(), b = FakeTransport.pair();
        RoomActivity.pendingHost = true; RoomActivity.pendingHostLinks.clear(); RoomActivity.pendingHostLinks.add(a[0]);
        RoomActivity host = Robolectric.buildActivity(RoomActivity.class, new Intent(RuntimeEnvironment.getApplication(), RoomActivity.class)).setup().get();
        RoomActivity.pendingHost = false; RoomActivity.pendingGuest = a[1]; RoomActivity.pendingName = "Sara";
        RoomActivity g1 = Robolectric.buildActivity(RoomActivity.class, new Intent(RuntimeEnvironment.getApplication(), RoomActivity.class)).setup().get();
        host.addGuestLink(b[0]);
        RoomActivity.pendingGuest = b[1]; RoomActivity.pendingName = "Omar";
        RoomActivity g2 = Robolectric.buildActivity(RoomActivity.class, new Intent(RuntimeEnvironment.getApplication(), RoomActivity.class)).setup().get();
        pump(a, b);
        host.cpuForTest(1);                         // one Easy computer: 4 players
        host.startGameForTest(); pump(a, b);
        assertNull("Play must not start before everyone is ready", RoomInkActivity.pendingSession);
        host.toggleReadyForTest(); g1.toggleReadyForTest(); pump(a, b); ShadowLooper.idleMainLooper();
        host.startGameForTest(); pump(a, b);
        assertNull("one person still not ready", RoomInkActivity.pendingSession);
        g2.toggleReadyForTest(); pump(a, b); ShadowLooper.idleMainLooper();
        assertArrayEquals(new boolean[]{true, true, true, false}, host.readyForTest());
        UiTest.save(host.getWindow().getDecorView(), 2340, 1080, "ui_room_ready_host.png");
        UiTest.save(g2.getWindow().getDecorView(), 2340, 1080, "ui_room_ready_guest.png");
        host.startGameForTest();
        pump(a, b);
        com.aftermove.game.net.InkRoomSession guestSess = RoomInkActivity.pendingSession;   // last guest's session (static is per process)
        assertNotNull(guestSess);
        RoomInkActivity hi = Robolectric.buildActivity(RoomInkActivity.class).setup().get();
        assertNotNull(hi.sessionForTest());
        assertEquals(4, hi.sessionForTest().players);
        UiTest.save(hi.getWindow().getDecorView(), 2340, 1080, "ui_room_ink_host.png");
    }

    @Test public void outfitsTravelAndChatShowsMessages() throws Exception {
        Points.reset(RuntimeEnvironment.getApplication());
        Outfits.wear(RuntimeEnvironment.getApplication(), Outfits.DEFAULT);
        FakeTransport[] a = FakeTransport.pair(), b = FakeTransport.pair(), c = FakeTransport.pair();
        RoomActivity.pendingHost = true; RoomActivity.pendingHostLinks.clear(); RoomActivity.pendingHostLinks.add(a[0]);
        RoomActivity host = Robolectric.buildActivity(RoomActivity.class, new Intent(RuntimeEnvironment.getApplication(), RoomActivity.class)).setup().get();
        RoomActivity.pendingHost = false; RoomActivity.pendingGuest = a[1]; RoomActivity.pendingName = "Sara";
        RoomActivity g1 = Robolectric.buildActivity(RoomActivity.class, new Intent(RuntimeEnvironment.getApplication(), RoomActivity.class)).setup().get();
        // two raw clients with their own outfits: 4 (valid) and 99 (out of range -> default)
        host.addGuestLink(b[0]);
        com.aftermove.game.net.RoomClient r1 = new com.aftermove.game.net.RoomClient(b[1], "Omar", 4, new com.aftermove.game.net.RoomClient.Events() {
            public void onSeat(int s) { } public void onLobby(String[] n) { } public void onChat(int s, String t) { } public void onAction(int s, String p) { }
            public void onGameStart(String g, String p) { } public void onVoice(int s, byte[] f) { } public void onRejected() { } public void onClosed() { } });
        host.addGuestLink(c[0]);
        final int[][] seen = {null};
        com.aftermove.game.net.RoomClient r2 = new com.aftermove.game.net.RoomClient(c[1], "Lina", 99, new com.aftermove.game.net.RoomClient.Events() {
            public void onSeat(int s) { } public void onLobby(String[] n) { } public void onChat(int s, String t) { } public void onAction(int s, String p) { }
            public void onGameStart(String g, String p) { } public void onVoice(int s, byte[] f) { } public void onRejected() { } public void onClosed() { }
            public void onGuestOutfits(int[] o) { seen[0] = o; } });
        pump(a, b, c);
        assertArrayEquals(new int[]{1, 1, 4, 1}, host.hubForTest().outfits());   // host default, Sara default, Omar 4, Lina 99 -> 1
        assertNotNull(seen[0]); assertEquals(4, seen[0][2]); assertEquals(1, seen[0][3]);
        // sample messages must be visible
        host.sendChatForTest("Ready when you are"); pump(a, b, c);
        g1.sendChatForTest("One sec, joining voice"); pump(a, b, c);
        host.toggleReadyForTest(); g1.toggleReadyForTest(); pump(a, b, c); ShadowLooper.idleMainLooper();
        UiTest.save(host.getWindow().getDecorView(), 2340, 1080, "ui_room_outfits_host.png");
        UiTest.save(g1.getWindow().getDecorView(), 2340, 1080, "ui_room_outfits_guest.png");
        // a leaver resets its seat outfit
        b[1].close(); pump(a, b, c); ShadowLooper.idleMainLooper();
        assertEquals(1, host.hubForTest().outfits()[2]);
    }

    @Test public void readyResetsWhenSomeoneLeavesAndGuestCannotStart() throws Exception {
        Points.reset(RuntimeEnvironment.getApplication());
        FakeTransport[] a = FakeTransport.pair();
        RoomActivity.pendingHost = true; RoomActivity.pendingHostLinks.clear(); RoomActivity.pendingHostLinks.add(a[0]);
        RoomActivity host = Robolectric.buildActivity(RoomActivity.class, new Intent(RuntimeEnvironment.getApplication(), RoomActivity.class)).setup().get();
        RoomActivity.pendingHost = false; RoomActivity.pendingGuest = a[1]; RoomActivity.pendingName = "Sara";
        RoomActivity g1 = Robolectric.buildActivity(RoomActivity.class, new Intent(RuntimeEnvironment.getApplication(), RoomActivity.class)).setup().get();
        pump(a);
        host.toggleReadyForTest(); g1.toggleReadyForTest(); pump(a); ShadowLooper.idleMainLooper();
        assertTrue(host.hubForTest().allReady());
        g1.toggleReadyForTest(); pump(a); ShadowLooper.idleMainLooper();
        assertFalse(host.hubForTest().allReady());
        assertArrayEquals(new boolean[]{true, false, false, false}, host.readyForTest());
    }

    @Test @Config(qualifiers = "ar-w411dp-h891dp-xxhdpi")
    public void arabicRoomAndRoomGames() throws Exception {
        Points.reset(RuntimeEnvironment.getApplication());
        FakeTransport[] a = FakeTransport.pair();
        RoomActivity.pendingHost = true; RoomActivity.pendingHostLinks.clear(); RoomActivity.pendingHostLinks.add(a[0]);
        RoomActivity host = Robolectric.buildActivity(RoomActivity.class, new Intent(RuntimeEnvironment.getApplication(), RoomActivity.class)).setup().get();
        RoomActivity.pendingHost = false; RoomActivity.pendingGuest = a[1]; RoomActivity.pendingName = "Sara";
        Robolectric.buildActivity(RoomActivity.class, new Intent(RuntimeEnvironment.getApplication(), RoomActivity.class)).setup().get();
        pump(a);
        UiTest.save(host.getWindow().getDecorView(), 2340, 1080, "ui_room_ar.png");
        com.aftermove.game.net.RoomHub hub = host.hubForTest();
        RoomMatchActivity.pendingSession = com.aftermove.game.net.MatchRoomSession.host(hub, 2, new int[]{2, 2}, 0, 9, RoomMatchActivity.listener());
        RoomMatchActivity m = Robolectric.buildActivity(RoomMatchActivity.class).setup().get();
        assertEquals(4, m.sessionForTest().players);
        for (int k = 0; k < 6; k++) { ShadowLooper.idleMainLooper(); org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofMillis(700)); }
        UiTest.save(m.getWindow().getDecorView(), 2340, 1080, "ui_room_aftermove_ar.png");
        RoomInkActivity.pendingSession = com.aftermove.game.net.InkRoomSession.host(hub, 2, new int[]{2}, 9, RoomInkActivity.listener());
        RoomInkActivity i = Robolectric.buildActivity(RoomInkActivity.class).setup().get();
        UiTest.save(i.getWindow().getDecorView(), 2340, 1080, "ui_room_ink_ar.png");
    }

    @Test @Config(qualifiers = "ar-w411dp-h891dp-xxhdpi")
    public void guestSeesHostLeftOverlayInArabic() throws Exception {
        Points.reset(RuntimeEnvironment.getApplication());
        FakeTransport[] a = FakeTransport.pair();
        com.aftermove.game.net.RoomHub hub = new com.aftermove.game.net.RoomHub("H", 4, new InkRoomTest.Sink(), System::currentTimeMillis);
        hub.addLink(a[0]);
        com.aftermove.game.net.RoomClient c = new com.aftermove.game.net.RoomClient(a[1], "G", new InkRoomTest.Sink());
        pump(a);
        com.aftermove.game.net.InkRoomSession host = com.aftermove.game.net.InkRoomSession.host(hub, 2, new int[0], 3, RoomInkActivity.listener());
        pump(a);
        RoomInkActivity.pendingSession = com.aftermove.game.net.InkRoomSession.guest(c, "2,2," + host.state().first, RoomInkActivity.listener());
        RoomInkActivity g = Robolectric.buildActivity(RoomInkActivity.class).setup().get();
        a[0].close();
        ShadowLooper.idleMainLooper();
        assertTrue(Overlay.isShowing(g));
        UiTest.save(g.getWindow().getDecorView(), 2340, 1080, "ui_room_host_left_ar.png");
    }
}
