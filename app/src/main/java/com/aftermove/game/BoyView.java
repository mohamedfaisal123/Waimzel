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
 * The official hero on the home screen. Drag sideways to turn him: 8 facing steps (front, three-quarter, side,
 * back three-quarter, back, then the mirrored views). Wave and Dance play drawn frame loops; they turn him to the
 * front first because the gesture frames exist only from the front.
 */
public class BoyView extends View {
    static final String[] WAVE = {"wave0", "wave1", "wave2", "wave3", "wave2", "wave3", "wave4", "wave5"};
    static final String[] DANCE = {"dance0", "dance1", "dance2", "dance3", "dance4", "dance5", "dance4", "dance3", "dance2", "dance1",
            "dance0", "dance1", "dance2", "dance3", "dance4", "dance5"};
    private static final String[] VIEWS = {"front", "q", "side", "bq", "back", "bq", "side", "q"};
    private static final boolean[] MIRROR = {false, false, false, false, false, true, true, true};

    private final Map<String, Bitmap> cache = new HashMap<>();
    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
    private final Handler h = new Handler(Looper.getMainLooper());
    private float angle;                // degrees, 0 = front
    private float lastX;
    private String[] seq; private int seqPos, loops;
    private String frameOverride;
    private boolean spinning;
    private int outfit;                 // 0 = original red hoodie, 1..6 = starting outfits

    public int outfit() { return outfit; }
    public void setOutfit(int o) { if (o == outfit) return; outfit = o; cache.clear(); invalidate(); }

    public BoyView(Context c) {
        super(c);
        setContentDescription("Hero character. Drag sideways to turn him.");
    }

    private Bitmap bmp(String n) {
        Bitmap b = cache.get(n);
        if (b == null) {
            try (InputStream in = getContext().getAssets().open("boy/" + (outfit > 0 ? "o" + outfit + "/" : "") + n + ".webp")) { b = BitmapFactory.decodeStream(in); }
            catch (Exception e) { return null; }
            cache.put(n, b);
        }
        return b;
    }

    int facing() { int i = Math.round(norm(angle) / 45f) % 8; return i; }
    private static float norm(float a) { a %= 360f; return a < 0 ? a + 360f : a; }
    String currentFrame() { return frameOverride != null ? frameOverride : VIEWS[facing()]; }
    boolean currentMirrored() { return frameOverride == null && MIRROR[facing()]; }
    float angle() { return angle; }
    void setAngle(float a) { angle = a; invalidate(); }
    boolean busy() { return seq != null || spinning; }

    @Override public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: lastX = e.getX(); stopAll(); getParent().requestDisallowInterceptTouchEvent(true); return true;
            case MotionEvent.ACTION_MOVE: angle = norm(angle - (e.getX() - lastX) * 0.6f); lastX = e.getX(); invalidate(); return true;
            case MotionEvent.ACTION_UP: performClick(); return true;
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
    /** One full turn in 8 steps. */
    void spin() {
        stopAll(); spinning = true;
        h.post(new Runnable() { int n = 0; @Override public void run() {
            angle = norm(angle + 45); invalidate();
            if (++n < 8) h.postDelayed(this, 140); else spinning = false;
        }});
    }

    @Override protected void onDraw(Canvas c) {
        Bitmap b = bmp(currentFrame());
        if (b == null) return;
        float s = Math.min(getWidth() / (float) b.getWidth(), getHeight() / (float) b.getHeight());
        Matrix m = new Matrix();
        m.postScale(currentMirrored() ? -s : s, s);
        m.postTranslate((getWidth() - b.getWidth() * s) / 2f + (currentMirrored() ? b.getWidth() * s : 0), getHeight() - b.getHeight() * s);
        c.drawBitmap(b, m, paint);
    }
}
