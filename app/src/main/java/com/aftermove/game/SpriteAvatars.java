package com.aftermove.game;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import java.io.InputStream;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** The original 2D character: 11 turn views (some mirrored) and drawn dance frames per outfit, decoded at half size. */
final class SpriteAvatars implements StageAvatars {
    private static final Map<String, Bitmap> CACHE = new ConcurrentHashMap<>();
    private final Context ctx; private final Runnable redraw; private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG); private final Matrix m = new Matrix();

    SpriteAvatars(Context c, Runnable redraw) { ctx = c.getApplicationContext(); this.redraw = redraw; }

    @Override public float aspect() { return .68f; }

    @Override public void prepare(final int outfit) {
        new Thread(() -> { for (String n : new String[]{"front", "q", "m67", "m112", "m157", "back", "side", "dance0"}) bmp(outfit, n); redraw.run(); }).start();
    }

    @Override public boolean draw(Canvas c, int outfit, int face, int dance, long danceMs, float cx, float footY, float height) {
        String name; boolean mirror = false, anim = false;
        if (dance >= 0 && dance < BoyView.DANCES.length) { String[] fr = BoyView.DANCES[dance]; name = fr[(int) ((danceMs / 110) % fr.length)]; anim = true; }
        else { int f = Math.max(0, Math.min(10, face)); name = BoyView.VIEWS[f]; mirror = BoyView.MIRROR[f]; }
        Bitmap b = bmp(outfit, name);
        if (b != null) {
            float s = height / b.getHeight(); m.reset(); m.postScale(mirror ? -s : s, s);
            m.postTranslate(cx - (mirror ? -1 : 1) * b.getWidth() * s / 2f, footY - b.getHeight() * s);
            c.drawBitmap(b, m, paint);
        }
        return anim;
    }

    private Bitmap bmp(int o, String n) {
        String key = o + "/" + n; Bitmap b = CACHE.get(key);
        if (b == null) {
            BitmapFactory.Options op = new BitmapFactory.Options(); op.inSampleSize = 2;
            try (InputStream in = ctx.getAssets().open("boy/" + (o > 0 ? "o" + o + "/" : "") + n + ".webp")) { b = BitmapFactory.decodeStream(in, null, op); }
            catch (Exception e) { return null; }
            if (b != null) CACHE.put(key, b);
        }
        return b;
    }
}
