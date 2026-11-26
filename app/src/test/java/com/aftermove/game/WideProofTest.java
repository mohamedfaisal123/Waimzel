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
        UiTest.save(a.getWindow().getDecorView(), 2400, 1080, "home_wide.png");
    }
}
