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
    private void render(String tag, int w, int h) throws Exception {
        android.content.Context app = RuntimeEnvironment.getApplication();
        Points.reset(app); Wallet.reset(app); Lang.set(app, "en");
        HubActivity a = Robolectric.buildActivity(HubActivity.class).setup().get();
        Wallet.seedCoins(app, "t1", 1250); Wallet.seedDiamonds(app, "t2", 7);
        View root = a.getWindow().getDecorView();
        String[] tags = {"nav_home", "nav_board", "nav_shop", "nav_more"}; String[] names = {"home", "board", "shop", "more"};
        for (int k = 0; k < 4; k++) {
            root.findViewWithTag(tags[k]).performClick(); org.robolectric.shadows.ShadowLooper.idleMainLooper(700, java.util.concurrent.TimeUnit.MILLISECONDS);
            UiTest.save(root, w, h, "prev_" + tag + "_" + names[k] + ".png");
        }
    }
    @Config(sdk = 34, qualifiers = "w800dp-h360dp-notnight-xxhdpi") @Test public void r20x9() throws Exception { render("20x9", 2400, 1080); }
    @Config(sdk = 34, qualifiers = "w640dp-h360dp-notnight-xxhdpi") @Test public void r16x9() throws Exception { render("16x9", 1920, 1080); }
    @Config(sdk = 34, qualifiers = "w480dp-h360dp-notnight-xxhdpi") @Test public void r4x3() throws Exception { render("4x3", 1440, 1080); }
    @Config(sdk = 34, qualifiers = "w780dp-h360dp-notnight-xxhdpi") @Test public void r195() throws Exception { render("195x9", 2340, 1080); }
}
