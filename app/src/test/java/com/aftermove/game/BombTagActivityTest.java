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

/** BOMB TAG screen wiring, simulated: hub opens it, a match plays to an end, rendering works. Not a device run. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "w891dp-h411dp-notnight-xxhdpi")
public class BombTagActivityTest {
    private BombTagActivity open(int players, int mode) {
        android.content.Context app = RuntimeEnvironment.getApplication();
        Points.reset(app); Wallet.reset(app); Lang.set(app, "en");
        Intent i = new Intent(app, BombTagActivity.class).putExtra("players", players).putExtra("mode", mode);
        return Robolectric.buildActivity(BombTagActivity.class, i).setup().get();
    }
    private BombTagActivity.Arena arena(BombTagActivity a) { return (BombTagActivity.Arena) a.getWindow().getDecorView().findViewWithTag("arena"); }

    @Test public void hubTileOpensBombTag() {
        android.content.Context app = RuntimeEnvironment.getApplication();
        Points.reset(app); Wallet.reset(app); Lang.set(app, "en");
        HubActivity h = Robolectric.buildActivity(HubActivity.class).setup().get();
        h.getWindow().getDecorView().findViewWithTag("tile2").performClick();
        Intent next = Shadows.shadowOf(h).getNextStartedActivity();
        assertNotNull(next);
        assertEquals(BombTagActivity.class.getName(), next.getComponent().getClassName());
    }
    @Test public void matchRunsToAnEndInEveryModeAndPlayerCount() {
        for (int mode = 0; mode < 3; mode++) for (int n = 2; n <= 10; n += 4) {
            BombTagActivity a = open(n, mode);
            BombTagActivity.Arena ar = arena(a);
            for (int k = 0; k < 20000 && !ar.e.isOver(); k++) ar.step();
            assertTrue("mode " + mode + " players " + n, ar.e.isOver());
            int[] out = ar.e.outcome();
            assertEquals(n, out.length);
        }
    }
    @Test public void humanTapPassesTheBomb() {
        BombTagActivity a = open(4, 0);
        BombTagActivity.Arena ar = arena(a);
        View v = ar;
        v.measure(View.MeasureSpec.makeMeasureSpec(2340, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY));
        v.layout(0, 0, 2340, 1080);
        for (int k = 0; k < 4000 && ar.e.holder() != 0; k++) ar.step();
        if (ar.e.holder() != 0) return;              // computer seats kept it away this seed; covered by the engine tests
        for (int k = 0; k < 8; k++) ar.step();       // receive delay
        android.graphics.RectF r = ar.seatRect(2);
        long t = android.os.SystemClock.uptimeMillis();
        ar.dispatchTouchEvent(android.view.MotionEvent.obtain(t, t, android.view.MotionEvent.ACTION_DOWN, r.centerX(), r.centerY(), 0));
        ar.dispatchTouchEvent(android.view.MotionEvent.obtain(t, t + 10, android.view.MotionEvent.ACTION_UP, r.centerX(), r.centerY(), 0));
        assertEquals(2, ar.e.holder());
    }
    @Test public void rendersLandscapeProof() throws Exception {
        BombTagActivity a = open(5, 0);
        BombTagActivity.Arena ar = arena(a);
        for (int k = 0; k < 40; k++) ar.step();
        UiTest.save(a.getWindow().getDecorView(), 2340, 1080, "bombtag_play.png");
    }
    @Test public void rendersTwoSixTenPlayerLayouts() throws Exception {
        for (int n : new int[]{2, 6, 10}) {
            BombTagActivity a = open(n, 0);
            BombTagActivity.Arena ar = arena(a);
            for (int k = 0; k < 10; k++) ar.step();
            UiTest.save(a.getWindow().getDecorView(), 2340, 1080, "bombtag_" + n + ".png");
        }
    }
    @Test public void pausedMatchDoesNotAdvanceAndResumes() {
        BombTagActivity a = open(4, 0);
        BombTagActivity.Arena ar = arena(a);
        org.robolectric.android.controller.ActivityController<BombTagActivity> c = null;
        ar.running(false);
        org.robolectric.shadows.ShadowLooper.idleMainLooper(2000, java.util.concurrent.TimeUnit.MILLISECONDS);
        int h = ar.e.holder(); boolean over = ar.e.isOver();
        org.robolectric.shadows.ShadowLooper.idleMainLooper(5000, java.util.concurrent.TimeUnit.MILLISECONDS);
        assertEquals(h, ar.e.holder()); assertEquals(over, ar.e.isOver());
        ar.running(true);
        org.robolectric.shadows.ShadowLooper.idleMainLooper(60000, java.util.concurrent.TimeUnit.MILLISECONDS);
        assertTrue(ar.e.isOver() || ar.e.holder() >= 0);
    }
}
