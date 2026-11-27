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
 * The official hero on the home screen. Drag sideways to turn him: 11 facing steps (views chosen by the user, some mirrored). Wave and Dance play drawn frame loops; they turn him to the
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
    // The 11 turn steps the user chose, in order (the earlier 10 plus the mirror of step 2 between his 9th and 10th), wrapping from the last back to the first.
    private static final String[] VIEWS = {"front", "q", "m67", "m112", "m157", "back", "m157", "m112", "side", "q", "front"};
    private static final boolean[] MIRROR = {false, false, false, false, true, false, false, true, true, true, true};

    static final int STEPS = 11; static final float STEP_DEG = 360f / STEPS;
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

    int facing() { int i = Math.round(norm(angle) / STEP_DEG) % STEPS; return i; }
    private static float norm(float a) { a %= 360f; return a < 0 ? a + 360f : a; }
    String currentFrame() { return frameOverride != null ? frameOverride : VIEWS[facing()]; }
    boolean currentMirrored() { return frameOverride == null && MIRROR[facing()]; }
    float angle() { return angle; }
    void setAngle(float a) { angle = a; invalidate(); }
    boolean busy() { return seq != null || spinning; }

    private long lastT; private float vel;      // degrees per second from the last real touch step
    private static final float DEG_PER_PX = 1.8f;   // 1.8 degrees per px: one 32.7 degree step (of 11) per about 18 px

    @Override public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: touching = true; lastX = e.getX(); lastT = e.getEventTime(); vel = 0; stopAll(); getParent().requestDisallowInterceptTouchEvent(true); return true;
            case MotionEvent.ACTION_MOVE: {
                float dx = e.getX() - lastX;
                angle = norm(angle + dx * DEG_PER_PX);          // drag right turns him to the right, like grabbing his shoulder
                lastX = e.getX(); lastT = e.getEventTime(); invalidate(); return true;
            }
            case MotionEvent.ACTION_UP: case MotionEvent.ACTION_CANCEL:
                touching = false;
                angle = norm(Math.round(norm(angle) / STEP_DEG) * STEP_DEG);   // lifting the finger settles on exactly one of the 11 directions, never in between
                invalidate(); if (e.getActionMasked() == MotionEvent.ACTION_UP) performClick(); return true;
            default: return true;
        }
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
    /** One full turn in 11 steps. */
    void spin() {
        stopAll(); spinning = true;
        h.post(new Runnable() { int n = 0; @Override public void run() {
            angle = norm(angle + STEP_DEG); invalidate();
            if (++n < STEPS) h.postDelayed(this, 80); else spinning = false;
        }});
    }

    // ---- idle breathing: a slow squash and stretch of the existing art around his feet, so he never stands frozen. Original frames only.
    private boolean idleMotion = true, touching;
    private long phaseOverride = -1;       // tests set a fixed time
    void setIdleMotion(boolean on) { idleMotion = on; invalidate(); }
    void setPhaseForTest(long ms) { phaseOverride = ms; invalidate(); }
    /** {scaleX, scaleY} for breathing at a time. Period 3.2 s, 1.3 percent taller at the top of the breath, width follows so the area stays about equal. */
    static float[] breath(long ms) {
        double w = Math.sin(2 * Math.PI * (ms % 3200L) / 3200.0);
        return new float[]{(float) (1 - 0.006 * w), (float) (1 + 0.013 * w)};
    }
    private boolean resting() { return idleMotion && !touching && frameOverride == null && seq == null && !spinning; }

    @Override protected void onDraw(Canvas c) {
        if (frameOverride != null) { drawFrame(c, frameOverride, false, 255); return; }
        int i = facing();
        if (resting()) {
            float[] k = breath(phaseOverride >= 0 ? phaseOverride : android.os.SystemClock.uptimeMillis());
            c.save(); c.scale(k[0], k[1], getWidth() / 2f, getHeight()); drawFrame(c, VIEWS[i], MIRROR[i], 255); c.restore();
            if (phaseOverride < 0 && isAttachedToWindow()) postInvalidateOnAnimation();
            return;
        }
        drawFrame(c, VIEWS[i], MIRROR[i], 255);   // exactly one of the 11 directions, no cross-fade between two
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
