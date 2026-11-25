package com.aftermove.game;

import static org.junit.Assert.*;
import android.content.Intent;
import android.view.View;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;
import java.util.concurrent.TimeUnit;

/** COURT 404 screen, simulated (Robolectric, not a device run). */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "w891dp-h411dp-notnight-xxhdpi")
public class Court404ActivityTest {
    private Court404Activity open(int players) {
        android.content.Context app = RuntimeEnvironment.getApplication();
        Points.reset(app); Wallet.reset(app); Lang.set(app, "en");
        return Robolectric.buildActivity(Court404Activity.class, new Intent(app, Court404Activity.class).putExtra("players", players)).setup().get();
    }
    private View tag(Court404Activity a, String t) { return a.getWindow().getDecorView().findViewWithTag(t); }

    @Test public void hubTileOpensCourt() {
        android.content.Context app = RuntimeEnvironment.getApplication();
        Points.reset(app); Wallet.reset(app); Lang.set(app, "en");
        HubActivity h = Robolectric.buildActivity(HubActivity.class).setup().get();
        h.getWindow().getDecorView().findViewWithTag("tile6").performClick();
        Intent next = Shadows.shadowOf(h).getNextStartedActivity();
        assertNotNull(next);
        assertEquals(Court404Activity.class.getName(), next.getComponent().getClassName());
    }

    @Test public void humanPlaysWholeCourtToAResult() throws Exception {
        boolean saved = false;
        for (int n : new int[]{3, 5, 8}) {
            Court404Activity a = open(n);
            int guard = 0;
            while (!a.e.isOver() && guard++ < 400) {
                if (n == 5 && tag(a, "card0") != null && tag(a, "card1") != null && !saved) { saved = true; assertNotNull(tag(a, "end")); UiTest.save(a.getWindow().getDecorView(), 2340, 1080, "court404_cards.png"); }
                // act on whatever my seat can do this moment, then let time pass
                for (String t : new String[]{"card0", "t0", "v1", "b_none", "continue"}) { View v = tag(a, t); if (v != null) { v.performClick(); break; } }
                ShadowLooper.idleMainLooper(4000, TimeUnit.MILLISECONDS);
                if (n == 5 && guard == 14) UiTest.save(a.getWindow().getDecorView(), 2340, 1080, "court404_play.png");
            }
            assertTrue("players " + n, a.e.isOver());
            assertNotNull(tag(a, "new"));
        }
    }
}
