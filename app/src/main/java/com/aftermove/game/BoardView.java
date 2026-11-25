package com.aftermove.game;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;
import java.util.ArrayList;
import java.util.List;

/** Flat 2D top-down board for Game.State. No words on it: colours, shapes, arrows and dots only. */
public class BoardView extends View {
    public interface Listener { void onMoveChosen(Game.Move move); }

    private Game.State state;
    private Listener listener;
    private int selPlayer = -1;
    private List<Game.Move> selMoves;
    private float[][] disp = new float[4][2];      // displayed runner positions (tile units)
    private final List<int[]> hiddenBeacons = new ArrayList<>();
    private float pulse = 0f;                      // 0..1 looping, drives the glow
    private float flashT = 1f; private int[] flashTile;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private ValueAnimator loop;
    private float ox, oy, ts;

    public BoardView(Context c) { super(c); init(); }
    public BoardView(Context c, AttributeSet a) { super(c, a); init(); }

    private void init() { line.setStyle(Paint.Style.STROKE); setLayerType(LAYER_TYPE_SOFTWARE, null); }
    public void setListener(Listener l) { listener = l; }

    public void setState(Game.State s) {
        state = s;
        for (int p = 0; p < s.players; p++) { disp[p][0] = s.pos[p][0]; disp[p][1] = s.pos[p][1]; }
        hiddenBeacons.clear();
        invalidate();
    }

