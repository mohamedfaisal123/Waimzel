package com.aftermove.game;

import static org.junit.Assert.*;
import android.content.Intent;
import org.json.JSONObject;
import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

/** Session recovery on the phone. Simulation only (Robolectric, not a device, no real network). */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "w780dp-h360dp-notnight-xxhdpi")
public class SessionRecoveryTest {
    @After public void tearDown() { WwApi.testCall = null; ResumeMatch.test = null; }
    private static JSONObject j(String s) { try { return new JSONObject(s); } catch (Exception e) { throw new RuntimeException(e); } }

    @Test public void lostConnectionShowsReconnectingKeepsTheMatchAndRecovers() {
        android.content.Context c = RuntimeEnvironment.getApplication(); Lang.set(c, "en"); Wallet.reset(c);
        WwApi.testCall = (m, p) -> j("{\"error\":\"network\"}");
        OnlineInkActivity a = Robolectric.buildActivity(OnlineInkActivity.class, new Intent(c, OnlineInkActivity.class).putExtra(OnlineInkActivity.EXTRA_CODE, "ABC234")).setup().get();
        for (int i = 0; i < 12; i++) a.onPoll(j("{\"error\":\"network\"}"));       // far more than the old 4-failure limit
        assertFalse("the screen stays", a.isFinishing());
        assertTrue("RECONNECTING is shown", Overlay.isShowing(a));
        a.onPoll(j("{\"seat\":0,\"ver\":3,\"status\":\"playing\",\"state\":" + OnlineWwTest.SERVER_STATE + "}"));
        assertFalse("the overlay goes away when the server answers", Overlay.isShowing(a));
        assertFalse(a.isFinishing());
    }

    @Test public void homeOffersToResumeARunningMatch() {
        android.content.Context c = RuntimeEnvironment.getApplication(); Lang.set(c, "en"); Wallet.reset(c);
        ResumeMatch.test = () -> j("{\"code\":\"ABC234\",\"seat\":1,\"status\":\"playing\"}");
        android.app.Activity a = Robolectric.buildActivity(HubActivity.class).setup().get();
        for (int k = 0; k < 40 && Dlg.latest() == null; k++) { try { Thread.sleep(50); } catch (Exception e) { } ShadowLooper.idleMainLooper(); }
        android.app.Dialog d = Dlg.latest(); assertNotNull("a resume question is shown", d); assertTrue(d.isShowing());
    }
}
