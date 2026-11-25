package com.aftermove.game;

import static org.junit.Assert.*;
import android.content.Intent;
import android.os.SystemClock;
import android.view.MotionEvent;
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

/** ROOFTOP RUMBLE screen, simulated (Robolectric, not a device run). */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "w891dp-h411dp-notnight-xxhdpi")
public class RooftopActivityTest {
    private RooftopActivity open(int players, int mode, int stage) {
        android.content.Context app = RuntimeEnvironment.getApplication();
        Points.reset(app); Wallet.reset(app); Lang.set(app, "en");
        Intent i = new Intent(app, RooftopActivity.class).putExtra("players", players).putExtra("mode", mode).putExtra("stage", stage);
        return Robolectric.buildActivity(RooftopActivity.class, i).setup().get();
    }
    private RooftopActivity.Arena arena(RooftopActivity a) { return (RooftopActivity.Arena) a.getWindow().getDecorView().findViewWithTag("arena"); }

    @Test public void hubTileOpensRooftop() {
        android.content.Context app = RuntimeEnvironment.getApplication();
        Points.reset(app); Wallet.reset(app); Lang.set(app, "en");
        HubActivity h = Robolectric.buildActivity(HubActivity.class).setup().get();
        h.getWindow().getDecorView().findViewWithTag("tile5").performClick();
        Intent next = Shadows.shadowOf(h).getNextStartedActivity();
        assertNotNull(next);
        assertEquals(RooftopActivity.class.getName(), next.getComponent().getClassName());
    }
    @Test public void stickDirectionsMap() {
        assertEquals(1, RooftopActivity.Arena.dirOf(0, -50, 10));
        assertEquals(3, RooftopActivity.Arena.dirOf(50, 0, 10));
        assertEquals(5, RooftopActivity.Arena.dirOf(0, 50, 10));
        assertEquals(7, RooftopActivity.Arena.dirOf(-50, 0, 10));
        assertEquals(0, RooftopActivity.Arena.dirOf(3, 3, 10));
    }
    @Test public void touchMovesTheHeroAndStopsOnRelease() {
        RooftopActivity a = open(4, 0, 0);
        RooftopActivity.Arena ar = arena(a);
        ar.measure(android.view.View.MeasureSpec.makeMeasureSpec(2340, android.view.View.MeasureSpec.EXACTLY), android.view.View.MeasureSpec.makeMeasureSpec(1080, android.view.View.MeasureSpec.EXACTLY)); ar.layout(0, 0, 2340, 1080);
        long t = SystemClock.uptimeMillis();
        ar.dispatchTouchEvent(MotionEvent.obtain(t, t, MotionEvent.ACTION_DOWN, 300, 600, 0));
        ar.dispatchTouchEvent(MotionEvent.obtain(t, t + 10, MotionEvent.ACTION_MOVE, 420, 600, 0));
        double x0 = ar.e.x(0);
        for (int k = 0; k < 10; k++) ar.step();
        assertTrue(ar.e.x(0) > x0);
        ar.dispatchTouchEvent(MotionEvent.obtain(t, t + 20, MotionEvent.ACTION_UP, 420, 600, 0));
        double x1 = ar.e.x(0); for (int k = 0; k < 10; k++) ar.step();
        assertEquals(x1, ar.e.x(0), 0.02);
    }
    @Test public void matchesRunToAnEndInAllStagesAndModes() throws Exception {
        int[][] cfg = {{4, 0, 0}, {4, 1, 1}, {6, 2, 2}, {2, 0, 0}};
        for (int[] c : cfg) {
            RooftopActivity a = open(c[0], c[1], c[2]);
            RooftopActivity.Arena ar = arena(a);
            for (int k = 0; k < 7000 && !ar.e.isOver(); k++) ar.step();
            assertTrue("players " + c[0] + " mode " + c[1] + " stage " + c[2], ar.e.isOver());
        }
        RooftopActivity a = open(4, 0, 1);
        RooftopActivity.Arena ar = arena(a);
        for (int k = 0; k < 120; k++) ar.step();
        UiTest.save(a.getWindow().getDecorView(), 2340, 1080, "rooftop_play.png");
    }
}
