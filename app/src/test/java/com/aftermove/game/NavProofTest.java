package com.aftermove.game;

import android.view.View;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

/** Renders Home, Leaderboard, Shop and More with the shared tab bar. Simulated render, not a device. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class NavProofTest {
    @Config(sdk = 34, qualifiers = "w780dp-h360dp-notnight-xxhdpi")
    @Test public void fourScreens() throws Exception {
        android.content.Context app = RuntimeEnvironment.getApplication();
        Points.reset(app); Wallet.reset(app); Lang.set(app, "en");
        app.getSharedPreferences("waimzel_outfit", android.content.Context.MODE_PRIVATE).edit().clear().commit();
        Wallet.seedCoins(app, "t1", 1250); Wallet.seedDiamonds(app, "t2", 7);
        HubActivity a = Robolectric.buildActivity(HubActivity.class).setup().get();
        View root = a.getWindow().getDecorView();
        String[] tags = {"nav_home", "nav_board", "nav_shop", "nav_more"}; String[] names = {"home", "board", "shop", "more"};
        // visit every page first so the order of visits cannot change what the bar looks like
        for (int k = 0; k < 4; k++) {
            root.findViewWithTag(tags[k]).performClick(); ShadowLooper.idleMainLooper(700, java.util.concurrent.TimeUnit.MILLISECONDS);
            UiTest.save(root, 2340, 1080, "nav4_" + names[k] + ".png");
        }
    }
}
