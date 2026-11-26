package com.aftermove.game;

import android.view.View;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

/** Home on a 20:9 landscape phone: the scene must fill edge to edge. Simulated render, not a device. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class WideProofTest {
    @Config(sdk = 34, qualifiers = "w800dp-h360dp-notnight-xhdpi")
    @Test public void wide() throws Exception {
        android.content.Context app = RuntimeEnvironment.getApplication();
        Points.reset(app); Wallet.reset(app); Lang.set(app, "en");
        HubActivity a = Robolectric.buildActivity(HubActivity.class).setup().get();
        Wallet.addCoins(app, "t1", 1250); Wallet.addDiamonds(app, "t2", 7);
        View root = a.getWindow().getDecorView();
        String[] tags = {"nav_home", "nav_board", "nav_shop", "nav_more"}; String[] names = {"home", "board", "shop", "more"};
        for (int k = 0; k < 4; k++) {
            root.findViewWithTag(tags[k]).performClick(); org.robolectric.shadows.ShadowLooper.idleMainLooper(700, java.util.concurrent.TimeUnit.MILLISECONDS);
            UiTest.save(root, 2400, 1080, "wide_" + names[k] + ".png");
        }
        UiTest.save(root, 2400, 1080, "home_wide.png");
    }
}
