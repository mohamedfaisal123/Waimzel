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
    @Test public void dragTurnsThroughAllSixteenFacings() throws Exception {
        BoyView b = boy(hub()); b.measure(0, 0);
        List<String> names = new ArrayList<>(); List<Bitmap> fr = new ArrayList<>();
        for (int i = 0; i < 16; i++) {
            names.add(b.currentFrame() + (b.currentMirrored() ? "*" : ""));
            fr.add(shot(b, 330, 480));
            drag(b, 25);                      // finger moves right 25 px = 22.5 degrees (0.9 deg per px)
        }
        assertEquals("[front, q, m22, m67, side, m112, m135, m157, back, m157*, m135*, m112*, side*, m67*, m22*, q*]", names.toString());
        strip(fr, "boy_turn16.png");
        assertEquals("front", b.currentFrame());   // full circle
    }
    @Test public void dragBothDirections() {
        BoyView b = boy(hub());
        drag(b, 50); String right = b.currentFrame() + b.currentMirrored();
        drag(b, -100); String left = b.currentFrame() + b.currentMirrored();
        assertEquals("m22false", right); assertEquals("m22true", left);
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
    @Test public void buttonsStartGestures() {
        HubActivity a = hub();
        a.getWindow().getDecorView().findViewWithTag("wave").performClick();
        ShadowLooper.idleMainLooper(300, TimeUnit.MILLISECONDS);
        assertTrue(boy(a).busy());
        a.getWindow().getDecorView().findViewWithTag("spin").performClick();
        ShadowLooper.idleMainLooper(2000, TimeUnit.MILLISECONDS);
        assertEquals("front", boy(a).currentFrame());   // 8 steps of 45 degrees = full turn
    }

    @Test public void wardrobeWearsOwnedAndRefusesLockedOutfits() throws Exception {
        android.content.Context app = RuntimeEnvironment.getApplication();
        app.getSharedPreferences("waimzel_outfit", android.content.Context.MODE_PRIVATE).edit().clear().commit();
        assertEquals(Outfits.DEFAULT, Outfits.current(app));
        assertTrue(Outfits.owned(app, 1) && Outfits.owned(app, 2) && Outfits.owned(app, 6));
        assertFalse(Outfits.owned(app, 0) || Outfits.owned(app, 3) || Outfits.owned(app, 4) || Outfits.owned(app, 5));
        assertTrue(Outfits.purchasable());
        WardrobeActivity w = Robolectric.buildActivity(WardrobeActivity.class).setup().get();
        View root = w.getWindow().getDecorView();
        root.findViewWithTag("outfit2").performClick();
        assertEquals(2, Outfits.current(app));
        Wallet.reset(app);
        assertEquals("500 Coins", ((android.widget.TextView) root.findViewWithTag("state3")).getText().toString());
        root.findViewWithTag("outfit3").performClick();           // first tap only asks to confirm
        assertEquals("Tap again to buy: 500 Coins", ((android.widget.TextView) root.findViewWithTag("state3")).getText().toString());
        root.findViewWithTag("outfit3").performClick();           // second tap with no Coins: refused, nothing deducted
        assertFalse(Outfits.owned(app, 3));
        assertEquals(2, Outfits.current(app));
        assertEquals(0, Wallet.coins(app));
        assertEquals("Wearing", ((android.widget.TextView) root.findViewWithTag("state2")).getText().toString());
        assertTrue(Wallet.addCoins(app, "test-fund", 1300));
        root.findViewWithTag("outfit3").performClick(); root.findViewWithTag("outfit3").performClick();
        assertTrue(Outfits.owned(app, 3));
        assertEquals(3, Outfits.current(app));
        assertEquals(800, Wallet.coins(app));
        assertFalse(Outfits.buy(app, 3));                          // a repeat never charges again
        assertEquals(800, Wallet.coins(app));
        root.findViewWithTag("outfit5").performClick(); root.findViewWithTag("outfit5").performClick();
        assertEquals(100, Wallet.coins(app));                      // 700 Coins outfit
        root.findViewWithTag("outfit0").performClick(); root.findViewWithTag("outfit0").performClick();
        assertFalse(Outfits.owned(app, 0));                        // 100 Coins is not enough for 700
        assertEquals(100, Wallet.coins(app));
        UiTest.save(root, 2340, 1080, "wardrobe.png");
        HubActivity a = Robolectric.buildActivity(HubActivity.class).setup().get();
        assertEquals(Outfits.current(app), boy(a).outfit());
        assertEquals(5, Outfits.current(app));
        // the 6 outfits drawn by the real BoyView
        List<Bitmap> looks = new ArrayList<>();
        for (int id = 1; id <= 6; id++) { boy(a).setOutfit(id); looks.add(shot(boy(a), 300, 440)); }
        strip(looks, "boy_outfits6.png");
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
        drag(b, 70); float mid = b.angle(); assertTrue(mid > 55 && mid < 70);
        drag(b, -70); assertEquals(start, b.currentFrame() + b.currentMirrored());
        // angle is monotonic while dragging right
        b.setAngle(0); float prev = b.angle();
        for (int i = 0; i < 40; i++) { drag(b, 5); assertTrue(b.angle() > prev || b.angle() < 10); prev = b.angle(); }
    }
}
