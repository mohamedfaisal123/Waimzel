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
    @Test public void dragTurnsThroughAllEightFacings() throws Exception {
        BoyView b = boy(hub()); b.measure(0, 0);
        List<String> names = new ArrayList<>(); List<Bitmap> fr = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            names.add(b.currentFrame() + (b.currentMirrored() ? "*" : ""));
            fr.add(shot(b, 330, 480));
            drag(b, 50);                      // finger moves right 50 px = 45 degrees (0.9 deg per px)
        }
        assertEquals("[front, q, side, bq, back, bq*, side*, q*]", names.toString());
        strip(fr, "boy_turn8.png");
        assertEquals("front", b.currentFrame());   // full circle
    }
    @Test public void dragBothDirections() {
        BoyView b = boy(hub());
        drag(b, 50); String right = b.currentFrame() + b.currentMirrored();
        drag(b, -100); String left = b.currentFrame() + b.currentMirrored();
        assertEquals("qfalse", right); assertEquals("qtrue", left);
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

    @Test public void outfitButtonCyclesAllSevenLooksAndPersists() throws Exception {
        HubActivity a = hub();
        android.content.Context app = RuntimeEnvironment.getApplication();
        Outfits.set(app, 0);
        a = Robolectric.buildActivity(HubActivity.class).setup().get();
        View btn = a.getWindow().getDecorView().findViewWithTag("outfit");
        assertNotNull(btn);
        assertEquals(0, boy(a).outfit());
        List<Bitmap> looks = new ArrayList<>();
        for (int k = 1; k <= 7; k++) {
            btn.performClick();
            assertEquals(k % 7, boy(a).outfit());
            assertEquals(k % 7, Outfits.current(app));
            if (k <= 6) looks.add(shot(boy(a), 300, 440));
        }
        assertEquals(0, boy(a).outfit());          // wrapped back to the original
        strip(looks, "boy_outfits6.png");
    }
    @Test public void everyOutfitHasAllSeventeenFrames() throws Exception {
        String[] names = {"front", "q", "side", "bq", "back", "wave0", "wave1", "wave2", "wave3", "wave4", "wave5",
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
}
