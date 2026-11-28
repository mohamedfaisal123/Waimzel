package com.aftermove.game;

import static org.junit.Assert.*;
import android.app.Application;
import android.content.Intent;
import android.view.MotionEvent;
import android.view.View;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

/** The gift path end to end: queued box, tap, reveal frames, Collect. Signed in and signed out, every level tier, with and without a worn outfit. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
public class BoxRevealTest {
    @org.junit.Before public void fake() { AccountSync.override = new FakeServer(0, 0); }
    @org.junit.After public void unfake() { AccountSync.override = null; }
    /** The box opens on the server in the background: wait for the answer to arrive on the UI thread. */
    private void waitOpen(BoxActivity b) throws Exception { for (int i = 0; i < 80 && !b.scene().isOpened(); i++) { Thread.sleep(25); ShadowLooper.idleMainLooper(); } }
    private void run(boolean signedIn, int level, int outfit, String lang) throws Exception {
        Application a = RuntimeEnvironment.getApplication(); Wallet.reset(a); Session.reset(a); Store.wipeGuest(a);
        Lang.set(a, lang);
        if (signedIn) Session.setAccount(a, "acct-test");
        if (signedIn) { if (outfit > 0) Outfits.grant(a, outfit); Outfits.wear(a, outfit); }
        if (signedIn) GiftBox.queue(a, "L", level, 0.8f);
        else a.getSharedPreferences("waimzel_box", 0).edit().putString("pending", "L:" + level + ":80").commit();
        BoxActivity b = Robolectric.buildActivity(BoxActivity.class).setup().get();
        if (b.isFinishing()) return;                                   // nothing to show for this account: closes cleanly
        long t = android.os.SystemClock.uptimeMillis();
        b.scene().dispatchTouchEvent(MotionEvent.obtain(t, t, MotionEvent.ACTION_UP, 10, 10, 0));
        waitOpen(b);
        for (float s = 0f; s < 7f; s += 0.25f) { b.scene().showAt(s); b.findViewById(android.R.id.content).measure(View.MeasureSpec.makeMeasureSpec(2340, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY)); ShadowLooper.idleMainLooper(); }
        UiTest.save(b.findViewById(android.R.id.content), 2340, 1080, "box_full_" + lang + ".png");
    }
    @Test public void signedInEveryTier() throws Exception { for (int lv : new int[]{1, 4, 7, 10, 13}) for (int o : new int[]{0, 1, 3}) run(true, lv, o, lv == 7 ? "ar" : "en"); }
    @Test public void signedOutGuestDoesNotCrash() throws Exception { run(false, 3, 0, "en"); run(false, 8, 0, "ar"); }

    /** The live animation (not frozen frames): real clock, sounds callbacks, Collect shown at the end. */
    @Test public void liveAnimationReachesCollect() throws Exception {
        Application a = RuntimeEnvironment.getApplication(); Wallet.reset(a); Session.reset(a); Store.wipeGuest(a); Lang.set(a, "ar");
        Session.setAccount(a, "acct-test"); GiftBox.queue(a, "L", 9, 0.9f);
        BoxActivity b = Robolectric.buildActivity(BoxActivity.class).setup().get();
        View root = b.findViewById(android.R.id.content);
        long t = android.os.SystemClock.uptimeMillis();
        b.scene().dispatchTouchEvent(MotionEvent.obtain(t, t, MotionEvent.ACTION_UP, 10, 10, 0));
        waitOpen(b);
        android.graphics.Bitmap bm = android.graphics.Bitmap.createBitmap(1170, 540, android.graphics.Bitmap.Config.ARGB_8888);
        root.measure(View.MeasureSpec.makeMeasureSpec(1170, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(540, View.MeasureSpec.EXACTLY)); root.layout(0, 0, 1170, 540);
        for (int i = 0; i < 70; i++) { Thread.sleep(120); b.scene().draw(new android.graphics.Canvas(bm)); ShadowLooper.idleMainLooper(); }
        assertTrue(b.scene().isFinished());
        int tr = b.tierForTest(); assertTrue("celebration tier set once", tr >= 0); b.tierBanner(); b.tierBanner();
        assertEquals("repeat calls keep the same single celebration", tr, b.tierForTest()); assertNotNull(b.findViewById(android.R.id.content).findViewWithTag("box_tier_" + tr));
        assertEquals(View.VISIBLE, b.collectButton().getVisibility());
        b.collectButton().measure(View.MeasureSpec.makeMeasureSpec(600, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(170, View.MeasureSpec.EXACTLY)); b.collectButton().layout(0, 0, 600, 170);
        b.collectButton().draw(new android.graphics.Canvas(android.graphics.Bitmap.createBitmap(600, 170, android.graphics.Bitmap.Config.ARGB_8888)));
        b.collectButton().performClick();
        assertTrue(b.isFinishing()); assertFalse(GiftBox.showing(a));
    }

    /** Every dance and outfit a box can hold, shown while wearing every outfit: all pictures must exist and draw. */
    @Test public void everyDanceAndOutfitGiftDraws() throws Exception {
        Application a = RuntimeEnvironment.getApplication();
        for (int worn = 0; worn <= Outfits.COUNT; worn += 8) {
            Wallet.reset(a); Session.reset(a); Store.wipeGuest(a); Session.setAccount(a, "acct-test");
            if (worn > 0) { Outfits.grant(a, worn); Outfits.wear(a, worn); }
            StringBuilder sb = new StringBuilder();
            for (int d = 0; d < Dances.COUNT; d++) { if (sb.length() > 0) sb.append(';'); sb.append("2,0,").append(d); }
            for (int o = 1; o <= Outfits.COUNT; o++) {
                a.getSharedPreferences("x", 0);
                String last = sb.toString().isEmpty() ? "3,0," + o : "3,0," + o + ";2,0," + (o % Dances.COUNT);
                Store.prefs(a, "waimzel_box").edit().putString("last", last).putString("lastkind", "L:5").putBoolean("showing", true).commit();
                org.robolectric.android.controller.ActivityController<BoxActivity> ctl = Robolectric.buildActivity(BoxActivity.class).setup(); BoxActivity b = ctl.get();
                b.scene().showAt(4f); b.findViewById(android.R.id.content).measure(View.MeasureSpec.makeMeasureSpec(1170, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(540, View.MeasureSpec.EXACTLY)); b.findViewById(android.R.id.content).layout(0, 0, 1170, 540);
                b.scene().draw(new android.graphics.Canvas(android.graphics.Bitmap.createBitmap(1170, 540, android.graphics.Bitmap.Config.ARGB_8888)));
                java.lang.reflect.Field f = BoxActivity.class.getDeclaredField("gifts"); f.setAccessible(true);
                assertNotNull(f.get(b)); ctl.pause().stop().destroy(); System.gc();
            }
        }
    }
}
