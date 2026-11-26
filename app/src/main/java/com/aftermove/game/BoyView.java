package com.aftermove.game;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.os.Handler;
import android.os.Looper;
import android.view.MotionEvent;
import android.view.View;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

/**
 * The official hero on the home screen. Drag sideways to turn him: 16 facing steps (9 drawn views each 22.5 degrees apart, then the mirrored ones). Wave and Dance play drawn frame loops; they turn him to the
 * front first because the gesture frames exist only from the front.
 */
public class BoyView extends View {
    static final String[] WAVE = {"wave0", "wave1", "wave2", "wave3", "wave2", "wave3", "wave4", "wave5"};
    static final String[] DANCE = {"dance0", "dance1", "dance2", "dance3", "dance4", "dance5", "dance4", "dance3", "dance2", "dance1",
            "dance0", "dance1", "dance2", "dance3", "dance4", "dance5"};
    private static String[] seq(int a) {
        String[] r = new String[12]; int[] o = {0, 1, 2, 3, 4, 5, 4, 3, 2, 1, 2, 3};
        for (int i = 0; i < 12; i++) r[i] = "dance" + (a + o[i]);
        return r;
    }
    /** Five dance routines: 0 = the original, then disco, robot, jump, floss (6 drawn poses each, played back and forth). */
    static final String[][] DANCES = {DANCE, seq(6), seq(12), seq(18), seq(24)};
    private static final String[] VIEWS = {"front", "q", "m22", "m67", "side", "m112", "m135", "m157", "back", "m157", "m135", "m112", "side", "m67", "m22", "q"};
    private static final boolean[] MIRROR = {false, false, false, false, false, false, false, false, false, true, true, true, true, true, true, true};

    static final float STEP_DEG = 22.5f;
    private final Map<String, Bitmap> cache = new java.util.concurrent.ConcurrentHashMap<>();
    private final Matrix drawMatrix = new Matrix();
    private int preloadToken;
    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
    private final Handler h = new Handler(Looper.getMainLooper());
    private float angle;                // degrees, 0 = front
    private float lastX;
    private String[] seq; private int seqPos, loops;
    private String frameOverride;
    private boolean spinning;
    private int outfit;                 // 0 = original red hoodie, 1..6 = starting outfits

    public int outfit() { return outfit; }
    public void setOutfit(int o) { if (o == outfit) return; outfit = o; cache.clear(); preload(); invalidate(); }
    /** Decodes every turn view once, off the UI thread, so dragging never decodes or allocates a bitmap. */
    private void preload() {
        final int token = ++preloadToken, o = outfit;
        new Thread(() -> { for (String n : VIEWS) { if (token != preloadToken) return; bmp(n); } postInvalidate(); }).start();
    }

    public BoyView(Context c) {
        super(c);
        preload();
        setContentDescription("Hero character. Drag sideways to turn him.");
    }

    private Bitmap bmp(String n) {
        final int o = outfit; final String key = o + n;
        Bitmap b = cache.get(key);
        if (b == null) {
            try (InputStream in = getContext().getAssets().open("boy/" + (o > 0 ? "o" + o + "/" : "") + n + ".webp")) { b = BitmapFactory.decodeStream(in); }
            catch (Exception e) { return null; }
            cache.put(key, b);
        }
        return b;
    }

    int facing() { int i = Math.round(norm(angle) / STEP_DEG) % 16; return i; }
    private static float norm(float a) { a %= 360f; return a < 0 ? a + 360f : a; }
    String currentFrame() { return frameOverride != null ? frameOverride : VIEWS[facing()]; }
    boolean currentMirrored() { return frameOverride == null && MIRROR[facing()]; }
    float angle() { return angle; }
    void setAngle(float a) { angle = a; invalidate(); }
    boolean busy() { return seq != null || spinning; }

    private long lastT; private float vel;      // degrees per second from the last real touch step
    private static final float DEG_PER_PX = 0.9f;

