package com.aftermove.game;

import android.view.View;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

/** Simulation only (Robolectric), not a device: Home rendered at the aspect ratio of the owner's screenshot (1280x574). */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class HomeAspectTest {
    @Config(sdk = 34, qualifiers = "w803dp-h360dp-notnight-xxhdpi")
    @Test public void home() throws Exception {
        android.content.Context app = RuntimeEnvironment.getApplication();
        Points.reset(app); Wallet.reset(app); Lang.set(app, "en");
        app.getSharedPreferences("waimzel_outfit", android.content.Context.MODE_PRIVATE).edit().clear().commit();
        HubActivity a = Robolectric.buildActivity(HubActivity.class).setup().get();
        View root = a.getWindow().getDecorView();
        UiTest.save(root, 2409, 1080, "home_aspect.png");
    }
}
