package com.aftermove.game;

import static org.junit.Assert.*;
import android.content.Intent;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

/** TRACE screen, simulated (Robolectric, not a device run). */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "w891dp-h411dp-notnight-xxhdpi")
public class TraceActivityTest {
    private TraceActivity open(int players) {
        android.content.Context app = RuntimeEnvironment.getApplication();
        Points.reset(app); Wallet.reset(app); Lang.set(app, "en");
        return Robolectric.buildActivity(TraceActivity.class, new Intent(app, TraceActivity.class).putExtra("players", players)).setup().get();
    }
    @Test public void hubTileOpensBlindDriver() {
        android.content.Context app = RuntimeEnvironment.getApplication();
        Points.reset(app); Wallet.reset(app); Lang.set(app, "en");
        HubActivity h = Robolectric.buildActivity(HubActivity.class).setup().get();
        h.getWindow().getDecorView().findViewWithTag("tile4").performClick();
        Intent next = Shadows.shadowOf(h).getNextStartedActivity();
        assertNotNull(next);
        assertEquals(TraceActivity.class.getName(), next.getComponent().getClassName());
    }
    @Test public void matchesEndAndRenders() throws Exception {
        for (int n : new int[]{2, 3, 4}) {
            TraceActivity a = open(n);
            TraceActivity.Maze r = (TraceActivity.Maze) a.getWindow().getDecorView().findViewWithTag("maze");
            for (int k = 0; k < 9000 && !r.e.isOver(); k++) r.step();
            assertTrue("players " + n, r.e.isOver());
            for (int k = 0; k < 20; k++) r.step();   // extra steps never pay twice
            assertEquals("pass-and-play on one phone pays nothing (owner rule), players " + n, 0, Wallet.coins(a));
        }
        TraceActivity a = open(2);
        TraceActivity.Maze r = (TraceActivity.Maze) a.getWindow().getDecorView().findViewWithTag("maze");
        for (int k = 0; k < 60; k++) r.step();
        UiTest.save(a.getWindow().getDecorView(), 2340, 1080, "trace_play.png");
    }
}
