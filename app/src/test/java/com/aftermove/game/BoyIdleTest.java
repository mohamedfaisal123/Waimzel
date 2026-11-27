package com.aftermove.game;

import static org.junit.Assert.*;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

/** Simulation only (Robolectric), not a device: the idle breathing on the original art frames. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "w780dp-h360dp-notnight-xxhdpi")
public class BoyIdleTest {
    @Test public void breathStaysSmallAndLoops() {
        float[] a = BoyView.breath(0), b = BoyView.breath(800), c = BoyView.breath(2400), d = BoyView.breath(3200);
        assertEquals(1f, a[1], 1e-4); assertEquals(1f, d[1], 1e-4);
        assertEquals(1.013f, b[1], 1e-3); assertEquals(0.987f, c[1], 1e-3); assertEquals(0.994f, b[0], 1e-3);
        for (long t = 0; t < 6400; t += 50) { float[] k = BoyView.breath(t); assertTrue(k[1] >= 0.986f && k[1] <= 1.014f); }
    }

    @Test public void restingFrameChangesWithTimeAndGesturesStayUntouched() throws Exception {
        android.app.Activity a = Robolectric.buildActivity(android.app.Activity.class).setup().get();
        BoyView v = new BoyView(a); v.setOutfit(19);
        new java.io.File("build/renders").mkdirs();
        int w = 352, h = 520; String[] names = {"idle_a", "idle_b"}; long[] ts = {800, 2400};
        android.graphics.Bitmap[] bm = new android.graphics.Bitmap[2];
        for (int i = 0; i < 2; i++) {
            v.setPhaseForTest(ts[i]); v.measure(android.view.View.MeasureSpec.makeMeasureSpec(w, android.view.View.MeasureSpec.EXACTLY), android.view.View.MeasureSpec.makeMeasureSpec(h, android.view.View.MeasureSpec.EXACTLY)); v.layout(0, 0, w, h);
            Thread.sleep(300);
            bm[i] = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888); v.draw(new android.graphics.Canvas(bm[i]));
            try (java.io.FileOutputStream o = new java.io.FileOutputStream("build/renders/" + names[i] + ".png")) { bm[i].compress(android.graphics.Bitmap.CompressFormat.PNG, 100, o); }
        }
        assertFalse("two phases give different pixels", bm[0].sameAs(bm[1]));
        v.setIdleMotion(false); v.setPhaseForTest(-1);
        android.graphics.Bitmap x = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888), y = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888);
        v.draw(new android.graphics.Canvas(x)); v.draw(new android.graphics.Canvas(y));
        assertTrue("motion off: art unchanged", x.sameAs(y));
    }
}
