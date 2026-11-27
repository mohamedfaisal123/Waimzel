package com.aftermove.game;

import static org.junit.Assert.*;

import com.aftermove.game.net.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** Phones tell each other their level; simulation only (in-memory links, not Bluetooth or the internet). */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w780dp-h360dp-notnight-xxhdpi")
public class LevelExchangeTest {
    static final class G implements RoomClient.Events {
        int[] levels;
        public void onSeat(int s) { } public void onLobby(String[] n) { } public void onChat(int s, String t) { } public void onAction(int s, String p) { }
        public void onGameStart(String g, String p) { } public void onVoice(int f, byte[] b) { } public void onRejected() { } public void onClosed() { }
        @Override public void onLevels(int[] l) { levels = l; }
    }
    static final class H implements RoomHub.Events {
        public void onLobby(String[] n) { } public void onChat(int s, String n, String t) { } public void onGuestAction(int s, String p) { }
        public void onVoice(int f, byte[] b) { } public void onGuestLeft(int s) { }
    }

    @Test public void roomLevelsReachEveryone() {
        RoomHub hub = new RoomHub("Mo", 4, new H(), () -> 1000L); hub.setHostLevel(7);
        FakeTransport[] p = FakeTransport.pair(); hub.addLink(p[0]);
        G g = new G(); new RoomClient(p[1], "Ann", 2, 12, g);
        for (int k = 0; k < 6; k++) { p[0].pump(); p[1].pump(); }
        assertEquals(12, hub.levels()[1]); assertEquals(7, hub.levels()[0]);
        assertNotNull(g.levels); assertEquals(7, g.levels[0]); assertEquals(12, g.levels[1]);
    }

    @Test public void oldPhoneWithoutLevelIsUnknownAndBadLevelIsDropped() {
        RoomHub hub = new RoomHub("Mo", 4, new H(), () -> 1000L);
        FakeTransport[] p = FakeTransport.pair(); hub.addLink(p[0]);
        new RoomClient(p[1], "Old", 2, new G());
        FakeTransport[] q = FakeTransport.pair(); hub.addLink(q[0]);
        q[1].send("J|Bad|1|9999");
        for (int k = 0; k < 6; k++) { p[0].pump(); p[1].pump(); q[0].pump(); q[1].pump(); }
        assertEquals(-1, hub.levels()[1]); assertEquals(-1, hub.levels()[2]);
    }

    @Test public void twoPhoneLinkExchangesLevels() {
        FakeTransport[] p = FakeTransport.pair();
        MatchLink a = new MatchLink(p[0], true, 0, new MatchLink.Events() { public void onState(Game.State s) { } public void onRejected(String w) { } public void onClosed() { } });
        MatchLink b = new MatchLink(p[1], false, 1, new MatchLink.Events() { public void onState(Game.State s) { } public void onRejected(String w) { } public void onClosed() { } });
        a.sendLevel(9); b.sendLevel(3);
        for (int k = 0; k < 4; k++) { p[0].pump(); p[1].pump(); }
        assertEquals(3, a.oppLevel); assertEquals(9, b.oppLevel);
    }

    @Test public void friendMatchPaysByTheFriendsLevel() {
        android.content.Context c = org.robolectric.RuntimeEnvironment.getApplication();
        Wallet.reset(c); Level.reset(c);
        Wallet.awardHuman(c, "t:low", "aftermove", Level.SRC_FRIEND, 1, 1, new int[]{10, 9}, 0, "", true);
        long low = Level.points(c);
        Level.reset(c);
        Wallet.awardHuman(c, "t:high", "aftermove", Level.SRC_FRIEND, 14, 1, new int[]{10, 9}, 0, "", true);
        assertTrue("a high level friend pays more: " + low + " vs " + Level.points(c), Level.points(c) > low);
    }
}
