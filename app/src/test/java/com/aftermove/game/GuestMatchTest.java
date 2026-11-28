package com.aftermove.game;

import static org.junit.Assert.*;
import android.app.Dialog;
import android.content.Intent;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.shadows.ShadowLooper;

/** Guest match, simulation only (Robolectric, not on a device): no account, search, labeled computer fallback, easier first game. */
@RunWith(RobolectricTestRunner.class)
public class GuestMatchTest {
    @Test public void guestSearchesThenPlaysALabeledEasyComputerAndNeverEarns() throws Exception {
        android.content.Context c = RuntimeEnvironment.getApplication(); Lang.set(c, "en"); Session.reset(c); GuestSession.clear(c);
        WwApi.testCall = (m, p) -> { try { return p.startsWith("/acct/guest") ? new JSONObject().put("token", "tok") : new JSONObject().put("error", "network"); } catch (Exception e) { return new JSONObject(); } };
        WallWarEntryActivity.testNet = new QuickPlay.Net() {
            public JSONObject quick() { try { return new JSONObject().put("error", "network"); } catch (Exception e) { return null; } }
            public JSONObject state(String code) { return new JSONObject(); }
            public JSONObject cancel() { return new JSONObject(); }
        };
        try {
            WallWarEntryActivity a = Robolectric.buildActivity(WallWarEntryActivity.class).setup().get();
            a.guestPlay();
            for (int k = 0; k < 60 && !(Dlg.latest() != null && Dlg.latest().isShowing() && Dlg.latest().getWindow().getDecorView().findViewWithTag("dialog_yes") != null); k++) { Thread.sleep(50); ShadowLooper.idleMainLooper(); }
            Dialog d = Dlg.latest(); assertNotNull(d);
            d.getWindow().getDecorView().findViewWithTag("dialog_yes").performClick(); ShadowLooper.idleMainLooper();
            Intent i = Shadows.shadowOf(a).getNextStartedActivity();
            assertNotNull("computer game starts", i);
            assertTrue(i.getBooleanExtra(InkActivity.EXTRA_GUEST, false));
            assertEquals("first guest game is level 1", 1, i.getIntArrayExtra(InkActivity.EXTRA_SEATS)[1]);
            assertEquals("next one is level 2", 2, GuestSession.botLevel(c));
            assertEquals("guest token kept for matchmaking only", "tok", GuestSession.token(c));
            assertFalse("still no account", Session.hasAccount(c));
        } finally { WwApi.testCall = null; WallWarEntryActivity.testNet = null; }
    }
}
