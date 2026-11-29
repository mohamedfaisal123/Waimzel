package com.aftermove.game;

import android.app.Application;
import android.content.Intent;
import android.view.View;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;
import static org.junit.Assert.*;

/** Arabic pictures of Settings (signed in) and the Store, and the Home swipe direction (simulation only). */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "ar-w780dp-h360dp-xxhdpi")
public class Rtl5ShotTest {
    private Application setup() { Application a = RuntimeEnvironment.getApplication(); Wallet.reset(a); Lang.set(a, "ar"); Session.reset(a); return a; }
    @Test public void settings() throws Exception {
        Application a = setup(); Session.setAccount(a, "acct1");
        SettingsActivity s = Robolectric.buildActivity(SettingsActivity.class, new Intent(a, SettingsActivity.class)).setup().get(); ShadowLooper.idleMainLooper();
        UiTest.save(s.getWindow().getDecorView(), 2340, 1080, "rtl5_settings_ar_" + System.getProperty("shot", "after") + ".png");
    }
    @Test public void store() throws Exception {
        Application a = setup(); Ads.testPlaceholder = true;
        try {
            HubActivity h = Robolectric.buildActivity(HubActivity.class, new Intent(a, HubActivity.class)).setup().get(); ShadowLooper.idleMainLooper();
            View root = h.getWindow().getDecorView(); root.findViewWithTag("nav_shop").performClick(); ShadowLooper.idleMainLooper();
            UiTest.save(root, 2340, 1080, "rtl5_store_ar_" + System.getProperty("shot", "after") + ".png");
        } finally { Ads.testPlaceholder = false; }
    }

    @Test public void swipeFlips() {
        Application a = setup();
        HubActivity h = Robolectric.buildActivity(HubActivity.class, new Intent(a, HubActivity.class)).setup().get(); ShadowLooper.idleMainLooper();
        View pages = h.getWindow().getDecorView().findViewWithTag("pages");
        float x0 = pages.getWidth() * .25f, x1 = pages.getWidth() * .85f;
        assertEquals(0, h.pageForTest());
        h.swipeForTest(x0, 6, x1, 6); ShadowLooper.idleMainLooper(400, java.util.concurrent.TimeUnit.MILLISECONDS);   // finger moves right: in Arabic that is the next tab
        assertEquals("Arabic: finger right goes to the next tab", 1, h.pageForTest());
        h.swipeForTest(x1, 6, x0, 6); ShadowLooper.idleMainLooper(400, java.util.concurrent.TimeUnit.MILLISECONDS);
        assertEquals("Arabic: finger left goes back", 0, h.pageForTest());
    }
}
