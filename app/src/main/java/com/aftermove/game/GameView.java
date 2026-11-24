package com.aftermove.game;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

import java.util.ArrayList;
import java.util.List;

/** Draws the tilted neon board and turns taps into moves. All rules live in {@link Engine}. */
public class GameView extends View {
    public interface Listener { void onMoveChosen(Engine.Move move); }

    static final int CYAN = 0xFF3CE1FF, RED = 0xFFFF465C, GOLD = 0xFFFFC84A, BG = 0xFF070B16;
    static final int N = Engine.N;

    private Engine.State state = Engine.newGame();
    private final float[][] disp = new float[2][2];         // runner centre in tile units
    private List<Engine.Move> selectable = null;            // moves the current human may tap
    private int selectablePlayer = 0;
    private Listener listener;
    private float time;
    private final List<float[]> flashes = new ArrayList<>(); // c, r, startTime
    private final List<int[]> hiddenBeacons = new ArrayList<>();
    private float[] trail;                                    // fromC, fromR, player
    private ValueAnimator ticker;

    private final Matrix proj = new Matrix(), inv = new Matrix();
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final float[] buf = new float[8];
    private float slab;
    private Shader sky;
    private float dens;

    public GameView(Context c) { super(c); init(); }
    public GameView(Context c, AttributeSet a) { super(c, a); init(); }

    private void init() {
        dens = getResources().getDisplayMetrics().density;
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeCap(Paint.Cap.ROUND);
        line.setStrokeJoin(Paint.Join.ROUND);
        text.setTextAlign(Paint.Align.CENTER);
        text.setFakeBoldText(true);
        resetDisp();
    }

    public void setListener(Listener l) { listener = l; }

    public void setState(Engine.State s) {
        state = s;
        flashes.clear(); hiddenBeacons.clear(); trail = null;
        resetDisp();
        invalidate();
    }

    /** Show tap targets for this player (null or empty hides them). */
    public void setSelectable(int player, List<Engine.Move> moves) {
        selectablePlayer = player;
        selectable = moves;
        invalidate();
    }

    private void resetDisp() {
        for (int p = 0; p < 2; p++) { disp[p][0] = state.pos[p][0]; disp[p][1] = state.pos[p][1]; }
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        ticker = ValueAnimator.ofFloat(0f, 1f);
        ticker.setDuration(1000);
        ticker.setRepeatCount(ValueAnimator.INFINITE);
        ticker.addUpdateListener(a -> { time += 1f / 60f; invalidate(); });
        ticker.start();
    }

