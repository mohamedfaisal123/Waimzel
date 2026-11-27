package com.aftermove.game;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.MotionEvent;
import android.view.View;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The stage of an online room. Everyone stands in a fixed line-up (one even row), each on a glowing
 * platform with a name plate. You only ever turn (drag) and dance with your own character; the others show what the server sent for them.
 * Drawn from the game's own art. Simulation only: never run on a device.
 */
public class StageView extends View {
    public interface Me { void changed(int x, int y, int face, int dance); }

    static final class P {
        int seat, outfit, level, face, dance = -1; String name = "";
        long danceAt, talkUntil; boolean me; float cx, base, size;
    }

    private static final Map<String, Bitmap> CACHE = new ConcurrentHashMap<>();
    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG), text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Matrix m = new Matrix();
    private final List<P> players = new ArrayList<>();
    private Bitmap bg; private Me listener; private int mySeat = -1;
    private long clock = -1;
    private float downX, turnAcc; private boolean moved;

    public StageView(Context c) {
        super(c);
        text.setTextAlign(Paint.Align.CENTER); text.setTypeface(Wz.heavy());
        try (InputStream in = c.getAssets().open("home/bg_blur.webp")) { bg = BitmapFactory.decodeStream(in); } catch (Exception e) { bg = null; }
    }
    public void setMe(Me l) { listener = l; }
    void setClockForTest(long ms) { clock = ms; }
    private long now() { return clock >= 0 ? clock : android.os.SystemClock.uptimeMillis(); }

    synchronized P find(int seat) { for (P p : players) if (p.seat == seat) return p; return null; }
    public synchronized void join(int seat, String name, int outfit, int level, boolean me) {
        P p = find(seat); if (p == null) { p = new P(); p.seat = seat; players.add(p); }
        p.name = name; p.outfit = outfit; p.level = level; p.me = me; if (me) mySeat = seat;
        preload(outfit); postInvalidate();
    }
    public synchronized void leave(int seat) { P p = find(seat); if (p != null) players.remove(p); postInvalidate(); }
    /** Position (x, y) is ignored on purpose: the line-up is the same on every phone. Only the turn and the dance of that seat are taken. */
    public synchronized void presence(int seat, int x, int y, int face, int dance) {
        P p = find(seat); if (p == null || p.me) return;
        p.face = Math.max(0, Math.min(10, face)); setDance(p, dance); postInvalidate();
    }
    public synchronized void dance(int seat, int dance) { P p = find(seat); if (p != null && !p.me) { setDance(p, dance); postInvalidate(); } }
    public synchronized void talking(int seat) { P p = find(seat); if (p != null) { p.talkUntil = now() + 450; postInvalidate(); } }
    public synchronized void level(int seat, int level) { P p = find(seat); if (p != null) p.level = level; }
    private void setDance(P p, int d) { if (d != p.dance) { p.dance = d; p.danceAt = now(); } }
    synchronized int count() { return players.size(); }
    synchronized int[] mine() { P p = find(mySeat); return p == null ? null : new int[]{500, 500, p.face, p.dance}; }
    public synchronized void danceMe(int d) { P p = find(mySeat); if (p == null) return; setDance(p, d); fire(p); postInvalidate(); }
    public synchronized int myDance() { P p = find(mySeat); return p == null ? -1 : p.dance; }
    public synchronized void turnMe(int steps) { P p = find(mySeat); if (p == null) return; p.face = ((p.face + steps) % 11 + 11) % 11; if (p.dance >= 0) setDance(p, -1); fire(p); postInvalidate(); }
    synchronized int faceOf(int seat) { P p = find(seat); return p == null ? -1 : p.face; }
    private void fire(P p) { if (listener != null) listener.changed(500, 500, p.face, p.dance); }

    /** Line-up slots for n seats present: one even row across the stage, {x 0..1, row 0}. */
    static float[][] lineup(int n) {
        float[][] r = new float[n][];
        for (int i = 0; i < n; i++) r[i] = new float[]{(i + .5f) / n, 0};
        return r;
    }

    private void preload(final int outfit) { new Thread(() -> { for (String n : new String[]{"front", "q", "m67", "m112", "m157", "back", "side", "dance0"}) bmp(outfit, n); postInvalidate(); }).start(); }
    private Bitmap bmp(int o, String n) {
        String key = o + "/" + n; Bitmap b = CACHE.get(key);
        if (b == null) {
            BitmapFactory.Options op = new BitmapFactory.Options(); op.inSampleSize = 2;
            try (InputStream in = getContext().getApplicationContext().getAssets().open("boy/" + (o > 0 ? "o" + o + "/" : "") + n + ".webp")) { b = BitmapFactory.decodeStream(in, null, op); }
            catch (Exception e) { return null; }
            if (b != null) CACHE.put(key, b);
        }
        return b;
    }

    @Override protected void onDraw(Canvas c) {
        int w = getWidth(), h = getHeight();
        if (bg != null) { m.reset(); float s = Math.max(w / (float) bg.getWidth(), h / (float) bg.getHeight()); m.postScale(s, s); m.postTranslate((w - bg.getWidth() * s) / 2f, (h - bg.getHeight() * s) / 2f); c.drawBitmap(bg, m, paint); }
        else c.drawColor(Color.rgb(40, 20, 70));
        // soft dark floor fade so the platforms and name plates read on any background
        paint.setShader(new LinearGradient(0, h * .45f, 0, h, 0x00140838, 0xB0140838, Shader.TileMode.CLAMP)); c.drawRect(0, h * .45f, w, h, paint); paint.setShader(null);
        List<P> list; synchronized (this) { list = new ArrayList<>(players); }
        java.util.Collections.sort(list, (a, b) -> Integer.compare(a.seat, b.seat));
        int n = list.size(); float[][] slots = lineup(n);
        float sizeFront = Math.min(h * .46f, (w * .90f / Math.max(1, n)) / .68f), sizeBack = sizeFront;
        for (int i = 0; i < n; i++) { P p = list.get(i); boolean back = slots[i][1] == 1; p.size = back ? sizeBack : sizeFront; p.cx = (.05f + .90f * slots[i][0]) * w; p.base = h * .70f; }
        // back row first so the front row overlaps it
        java.util.Collections.sort(list, (a, b) -> Float.compare(a.base, b.base));
        long t = now(); boolean anim = false;
        for (P p : list) {
            float size = p.size;
            platform(c, p.cx, p.base, size, p.me, p.talkUntil > t);
            String name; boolean mirror = false;
            if (p.dance >= 0 && p.dance < BoyView.DANCES.length) { String[] fr = BoyView.DANCES[p.dance]; name = fr[(int) (((t - p.danceAt) / 110) % fr.length)]; anim = true; }
            else { name = BoyView.VIEWS[p.face]; mirror = BoyView.MIRROR[p.face]; }
            Bitmap b = bmp(p.outfit, name);
            if (b != null) {
                float s = size / b.getHeight(); m.reset(); m.postScale(mirror ? -s : s, s);
                m.postTranslate(p.cx - (mirror ? -1 : 1) * b.getWidth() * s / 2f, p.base - b.getHeight() * s);
                c.drawBitmap(b, m, paint);
            }
            plate(c, p);
            if (p.talkUntil > t) anim = true;
        }
        if (anim && clock < 0 && isAttachedToWindow()) postInvalidateOnAnimation();
    }

    private void platform(Canvas c, float cx, float base, float size, boolean me, boolean talk) {
        float rw = size * .46f, rh = size * .11f;
        int glow = talk ? 0xFFFFE27A : me ? 0xFFFFC93C : 0xFF5CC8FF;
        paint.setShader(new RadialGradient(cx, base, rw * 1.5f, (glow & 0xFFFFFF) | 0x66000000, (glow & 0xFFFFFF), Shader.TileMode.CLAMP));
        c.drawOval(new RectF(cx - rw * 1.5f, base - rh * 1.7f, cx + rw * 1.5f, base + rh * 1.7f), paint); paint.setShader(null);
        paint.setColor(0xFF1C1747); c.drawOval(new RectF(cx - rw, base - rh, cx + rw, base + rh), paint);
        paint.setColor(0xFF3F1E96); c.drawOval(new RectF(cx - rw * .92f, base - rh * .86f, cx + rw * .92f, base + rh * .86f), paint);
        paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(Math.max(3f, size * .014f)); paint.setColor(glow); c.drawOval(new RectF(cx - rw, base - rh, cx + rw, base + rh), paint); paint.setStyle(Paint.Style.FILL); paint.setColor(Color.WHITE);
    }

    private void plate(Canvas c, P p) {
        float ts = Math.max(22f, p.size * .085f); text.setTextSize(ts);
        int lim = players.size() > 6 ? 7 : 10; String nm = p.name.length() > lim ? p.name.substring(0, lim) : p.name;
        float tw = text.measureText(nm), chip = ts * 2.1f, pad = ts * .6f, ph = ts * 1.7f, pw = tw + chip + pad * 2;
        float left = p.cx - pw / 2f, top = p.base + p.size * .075f;
        paint.setColor(0xDD1C1747); c.drawRoundRect(new RectF(left, top, left + pw, top + ph), ph / 2, ph / 2, paint);
        paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(Math.max(2f, ts * .09f)); paint.setColor(p.me ? 0xFFFFE27A : 0x88FFFFFF); c.drawRoundRect(new RectF(left, top, left + pw, top + ph), ph / 2, ph / 2, paint); paint.setStyle(Paint.Style.FILL);
        paint.setShader(new LinearGradient(0, top, 0, top + ph, 0xFFFFE27A, 0xFFE08A00, Shader.TileMode.CLAMP)); c.drawRoundRect(new RectF(left + ts * .15f, top + ts * .15f, left + chip, top + ph - ts * .15f), ph / 2, ph / 2, paint); paint.setShader(null);
        text.setColor(0xFF2B1459); text.setTextSize(ts * .8f); c.drawText("Lv " + p.level, left + chip / 2f + ts * .05f, top + ph / 2f + ts * .28f, text);
        text.setTextSize(ts); text.setColor(p.me ? 0xFFFFE27A : Color.WHITE); c.drawText(nm, left + chip + (pw - chip) / 2f, top + ph / 2f + ts * .34f, text);
        paint.setColor(Color.WHITE);
        if (p.talkUntil > now()) { // small speaker mark above the head
            paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(p.size * .018f); paint.setColor(0xFFFFE27A);
            float hx = p.cx, hy = p.base - p.size - p.size * .05f, r = p.size * .05f;
            c.drawArc(new RectF(hx - r, hy - r, hx + r, hy + r), -50, 100, false, paint); c.drawArc(new RectF(hx - r * 1.8f, hy - r * 1.8f, hx + r * 1.8f, hy + r * 1.8f), -50, 100, false, paint);
            paint.setStyle(Paint.Style.FILL); c.drawCircle(hx - r * .9f, hy, r * .35f, paint); paint.setColor(Color.WHITE);
        }
    }

    /** Dragging sideways anywhere on the stage turns your own character. Nothing here moves or turns anyone else. */
    @Override public boolean onTouchEvent(MotionEvent e) {
        int w = Math.max(1, getWidth());
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: downX = e.getX(); turnAcc = 0; moved = false; return true;
            case MotionEvent.ACTION_MOVE: { float dx = e.getX() - downX; int steps = (int) (dx / (w * .035f)) - (int) turnAcc; if (steps != 0) { turnAcc += steps; turnMe(steps); moved = true; } return true; }
            case MotionEvent.ACTION_UP: if (!moved) performClick(); return true;
            default: return true;
        }
    }
    @Override public boolean performClick() { return super.performClick(); }
}
