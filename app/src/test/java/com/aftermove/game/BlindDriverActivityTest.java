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

/** BLIND DRIVER screen, simulated (Robolectric, not a device run). */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "w891dp-h411dp-notnight-xxhdpi")
public class BlindDriverActivityTest {
    private BlindDriverActivity open(int players) {
        android.content.Context app = RuntimeEnvironment.getApplication();
        Points.reset(app); Wallet.reset(app); Lang.set(app, "en");
        return Robolectric.buildActivity(BlindDriverActivity.class, new Intent(app, BlindDriverActivity.class).putExtra("players", players)).setup().get();
    }
    @Test public void hubTileOpensBlindDriver() {
        android.content.Context app = RuntimeEnvironment.getApplication();
        Points.reset(app); Wallet.reset(app); Lang.set(app, "en");
        HubActivity h = Robolectric.buildActivity(HubActivity.class).setup().get();
        h.getWindow().getDecorView().findViewWithTag("tile7").performClick();
        Intent next = Shadows.shadowOf(h).getNextStartedActivity();
        assertNotNull(next);
        assertEquals(BlindDriverActivity.class.getName(), next.getComponent().getClassName());
    }
    @Test public void matchesEndAndRenders() throws Exception {
        for (int n : new int[]{2, 3, 4}) {
            BlindDriverActivity a = open(n);
            BlindDriverActivity.Road r = (BlindDriverActivity.Road) a.getWindow().getDecorView().findViewWithTag("road");
            for (int k = 0; k < 8000 && !r.e.isOver(); k++) r.step();
            assertTrue("players " + n, r.e.isOver());
            for (int k = 0; k < 20; k++) r.step();   // extra steps never pay twice
            assertEquals("pass-and-play on one phone pays nothing (owner rule), players " + n, 0, Wallet.coins(a));
        }
        BlindDriverActivity a = open(2);
        BlindDriverActivity.Road r = (BlindDriverActivity.Road) a.getWindow().getDecorView().findViewWithTag("road");
        for (int k = 0; k < 60; k++) r.step();
        UiTest.save(a.getWindow().getDecorView(), 2340, 1080, "blinddriver_play.png");
    }
}
