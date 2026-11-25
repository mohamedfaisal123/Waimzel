package com.aftermove.game;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

/**
 * The official hero as a piece on the board. Seat 0 wears the outfit equipped on this phone, the other seats wear other outfits from the same
 * wardrobe (outfit only changes the look, never the rules). Views come from the same drawn sprites as the home screen: front, back and side
 * (side faces right, mirrored for left). Sprites are decoded once at half size.
 */
final class InkAvatars {
    private InkAvatars() {}
    static final int FRONT = 0, BACK = 1, RIGHT = 2, LEFT = 3;
    private static final String[] NAMES = {"front", "back", "side", "side"};
    private static final int[] ORDER = {1, 2, 6, 3, 4, 5, 0};
    private static final Map<String, Bitmap> CACHE = new HashMap<>();

    /** Outfit per seat: seat 0 = equipped outfit, then the first outfits from ORDER that nobody else wears. */
    static int[] outfits(Context c, int players) {
        int[] o = new int[4]; o[0] = Outfits.current(c);
        int k = 0;
        for (int i = 1; i < 4; i++) {
            while (true) { int cand = ORDER[k++ % ORDER.length]; boolean used = false; for (int j = 0; j < i; j++) if (o[j] == cand) used = true; if (!used) { o[i] = cand; break; } }
        }
        return o;
    }

    static synchronized Bitmap sprite(Context c, int outfit, int face) {
        String key = outfit + NAMES[face];
        Bitmap b = CACHE.get(key);
        if (b == null) {
            BitmapFactory.Options o = new BitmapFactory.Options(); o.inSampleSize = 2;
            try (InputStream in = c.getApplicationContext().getAssets().open("boy/" + (outfit > 0 ? "o" + outfit + "/" : "") + NAMES[face] + ".webp")) { b = BitmapFactory.decodeStream(in, null, o); }
            catch (Exception e) { return null; }
            CACHE.put(key, b);
        }
        return b;
    }
}
