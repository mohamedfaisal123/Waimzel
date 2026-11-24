package com.aftermove.game;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.View;
import java.util.ArrayList;
import java.util.List;

/** INK WAR views: board with ink walls, top bar, wordless legend. */
final class InkUi {
    private InkUi() {}

    interface Listener { void onPreview(int action); }

    static final class Board extends View {
        private InkGame.State state;
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), line = new Paint(Paint.ANTI_ALIAS_FLAG);
        private float ts, ox, oy;
        private int len = InkGame.WALL_LEN, preview = -1;
        private boolean selecting;
        private int[][] shown;               // runner positions while animating
        private Listener listener;
        private final android.os.Handler h = new android.os.Handler(android.os.Looper.getMainLooper());

        Board(Context c) { super(c); }
        Board(Context c, android.util.AttributeSet a) { super(c, a); }
        void setListener(Listener l) { listener = l; }
        void setState(InkGame.State s) { state = s; shown = null; preview = -1; invalidate(); }
        void setSelecting(boolean b) { selecting = b; preview = -1; invalidate(); }
        void setLen(int l) { len = l; preview = -1; invalidate(); }
        int preview() { return preview; }

        /** Animates run-phase steps, then calls done. */
        void play(final List<InkGame.Step> steps, final Runnable done) {
            if (state == null || steps == null || steps.isEmpty()) { done.run(); return; }
            shown = new int[4][];
            for (int i = 0; i < state.players; i++) shown[i] = new int[]{-9, -9};
            for (InkGame.Step s : steps) if (shown[s.player][0] == -9) { shown[s.player][0] = s.fromC; shown[s.player][1] = s.fromR; }
            final int[] k = {0};
            h.post(new Runnable() { public void run() {
                if (k[0] >= steps.size()) { shown = null; invalidate(); done.run(); return; }
                InkGame.Step s = steps.get(k[0]++);
                shown[s.player][0] = s.toC; shown[s.player][1] = s.toR;
                invalidate();
                h.postDelayed(this, 170);
            }});
        }

        @Override protected void onMeasure(int w, int hh) {
            int s = Math.min(MeasureSpec.getSize(w), MeasureSpec.getSize(hh));
            setMeasuredDimension(MeasureSpec.getSize(w), MeasureSpec.getSize(hh));
        }

        private int bn() { return state == null ? InkGame.N : state.n; }
        private int ownerColor(int o) { return o == InkGame.NEUTRAL ? 0xFF8EA2BC : Look.COLORS[o - 1]; }

        private void layoutBoard() {
            ts = Math.min(getWidth(), getHeight()) / (float) bn();
            ox = (getWidth() - ts * bn()) / 2f; oy = (getHeight() - ts * bn()) / 2f;
        }

        /** Action for a touch point: near a grid line = wall, otherwise the tapped tile = move. -1 when nothing fits. */
        int actionForTouch(float x, float y) {
            layoutBoard();
            float gx = (x - ox) / ts, gy = (y - oy) / ts;
            if (gx < 0 || gy < 0 || gx > bn() || gy > bn()) return -1;
            float fx = gx - Math.round(gx), fy = gy - Math.round(gy);
            float near = Math.min(Math.abs(fx), Math.abs(fy));
            if (near < .2f) {
                int type, c, r;
                if (Math.abs(fy) <= Math.abs(fx)) { type = 0; r = Math.round(gy); c = (int) Math.floor(gx); }
                else { type = 1; c = Math.round(gx); r = (int) Math.floor(gy); }
                if (type == 0) { if (r < 1 || r > bn() - 1) return -1; c = Math.max(0, Math.min(c, bn() - len)); }
                else { if (c < 1 || c > bn() - 1) return -1; r = Math.max(0, Math.min(r, bn() - len)); }
                for (int i = 0; i < InkGame.runs(bn()).size(); i++) {
                    InkGame.Run w = InkGame.runs(bn()).get(i);
                    if (w.type == type && w.c == c && w.r == r && w.len == len) return i;
                }
                return -1;
            }
            int c = (int) Math.floor(gx), r = (int) Math.floor(gy);
            return InkGame.MOVE_BASE + c * bn() + r;
        }

        @Override public boolean onTouchEvent(MotionEvent e) {
            if (!selecting) return false;
            if (e.getAction() == MotionEvent.ACTION_DOWN || e.getAction() == MotionEvent.ACTION_MOVE || e.getAction() == MotionEvent.ACTION_UP) {
                int idx = actionForTouch(e.getX(), e.getY());
                if (idx != preview) { preview = idx; invalidate(); if (listener != null) listener.onPreview(idx); }
                return true;
            }
            return super.onTouchEvent(e);
        }

