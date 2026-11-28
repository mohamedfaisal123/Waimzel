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

/** CASE ZERO screen wiring, simulated (Robolectric, not a device run). */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "w891dp-h411dp-notnight-xxhdpi")
public class CaseZeroActivityTest {
    private CaseZeroActivity open(int players) {
        android.content.Context app = RuntimeEnvironment.getApplication();
        Points.reset(app); Wallet.reset(app); Lang.set(app, "en");
        return Robolectric.buildActivity(CaseZeroActivity.class, new Intent(app, CaseZeroActivity.class).putExtra("players", players).putExtra("seed", 12345L)).setup().get();
    }
    private View tag(CaseZeroActivity a, String t) { return a.getWindow().getDecorView().findViewWithTag(t); }

    @Test public void hubTileOpensCaseZero() {
        android.content.Context app = RuntimeEnvironment.getApplication();
        Points.reset(app); Wallet.reset(app); Lang.set(app, "en");
        HubActivity h = Robolectric.buildActivity(HubActivity.class).setup().get();
        h.getWindow().getDecorView().findViewWithTag("tile3").performClick();
        Intent next = Shadows.shadowOf(h).getNextStartedActivity();
        assertNotNull(next);
        assertEquals(CaseZeroActivity.class.getName(), next.getComponent().getClassName());
    }

    @Test public void humanPlaysAllFourPhasesToAResult() throws Exception {
        for (int n : new int[]{4, 6, 10}) {
            CaseZeroActivity a = open(n);
            assertEquals(0, a.e.phase());
            if (n == 6) UiTest.save(a.getWindow().getDecorView(), 2340, 1080, "casezero_p1.png");
            tag(a, "share").performClick();
            assertTrue(a.e.isRevealed(0));
            ShadowLooper.idleMainLooper(46000, TimeUnit.MILLISECONDS);
            assertEquals(1, a.e.phase());
            if (n == 6) UiTest.save(a.getWindow().getDecorView(), 2340, 1080, "casezero_p2.png");
            View ask = null; for (int s = 1; s < n && ask == null; s++) ask = tag(a, "ask" + s);
            if (ask != null) { ask.performClick(); assertEquals(1, a.e.asksUsed(0)); }
            ShadowLooper.idleMainLooper(91000, TimeUnit.MILLISECONDS);
            assertEquals(2, a.e.phase());
            for (int l = 0; l < 5; l++) tag(a, "event" + l).performClick();
            if (n == 6) UiTest.save(a.getWindow().getDecorView(), 2340, 1080, "casezero_p3.png");
            tag(a, "submit").performClick();
            assertTrue(a.e.hasSubmittedOrder(0));
            ShadowLooper.idleMainLooper(3000, TimeUnit.MILLISECONDS);
            assertEquals(3, a.e.phase());
            tag(a, "vote1").performClick();
            assertTrue(a.e.hasVoted(0));
            ShadowLooper.idleMainLooper(31000, TimeUnit.MILLISECONDS);
            assertTrue(a.e.isOver());
            if (n == 6) UiTest.save(a.getWindow().getDecorView(), 2340, 1080, "casezero_result.png");
            assertNotNull(tag(a, "new"));
            tag(a, "new").performClick();
            assertEquals(0, a.e.phase());
        }
    }
}
