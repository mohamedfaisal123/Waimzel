package com.aftermove.game;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

/** Renders the new home screen on a normal and a compact phone, with some wallet balance. Simulated render, not a device. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class HomeProofTest {
    private void shot(String name, int w, int h) throws Exception {
        android.content.Context app = RuntimeEnvironment.getApplication();
        Points.reset(app); Wallet.reset(app); Lang.set(app, "en");
        Wallet.addCoins(app, "t1", 1250); Wallet.addDiamonds(app, "t2", 7);
        HubActivity a = Robolectric.buildActivity(HubActivity.class).setup().get();
        UiTest.save(a.getWindow().getDecorView(), w, h, name);
    }
    @Config(sdk = 34, qualifiers = "w411dp-h891dp-notnight-xxhdpi")
    @Test public void normal() throws Exception { shot("home_normal.png", 1080, 2340); }
    @Config(sdk = 34, qualifiers = "w360dp-h640dp-notnight-xhdpi")
    @Test public void compact() throws Exception { shot("home_compact.png", 720, 1280); }
}
