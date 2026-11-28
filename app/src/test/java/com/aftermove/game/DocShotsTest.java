package com.aftermove.game;

import static org.junit.Assert.*;
import android.view.View;
import android.widget.HorizontalScrollView;
import java.util.concurrent.TimeUnit;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

/** Documentation renders for the four fixes. Simulation only (Robolectric), not a device. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "w780dp-h360dp-notnight-xxhdpi")
public class DocShotsTest {
    @Test public void scrollKeptAndDialogs() throws Exception {
        android.content.Context app = RuntimeEnvironment.getApplication();
        app.getSharedPreferences("waimzel_outfit", android.content.Context.MODE_PRIVATE).edit().clear().commit();
        Points.reset(app); Lang.set(app, "en"); Wallet.reset(app); assertTrue(Wallet.seedCoins(app, "test-fund", 5000));
        HubActivity a = Robolectric.buildActivity(HubActivity.class).setup().get();
        View root = a.getWindow().getDecorView();
        root.findViewWithTag("nav_shop").performClick(); ShadowLooper.idleMainLooper(600, TimeUnit.MILLISECONDS);
        ShadowLooper.idleMainLooper(300, TimeUnit.MILLISECONDS); UiTest.save(root, 2340, 1080, "doc_shop_0.png"); ShadowLooper.idleMainLooper(300, TimeUnit.MILLISECONDS); UiTest.save(root, 2340, 1080, "doc_shop_0.png");
        HorizontalScrollView sv = (HorizontalScrollView) root.findViewWithTag("store_scroll");
        View far = root.findViewWithTag("outfit14");
        int max = sv.getChildAt(0).getWidth() - sv.getWidth(); System.out.println("MAX " + max + " left " + far.getLeft()); sv.scrollTo(max / 2, 0); ShadowLooper.idleMainLooper(100, TimeUnit.MILLISECONDS);
        int before = sv.getScrollX();
        UiTest.save(root, 2340, 1080, "doc_scroll_before.png");
        far.performClick(); ShadowLooper.idleMainLooper(300, TimeUnit.MILLISECONDS);
        int after = sv.getScrollX();
        UiTest.save(root, 2340, 1080, "doc_scroll_after.png");
        System.out.println("SCROLL before=" + before + " after=" + after);
        assertTrue("scroll must have moved away from 0", before > 0);
        assertEquals(before, after);
        root.findViewWithTag("buy_button").performClick();
        android.app.Dialog d = Dlg.latest(); assertNotNull(Dlg.find(d, "dialog_boy"));
        UiTest.save(d.getWindow().getDecorView(), 1560, 780, "doc_dialog_buy.png");
        d.dismiss();
        root.findViewWithTag("mail").performClick();
        UiTest.save(Dlg.latest().getWindow().getDecorView(), 1200, 640, "doc_dialog_mail.png");
    }
}
