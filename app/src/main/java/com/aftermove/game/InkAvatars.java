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
    static final int FRONT = 0, BACK = 1, RIGHT = 2, LEFT = 3, FRONT_RIGHT = 4, FRONT_LEFT = 5, BACK_RIGHT = 6, BACK_LEFT = 7;
    /** Sprite per facing: the turntable views of the hero (front quarter and back quarter views are reused mirrored for the left side). */
    private static final String[] NAMES = {"front", "back", "side", "side", "m22", "m22", "m135", "m135"};
    static boolean mirrored(int face) { return face == LEFT || face == FRONT_LEFT || face == BACK_LEFT; }
    /** One of the 8 facings for a direction on the screen grid (dx right, dy down); a zero vector faces the front. */
    static int facing8(float dx, float dy) {
        if (dx == 0 && dy == 0) return FRONT;
        double a = Math.toDegrees(Math.atan2(dy, dx));   // 0 = right, 90 = down
        int sector = (int) Math.floor((a + 22.5 + 360) % 360 / 45);   // 0 right, 1 down-right, 2 down, 3 down-left, 4 left, 5 up-left, 6 up, 7 up-right
        int[] map = {RIGHT, FRONT_RIGHT, FRONT, FRONT_LEFT, LEFT, BACK_LEFT, BACK, BACK_RIGHT};
        return map[sector];
    }
    private static final Map<String, Bitmap> CACHE = new HashMap<>();

    /** Outfit per seat: seat 0 = equipped outfit, every other seat wears the starter default (the plain blue tee). */
    static int[] outfits(Context c, int players) {
        int[] o = new int[4]; o[0] = Outfits.current(c);
        for (int i = 1; i < 4; i++) o[i] = Outfits.DEFAULT;
        return o;   // every other seat wears the plain default outfit; only a real account (Bluetooth or online, later) shows its own outfit
    }

    /** The same front picture the Home screen shows (eye-level art, full body, same proportions). Used on the waiting-room seat cards; the board keeps its high-camera art. */
    static synchronized Bitmap homeFront(Context c, int outfit) {
        String key = "home" + outfit; Bitmap b = CACHE.get(key);
        if (b == null) {
            BitmapFactory.Options o = new BitmapFactory.Options(); o.inSampleSize = 2;
            try (InputStream in = c.getApplicationContext().getAssets().open("boy/" + (outfit > 0 ? "o" + outfit + "/" : "") + "front.webp")) { b = BitmapFactory.decodeStream(in, null, o); } catch (Exception e) { return null; }
            CACHE.put(key, b);
        }
        return b;
    }

    static synchronized Bitmap sprite(Context c, int outfit, int face) {
        String key = outfit + NAMES[face];
        Bitmap b = CACHE.get(key);
        if (b == null) {
            BitmapFactory.Options o = new BitmapFactory.Options(); o.inSampleSize = 2;
            String sub = (outfit > 0 ? "o" + outfit + "/" : "") + NAMES[face] + ".webp";
            // high-camera art first (steeper view, matches the flatter board); the older eye-level sprite only if a high-camera view is missing
            try (InputStream in = c.getApplicationContext().getAssets().open("boy_td/" + sub)) { b = BitmapFactory.decodeStream(in, null, o); }
            catch (Exception e) {
                try (InputStream in2 = c.getApplicationContext().getAssets().open("boy/" + sub)) { b = BitmapFactory.decodeStream(in2, null, o); }
                catch (Exception e2) { return null; }
            }
            CACHE.put(key, b);
        }
        return b;
    }
}
