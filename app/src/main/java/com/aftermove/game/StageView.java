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

    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG), text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Matrix m = new Matrix();
    private final List<P> players = new ArrayList<>();
    private Bitmap bg; private Me listener; private StageAvatars avatars; private int mySeat = -1;
    private long clock = -1;
    private float downX, turnAcc; private boolean moved;

    public StageView(Context c) {
        super(c);
        avatars = new SpriteAvatars(c, this::postInvalidate);
        text.setTextAlign(Paint.Align.CENTER); text.setTypeface(Wz.heavy());
        try (InputStream in = c.getAssets().open("home/bg2.webp")) { bg = BitmapFactory.decodeStream(in); } catch (Exception e) { bg = null; }
    }
    public void setMe(Me l) { listener = l; }
    /** Swap the character renderer (the 2D sprites today, a 3D model later). Layout, slots, control and dance state do not depend on it. */
    public void setAvatars(StageAvatars a) { avatars = a; postInvalidate(); }
    void setClockForTest(long ms) { clock = ms; }
    private long now() { return clock >= 0 ? clock : android.os.SystemClock.uptimeMillis(); }

    synchronized P find(int seat) { for (P p : players) if (p.seat == seat) return p; return null; }
    public synchronized void join(int seat, String name, int outfit, int level, boolean me) {
        P p = find(seat); if (p == null) { p = new P(); p.seat = seat; players.add(p); }
        p.name = name; p.outfit = outfit; p.level = level; p.me = me; if (me) mySeat = seat;
        avatars.prepare(outfit); postInvalidate();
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

    @Override protected void onDraw(Canvas c) {
        int w = getWidth(), h = getHeight();
        if (bg != null) { m.reset(); float s = Math.max(w / (float) bg.getWidth(), h / (float) bg.getHeight()); m.postScale(s, s); m.postTranslate((w - bg.getWidth() * s) / 2f, (h - bg.getHeight() * s) / 2f); c.drawBitmap(bg, m, paint); }
        else c.drawColor(Color.rgb(40, 20, 70));
        // soft dark floor fade so the platforms and name plates read on any background
        paint.setShader(new LinearGradient(0, h * .72f, 0, h, 0x00140838, 0x30140838, Shader.TileMode.CLAMP)); c.drawRect(0, h * .72f, w, h, paint); paint.setShader(null);
        List<P> list; synchronized (this) { list = new ArrayList<>(players); }
        java.util.Collections.sort(list, (a, b) -> Integer.compare(a.seat, b.seat));
        int n = list.size(); float[][] slots = lineup(n);
        float sizeFront = Math.min(h * .46f, (w * .90f / Math.max(1, n)) / avatars.aspect()), sizeBack = sizeFront;
        for (int i = 0; i < n; i++) { P p = list.get(i); boolean back = slots[i][1] == 1; p.size = back ? sizeBack : sizeFront; p.cx = (.05f + .90f * slots[i][0]) * w; p.base = h * .76f; }
        // back row first so the front row overlaps it
        java.util.Collections.sort(list, (a, b) -> Float.compare(a.base, b.base));
        long t = now(); boolean anim = false;
        for (P p : list) {
            float size = p.size;
            groundShadow(c, p);
            if (avatars.draw(c, p.outfit, p.face, p.dance, t - p.danceAt, p.cx, p.base, size)) anim = true;
            plate(c, p);
            if (p.talkUntil > t) anim = true;
        }
        if (anim && clock < 0 && isAttachedToWindow()) postInvalidateOnAnimation();
    }

    private void groundShadow(Canvas c, P p) {
        float rw = p.size * .26f, rh = p.size * .045f;
        paint.setShader(new RadialGradient(p.cx, p.base, rw, 0x77000000, 0x00000000, Shader.TileMode.CLAMP));
        c.drawOval(new RectF(p.cx - rw, p.base - rh, p.cx + rw, p.base + rh), paint); paint.setShader(null);
        if (p.me) { paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(Math.max(2f, p.size * .01f)); paint.setColor(0xDDFFE27A); c.drawOval(new RectF(p.cx - rw * .8f, p.base - rh * .7f, p.cx + rw * .8f, p.base + rh * .7f), paint); paint.setStyle(Paint.Style.FILL); paint.setColor(Color.WHITE); }
    }

    /** Name and level straight under the character, no plate. */
    private void outline(Canvas c, String t, float x, float y, float ts) {
        text.setStyle(Paint.Style.STROKE); text.setStrokeWidth(Math.max(3f, ts * .22f)); text.setStrokeJoin(Paint.Join.ROUND); text.setColor(0xE60A0528); c.drawText(t, x, y, text); text.setStyle(Paint.Style.FILL);
    }
    private void plate(Canvas c, P p) {
        float ts = Math.max(22f, p.size * .075f); int lim = players.size() > 6 ? 8 : 12; String nm = p.name.length() > lim ? p.name.substring(0, lim) : p.name;
        float y = p.base + p.size * .10f;
        text.setTextSize(ts); outline(c, nm, p.cx, y, ts); text.setColor(p.me ? 0xFFFFE27A : Color.WHITE); c.drawText(nm, p.cx, y, text);
        text.setTextSize(ts * .8f); outline(c, "Lv " + p.level, p.cx, y + ts * .95f, ts * .8f); text.setColor(p.me ? 0xFFFFC85A : 0xFFE6E6F5); c.drawText("Lv " + p.level, p.cx, y + ts * .95f, text);
        if (p.talkUntil > now()) {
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
