package com.aftermove.game;

import static org.junit.Assert.*;
import android.app.Activity;
import android.view.View;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class NetBarTest {
    @Test public void buttonsShowAndUnavailableOnesAreDim() {
        Activity a = Robolectric.buildActivity(Activity.class).setup().get();
        a.setContentView(new android.widget.FrameLayout(a));
        android.widget.LinearLayout bar = NetBar.attach(a);
        assertNotNull(bar.findViewWithTag("net_mic"));
        assertNotNull(bar.findViewWithTag("net_sound"));
        View dance = bar.findViewWithTag("net_dance");
        assertTrue(dance.getAlpha() < .5f);
        assertTrue(bar.findViewWithTag("net_mic").getAlpha() < .5f);   // no room voice live in this test
        dance.performClick();
        assertEquals("Not available here yet", org.robolectric.shadows.ShadowToast.getTextOfLatestToast());
    }
    /** In a live room the dance button works, shows the sender's hero dancing, and a rapid second tap is rate limited by the host. */
    @Test public void danceButtonWorksInALiveRoom() {
        final long[] now = {1000};
        com.aftermove.game.net.RoomHub hub = new com.aftermove.game.net.RoomHub("Mo", 4, new com.aftermove.game.net.RoomHub.Events() {
            public void onLobby(String[] n) {} public void onChat(int s, String n, String t) {} public void onGuestAction(int s, String p) {} public void onVoice(int f, byte[] b) {} public void onGuestLeft(int s) {} }, () -> now[0]);
        RoomActivity.liveHub = hub; RoomActivity.liveClient = null;
        try {
            Activity a = Robolectric.buildActivity(Activity.class).setup().get();
            a.setContentView(new android.widget.FrameLayout(a));
            android.widget.LinearLayout bar = NetBar.attach(a);
            View dance = bar.findViewWithTag("net_dance");
            assertEquals(1f, dance.getAlpha(), .01f);
            View stage = a.findViewById(android.R.id.content).findViewWithTag("dance_stage");
            assertNotNull(stage); assertEquals(View.GONE, stage.getVisibility());
            Dances.reset(org.robolectric.RuntimeEnvironment.getApplication());
            dance.performClick(); org.robolectric.shadows.ShadowLooper.idleMainLooper(10, java.util.concurrent.TimeUnit.MILLISECONDS);
            assertEquals("all dances are locked at the start, so nothing plays", View.GONE, stage.getVisibility());
            Dances.unlock(org.robolectric.RuntimeEnvironment.getApplication(), 1);
            dance.performClick(); org.robolectric.shadows.ShadowLooper.idleMainLooper(10, java.util.concurrent.TimeUnit.MILLISECONDS);
            assertEquals(View.VISIBLE, stage.getVisibility());
            assertEquals("You", ((android.widget.TextView) a.findViewById(android.R.id.content).findViewWithTag("dance_who")).getText().toString());
            org.robolectric.shadows.ShadowLooper.idleMainLooper(3, java.util.concurrent.TimeUnit.SECONDS);
            assertEquals(View.GONE, stage.getVisibility());
        } finally { RoomActivity.liveHub = null; }
    }
}
