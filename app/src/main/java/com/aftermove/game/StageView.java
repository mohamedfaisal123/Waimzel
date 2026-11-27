package com.aftermove.game;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The stage of an online room: every player's real 2D character, drawn with their own outfit, walking, turning (the 11 turn views) and dancing.
 * Remote players glide to the last position the server sent. Tap the floor to walk, drag on your own character to turn, a dance plays its drawn frames.
 * Simulation only: drawn from the game's own art; never run on a device.
 */
public class StageView extends View {
    public interface Me { void changed(int x, int y, int face, int dance); }

    static final class P {
        int seat, outfit, level, face, dance = -1; String name = "";
        float x = .5f, y = .6f, tx = .5f, ty = .6f; long danceAt; long talkUntil; boolean me;
    }

    private static final Map<String, Bitmap> CACHE = new ConcurrentHashMap<>();
    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG), text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Matrix m = new Matrix();
    private final List<P> players = new ArrayList<>();
    private Bitmap bg; private Me listener; private int mySeat = -1;
    private long clock = -1;                  // tests fix the clock
    private float downX, downY, turnAcc; private boolean turning, moved;

    public StageView(Context c) {
        super(c);
        text.setTextAlign(Paint.Align.CENTER); text.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        try (InputStream in = c.getAssets().open("home/bg_blur.webp")) { bg = BitmapFactory.decodeStream(in); } catch (Exception e) { bg = null; }
    }
    public void setMe(Me l) { listener = l; }
    void setClockForTest(long ms) { clock = ms; }
    private long now() { return clock >= 0 ? clock : android.os.SystemClock.uptimeMillis(); }

    synchronized P find(int seat) { for (P p : players) if (p.seat == seat) return p; return null; }
    public synchronized void join(int seat, String name, int outfit, int level, boolean me) {
        P p = find(seat); if (p == null) { p = new P(); p.seat = seat; players.add(p); p.x = p.tx = .15f + .7f * ((seat * 37) % 100) / 100f; p.y = p.ty = .5f + .35f * ((seat * 53) % 100) / 100f; }
        p.name = name; p.outfit = outfit; p.level = level; p.me = me; if (me) mySeat = seat;
        preload(outfit); postInvalidate();
    }
    public synchronized void leave(int seat) { P p = find(seat); if (p != null) players.remove(p); postInvalidate(); }
    public synchronized void presence(int seat, int x, int y, int face, int dance) {
        P p = find(seat); if (p == null || p.me) return;
        p.tx = x / 1000f; p.ty = y / 1000f; p.face = Math.max(0, Math.min(10, face)); setDance(p, dance); postInvalidate();
    }
    public synchronized void dance(int seat, int dance) { P p = find(seat); if (p != null) { setDance(p, dance); postInvalidate(); } }
    public synchronized void talking(int seat) { P p = find(seat); if (p != null) { p.talkUntil = now() + 400; postInvalidate(); } }
    public synchronized void level(int seat, int level) { P p = find(seat); if (p != null) p.level = level; }
    private void setDance(P p, int d) { if (d != p.dance) { p.dance = d; p.danceAt = now(); } }
    synchronized int count() { return players.size(); }
    synchronized int[] mine() { P p = find(mySeat); return p == null ? null : new int[]{Math.round(p.tx * 1000), Math.round(p.ty * 1000), p.face, p.dance}; }
    /** Start or stop my dance (-1 stops). */
    public synchronized void danceMe(int d) { P p = find(mySeat); if (p == null) return; setDance(p, d); fire(p); postInvalidate(); }
    public synchronized int myDance() { P p = find(mySeat); return p == null ? -1 : p.dance; }
    public synchronized void turnMe(int steps) { P p = find(mySeat); if (p == null) return; p.face = ((p.face + steps) % 11 + 11) % 11; fire(p); postInvalidate(); }
    public synchronized void walkMe(float fx, float fy) {
        P p = find(mySeat); if (p == null) return;
        fx = Math.max(.05f, Math.min(.95f, fx)); fy = Math.max(.42f, Math.min(.95f, fy));
        p.face = faceFor(fx - p.tx, fy - p.ty); p.tx = fx; p.ty = fy; if (p.dance >= 0) setDance(p, -1); fire(p); postInvalidate();
    }
    private void fire(P p) { if (listener != null) listener.changed(Math.round(p.tx * 1000), Math.round(p.ty * 1000), p.face, p.dance); }

    /** Turn view (0..10, see BoyView) for a walking direction on the stage (dx right, dy down). */
    static int faceFor(float dx, float dy) {
        if (Math.abs(dx) < .001f && Math.abs(dy) < .001f) return 0;
        double a = Math.toDegrees(Math.atan2(dx, dy));          // 0 = toward the viewer, 90 = right, -90 = left, 180 = away
        int k = (int) Math.round(((a + 360) % 360) / 45.0) % 8;
        return new int[]{0, 9, 8, 6, 5, 4, 2, 1}[k];           // down, down-right, right, up-right, up, up-left, left, down-left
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
                List<P> list; synchronized (this) { list = new ArrayList<>(players); }
        java.util.Collections.sort(list, (a, b) -> Float.compare(a.y, b.y));
        long t = now(); boolean anim = false;
        for (P p : list) {
            float dx = p.tx - p.x, dy = p.ty - p.y;
            if (Math.abs(dx) + Math.abs(dy) > .004f) { p.x += dx * .18f; p.y += dy * .18f; anim = true; if (!p.me) p.face = p.face; } else { p.x = p.tx; p.y = p.ty; }
            boolean walking = Math.abs(dx) + Math.abs(dy) > .01f;
            float size = h * (.26f + .14f * p.y);
            String name; boolean mirror = false; float bob = 0;
            if (p.dance >= 0 && p.dance < BoyView.DANCES.length) { String[] fr = BoyView.DANCES[p.dance]; name = fr[(int) (((t - p.danceAt) / 110) % fr.length)]; anim = true; }
            else { name = BoyView.VIEWS[p.face]; mirror = BoyView.MIRROR[p.face]; if (walking) { bob = (float) Math.abs(Math.sin(t / 90.0)) * size * .03f; anim = true; } }
            Bitmap b = bmp(p.outfit, name);
            float cx = p.x * w, base = p.y * h - bob;
            // soft ground shadow
            paint.setColor(Color.argb(70, 0, 0, 0)); c.drawOval(new RectF(cx - size * .22f, p.y * h - size * .03f, cx + size * .22f, p.y * h + size * .03f), paint); paint.setColor(Color.WHITE);
            if (b != null) {
                float s = size / b.getHeight(); m.reset(); m.postScale(mirror ? -s : s, s);
                m.postTranslate(cx - (mirror ? -1 : 1) * b.getWidth() * s / 2f, base - b.getHeight() * s);
                c.drawBitmap(b, m, paint);
            }
            if (p.talkUntil > t) { paint.setColor(Color.argb(200, 255, 226, 122)); paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(size * .02f); c.drawCircle(cx, base - size - size * .06f, size * .07f, paint); c.drawCircle(cx, base - size - size * .06f, size * .12f, paint); paint.setStyle(Paint.Style.FILL); paint.setColor(Color.WHITE); anim = true; }
            text.setTextSize(Math.max(20f, size * .075f));
            text.setColor(Color.argb(190, 20, 8, 50)); c.drawText(p.name + "  Lv " + p.level, cx + 2, p.y * h + size * .10f + 2, text);
            text.setColor(p.me ? Color.rgb(255, 226, 122) : Color.WHITE); c.drawText(p.name + "  Lv " + p.level, cx, p.y * h + size * .10f, text);
        }
        if (anim && clock < 0 && isAttachedToWindow()) postInvalidateOnAnimation();
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        int w = Math.max(1, getWidth()), h = Math.max(1, getHeight());
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: {
                downX = e.getX(); downY = e.getY(); turnAcc = 0; moved = false; turning = false;
                P me; synchronized (this) { me = find(mySeat); }
                if (me != null) { float size = h * (.26f + .14f * me.y); if (Math.abs(downX - me.x * w) < size * .3f && downY < me.y * h && downY > me.y * h - size) turning = true; }
                return true;
            }
            case MotionEvent.ACTION_MOVE: {
                if (turning) { float dx = e.getX() - downX; int steps = (int) (dx / (w * .03f)) - (int) turnAcc; if (steps != 0) { turnAcc += steps; turnMe(steps); } }
                if (Math.abs(e.getX() - downX) + Math.abs(e.getY() - downY) > 14) moved = true;
                return true;
            }
            case MotionEvent.ACTION_UP:
                if (!turning && !moved) { walkMe(e.getX() / w, e.getY() / h); performClick(); }
                return true;
            default: return true;
        }
    }
    @Override public boolean performClick() { return super.performClick(); }
}
