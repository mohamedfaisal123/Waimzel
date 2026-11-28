package com.aftermove.game;

import static org.junit.Assert.*;
import android.view.View;
import java.util.concurrent.TimeUnit;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

/** Renders for the Home and Shop layout requests. Simulation only (Robolectric), not a device. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "w780dp-h360dp-xxhdpi")
public class UiProofTest {
    @Test public void homeAndShopRenders() throws Exception {
        android.content.Context app = RuntimeEnvironment.getApplication();
        Points.reset(app); Lang.set(app, "en"); Wallet.reset(app); assertTrue(Wallet.seedCoins(app, "test-fund", 5000));
        HubActivity a = Robolectric.buildActivity(HubActivity.class).setup().get();
        View root = a.getWindow().getDecorView();
        assertNull("wordmark removed from Home", root.findViewWithTag("wordmark"));
        int cm = a.getWindow().getAttributes().layoutInDisplayCutoutMode; assertTrue("draws into the camera cutout (short edges or always), mode " + cm, cm == 1 || cm == 3);
        ShadowLooper.idleMainLooper(300, TimeUnit.MILLISECONDS); UiTest.save(root, 2340, 1080, "ui_home.png");
        root.findViewWithTag("nav_shop").performClick(); ShadowLooper.idleMainLooper(700, TimeUnit.MILLISECONDS);
        UiTest.save(root, 2340, 1080, "ui_shop.png"); ShadowLooper.idleMainLooper(300, TimeUnit.MILLISECONDS); UiTest.save(root, 2340, 1080, "ui_shop.png");
        for (String pg : new String[]{"board", "more"}) {
            root.findViewWithTag("nav_" + pg).performClick(); ShadowLooper.idleMainLooper(700, TimeUnit.MILLISECONDS);
            UiTest.save(root, 2340, 1080, "ui_" + pg + ".png"); ShadowLooper.idleMainLooper(300, TimeUnit.MILLISECONDS); UiTest.save(root, 2340, 1080, "ui_" + pg + ".png");
        }
    }
}