        @Override protected void onDraw(Canvas cv) {
            if (state == null) return;
            layoutBoard();
            for (int c = 0; c < bn(); c++) for (int r = 0; r < bn(); r++) {
                fill.setColor(((c + r) & 1) == 0 ? Look.TILE : Look.TILE2);
                float l = ox + c * ts, t = oy + r * ts;
                cv.drawRoundRect(l + 1.5f, t + 1.5f, l + ts - 1.5f, t + ts - 1.5f, ts * .12f, ts * .12f, fill);
            }
            {
                float cx = ox + (InkGame.centre(bn()) + .5f) * ts, cy = oy + (InkGame.centre(bn()) + .5f) * ts;
                fill.setColor(0x33FFC84A); cv.drawCircle(cx, cy, ts * .46f, fill);
                line.setStyle(Paint.Style.STROKE); line.setColor(Look.GOLD); line.setStrokeWidth(ts * .07f); line.setPathEffect(null);
                cv.drawCircle(cx, cy, ts * .36f, line); cv.drawCircle(cx, cy, ts * .18f, line);
            }
            if (selecting && state.winner < 0) {   // legal steps for whoever moves now
                for (int m : InkGame.moves(state, state.placer())) {
                    fill.setColor((Look.COLORS[state.placer()] & 0x00FFFFFF) | 0x44000000);
                    cv.drawCircle(ox + (m / bn() + .5f) * ts, oy + (m % bn() + .5f) * ts, ts * .3f, fill);
                }
            }
            line.setStyle(Paint.Style.STROKE); line.setStrokeCap(Paint.Cap.ROUND); line.setPathEffect(null);
            line.setStrokeWidth(ts * .12f);
            for (int c = 0; c < bn(); c++) for (int r = 1; r < bn(); r++) if (state.h[c][r] != 0) {
                line.setColor(ownerColor(state.h[c][r]));
                cv.drawLine(ox + c * ts + ts * .06f, oy + r * ts, ox + (c + 1) * ts - ts * .06f, oy + r * ts, line);
            }
            for (int c = 1; c < bn(); c++) for (int r = 0; r < bn(); r++) if (state.v[c][r] != 0) {
                line.setColor(ownerColor(state.v[c][r]));
                cv.drawLine(ox + c * ts, oy + r * ts + ts * .06f, ox + c * ts, oy + (r + 1) * ts - ts * .06f, line);
            }
            if (preview >= InkGame.MOVE_BASE) {
                int m = preview - InkGame.MOVE_BASE;
                boolean ok = InkGame.legal(state, preview);
                line.setStyle(Paint.Style.STROKE); line.setStrokeWidth(ts * .07f);
                line.setColor(ok ? Look.COLORS[state.placer()] : 0xFFFF465C);
                cv.drawCircle(ox + (m / bn() + .5f) * ts, oy + (m % bn() + .5f) * ts, ts * .4f, line);
            } else if (preview >= 0) {
                InkGame.Run w = InkGame.runs(bn()).get(preview);
                boolean ok = InkGame.legal(state, preview);
                line.setStrokeWidth(ts * .12f);
                line.setColor(ok ? Look.COLORS[state.placer()] : 0xFFFF465C);
                line.setPathEffect(new DashPathEffect(new float[]{ts * .14f, ts * .1f}, 0));
                if (w.type == 0) cv.drawLine(ox + w.c * ts, oy + w.r * ts, ox + (w.c + w.len) * ts, oy + w.r * ts, line);
                else cv.drawLine(ox + w.c * ts, oy + w.r * ts, ox + w.c * ts, oy + (w.r + w.len) * ts, line);
                line.setPathEffect(null);
            }
            for (int p = 0; p < state.players; p++) {
                int[] ps = shown != null && shown[p] != null ? shown[p] : state.pos[p];
                float x = ox + (ps[0] + .5f) * ts + (p - (state.players - 1) / 2f) * ts * .06f, y = oy + (ps[1] + .5f) * ts;
                fill.setColor(0x55000000); cv.drawCircle(x, y, ts * .34f, fill);
                fill.setColor(Look.COLORS[p]); Look.marker(cv, p, x, y, ts * .3f, fill);
            }
        }
    }

    static final class Hud extends View {
        private InkGame.State state;
        private int[] types = new int[4];
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), line = new Paint(Paint.ANTI_ALIAS_FLAG);
        Hud(Context c) { super(c); }
        Hud(Context c, android.util.AttributeSet a) { super(c, a); }
        void set(InkGame.State s, int[] t) { state = s; types = t; invalidate(); }
        @Override protected void onMeasure(int w, int h) {
            setMeasuredDimension(MeasureSpec.getSize(w), (int) (64 * getResources().getDisplayMetrics().density));
        }
        @Override protected void onDraw(Canvas cv) {
            if (state == null) return;
            int n = state.players;
            float gap = getWidth() * .02f, cw = (getWidth() - gap * (n - 1)) / n, h = getHeight();
            for (int p = 0; p < n; p++) {
                float l = p * (cw + gap);
                fill.setStyle(Paint.Style.FILL); fill.setColor(0xCC0A1220);
                cv.drawRoundRect(l, 2, l + cw, h - 2, h * .22f, h * .22f, fill);
                boolean active = state.placer() == p && state.winner < 0;
                line.setStyle(Paint.Style.STROKE); line.setColor(Look.COLORS[p]);
                line.setStrokeWidth(active ? h * .07f : h * .03f); line.setAlpha(active ? 255 : 130);
                cv.drawRoundRect(l, 2, l + cw, h - 2, h * .22f, h * .22f, line);
                fill.setColor(Look.COLORS[p]);
                Look.marker(cv, p, l + h * .42f, h * .38f, h * .2f, fill);
                for (int i = 0; i < types[p]; i++) {
                    float bh = h * (.1f + .06f * i);
                    cv.drawRect(l + h * .22f + i * h * .12f, h * .78f - bh, l + h * .22f + i * h * .12f + h * .08f, h * .78f, fill);
                }
                float px = l + h * .85f, step = Math.min(h * .2f, (cw - h * .95f) / InkGame.WALLS);
                for (int i = 0; i < InkGame.WALLS; i++) {
                    float x = px + i * step + step * .3f;
                    if (i < state.walls[p]) { fill.setColor(Look.COLORS[p]); cv.drawRoundRect(x, h * .3f, x + step * .45f, h * .72f, 3, 3, fill); }
                    else { line.setColor(0xFF4A5876); line.setAlpha(255); line.setStrokeWidth(2); cv.drawRoundRect(x, h * .3f, x + step * .45f, h * .72f, 3, 3, line); }
                }
            }
        }
    }

    /** Wordless how-to: step one tile or place one wall; jump over runners; first on the centre wins. */
    static final class Legend extends View {
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), line = new Paint(Paint.ANTI_ALIAS_FLAG);
        Legend(Context c) { super(c); }
        @Override protected void onMeasure(int w, int h) {
            setMeasuredDimension(MeasureSpec.getSize(w), (int) (3 * 78 * getResources().getDisplayMetrics().density));
        }
        @Override protected void onDraw(Canvas cv) {
            float rh = getHeight() / 3f, u = rh * .3f, cx = getWidth() / 2f;
            // row 1: one action per turn: a step OR a wall
            fill.setColor(Look.COLORS[0]); cv.drawCircle(cx - u * 5, rh * .5f, u * .8f, fill);
            fill.setColor(0xFFF0F4FF); Look.arrow(cv, 3, cx - u * 3, rh * .5f, u * .6f, fill);
            fill.setColor(0x55FFFFFF); cv.drawCircle(cx - u * 1.2f, rh * .5f, u * .8f, fill);
            line.setStyle(Paint.Style.STROKE); line.setStrokeCap(Paint.Cap.ROUND); line.setStrokeWidth(u * .45f); line.setColor(Look.COLORS[1]);
            cv.drawLine(cx + u * 1.5f, rh * .5f - u, cx + u * 1.5f, rh * .5f + u, line);
            cv.drawLine(cx + u * 3f, rh * .5f, cx + u * 6f, rh * .5f, line);
            // row 2: a runner in front: jump over it
            fill.setColor(Look.COLORS[0]); cv.drawCircle(cx - u * 5, rh * 1.5f, u * .8f, fill);
            fill.setColor(Look.COLORS[1]); cv.drawCircle(cx - u * 2.6f, rh * 1.5f, u * .8f, fill);
            fill.setColor(0xFFF0F4FF); Look.arrow(cv, 3, cx + u * .4f, rh * 1.5f, u * .6f, fill);
            fill.setColor(0x55FFFFFF); cv.drawCircle(cx + u * 2.6f, rh * 1.5f, u * .8f, fill);
            // row 3: first on the centre wins
            fill.setColor(Look.COLORS[0]); cv.drawCircle(cx - u * 4, rh * 2.5f, u * .8f, fill);
            fill.setColor(0xFFF0F4FF); Look.arrow(cv, 3, cx - u * 1.8f, rh * 2.5f, u * .6f, fill);
            line.setColor(Look.GOLD); line.setStrokeWidth(u * .3f);
            cv.drawCircle(cx + u * 1.5f, rh * 2.5f, u * 1.1f, line); cv.drawCircle(cx + u * 1.5f, rh * 2.5f, u * .55f, line);
        }
    }
}
