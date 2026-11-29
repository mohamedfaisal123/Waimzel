package com.aftermove.game;

import android.view.View;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

/** Renders the bottom bar with each of the four tabs active (simulation only, not a device). */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "w891dp-h411dp-notnight-xxhdpi")
public class NavShotTest {
    @Test public void tabs() throws Exception {
        String[] tg = {"nav_home", "nav_board", "nav_shop", "nav_more"};
        String pre = "nav_after";
        for (int i = 0; i < 4; i++) {
            android.content.Context app = RuntimeEnvironment.getApplication();
            Points.reset(app); Wallet.reset(app); Lang.set(app, "en");
            HubActivity a = Robolectric.buildActivity(HubActivity.class).setup().get();
            View t = a.getWindow().getDecorView().findViewWithTag(tg[i]); if (i > 0) t.performClick();
            org.robolectric.shadows.ShadowLooper.idleMainLooper(1000, java.util.concurrent.TimeUnit.MILLISECONDS);
            UiTest.save(a.getWindow().getDecorView(), 2340, 1080, pre + "_" + i + ".png");
        }
    }
}