    @Override protected void onDetachedFromWindow() {
        if (ticker != null) ticker.cancel();
        super.onDetachedFromWindow();
    }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        float topW = w * 0.66f, botW = w * 0.96f;
        float y0 = h * 0.05f, y1 = h * 0.90f;
        slab = Math.max(10 * dens, h * 0.028f);
        float[] src = {0, 0, N, 0, N, N, 0, N};
        float[] dst = {(w - topW) / 2f, y0, (w + topW) / 2f, y0, (w + botW) / 2f, y1, (w - botW) / 2f, y1};
        proj.setPolyToPoly(src, 0, dst, 0, 4);
        proj.invert(inv);
        sky = new LinearGradient(0, 0, 0, h, new int[]{0xFF0B1330, 0xFF070B16, 0xFF070B16}, null, Shader.TileMode.CLAMP);
    }

    // ----- projection helpers -----
    private float px, py;
    private void P(float c, float r) {
        buf[0] = c; buf[1] = r;
        proj.mapPoints(buf, 2, buf, 0, 1);
        px = buf[2]; py = buf[3];
    }
    /** Tile width in pixels at row r (used for sizing things that should scale with depth). */
    private float tileW(float r) {
        P(0, r); float x0 = px; P(1, r); return Math.abs(px - x0);
    }

    private int alpha(int color, float a) {
        return (color & 0x00FFFFFF) | (Math.max(0, Math.min(255, Math.round(a * 255))) << 24);
    }

    private void quad(Path p, float c, float r, float c2, float r2) {
        p.reset();
        P(c, r); p.moveTo(px, py);
        P(c2, r); p.lineTo(px, py);
        P(c2, r2); p.lineTo(px, py);
        P(c, r2); p.lineTo(px, py);
        p.close();
    }

    @Override protected void onDraw(Canvas cv) {
        int w = getWidth(), h = getHeight();
        fill.setShader(sky); fill.setStyle(Paint.Style.FILL);
        cv.drawRect(0, 0, w, h, fill);
        fill.setShader(null);

        // faint stars / dust
        fill.setColor(alpha(0xFFFFFFFF, 0.10f));
        for (int i = 0; i < 28; i++) {
            float sx = (i * 977 % 1000) / 1000f * w, sy = (i * 389 % 1000) / 1000f * h * 0.5f;
            cv.drawCircle(sx, sy, (1 + (i % 3)) * dens * 0.6f, fill);
        }

        drawSlab(cv);
        drawTiles(cv);
        drawGrid(cv);
        drawGhosts(cv);
        drawBeacons(cv);
        drawTargets(cv);
        drawRunners(cv);
        drawFlashes(cv);
    }

    private void drawSlab(Canvas cv) {
        // glow under the board then the front face
        P(0, N); float lx = px, ly = py; P(N, N); float rx = px, ry = py;
        for (int k = 5; k >= 1; k--) {
            line.setColor(alpha(CYAN, 0.05f * (6 - k)));
            line.setStrokeWidth(dens * (3 + k * 5));
            cv.drawLine(lx, ly + slab, rx, ry + slab, line);
        }
        path.reset();
        path.moveTo(lx, ly); path.lineTo(rx, ry); path.lineTo(rx, ry + slab); path.lineTo(lx, ly + slab); path.close();
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(0xFF0A2236);
        cv.drawPath(path, fill);
        line.setStrokeWidth(dens * 1.6f); line.setColor(alpha(CYAN, 0.9f));
        cv.drawLine(lx, ly + slab, rx, ry + slab, line);
    }

    private boolean isDest(int c, int r) {
        if (selectable == null) return false;
        int[] me = state.pos[selectablePlayer];
        for (Engine.Move m : selectable) {
            if (m == null) continue;
            if (me[0] + Engine.DIRS[m.d][0] * m.n == c && me[1] + Engine.DIRS[m.d][1] * m.n == r) return true;
        }
        return false;
    }

    private void drawTiles(Canvas cv) {
        fill.setStyle(Paint.Style.FILL);
        for (int r = 0; r < N; r++) {
            for (int c = 0; c < N; c++) {
                quad(path, c + 0.03f, r + 0.03f, c + 0.97f, r + 0.97f);
                int base = ((c + r) % 2 == 0) ? 0xFF123049 : 0xFF0E2740;
                // depth shading: far rows darker
                float depth = 0.65f + 0.35f * (r / (float) (N - 1));
                fill.setColor(shade(base, depth));
                cv.drawPath(path, fill);
                if (isDest(c, r)) {
                    float pulse = 0.55f + 0.25f * (float) Math.sin(time * 5f);
                    fill.setColor(alpha(selectablePlayer == 0 ? CYAN : RED, 0.30f * pulse + 0.1f));
                    cv.drawPath(path, fill);
                }
            }
        }
    }

    private int shade(int color, float f) {
        int r = (int) (Color.red(color) * f), g = (int) (Color.green(color) * f), b = (int) (Color.blue(color) * f);
        return Color.rgb(r, g, b);
    }

    private void drawGrid(Canvas cv) {
        path.reset();
        for (int i = 0; i <= N; i++) {
            P(i, 0); path.moveTo(px, py); P(i, N); path.lineTo(px, py);
            P(0, i); path.moveTo(px, py); P(N, i); path.lineTo(px, py);
        }
        line.setColor(alpha(CYAN, 0.16f)); line.setStrokeWidth(dens * 1.0f);
        cv.drawPath(path, line);
        // neon border, glow by layering
        quad(path, 0, 0, N, N);
        for (int k = 4; k >= 1; k--) {
            line.setColor(alpha(CYAN, 0.07f * (5 - k)));
            line.setStrokeWidth(dens * (2 + k * 4));
            cv.drawPath(path, line);
        }
        line.setColor(alpha(0xFFB8F4FF, 0.95f)); line.setStrokeWidth(dens * 1.8f);
        cv.drawPath(path, line);
    }

    private void drawGhosts(Canvas cv) {
        for (int p = 0; p < 2; p++) {
            Engine.Move q0 = state.q[p][0], q1 = state.q[p][1];
            int col = p == 0 ? CYAN : RED;
            int[] d0 = null;
            if (q0 != null) {
                d0 = Engine.peek(state, p, q0);
                drawGhost(cv, state.pos[p], d0, col, "1", 0.95f);
            }
            if (q1 != null) {
                Engine.State t = state.copy();
                if (d0 != null) t.pos[p] = d0;
                int[] d1 = Engine.peek(t, p, q1);
                drawGhost(cv, t.pos[p], d1, col, "2", 0.55f);
            }
        }
    }

    private void drawGhost(Canvas cv, int[] from, int[] to, int col, String label, float a) {
        if (from[0] == to[0] && from[1] == to[1]) return;
        P(from[0] + 0.5f, from[1] + 0.5f); float x0 = px, y0 = py;
        P(to[0] + 0.5f, to[1] + 0.5f); float x1 = px, y1 = py;
        float tw = tileW(to[1] + 0.5f);
        line.setColor(alpha(col, 0.55f * a)); line.setStrokeWidth(dens * 2f);
        line.setPathEffect(new android.graphics.DashPathEffect(new float[]{dens * 6, dens * 6}, time * 40f));
        cv.drawLine(x0, y0, x1, y1, line);
        line.setPathEffect(null);
        float rr = tw * 0.30f;
        for (int k = 3; k >= 1; k--) {
            line.setColor(alpha(col, 0.07f * a * (4 - k))); line.setStrokeWidth(dens * (2 + k * 3));
            cv.drawCircle(x1, y1, rr, line);
        }
        line.setColor(alpha(col, 0.95f * a)); line.setStrokeWidth(dens * 2.2f);
        cv.drawCircle(x1, y1, rr, line);
        text.setColor(alpha(col, a)); text.setTextSize(rr * 1.1f);
        cv.drawText(label, x1, y1 + rr * 0.38f, text);
    }

    private boolean hidden(int c, int r) {
        for (int[] h : hiddenBeacons) if (h[0] == c && h[1] == r) return true;
        return false;
    }

    private void drawBeacons(Canvas cv) {
        fill.setStyle(Paint.Style.FILL);
        for (int[] b : state.beacons) {
            if (hidden(b[0], b[1])) continue;
            P(b[0] + 0.5f, b[1] + 0.5f);
            float x = px, y = py + (float) Math.sin(time * 3 + b[0] + b[1]) * dens * 2.5f;
            float s = tileW(b[1] + 0.5f) * 0.30f;
            for (int k = 4; k >= 1; k--) {
                fill.setColor(alpha(GOLD, 0.06f * (5 - k)));
                cv.drawCircle(x, y, s * (1 + k * 0.45f), fill);
            }
            path.reset();
            for (int i = 0; i < 8; i++) {
                double a = -Math.PI / 2 + i * Math.PI / 4;
                float rr = (i % 2 == 0) ? s : s * 0.45f;
                float vx = x + (float) Math.cos(a) * rr, vy = y + (float) Math.sin(a) * rr;
                if (i == 0) path.moveTo(vx, vy); else path.lineTo(vx, vy);
            }
            path.close();
            fill.setColor(GOLD); cv.drawPath(path, fill);
            line.setColor(0xFFFFFFFF); line.setStrokeWidth(dens * 1.4f); cv.drawPath(path, line);
        }
    }

    private void drawTargets(Canvas cv) {
        if (selectable == null) return;
        int[] me = state.pos[selectablePlayer];
        text.setTextSize(dens * 12);
        for (Engine.Move m : selectable) {
            if (m == null) continue;
            int c = me[0] + Engine.DIRS[m.d][0] * m.n, r = me[1] + Engine.DIRS[m.d][1] * m.n;
            P(c + 0.5f, r + 0.5f);
            float x = px, y = py;
            float s = tileW(r + 0.5f) * 0.17f;
            int col = selectablePlayer == 0 ? CYAN : RED;
            fill.setColor(alpha(col, 0.25f)); cv.drawCircle(x, y, s * 1.7f, fill);
            fill.setColor(alpha(col, 0.95f)); cv.drawCircle(x, y, s, fill);
            text.setColor(0xFF05101C); text.setTextSize(s * 1.35f);
            cv.drawText("" + m.n, x, y + s * 0.48f, text);
        }
    }

    private void drawRunners(Canvas cv) {
        if (trail != null) {
            int p = (int) trail[2];
            P(trail[0] + 0.5f, trail[1] + 0.5f); float x0 = px, y0 = py;
            P(disp[p][0] + 0.5f, disp[p][1] + 0.5f);
            int col = p == 0 ? CYAN : RED;
            for (int k = 3; k >= 1; k--) {
                line.setColor(alpha(col, 0.12f * (4 - k))); line.setStrokeWidth(dens * (3 + k * 6));
                cv.drawLine(x0, y0, px, py, line);
            }
            line.setColor(alpha(0xFFFFFFFF, 0.8f)); line.setStrokeWidth(dens * 2);
            cv.drawLine(x0, y0, px, py, line);
        }
        int first = disp[0][1] <= disp[1][1] ? 0 : 1;   // draw back (smaller row) first
        for (int k = 0; k < 2; k++) drawRunner(cv, k == 0 ? first : 1 - first);
    }

    private void drawRunner(Canvas cv, int p) {
        int col = p == 0 ? CYAN : RED;
        P(disp[p][0] + 0.5f, disp[p][1] + 0.5f);
        float x = px, y = py, s = tileW(disp[p][1] + 0.5f) * 0.34f;
        fill.setStyle(Paint.Style.FILL);
        // shadow
        fill.setColor(alpha(0xFF000000, 0.45f));
        cv.drawOval(x - s * 1.05f, y + s * 0.55f, x + s * 1.05f, y + s * 1.0f, fill);
        // glow
        for (int k = 5; k >= 1; k--) { fill.setColor(alpha(col, 0.07f * (6 - k))); cv.drawCircle(x, y - s * 0.2f, s * (1 + k * 0.38f), fill); }
        float cy = y - s * 0.25f;
        if (p == 0) {
            fill.setColor(shade(col, 0.45f)); cv.drawCircle(x, cy, s, fill);
            fill.setColor(col); cv.drawCircle(x, cy - s * 0.04f, s * 0.9f, fill);
            fill.setColor(alpha(0xFFFFFFFF, 0.55f)); cv.drawCircle(x - s * 0.15f, cy - s * 0.25f, s * 0.5f, fill);
            fill.setColor(0xFFFFFFFF); cv.drawCircle(x, cy, s * 0.2f, fill);
        } else {
            hex(x, cy, s * 1.05f); fill.setColor(shade(col, 0.45f)); cv.drawPath(path, fill);
            hex(x, cy - s * 0.05f, s * 0.95f); fill.setColor(col); cv.drawPath(path, fill);
            hex(x - s * 0.08f, cy - s * 0.2f, s * 0.55f); fill.setColor(alpha(0xFFFFFFFF, 0.55f)); cv.drawPath(path, fill);
            fill.setColor(0xFFFFFFFF); cv.drawCircle(x, cy, s * 0.2f, fill);
        }
        // turn marker
        if (state.winner < 0 && state.turn == p) {
            line.setColor(alpha(0xFFFFFFFF, 0.5f + 0.4f * (float) Math.sin(time * 6)));
            line.setStrokeWidth(dens * 2);
            cv.drawCircle(x, cy, s * 1.35f, line);
        }
    }

    private void hex(float x, float y, float r) {
        path.reset();
        for (int i = 0; i < 6; i++) {
            double a = Math.toRadians(60 * i + 30);
            float vx = x + (float) Math.cos(a) * r, vy = y + (float) Math.sin(a) * r;
            if (i == 0) path.moveTo(vx, vy); else path.lineTo(vx, vy);
        }
        path.close();
    }

    private void drawFlashes(Canvas cv) {
        for (int i = flashes.size() - 1; i >= 0; i--) {
            float[] f = flashes.get(i);
            float u = (time - f[2]) / 0.7f;
            if (u > 1) { flashes.remove(i); continue; }
            P(f[0] + 0.5f, f[1] + 0.5f);
            float x = px, y = py;
            float rad = tileW(f[1] + 0.5f) * (0.2f + 0.9f * u);
            line.setColor(alpha(GOLD, 1 - u)); line.setStrokeWidth(dens * (5 - 3 * u));
            cv.drawCircle(x, y, rad, line);
        }
    }

    // ----- input -----
    @Override public boolean onTouchEvent(MotionEvent e) {
        if (selectable == null || selectable.isEmpty()) return super.onTouchEvent(e);
        if (e.getAction() == MotionEvent.ACTION_DOWN) return true;
        if (e.getAction() == MotionEvent.ACTION_UP) {
            float[] pt = {e.getX(), e.getY()};
            inv.mapPoints(pt);
            int c = (int) Math.floor(pt[0]), r = (int) Math.floor(pt[1]);
            Engine.Move m = moveForTile(c, r);
            if (m != null && listener != null) { performClick(); listener.onMoveChosen(m); }
            return true;
        }
        return super.onTouchEvent(e);
    }

    @Override public boolean performClick() { return super.performClick(); }

    /** Package visible for tests: which move a tap on tile (c,r) means for the current selectable player. */
    Engine.Move moveForTile(int c, int r) {
        if (selectable == null) return null;
        int[] me = state.pos[selectablePlayer];
        for (Engine.Move m : selectable) {
            if (m == null) continue;
            if (me[0] + Engine.DIRS[m.d][0] * m.n == c && me[1] + Engine.DIRS[m.d][1] * m.n == r) return m;
        }
        return null;
    }

    /** Screen position of the centre of tile (c,r), for tests and tutorials. */
    public float[] tileCentre(int c, int r) {
        P(c + 0.5f, r + 0.5f);
        return new float[]{px, py};
    }

    // ----- animation -----
    /** Animate the events that were already applied to the state. */
    public void playEvents(List<Engine.Event> events, Runnable done) {
        hiddenBeacons.clear();
        for (Engine.Event ev : events) if (ev.collected != null) hiddenBeacons.add(ev.collected);
        playFrom(new ArrayList<>(events), 0, done);
    }

    private void playFrom(List<Engine.Event> evs, int i, Runnable done) {
        if (i >= evs.size()) {
            hiddenBeacons.clear(); trail = null; resetDisp(); invalidate();
            if (done != null) done.run();
            return;
        }
        final Engine.Event ev = evs.get(i);
        if (ev.from == null || (ev.steps == 0 && ev.shovedFrom == null)) {
            finishEvent(ev);
            playFrom(evs, i + 1, done);
            return;
        }
        final int p = ev.player;
        final int sp = Engine.opp(p);
        if (ev.echo) trail = new float[]{ev.from[0], ev.from[1], p};
        ValueAnimator a = ValueAnimator.ofFloat(0f, 1f);
        a.setDuration(150L * Math.max(1, ev.steps) + 160);
        a.setInterpolator(new DecelerateInterpolator());
        a.addUpdateListener(v -> {
            float u = (float) v.getAnimatedValue();
            disp[p][0] = ev.from[0] + (ev.to[0] - ev.from[0]) * u;
            disp[p][1] = ev.from[1] + (ev.to[1] - ev.from[1]) * u;
            if (ev.shovedFrom != null) {
                disp[sp][0] = ev.shovedFrom[0] + (ev.shovedTo[0] - ev.shovedFrom[0]) * u;
                disp[sp][1] = ev.shovedFrom[1] + (ev.shovedTo[1] - ev.shovedFrom[1]) * u;
            }
        });
        a.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator an) {
                finishEvent(ev);
                postDelayed(() -> playFrom(evs, i + 1, done), ev.echo ? 120 : 60);
            }
        });
        a.start();
    }

    private void finishEvent(Engine.Event ev) {
        if (ev.collected != null) {
            flashes.add(new float[]{ev.collected[0], ev.collected[1], time});
            for (int k = hiddenBeacons.size() - 1; k >= 0; k--) {
                int[] h = hiddenBeacons.get(k);
                if (h[0] == ev.collected[0] && h[1] == ev.collected[1]) hiddenBeacons.remove(k);
            }
        }
        trail = null;
    }
             }
