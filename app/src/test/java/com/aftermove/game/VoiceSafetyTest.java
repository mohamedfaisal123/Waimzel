package com.aftermove.game;

import static org.junit.Assert.*;
import android.content.Context;
import android.content.Intent;
import android.view.View;
import org.json.JSONObject;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

/** Simulation only (Robolectric, not on a device): mute, block and report for stage rooms. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "w891dp-h411dp-xxhdpi")
public class VoiceSafetyTest {
    private Context c;
    @Before public void setUp() { c = RuntimeEnvironment.getApplication(); Wallet.reset(c); Lang.set(c, "en"); }

    @Test public void muteIsForTheVisitAndBlockFollowsTheName() {
        VoiceSafety v = new VoiceSafety(c);
        v.seen(2, "Rude"); assertFalse(v.isMuted(2));
        v.mute(2); assertTrue(v.isMuted(2));
        v.left(2); assertFalse("a plain mute ends when the player leaves", v.isMuted(2));
        v.seen(3, "Rude"); assertFalse(v.isMuted(3));
        v.block(3); assertTrue(v.isMuted(3));
        VoiceSafety later = new VoiceSafety(c);
        later.seen(7, " rude "); assertTrue("blocked name is muted in a later room, case and spaces ignored", later.isMuted(7));
        later.unmute(7); assertFalse(later.isMuted(7)); assertFalse(later.isBlockedName("Rude"));
    }
    @Test public void reportNeedsAnAccountAndSendsOnlySeatNameRoomReason() {
        final String[] sent = new String[1];
        AccountSync.Api api = new AccountSync.Api() { public String get(String p) { return null; } public String post(String p, String b) { sent[0] = p + " " + b; return "{\"ok\":true}"; } };
        assertTrue(VoiceSafety.report(c, api, "ABC234", 4, "Rude", "abuse"));
        assertTrue(sent[0].startsWith("/acct/report"));
        assertFalse(sent[0].contains("token") || sent[0].contains("audio"));
        Session.setAccount(c, ""); assertFalse(VoiceSafety.report(c, api, "ABC234", 4, "Rude", "abuse"));
    }
    @Test public void tapMenuMutesAndBlocksFromTheScreen() throws Exception {
        StageTest.FakeServer srv = new StageTest.FakeServer(); StageActivity.testTransport = srv.connect();
        StageActivity a = Robolectric.buildActivity(StageActivity.class, new Intent(c, StageActivity.class)).setup().get();
        a.onJoin(5, "Rude", 1, 3);
        a.playerMenu(5, "Rude"); ShadowLooper.idleMainLooper();
        View root = a.findViewById(android.R.id.content);
        View mute = root.findViewWithTag("safety_mute"); assertNotNull(mute); assertNotNull(root.findViewWithTag("safety_block")); assertNotNull(root.findViewWithTag("safety_report"));
        mute.performClick(); ShadowLooper.idleMainLooper();
        assertTrue(a.safetyForTest().isMuted(5));
        a.playerMenu(5, "Rude"); ShadowLooper.idleMainLooper();
        root.findViewWithTag("safety_block").performClick(); ShadowLooper.idleMainLooper();
        assertTrue(a.safetyForTest().isBlockedName("Rude"));
    }
}
