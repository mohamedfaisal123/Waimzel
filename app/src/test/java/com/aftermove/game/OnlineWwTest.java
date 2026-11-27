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
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

/** Online Wall War client: server JSON maps to the engine state, guests are told an account is needed, a missing session ends in a plain message. Simulation only, no network. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "w780dp-h360dp-notnight-xxhdpi")
public class OnlineWwTest {
    static final String SERVER_STATE = "{\"players\":2,\"template\":3,\"cols\":11,\"rows\":7,\"h\":[[0,0,0,0,0,0,0,0],[0,0,0,5,5,0,0,0],[0,0,0,0,0,0,0,0],[0,0,0,0,0,0,0,0],[0,0,0,0,0,0,0,0],[0,0,0,0,0,0,0,0],[0,0,0,0,0,0,0,0],[0,0,0,0,0,0,0,0],[0,0,0,0,0,0,0,0],[0,0,0,5,5,0,0,0],[0,0,0,0,0,0,0,0]],\"v\":[[0,0,0,0,0,0,0],[0,0,0,0,0,0,0],[0,0,0,0,0,0,0],[0,0,0,0,0,0,0],[0,5,0,0,0,5,0],[0,0,0,0,0,0,0],[0,0,0,0,0,0,0],[0,5,0,0,0,5,0],[0,0,0,0,0,0,0],[0,0,0,0,0,0,0],[0,0,0,0,0,0,0],[0,0,0,0,0,0,0]],\"pos\":[[0,2],[10,3]],\"walls\":[10,10],\"placed\":1,\"first\":0,\"winner\":-1,\"maxWalls\":10}";

    @Test public void serverStateBecomesEngineState() throws Exception {
        InkGame.State s = WwApi.toState(new JSONObject(SERVER_STATE));
        assertNotNull(s);
        assertEquals(2, s.players); assertEquals(3, s.template);
        assertEquals(1, s.placed); assertEquals(-1, s.winner);
        assertEquals(1, s.placer());
        assertEquals(1, InkGame.legalActions(s).size() > 0 ? 1 : 0);
        assertNull("malformed data is refused", WwApi.toState(new JSONObject("{\"template\":1}")));
    }

    @Test public void guestOnlinePlayAsksForAnAccountAndStartsNothing() {
        android.content.Context c = RuntimeEnvironment.getApplication(); Lang.set(c, "en"); Session.reset(c);
        WallWarEntryActivity a = Robolectric.buildActivity(WallWarEntryActivity.class).setup().get();
        a.findViewById(android.R.id.content).findViewWithTag("mode_online").performClick();
        a.findViewById(android.R.id.content).findViewWithTag("play").performClick();
        ShadowLooper.idleMainLooper();
        assertNull("no online screen for a guest", Shadows.shadowOf(a).getNextStartedActivity());
        Dialog d = Dlg.latest(); assertNotNull(d); assertTrue(d.isShowing());
    }

    @Test public void missingSessionEndsWithAMessageNotAHang() throws Exception {
        android.content.Context c = RuntimeEnvironment.getApplication(); Lang.set(c, "en"); Session.reset(c);
        Intent i = new Intent(c, OnlineInkActivity.class).putExtra(OnlineInkActivity.EXTRA_CODE, "ABC234");
        OnlineInkActivity a = Robolectric.buildActivity(OnlineInkActivity.class, i).setup().get();
        for (int k = 0; k < 40 && !Overlay.isShowing(a); k++) { Thread.sleep(50); ShadowLooper.idleMainLooper(); }
        assertTrue("an explanation is shown", Overlay.isShowing(a));
    }

    /** The bug Mohamed saw on a phone: every 1.5 s poll wiped the wall or piece being lined up, so Confirm found nothing and he had to try 7 to 10 times. Simulation only. */
    @Test public void pollingDoesNotEraseThePreviewTheMoverIsLiningUp() throws Exception {
        android.content.Context c = RuntimeEnvironment.getApplication(); Lang.set(c, "en"); Session.reset(c);
        Intent i = new Intent(c, OnlineInkActivity.class).putExtra(OnlineInkActivity.EXTRA_CODE, "ABC234");
        OnlineInkActivity a = Robolectric.buildActivity(OnlineInkActivity.class, i).setup().get();
        JSONObject r = new JSONObject().put("seat", 1).put("ver", 3).put("status", "playing").put("state", new JSONObject(SERVER_STATE));
        for (String f : new String[]{"stopped", "finished"}) { java.lang.reflect.Field fl = OnlineInkActivity.class.getDeclaredField(f); fl.setAccessible(true); fl.setBoolean(a, false); }   // the sign-in-less start already ended itself
        Overlay.dismiss(a);
        a.onPoll(r);
        assertEquals(1, a.seat);
        a.board.setPreviewForTest(5);
        for (int k = 0; k < 6; k++) a.onPoll(r);          // six polls with nothing new from the server
        assertEquals("the preview survives polls", 5, a.board.preview());
    }
}