    public void setSelectable(int player, List<Game.Move> moves) { selPlayer = player; selMoves = moves; invalidate(); }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        loop = ValueAnimator.ofFloat(0f, 1f);
        loop.setDuration(1600); loop.setRepeatCount(ValueAnimator.INFINITE);
        loop.addUpdateListener(a -> { pulse = (float) a.getAnimatedValue(); invalidate(); });
        loop.start();
    }
    @Override protected void onDetachedFromWindow() { if (loop != null) loop.cancel(); super.onDetachedFromWindow(); }

    private void layoutBoard() {
        float side = Math.min(getWidth(), getHeight()) - 8;
        ts = side / Game.N;
        ox = (getWidth() - side) / 2f; oy = (getHeight() - side) / 2f;
    }
    private float cx(float c) { return ox + (c + .5f) * ts; }
    private float cy(float r) { return oy + (r + .5f) * ts; }

    @Override protected void onDraw(Canvas cv) {
        if (state == null) return;
        layoutBoard();
        cv.drawColor(Look.BG);
        float pulseA = (float) (0.5 + 0.5 * Math.sin(pulse * 2 * Math.PI));
        // tiles and walls
        for (int c = 0; c < Game.N; c++) for (int r = 0; r < Game.N; r++) {
            float l = ox + c * ts, t = oy + r * ts;
            fill.setStyle(Paint.Style.FILL);
            if (state.tpl.wall[c][r]) {
                fill.setColor(Look.WALL);
                cv.drawRoundRect(l + 2, t + 2, l + ts - 2, t + ts - 2, ts * .14f, ts * .14f, fill);
                line.setColor(0xFF6A7A9A); line.setStrokeWidth(ts * .06f);
                cv.drawLine(l + ts * .25f, t + ts * .75f, l + ts * .75f, t + ts * .25f, line);
            } else {
                fill.setColor((c + r) % 2 == 0 ? Look.TILE : Look.TILE2);
                cv.drawRoundRect(l + 1.5f, t + 1.5f, l + ts - 1.5f, t + ts - 1.5f, ts * .12f, ts * .12f, fill);
            }
        }
        // start markers are not drawn; beacons
        for (int[] b : state.beacons) {
            if (hidden(b[0], b[1])) continue;
            fill.setColor(0x33FFC84A); cv.drawCircle(cx(b[0]), cy(b[1]), ts * (.36f + .06f * pulseA), fill);
            fill.setColor(Look.GOLD); Look.star(cv, cx(b[0]), cy(b[1]), ts * .27f, fill);
        }
        // echo ghosts (dashed outline marker with arrow and pips for distance)
        for (int p = 0; p < state.players; p++) for (int k = 0; k < 2; k++) {
            Game.Move m = state.q[p][k];
            if (m == null) continue;
            float gx = cx(state.pos[p][0] + Game.DIRS[m.d][0] * m.n), gy = cy(state.pos[p][1] + Game.DIRS[m.d][1] * m.n);
            int gc = state.pos[p][0] + Game.DIRS[m.d][0] * m.n, gr = state.pos[p][1] + Game.DIRS[m.d][1] * m.n;
            if (gc < 0 || gr < 0 || gc >= Game.N || gr >= Game.N) continue;
            line.setColor(Look.COLORS[p]); line.setStrokeWidth(ts * .06f);
            line.setPathEffect(new DashPathEffect(new float[]{ts * .12f, ts * .1f}, 0));
            line.setAlpha(k == 0 ? 255 : 130);
            Look.marker(cv, p, gx, gy, ts * .3f, line);
            line.setPathEffect(null);
            fill.setColor(Look.COLORS[p]); fill.setAlpha(k == 0 ? 230 : 120);
            Look.arrow(cv, m.d, gx, gy, ts * .16f, fill); fill.setAlpha(255);
            // k: one dot = fires next turn, two dots = the turn after
            for (int i = 0; i <= k; i++) cv.drawCircle(gx - ts * .09f * k + ts * .18f * i, gy + ts * .36f, ts * .045f, fill);
        }
        // legal targets for the human to move
        if (selMoves != null && selPlayer >= 0) {
            for (Game.Move m : selMoves) {
                if (m == null) continue;
                int c = state.pos[selPlayer][0] + Game.DIRS[m.d][0] * m.n, r = state.pos[selPlayer][1] + Game.DIRS[m.d][1] * m.n;
                float x = cx(c), y = cy(r);
                fill.setColor(Look.COLORS[selPlayer]); fill.setAlpha((int) (70 + 60 * pulseA));
                cv.drawRoundRect(x - ts * .45f, y - ts * .45f, x + ts * .45f, y + ts * .45f, ts * .14f, ts * .14f, fill);
                fill.setAlpha(255); Look.arrow(cv, m.d, x, y - ts * .04f, ts * .22f, fill);
                for (int i = 0; i < m.n; i++) cv.drawCircle(x + (i - (m.n - 1) / 2f) * ts * .14f, y + ts * .32f, ts * .04f, fill);
            }
        }
        // runners
        for (int p = 0; p < state.players; p++) {
            float x = cx(disp[p][0]), y = cy(disp[p][1]);
            fill.setColor(Look.COLORS[p]); fill.setAlpha(60); cv.drawCircle(x, y, ts * .5f, fill); fill.setAlpha(255);
            if (state.turn == p && state.winner < 0) {
                line.setColor(0xFFFFFFFF); line.setStrokeWidth(ts * .05f); line.setAlpha(120 + (int) (100 * pulseA));
                cv.drawCircle(x, y, ts * .47f, line); line.setAlpha(255);
            }
            fill.setColor(Look.COLORS[p]); Look.marker(cv, p, x, y, ts * .3f, fill);
            fill.setColor(Look.BG); Look.marker(cv, p, x, y, ts * .12f, fill);
        }
        if (flashTile != null && flashT < 1f) {
            line.setColor(Look.GOLD); line.setStrokeWidth(ts * .07f); line.setAlpha((int) (255 * (1 - flashT)));
            cv.drawCircle(cx(flashTile[0]), cy(flashTile[1]), ts * (.3f + .6f * flashT), line); line.setAlpha(255);
        }
    }

    private boolean hidden(int c, int r) { for (int[] h : hiddenBeacons) if (h[0] == c && h[1] == r) return true; return false; }

    /** Which legal move (if any) a tap on tile (c,r) selects. Used by touch and by tests. */
    public Game.Move moveForTile(int c, int r) {
        if (selMoves == null || selPlayer < 0) return null;
        for (Game.Move m : selMoves) {
            if (m == null) continue;
            if (state.pos[selPlayer][0] + Game.DIRS[m.d][0] * m.n == c && state.pos[selPlayer][1] + Game.DIRS[m.d][1] * m.n == r) return m;
        }
        return null;
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        if (e.getActionMasked() == MotionEvent.ACTION_UP && listener != null && state != null) {
            layoutBoard();
            int c = (int) Math.floor((e.getX() - ox) / ts), r = (int) Math.floor((e.getY() - oy) / ts);
            Game.Move m = moveForTile(c, r);
            if (m != null) { performClick(); listener.onMoveChosen(m); }
        }
        return true;
    }
    @Override public boolean performClick() { return super.performClick(); }

    // ---------- animation ----------
    public void playEvents(List<Game.Event> events, Runnable done) { playFrom(events, 0, done); }

    private void playFrom(final List<Game.Event> evs, final int i, final Runnable done) {
        if (i >= evs.size()) { if (done != null) done.run(); return; }
        final Game.Event ev = evs.get(i);
        final float[] a = {ev.from[0], ev.from[1]}, b = {ev.to[0], ev.to[1]};
        final int p = ev.player;
        if (ev.collected != null) hiddenBeacons.add(ev.collected);
        ValueAnimator va = ValueAnimator.ofFloat(0f, 1f);
        va.setDuration(ev.steps == 0 ? 120 : 140L + 90L * ev.steps);
        va.addUpdateListener(an -> {
            float f = (float) an.getAnimatedValue();
            disp[p][0] = a[0] + (b[0] - a[0]) * f; disp[p][1] = a[1] + (b[1] - a[1]) * f;
            invalidate();
        });
        va.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator an) {
                disp[p][0] = b[0]; disp[p][1] = b[1];
                if (ev.shoved >= 0) { disp[ev.shoved][0] = ev.shovedTo[0]; disp[ev.shoved][1] = ev.shovedTo[1]; }
                if (ev.collected != null) {
                    flashTile = ev.collected; flashT = 0f;
                    ValueAnimator fl = ValueAnimator.ofFloat(0f, 1f); fl.setDuration(380);
                    fl.addUpdateListener(x -> { flashT = (float) x.getAnimatedValue(); invalidate(); });
                    fl.start();
                }
                hiddenBeacons.clear();
                invalidate();
                postDelayed(() -> playFrom(evs, i + 1, done), ev.collected != null ? 260 : 60);
            }
        });
        va.start();
    }
}
