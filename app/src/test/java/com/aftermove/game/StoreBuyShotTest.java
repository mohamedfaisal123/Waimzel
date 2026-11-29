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

/** Store page with the Home ad card on screen: the Buy button must not be covered by it (simulation only). */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "w780dp-h360dp-xxhdpi")
public class StoreBuyShotTest {
    private void run(String lang) throws Exception {
        Application a = RuntimeEnvironment.getApplication(); Wallet.reset(a); Lang.set(a, lang); Session.reset(a);
        Ads.testPlaceholder = true;
        try {
            HubActivity h = Robolectric.buildActivity(HubActivity.class, new Intent(a, HubActivity.class)).setup().get(); ShadowLooper.idleMainLooper();
            View root = h.getWindow().getDecorView();
            root.findViewWithTag("nav_shop").performClick(); ShadowLooper.idleMainLooper();
            // preview an outfit that is not owned so the Buy button shows
            for (int id = 1; id < 20; id++) if (!Outfits.owned(a, id) && Outfits.price(id) > 0) { View c = root.findViewWithTag("outfit" + id); if (c != null) { c.performClick(); ShadowLooper.idleMainLooper(); break; } }
            UiTest.save(root, 2340, 1080, "store_buy_" + lang + "_after.png");
            View buy = root.findViewWithTag("buy_button"), ad = root.findViewWithTag("ad_card");
            int[] b = new int[2], d = new int[2]; buy.getLocationInWindow(b); ad.getLocationInWindow(d);
            System.out.println("BUYAD " + lang + " buy=" + b[0] + "," + b[1] + "," + buy.getWidth() + "x" + buy.getHeight() + " vis=" + buy.getVisibility() + " ad=" + d[0] + "," + d[1] + "," + ad.getWidth() + "x" + ad.getHeight());
            assertEquals(View.VISIBLE, buy.getVisibility());
            boolean overlap = b[0] < d[0] + ad.getWidth() && d[0] < b[0] + buy.getWidth() && b[1] < d[1] + ad.getHeight() && d[1] < b[1] + buy.getHeight();
            assertFalse("buy covered by ad", overlap);
        } finally { Ads.testPlaceholder = false; }
    }
    @Test public void english() throws Exception { run("en"); }
}
