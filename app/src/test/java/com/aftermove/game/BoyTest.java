package com.aftermove.game;

import static org.junit.Assert.*;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

/** The hero on the home screen: drag-to-turn through 8 facings, Wave and Dance frame loops, and filmstrip proofs. Simulated, not a device. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "w891dp-h411dp-notnight-xxhdpi")
public class BoyTest {
    private HubActivity hub() {
        android.content.Context app = RuntimeEnvironment.getApplication();
        Points.reset(app); Wallet.reset(app); Lang.set(app, "en");
        return Robolectric.buildActivity(HubActivity.class).setup().get();
    }
    private BoyView boy(HubActivity a) { return (BoyView) a.getWindow().getDecorView().findViewWithTag("boy"); }
    private void drag(BoyView b, float dx) {
        long t = SystemClock.uptimeMillis();
        b.dispatchTouchEvent(MotionEvent.obtain(t, t, MotionEvent.ACTION_DOWN, 300, 200, 0));
        b.dispatchTouchEvent(MotionEvent.obtain(t, t + 10, MotionEvent.ACTION_MOVE, 300 + dx, 200, 0));
        b.dispatchTouchEvent(MotionEvent.obtain(t, t + 20, MotionEvent.ACTION_UP, 300 + dx, 200, 0));
    }
    private Bitmap shot(BoyView b, int w, int h) {
        b.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
        b.layout(0, 0, w, h);
        Bitmap bm = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        bm.eraseColor(0xFF46286E);
        b.draw(new Canvas(bm));
        return bm;
    }
    private void strip(List<Bitmap> fr, String name) throws Exception {
        int w = fr.get(0).getWidth(), h = fr.get(0).getHeight();
        Bitmap s = Bitmap.createBitmap(w * fr.size(), h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(s);
        for (int i = 0; i < fr.size(); i++) c.drawBitmap(fr.get(i), i * w, 0, null);
        File dir = new File(System.getProperty("renderDir", "build/renders")); dir.mkdirs();
        try (FileOutputStream o = new FileOutputStream(new File(dir, name))) { s.compress(Bitmap.CompressFormat.PNG, 100, o); }
    }

    @Test public void startsFacingFront() {
        BoyView b = boy(hub());
        assertEquals("front", b.currentFrame()); assertFalse(b.currentMirrored());
    }
    @Test public void dragTurnsThroughAllElevenFacings() throws Exception {
        BoyView b = boy(hub()); b.measure(0, 0);
        List<String> names = new ArrayList<>(); List<Bitmap> fr = new ArrayList<>();
        for (int i = 0; i < 11; i++) {
            names.add(b.currentFrame() + (b.currentMirrored() ? "*" : ""));
            fr.add(shot(b, 330, 480));
            drag(b, 18.2f);                   // finger moves right 18.2 px = one step of 32.7 degrees (1.8 deg per px)
        }
        assertEquals("[front, q, m67, m112, m157*, back, m157, m112*, side*, q*, front*]", names.toString());
        strip(fr, "boy_turn11.png");
        assertEquals("front", b.currentFrame());   // full circle
    }
    /** Any drag amount, any direction, any starting angle: after lifting the finger the angle sits exactly on one of the 16 steps and exactly one view is drawn. */
    @Test public void liftAlwaysSettlesOnExactlyOneOfElevenDirections() {
        BoyView b = boy(hub());
        float[] starts = {0, 11, 90, 179, 181, 270, 359};
        float[] drags = {1, 3, 6, 6.2f, 7, 12, 19, 33, 47, 71, 100, 131, -1, -6, -7, -19, -47, -100, -131};
        for (float s0 : starts) for (float dx : drags) {
            b.setAngle(s0); drag(b, dx);
            float a = b.angle(); float steps = a / BoyView.STEP_DEG;
            assertEquals("angle " + a, Math.round(steps), steps, 0.001f);
            assertTrue(b.facing() >= 0 && b.facing() < 11);
        }
    }
    @Test public void dragBothDirections() {
        BoyView b = boy(hub());
        drag(b, 20); String right = b.currentFrame() + b.currentMirrored();
        drag(b, -40); String left = b.currentFrame() + b.currentMirrored();
        assertEquals("qfalse", right); assertEquals("fronttrue", left);
    }
    @Test public void waveRunsItsFramesInOrderThenReturns() throws Exception {
        BoyView b = boy(hub());
        b.play(BoyView.WAVE, 1, 120);
        List<String> seen = new ArrayList<>(); List<Bitmap> fr = new ArrayList<>();
        for (int i = 0; i < 40; i++) {
            ShadowLooper.idleMainLooper(60, TimeUnit.MILLISECONDS);
            String f = b.currentFrame();
            if (seen.isEmpty() || !seen.get(seen.size() - 1).equals(f)) { seen.add(f); if (f.startsWith("wave") && fr.size() < 8) fr.add(shot(b, 330, 480)); }
        }
        assertTrue(seen.toString(), seen.containsAll(java.util.Arrays.asList("wave0", "wave1", "wave2", "wave3", "wave4", "wave5")));
        assertFalse(b.busy()); assertEquals("front", b.currentFrame());
        strip(fr, "boy_wave.png");
    }
    @Test public void danceRunsAndTurnsToFrontFirstWhenRotated() throws Exception {
        BoyView b = boy(hub());
        drag(b, 100);                          // now facing the side/back, not the front
        assertNotEquals("front", b.currentFrame());
        b.play(BoyView.DANCE, 1, 140);
        List<String> seen = new ArrayList<>(); List<Bitmap> fr = new ArrayList<>();
        for (int i = 0; i < 80; i++) {
            ShadowLooper.idleMainLooper(70, TimeUnit.MILLISECONDS);
            String f = b.currentFrame();
            if (seen.isEmpty() || !seen.get(seen.size() - 1).equals(f)) { seen.add(f); if (f.startsWith("dance") && fr.size() < 8) fr.add(shot(b, 330, 480)); }
        }
        assertTrue(seen.toString(), seen.contains("dance0") && seen.contains("dance5"));
        assertEquals("front", b.currentFrame()); assertFalse(b.busy());
        strip(fr, "boy_dance.png");
    }
    @Test public void touchCancelsAGesture() {
        BoyView b = boy(hub());
        b.play(BoyView.DANCE, 2, 140);
        ShadowLooper.idleMainLooper(500, TimeUnit.MILLISECONDS);
        drag(b, 30);
        assertFalse(b.busy());
    }
    @Test public void swipeMovesAcrossPagesAndNeverStealsHeroOrLists() {
        HubActivity a = hub();
        View pages = a.getWindow().getDecorView().findViewWithTag("pages");
        int w = pages.getWidth(), h = pages.getHeight();
        assertTrue(w > 0 && h > 0);
        float x0 = w * .25f, x1 = w * .85f, y = 6;                  // top strip: not over the hero, cards or lists
        assertEquals(0, a.pageForTest());
        a.swipeForTest(x1, y, x0, y); ShadowLooper.idleMainLooper(400, TimeUnit.MILLISECONDS);
        assertEquals("finger left goes Home to Leaderboard", 1, a.pageForTest());
        a.swipeForTest(x1, y, x0, y); ShadowLooper.idleMainLooper(400, TimeUnit.MILLISECONDS);
        assertEquals("then Shop", 2, a.pageForTest());
        a.swipeForTest(x1, y, x0, y); ShadowLooper.idleMainLooper(400, TimeUnit.MILLISECONDS);
        assertEquals("then More", 3, a.pageForTest());
        a.swipeForTest(x1, y, x0, y); ShadowLooper.idleMainLooper(400, TimeUnit.MILLISECONDS);
        assertEquals("last page stays", 3, a.pageForTest());
        a.swipeForTest(x0, y, x1, y); ShadowLooper.idleMainLooper(400, TimeUnit.MILLISECONDS);
        assertEquals("finger right goes back", 2, a.pageForTest());
        a.swipeForTest(x0, y, x0 + 20, y); ShadowLooper.idleMainLooper(400, TimeUnit.MILLISECONDS);
        assertEquals("a tiny drag is not a swipe", 2, a.pageForTest());
        // a drag that starts on the hero turns him and does not change page
        HubActivity b = hub();
        View boy = b.getWindow().getDecorView().findViewWithTag("boy");
        int[] bp = new int[2], pp = new int[2]; boy.getLocationInWindow(bp); b.getWindow().getDecorView().findViewWithTag("pages").getLocationInWindow(pp);
        float bx = bp[0] - pp[0] + boy.getWidth() / 2f, by = bp[1] - pp[1] + boy.getHeight() / 2f;
        b.swipeForTest(bx - 40, by, bx + 160, by); ShadowLooper.idleMainLooper(400, TimeUnit.MILLISECONDS);
        assertEquals("drag on the hero does not change page", 0, b.pageForTest());
    }
    @Test public void storeButtonsStartGestures() {
        HubActivity a = hub();
        View root = a.getWindow().getDecorView();
        BoyView sb = (BoyView) root.findViewWithTag("store_boy");
        root.findViewWithTag("tab_dances").performClick();
        root.findViewWithTag("dance5").performClick();     // wave
        ShadowLooper.idleMainLooper(300, TimeUnit.MILLISECONDS);
        assertTrue(sb.busy());
        root.findViewWithTag("dance6").performClick();     // spin
        ShadowLooper.idleMainLooper(2000, TimeUnit.MILLISECONDS);
        assertEquals("front", sb.currentFrame());
    }
    private static void pump() { for (int i = 0; i < 60; i++) { try { Thread.sleep(25); } catch (InterruptedException e) { } ShadowLooper.idleMainLooper(); } }
    @org.junit.After public void unfakeServer() { AccountSync.override = null; }
    @Test public void storeFreeThreeBuyConfirmAndNotEnough() throws Exception {
        android.content.Context app = RuntimeEnvironment.getApplication();
        app.getSharedPreferences("waimzel_outfit", android.content.Context.MODE_PRIVATE).edit().clear().commit();
        Wallet.reset(app); assertTrue(Wallet.seedCoins(app, "test-fund", 5000)); AccountSync.override = new FakeServer(5000, 0);
        assertEquals(Outfits.DEFAULT, Outfits.current(app));
        for (int id : new int[]{1, 2, 6}) assertTrue("free " + id, Outfits.owned(app, id));
        for (int id : new int[]{0, 3, 4, 5, 7, 19, 20, 21}) assertFalse("outfit " + id, Outfits.owned(app, id));
        assertEquals(100000, Outfits.price(19));
        assertTrue(Outfits.featured(20) && Outfits.featured(21) && Outfits.price(20) == 0);
        HubActivity a = Robolectric.buildActivity(HubActivity.class).setup().get();
        View root = a.getWindow().getDecorView();
        StorePanel st = (StorePanel) root.findViewWithTag("store_panel");
        assertNotNull(st);
        View buy = root.findViewWithTag("buy_button");
        assertEquals("buy hidden while the owned outfit is on the pedestal", View.GONE, buy.getVisibility());
        root.findViewWithTag("outfit3").performClick();             // preview only
        assertEquals(Outfits.DEFAULT, Outfits.current(app));
        assertFalse(Outfits.owned(app, 3)); assertEquals(5000, Wallet.coins(app));
        assertEquals(View.VISIBLE, buy.getVisibility());
        assertEquals("800", ((android.widget.TextView) root.findViewWithTag("buy_price")).getText().toString());
        assertEquals("800", ((android.widget.TextView) root.findViewWithTag("outfit3_state")).getText().toString());
        assertEquals("Equipped", ((android.widget.TextView) root.findViewWithTag("outfit1_state")).getText().toString());
        buy.performClick();                                          // confirm dialog, nothing spent yet
        android.app.Dialog dlg = Dlg.latest();
        assertNotNull(dlg); assertNotNull(Dlg.find(dlg, "dialog_boy")); assertEquals(5000, Wallet.coins(app)); assertFalse(Outfits.owned(app, 3));
        Dlg.click(dlg, "dialog_yes"); pump();
        assertTrue(Outfits.owned(app, 3)); assertEquals(4200, Wallet.coins(app)); assertEquals(3, Outfits.current(app));
        assertEquals(View.GONE, buy.getVisibility());
        // not enough Coins: dialog that points to Rewards, nothing spent
        root.findViewWithTag("outfit19").performClick();
        assertEquals(View.VISIBLE, buy.getVisibility());
        buy.performClick();
        Dlg.click(Dlg.latest(), "dialog_yes"); pump();
        assertEquals(4200, Wallet.coins(app)); assertFalse(Outfits.owned(app, 19));
        android.app.Dialog poor = Dlg.latest();
        assertTrue(poor.isShowing());
        assertEquals("Not enough Coins", Dlg.title(poor));
        poor.dismiss();
        BoyView sbo = (BoyView) root.findViewWithTag("store_boy");
        assertEquals("unowned outfit is being previewed", 19, sbo.outfit());
        root.findViewWithTag("tab_dances").performClick();
        assertEquals("preview ends on tab switch", Outfits.current(app), sbo.outfit());
        root.findViewWithTag("tab_outfits").performClick(); root.findViewWithTag("outfit14").performClick();
        assertEquals(14, sbo.outfit());
        root.findViewWithTag("tab_featured").performClick();
        assertEquals("preview ends on another item type", Outfits.current(app), sbo.outfit());
        root.findViewWithTag("nav_shop").performClick(); ShadowLooper.idleMainLooper(600, TimeUnit.MILLISECONDS);
        root.findViewWithTag("outfit21").performClick(); assertEquals(21, sbo.outfit());
        root.findViewWithTag("nav_home").performClick(); ShadowLooper.idleMainLooper(600, TimeUnit.MILLISECONDS);
        assertEquals("preview ends when leaving the Shop", Outfits.current(app), sbo.outfit());
        root.findViewWithTag("nav_shop").performClick(); ShadowLooper.idleMainLooper(600, TimeUnit.MILLISECONDS);
        // one list at a time
        root.findViewWithTag("tab_dances").performClick();
        for (int d = 0; d < 7; d++) assertNotNull("dance tile " + d, root.findViewWithTag("dance" + d));
        assertNull(root.findViewWithTag("outfit3")); assertEquals(View.GONE, buy.getVisibility());
        root.findViewWithTag("tab_featured").performClick();
        assertNotNull(root.findViewWithTag("outfit20")); assertNotNull(root.findViewWithTag("outfit21")); assertNull(root.findViewWithTag("outfit3")); assertNull(root.findViewWithTag("dance0"));
        root.findViewWithTag("outfit20").performClick();
        assertEquals("300", ((android.widget.TextView) root.findViewWithTag("buy_price")).getText().toString());
        assertEquals(0, Wallet.diamonds(app));
        buy.performClick();
        Dlg.click(Dlg.latest(), "dialog_yes"); ShadowLooper.idleMainLooper();
        assertEquals("Not enough Diamonds", Dlg.title(Dlg.latest()));
        assertFalse(Outfits.owned(app, 20));
        root.findViewWithTag("tab_outfits").performClick();
        UiTest.save(st, 2340, 1080, "store_outfits.png");
        root.findViewWithTag("tab_featured").performClick();
        UiTest.save(st, 2340, 1080, "store_featured.png");
        root.findViewWithTag("tab_dances").performClick();
        UiTest.save(st, 2340, 1080, "store_dances.png");
    }
    @Test public void everyOutfitHasAllSeventeenFrames() throws Exception {
        String[] names = {"front", "q", "m22", "m67", "side", "m112", "m135", "m157", "bq", "back", "wave0", "wave1", "wave2", "wave3", "wave4", "wave5",
                "dance0", "dance1", "dance2", "dance3", "dance4", "dance5"};
        android.content.Context app = RuntimeEnvironment.getApplication();
        for (int o = 0; o <= Outfits.COUNT; o++) {
            String dir = o == 0 ? "boy/" : "boy/o" + o + "/";
            for (String n : names) {
                try (java.io.InputStream in = app.getAssets().open(dir + n + ".webp")) {
                    Bitmap b = android.graphics.BitmapFactory.decodeStream(in);
                    assertNotNull(dir + n, b);
                    assertEquals(dir + n, 352, b.getWidth()); assertEquals(dir + n, 520, b.getHeight());
                    assertTrue(dir + n, b.hasAlpha());
                    assertEquals(dir + n + " corner transparent", 0, android.graphics.Color.alpha(b.getPixel(2, 2)));
                    b.recycle();
                }
            }
        }
    }
    @Test public void slowTurnAndDragReversalFrames() throws Exception {
        BoyView b = boy(hub()); b.measure(0, 0);
        File dir = new File(System.getProperty("renderDir", "build/renders"), "turn72"); dir.mkdirs();
        for (int i = 0; i < 72; i++) {
            b.setAngle(i * 5f);
            Bitmap bm = shot(b, 330, 480);
            try (FileOutputStream o = new FileOutputStream(new File(dir, String.format("t%02d.png", i)))) { bm.compress(Bitmap.CompressFormat.PNG, 100, o); }
        }
        // drag right then back left by the same distance returns to the same facing
        b.setAngle(0);
        String start = b.currentFrame() + b.currentMirrored();
        drag(b, 35); float mid = b.angle(); assertTrue(mid > 55 && mid < 80);
        drag(b, -35); assertEquals(start, b.currentFrame() + b.currentMirrored());
        // angle is monotonic while dragging right
        b.setAngle(0); float prev = b.angle();
        for (int i = 0; i < 40; i++) { drag(b, 18.2f); float dd = (((b.angle() - (prev + BoyView.STEP_DEG)) % 360f) + 540f) % 360f - 180f; assertEquals(0f, dd, 0.01f); prev = b.angle(); }
    }

    @Test public void fiveDanceRoutinesHaveDistinctDrawnFrames() throws Exception {
        assertEquals(5, BoyView.DANCES.length);
        java.util.Set<String> all = new java.util.HashSet<>();
        for (String[] d : BoyView.DANCES) {
            java.util.Set<String> mine = new java.util.HashSet<>(java.util.Arrays.asList(d));
            assertTrue(mine.size() >= 6);
            for (String f : mine) { assertTrue("shared frame " + f, all.add(f)); }
        }
        android.content.Context c = RuntimeEnvironment.getApplication();
        for (int o : new int[]{0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17, 18, 19, 20, 21}) for (String[] d : BoyView.DANCES) for (String f : d) {
            String path = "boy/" + (o > 0 ? "o" + o + "/" : "") + f + ".webp";
            try (java.io.InputStream in = c.getAssets().open(path)) { assertTrue(path, in.available() > 2000); }
        }
    }
}
