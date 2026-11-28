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

/** Renders the whole Shop page (with the shared top bar and tab bar) on a compact landscape phone. Simulated render, not a device. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class ShopProofTest {
    @Config(sdk = 34, qualifiers = "w640dp-h360dp-notnight-xhdpi")
    @Test public void shop() throws Exception {
        android.content.Context app = RuntimeEnvironment.getApplication();
        Points.reset(app); Wallet.reset(app); Lang.set(app, "en");
        app.getSharedPreferences("waimzel_outfit", android.content.Context.MODE_PRIVATE).edit().clear().commit();
        Wallet.seedCoins(app, "t1", 1250); Wallet.seedDiamonds(app, "t2", 7);
        HubActivity a = Robolectric.buildActivity(HubActivity.class).setup().get();
        View root = a.getWindow().getDecorView();
        root.findViewWithTag("nav_shop").performClick(); ShadowLooper.idleMainLooper(600, java.util.concurrent.TimeUnit.MILLISECONDS);
        ShadowLooper.idleMainLooper(600, java.util.concurrent.TimeUnit.MILLISECONDS); root.findViewWithTag("outfit19").performClick();
        UiTest.save(root, 1280, 720, "shop_outfits_full.png");
        root.findViewWithTag("tab_dances").performClick(); ShadowLooper.idleMainLooper(600, java.util.concurrent.TimeUnit.MILLISECONDS);
        UiTest.save(root, 1280, 720, "shop_emotes_full.png");
        root.findViewWithTag("tab_featured").performClick(); root.findViewWithTag("outfit20").performClick();
        UiTest.save(root, 1280, 720, "shop_featured_full.png");
    }
}
