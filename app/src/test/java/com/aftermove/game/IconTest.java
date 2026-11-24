package com.aftermove.game;

import static org.junit.Assert.*;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.graphics.drawable.Drawable;
import java.io.File;
import java.io.FileOutputStream;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34)
public class IconTest {
    @Test public void adaptiveIconLayersRender() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        Drawable d = c.getResources().getDrawable(R.mipmap.ic_app, null);
        assertTrue(d instanceof AdaptiveIconDrawable);
        AdaptiveIconDrawable a = (AdaptiveIconDrawable) d;
        int s = 432;
        File dir = new File(System.getProperty("renderDir", "build/renders")); dir.mkdirs();
        Drawable[] layers = {a.getBackground(), a.getForeground()};
        // adaptive layers are 108dp canvases; draw background then foreground without a mask
        Bitmap bm = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(bm);
        for (Drawable l : layers) { l.setBounds(0, 0, s, s); l.draw(cv); }
        try (FileOutputStream o = new FileOutputStream(new File(dir, "adaptive_full.png"))) { bm.compress(Bitmap.CompressFormat.PNG, 100, o); }
    }
}