    @Override public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: lastX = e.getX(); lastT = e.getEventTime(); vel = 0; stopAll(); getParent().requestDisallowInterceptTouchEvent(true); return true;
            case MotionEvent.ACTION_MOVE: {
                float dx = e.getX() - lastX; long dt = e.getEventTime() - lastT;
                angle = norm(angle + dx * DEG_PER_PX);          // drag right turns him to the right, like grabbing his shoulder
                vel = dt >= 12 ? Math.max(-540f, Math.min(540f, dx * DEG_PER_PX * 1000f / dt)) : 0f;
                lastX = e.getX(); lastT = e.getEventTime(); invalidate(); return true;
            }
            case MotionEvent.ACTION_UP: if (Math.abs(vel) > 40f) fling(); performClick(); return true;
            default: return true;
        }
    }
    /** Keeps turning after a quick flick, slowing down, so the drag feels like moving a camera rather than flipping pictures. */
    private void fling() {
        spinning = true;
        h.post(new Runnable() { @Override public void run() {
            angle = norm(angle + vel * 0.016f); vel *= 0.93f; invalidate();
            if (Math.abs(vel) > 12f && spinning) h.postDelayed(this, 16); else spinning = false;
        }});
    }
    @Override public boolean performClick() { return super.performClick(); }

    void stopAll() { h.removeCallbacksAndMessages(null); seq = null; spinning = false; frameOverride = null; invalidate(); }

    /** Turn to the front by the short way, then run the frame list (loops times). */
    void play(String[] frames, int loopCount, int frameMs) {
        stopAll();
        turnFront(() -> { seq = frames; seqPos = 0; loops = loopCount; step(frameMs); });
    }
    private void turnFront(Runnable done) {
        float a = norm(angle); float d = a <= 180 ? -a : 360 - a;
        if (Math.abs(d) < 1) { angle = 0; done.run(); return; }
        final int steps = Math.max(1, (int) (Math.abs(d) / 15)); final float per = d / steps;
        h.post(new Runnable() { int n = 0; @Override public void run() {
            angle = norm(angle + per); invalidate();
            if (++n < steps) h.postDelayed(this, 30); else { angle = 0; invalidate(); done.run(); }
        }});
    }
    private void step(final int ms) {
        if (seq == null) return;
        frameOverride = seq[seqPos]; invalidate();
        seqPos++;
        if (seqPos >= seq.length) { seqPos = 0; if (--loops <= 0) { h.postDelayed(() -> { seq = null; frameOverride = null; invalidate(); }, ms); return; } }
        h.postDelayed(() -> step(ms), ms);
    }
    /** One full turn in 16 steps. */
    void spin() {
        stopAll(); spinning = true;
        h.post(new Runnable() { int n = 0; @Override public void run() {
            angle = norm(angle + STEP_DEG); invalidate();
            if (++n < 16) h.postDelayed(this, 80); else spinning = false;
        }});
    }

    @Override protected void onDraw(Canvas c) {
        if (frameOverride != null) { drawFrame(c, frameOverride, false, 255); return; }
        float pos = norm(angle) / STEP_DEG; int i0 = ((int) Math.floor(pos)) % 16, i1 = (i0 + 1) % 16; float f = pos - (float) Math.floor(pos);
        drawFrame(c, VIEWS[i0], MIRROR[i0], 255);
        float t = Math.max(0f, Math.min(1f, (f - 0.47f) / 0.06f)); t = t * t * (3f - 2f * t);   // only blend around the middle, avoids ghosting
        if (t > 0.02f) drawFrame(c, VIEWS[i1], MIRROR[i1], (int) (255 * t));
    }
    private void drawFrame(Canvas c, String name, boolean mirrored, int alpha) {
        Bitmap b = bmp(name);
        if (b == null) return;
        float s = Math.min(getWidth() / (float) b.getWidth(), getHeight() / (float) b.getHeight());
        Matrix m = drawMatrix; m.reset();
        m.postScale(mirrored ? -s : s, s);
        m.postTranslate((getWidth() - b.getWidth() * s) / 2f + (mirrored ? b.getWidth() * s : 0), getHeight() - b.getHeight() * s);
        paint.setAlpha(alpha);
        c.drawBitmap(b, m, paint);
        paint.setAlpha(255);
    }
}
