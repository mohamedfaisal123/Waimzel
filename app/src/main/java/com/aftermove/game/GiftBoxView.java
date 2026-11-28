package com.aftermove.game;

import android.content.Context;
import android.graphics.*;
import android.view.MotionEvent;
import android.view.View;
import java.util.List;
import java.util.Random;

/**
 * The reward box scene, drawn from one clock: idle float, shake, flash and lid pop with confetti, then the gift cards fly out one by one and flip.
 * Everything is a function of the time since the tap, so a screenshot at any moment is exact. Cosmetic code only, no game rules here.
 */
final class GiftBoxView extends View {
    interface Listener { void onTap(); void onSound(String name); void onFinished(); }
    static final float SHAKE_END = 1.05f, CARD_START = 1.55f, CARD_GAP = 0.55f, CARD_TIME = 0.8f;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG), tp = new Paint(Paint.ANTI_ALIAS_FLAG);
    private List<GiftBox.Gift> gifts; private Bitmap[] icons; private String[] labels, captions; private boolean[] rare;
    private float clock = -1f;           // seconds since the tap; negative = waiting for the tap
    private long start;
    private boolean running, finished, opened;
    private Listener l;
    private final Random rnd = new Random(5);
    private final float[][] part = new float[90][7];   // angle, speed, size, hue index, spin, delay, kind
    private static final int[] COLORS = {0xFFFFE27A, 0xFFFF7BD5, 0xFF7AD7FF, 0xFFB69BFF, 0xFFFFFFFF, 0xFF8DFFA8};
    private boolean sound1, sound2;
    private final boolean[] cardSound = new boolean[3];

    GiftBoxView(Context c) {
        super(c); setTag("gift_box_view");
        for (float[] q : part) { q[0] = (float) (rnd.nextFloat() * Math.PI * 2); q[1] = 0.35f + rnd.nextFloat() * 0.9f; q[2] = 0.012f + rnd.nextFloat() * 0.016f; q[3] = rnd.nextInt(COLORS.length); q[4] = (rnd.nextFloat() - .5f) * 14; q[5] = rnd.nextFloat() * 0.12f; q[6] = rnd.nextInt(3); }
        setLayerType(LAYER_TYPE_HARDWARE, null);
    }
    void setListener(Listener x) { l = x; }
    void setGifts(List<GiftBox.Gift> g, Bitmap[] ic, String[] lab, String[] cap, boolean[] rr) { gifts = g; icons = ic; labels = lab; captions = cap; rare = rr; }
    private boolean busy;
    /** The server has not answered yet: allow a new tap. */
    void reset() { busy = false; }
    boolean isOpened() { return opened; }
    boolean isFinished() { return finished; }
    /** Starts the opening sequence. */
    void play() { if (opened) return; opened = true; start = System.nanoTime(); running = true; clock = 0; postInvalidateOnAnimation(); }
    /** Test and screenshot helper: show the scene at an exact time since the tap (sounds and callbacks are not fired). */
    void showAt(float t) { running = false; opened = t >= 0; clock = t; invalidate(); }
    float cardsDoneAt() { return CARD_START + (gifts == null ? 0 : gifts.size() - 1) * CARD_GAP + CARD_TIME; }

    @Override public boolean onTouchEvent(MotionEvent e) {
        if (e.getAction() == MotionEvent.ACTION_UP && !opened && !busy) { busy = true; if (l != null) l.onTap(); else play(); }
        return true;
    }
    private void sh(Shader x) { p.setColor(0xFF000000); p.setShader(x); }
    private static float ease(float x) { x = Math.max(0, Math.min(1, x)); return 1 - (float) Math.pow(1 - x, 3); }
    private static float back(float x) { x = Math.max(0, Math.min(1, x)); float c1 = 1.9f, c3 = c1 + 1; return 1 + c3 * (float) Math.pow(x - 1, 3) + c1 * (float) Math.pow(x - 1, 2); }

    @Override protected void onDraw(Canvas cv) {
        try { draw1(cv); } catch (RuntimeException e) { CrashLog.note(getContext(), e); if (running) { running = false; finished = true; if (l != null) l.onFinished(); } }
    }
    private void draw1(Canvas cv) {
        if (running) { clock = (System.nanoTime() - start) / 1e9f; }
        int w = getWidth(), h = getHeight(); float u = h / 360f * 1.2f;
        float t = clock, idle = (System.nanoTime() / 1e9f);
        if (!running) idle = 0.6f;
        float cx = w / 2f, cy = h * 0.5f;
        // dim background so the scene reads over any screen
        cv.drawColor(0x8A2A1070);
        RadialGradient bgG = new RadialGradient(cx, cy, h * 0.9f, new int[]{0x88B58CFF, 0x00000000}, null, Shader.TileMode.CLAMP); p.setShader(bgG); cv.drawRect(0, 0, w, h, p); p.setShader(null);
        float glow = t < 0 ? 0.55f + 0.1f * (float) Math.sin(idle * 2.2) : t < SHAKE_END ? 0.6f + 0.4f * t / SHAKE_END : 1f - 0.45f * ease((t - SHAKE_END) / 1.6f);
        drawRays(cv, cx, cy - 20 * u, h, glow, idle);
        // sounds
        if (running && l != null) {
            if (!sound1 && t >= 0) { sound1 = true; l.onSound("shake"); }
            if (!sound2 && t >= SHAKE_END) { sound2 = true; l.onSound("open"); }
            for (int i = 0; gifts != null && i < gifts.size() && i < 3; i++) if (!cardSound[i] && t >= CARD_START + i * CARD_GAP + CARD_TIME * 0.55f) { cardSound[i] = true; l.onSound("card"); }
        }
        // box
        float boxS = 1f, dy = 0, rot = 0, alpha = 1f;
        if (t < 0) { dy = (float) Math.sin(idle * 2.4) * 6 * u; rot = (float) Math.sin(idle * 1.7) * 1.5f; }
        else if (t < SHAKE_END) {
            float k = t / SHAKE_END; rot = (float) Math.sin(t * 38) * (3 + 11 * k); dy = -Math.abs((float) Math.sin(t * 19)) * 10 * u * k; boxS = 1 + 0.08f * k;
        } else { float k = ease((t - SHAKE_END - 0.35f) / 0.8f); dy = k * h * 0.42f; alpha = 1 - k; boxS = 1.08f - 0.25f * k; }
        if (alpha > 0.01f) drawBox(cv, cx, cy + dy, u * boxS, rot, t, alpha);
        // sparkle stars around the box while waiting and shaking
        if (t < SHAKE_END) for (int i = 0; i < 7; i++) {
            float ph = (idle * 0.9f + i * 0.37f) % 1f, a = (float) Math.sin(ph * Math.PI); float ang = i * 0.9f + idle * 0.3f, r = (95 + 25 * (i % 3)) * u;
            star(cv, cx + (float) Math.cos(ang) * r * 1.3f, cy - 20 * u + (float) Math.sin(ang) * r * 0.7f, (5 + 5 * (i % 2)) * u * a, 0xFFFFE27A, (int) (230 * a));
        }
        // flash at the open
        if (t >= SHAKE_END && t < SHAKE_END + 0.45f) { float a = 1 - (t - SHAKE_END) / 0.45f; p.setColor(Color.argb((int) (190 * a * a), 255, 244, 200)); cv.drawRect(0, 0, w, h, p); }
        // confetti burst
        if (t >= SHAKE_END) drawBurst(cv, cx, cy - 10 * u, h, t - SHAKE_END);
        // cards
        if (gifts != null && t >= CARD_START - 0.1f) drawCards(cv, w, h, t);
        if (running) {
            if (t >= cardsDoneAt() + 0.2f && !finished) { finished = true; running = false; if (l != null) l.onFinished(); }
            else postInvalidateOnAnimation();
        } else if (t >= cardsDoneAt() + 0.2f) finished = true;
    }

    private void drawRays(Canvas cv, float cx, float cy, int h, float glow, float t) {
        cv.save(); cv.rotate(t * 12, cx, cy);
        int n = 14; float R = h * 1.1f;
        for (int i = 0; i < n; i++) {
            Path q = new Path(); float a0 = (float) (i * 2 * Math.PI / n), a1 = a0 + (float) (Math.PI / n * 0.75);
            q.moveTo(cx, cy); q.lineTo(cx + (float) Math.cos(a0) * R, cy + (float) Math.sin(a0) * R); q.lineTo(cx + (float) Math.cos(a1) * R, cy + (float) Math.sin(a1) * R); q.close();
            sh(new RadialGradient(cx, cy, R, new int[]{Color.argb((int) (120 * glow), 255, 226, 122), 0x00FFE27A}, null, Shader.TileMode.CLAMP)); cv.drawPath(q, p);
        }
        p.setShader(null); cv.restore();
        sh(new RadialGradient(cx, cy, h * 0.42f, new int[]{Color.argb((int) (170 * glow), 255, 214, 90), 0x00FFD65A}, null, Shader.TileMode.CLAMP)); cv.drawCircle(cx, cy, h * 0.42f, p); p.setShader(null);
    }

    private void drawBox(Canvas cv, float cx, float cy, float s, float rot, float t, float alpha) {
        int a = (int) (255 * alpha);
        cv.save(); cv.rotate(rot, cx, cy + 70 * s); 
        // shadow
        p.setColor(Color.argb((int) (90 * alpha), 0, 0, 0)); cv.drawOval(cx - 92 * s, cy + 82 * s, cx + 92 * s, cy + 104 * s, p);
        float bw = 150 * s, bh = 100 * s, bx = cx - bw / 2, by = cy - 10 * s;
        RectF body = new RectF(bx, by, bx + bw, by + bh);
        sh(new LinearGradient(0, by, 0, by + bh, mul(0xFF7C4EEA, a), mul(0xFF40208F, a), Shader.TileMode.CLAMP)); cv.drawRoundRect(body, 14 * s, 14 * s, p); p.setShader(null);
        p.setColor(Color.argb((int) (60 * alpha), 255, 255, 255)); cv.drawRoundRect(new RectF(bx + 8 * s, by + 8 * s, bx + 28 * s, by + bh - 8 * s), 8 * s, 8 * s, p);
        sh(new LinearGradient(0, by, 0, by + bh, mul(0xFFFFE27A, a), mul(0xFFE59A12, a), Shader.TileMode.CLAMP)); cv.drawRect(cx - 14 * s, by, cx + 14 * s, by + bh, p); p.setShader(null);
        // lid
        float lidLift = 0, lidRot = 0, la = alpha;
        if (t >= SHAKE_END) { float k = (t - SHAKE_END) / 0.6f; lidLift = ease(k) * 260 * s; lidRot = ease(k) * -38; la = alpha * Math.max(0, 1 - Math.max(0, (t - SHAKE_END - 0.35f) / 0.4f)); }
        else if (t > 0) lidLift = Math.abs((float) Math.sin(t * 19)) * 4 * s * (t / SHAKE_END);
        if (la > 0.01f) {
            int b = (int) (255 * la);
            cv.save(); cv.translate(0, -lidLift); cv.rotate(lidRot, cx, by - 6 * s);
            RectF lid = new RectF(bx - 9 * s, by - 34 * s, bx + bw + 9 * s, by + 8 * s);
            sh(new LinearGradient(0, lid.top, 0, lid.bottom, mul(0xFF9366FF, b), mul(0xFF5A30BE, b), Shader.TileMode.CLAMP)); cv.drawRoundRect(lid, 12 * s, 12 * s, p); p.setShader(null);
            p.setColor(Color.argb((int) (70 * la), 255, 255, 255)); cv.drawRoundRect(new RectF(lid.left + 8 * s, lid.top + 5 * s, lid.right - 8 * s, lid.top + 12 * s), 4 * s, 4 * s, p);
            sh(new LinearGradient(0, lid.top, 0, lid.bottom, mul(0xFFFFE27A, b), mul(0xFFE59A12, b), Shader.TileMode.CLAMP)); cv.drawRect(cx - 14 * s, lid.top, cx + 14 * s, lid.bottom, p); p.setShader(null);
            // bow
            p.setColor(mul(0xFFFFD34D, b)); cv.save(); cv.rotate(-28, cx - 20 * s, lid.top - 8 * s); cv.drawOval(cx - 46 * s, lid.top - 30 * s, cx - 2 * s, lid.top - 2 * s, p); cv.restore();
            cv.save(); cv.rotate(28, cx + 20 * s, lid.top - 8 * s); cv.drawOval(cx + 2 * s, lid.top - 30 * s, cx + 46 * s, lid.top - 2 * s, p); cv.restore();
            p.setColor(mul(0xFFE59A12, b)); cv.drawCircle(cx, lid.top - 8 * s, 10 * s, p);
            p.setColor(Color.argb((int) (140 * la), 255, 255, 255)); cv.drawCircle(cx - 3 * s, lid.top - 11 * s, 3.5f * s, p);
            cv.restore();
        }
        cv.restore();
    }
    private static int mul(int c, int a) { return Color.argb(a * Color.alpha(c) / 255, Color.red(c), Color.green(c), Color.blue(c)); }

    private void drawBurst(Canvas cv, float cx, float cy, int h, float t) {
        for (float[] q : part) {
            float tt = t - q[5]; if (tt < 0 || tt > 2.4f) continue;
            float sp = q[1] * h * 1.25f, x = cx + (float) Math.cos(q[0]) * sp * (1 - (float) Math.exp(-tt * 2.2f)) / 1.6f, y = cy + (float) Math.sin(q[0]) * sp * (1 - (float) Math.exp(-tt * 2.2f)) / 1.6f + 0.9f * h * tt * tt * 0.55f - h * 0.25f * tt * 0.3f;
            float a = Math.min(1f, (2.4f - tt) / 0.8f), sz = q[2] * h;
            p.setColor(mul(COLORS[(int) q[3]], (int) (255 * a)));
            cv.save(); cv.translate(x, y); cv.rotate(q[4] * tt * 40);
            if (q[6] == 0) cv.drawRect(-sz, -sz * .5f, sz, sz * .5f, p); else if (q[6] == 1) cv.drawCircle(0, 0, sz * .7f, p); else star(cv, 0, 0, sz * 1.2f, COLORS[(int) q[3]], (int) (255 * a));
            cv.restore();
        }
    }
    private void star(Canvas cv, float x, float y, float r, int color, int a) {
        if (r <= 0.5f) return; Path s = new Path(); s.moveTo(x, y - r); s.quadTo(x, y, x + r, y); s.quadTo(x, y, x, y + r); s.quadTo(x, y, x - r, y); s.quadTo(x, y, x, y - r); s.close();
        p.setColor(mul(color, a)); cv.drawPath(s, p);
    }

    private void drawCards(Canvas cv, int w, int h, float t) {
        int n = gifts.size(); float dd = getResources().getDisplayMetrics().density, top = h * 0.2f, avail = (h - 92 * dd) - top; float ch = Math.min(h * 0.48f, avail / 1.06f), cw = ch * 0.72f; if (n * cw + (n - 1) * cw * 0.14f > w * 0.94f) { cw = w * 0.94f / (n + (n - 1) * 0.14f); ch = cw / 0.72f; } float gap = cw * 0.14f, total = n * cw + (n - 1) * gap, x0 = (w - total) / 2f, cy = top + avail / 2f, ox = w / 2f, oy = h * 0.5f;
        for (int i = 0; i < n; i++) {
            float k = (t - (CARD_START + i * CARD_GAP)) / CARD_TIME; if (k <= 0) continue; k = Math.min(1f, k);
            float fly = back(Math.min(1f, k / 0.65f)), tx = x0 + i * (cw + gap) + cw / 2f;
            float x = ox + (tx - ox) * fly, y = oy + (cy - oy) * fly - (float) Math.sin(Math.min(1f, k / 0.65f) * Math.PI) * h * 0.08f;
            float sc = 0.35f + 0.65f * fly, flip = Math.max(0f, Math.min(1f, (k - 0.5f) / 0.5f));
            float sx = Math.abs((float) Math.cos(flip * Math.PI)); boolean front = flip >= 0.5f;
            float pop = k >= 1f ? 1f + 0.05f * (float) Math.max(0, Math.sin((t - (CARD_START + i * CARD_GAP + CARD_TIME)) * 14)) * (float) Math.exp(-(t - (CARD_START + i * CARD_GAP + CARD_TIME)) * 4) : 1f;
            cv.save(); cv.translate(x, y); cv.scale(sc * (flip < 1f ? Math.max(0.02f, sx) : 1f) * pop, sc * pop);
            card(cv, cw, ch, i, front, t);
            cv.restore();
        }
    }
    private void card(Canvas cv, float cw, float ch, int i, boolean front, float t) {
        RectF r = new RectF(-cw / 2, -ch / 2, cw / 2, ch / 2); float rad = cw * 0.1f;
        boolean rr = rare != null && rare[i];
        if (rr) { sh(new RadialGradient(0, 0, ch * 0.85f, new int[]{0x99FFE27A, 0x00FFE27A}, null, Shader.TileMode.CLAMP)); cv.drawCircle(0, 0, ch * 0.85f, p); p.setShader(null); }
        if (!front) {
            sh(new LinearGradient(0, r.top, 0, r.bottom, 0xFFFFD34D, 0xFFB86F0A, Shader.TileMode.CLAMP)); cv.drawRoundRect(r, rad, rad, p); p.setShader(null);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(cw * 0.03f); p.setColor(0xFFFFF3B0); cv.drawRoundRect(new RectF(r.left + cw * .06f, r.top + cw * .06f, r.right - cw * .06f, r.bottom - cw * .06f), rad * .7f, rad * .7f, p); p.setStyle(Paint.Style.FILL);
            star(cv, 0, 0, cw * 0.28f, 0xFFFFF3B0, 255); return;
        }
        sh(new LinearGradient(0, r.top, 0, r.bottom, rr ? 0xFF4A2C9E : 0xFF35207A, 0xFF1C1050, Shader.TileMode.CLAMP)); cv.drawRoundRect(r, rad, rad, p); p.setShader(null);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(cw * (rr ? 0.035f : 0.02f)); p.setColor(rr ? 0xFFFFE27A : 0xAAFFFFFF); cv.drawRoundRect(r, rad, rad, p); p.setStyle(Paint.Style.FILL);
        Bitmap b = icons == null ? null : icons[i];
        if (b != null) { float box = cw * 0.72f, bs = Math.min(box / b.getWidth(), (ch * 0.5f) / b.getHeight()); float bw = b.getWidth() * bs, bh = b.getHeight() * bs;
            tp.setFilterBitmap(true); cv.drawBitmap(b, null, new RectF(-bw / 2, r.top + ch * 0.1f, bw / 2, r.top + ch * 0.1f + bh), tp); }
        tp.setTextAlign(Paint.Align.CENTER); tp.setTypeface(Wz.heavy()); tp.setColor(0xFFFFE27A); tp.setTextSize(cw * (labels[i].length() > 6 ? 0.2f : 0.27f)); tp.setShadowLayer(cw * 0.02f, 0, cw * 0.015f, 0xAA000000);
        cv.drawText(labels[i], 0, r.bottom - ch * 0.2f, tp);
        tp.setColor(0xFFFFFFFF); tp.setTextSize(cw * 0.14f); tp.setTypeface(Typeface.DEFAULT_BOLD); cv.drawText(captions[i], 0, r.bottom - ch * 0.07f, tp); tp.clearShadowLayer();
        // soft shine sweep
        if (rr) { float sh = ((t * 0.7f + i * 0.3f) % 1.6f) - 0.3f; p.setColor(0x33FFFFFF); cv.save(); cv.clipPath(roundPath(r, rad)); cv.rotate(18); cv.drawRect(r.left + (sh * 1.6f - 0.3f) * cw, r.top - ch, r.left + (sh * 1.6f - 0.3f) * cw + cw * 0.18f, r.bottom + ch, p); cv.restore(); }
    }
    private static Path roundPath(RectF r, float rad) { Path q = new Path(); q.addRoundRect(r, rad, rad, Path.Direction.CW); return q; }
}
