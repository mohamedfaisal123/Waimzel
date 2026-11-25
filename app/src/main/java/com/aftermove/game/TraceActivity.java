package com.aftermove.game;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;
import com.aftermove.game.party.trace.TraceActions;
import com.aftermove.game.party.trace.TraceEngine;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** TRACE screen: you are a runner (seat 0) in the maze, the computer is the hunter. Hold a direction to move. Rules live in TraceEngine. */
public class TraceActivity extends BaseActivity {
    static final String EXTRA_PLAYERS = "players";
    private Maze maze;
    private int players = 2;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Look.apply(Points.skin(this));
        players = Math.max(2, Math.min(4, getIntent().getIntExtra(EXTRA_PLAYERS, 2)));
        FrameLayout root = new FrameLayout(this);
        maze = new Maze(this);
        root.addView(maze, new FrameLayout.LayoutParams(-1, -1));
        root.addView(corner(getString(R.string.tr_back), 0xFF3A3F55, "back", Gravity.TOP | Gravity.START, 48, v -> GameChrome.confirmLeave(this)));
        GameChrome.addHelp(this, root, R.array.help_trace);
        root.addView(corner(getString(R.string.bt_new), 0xFF2A9D5C, "new", Gravity.TOP | Gravity.END, 80, v -> maze.begin(players, System.nanoTime())));
        setContentView(root);
        maze.begin(players, System.nanoTime());
    }
    private TextView corner(String t, int fill, String tag, int grav, int wDp, View.OnClickListener l) {
        TextView v = new TextView(this);
        v.setText(t); v.setTextColor(Color.WHITE); v.setTextSize(14); v.setGravity(Gravity.CENTER); v.setTag(tag);
        v.setTypeface(Typeface.create("sans-serif-rounded", Typeface.BOLD));
        v.setBackground(Ui.shape(this, fill, 0x88FFFFFF, 1.5f, 18)); v.setOnClickListener(l);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(Ui.dp(this, wDp), Ui.dp(this, 40), grav);
        lp.setMargins(Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 10), 0);
        v.setLayoutParams(lp);
        return v;
    }
    @Override protected void onPause() { super.onPause(); maze.running(false); }
    @Override protected void onResume() { super.onResume(); maze.running(true); }

    static final class Maze extends View {
        private static final int STEP = 50;
        final TraceEngine e = new TraceEngine();
        private final Handler h = new Handler(Looper.getMainLooper());
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private boolean on, paid;
        private int held = -1, heldPointer = -1, earned;
        private String matchKey = "0";
        private final RectF[] dir = new RectF[4];
        private final RectF run = new RectF(), hide = new RectF(), decoy = new RectF();
        private final Runnable loop = new Runnable() { @Override public void run() { if (on) { step(); h.postDelayed(this, STEP); } } };

        Maze(Context c) { super(c); setTag("maze"); for (int i = 0; i < 4; i++) dir[i] = new RectF(); }

        void begin(int n, long seed) {
            boolean[] human = new boolean[n]; human[0] = true;
            e.startWithRole(n, human, seed, false, Feedback.level(getContext()) - 1);
            paid = false; earned = 0; held = -1; matchKey = Long.toString(seed); invalidate();
        }
        void running(boolean r) { on = r; h.removeCallbacks(loop); if (r) h.postDelayed(loop, STEP); }
        void step() {
            if (!e.isOver()) {
                if (held >= 0) e.act(0, TraceActions.MOVE, held);
                e.tick(STEP);
                for (int s = 1; s < e.players(); s++) e.aiStep(s);
            }
            if (e.isOver() && !paid) {
                paid = true;
                Map<String, Integer> f = new HashMap<>();
                if (e.status(0) == TraceEngine.ST_ESCAPED) f.put("escape", 1);
                { if (e.keysBy(0) > 0) f.put("key", e.keysBy(0)); }
                earned = PartyRewards.pay(getContext(), "trace", matchKey, f);
            }
            invalidate();
        }
        void press(int d) { held = d; }
        void act(int action, int arg) { e.act(0, action, arg); invalidate(); }

        @Override protected void onSizeChanged(int w, int hh, int ow, int oh) {
            float u = Ui.dp(getContext(), 56), g = Ui.dp(getContext(), 6), cx = u * 1.8f, cy = hh - u * 1.8f;
            dir[0].set(cx - u / 2, cy - u * 1.5f - g, cx + u / 2, cy - u / 2 - g);
            dir[2].set(cx - u / 2, cy + u / 2 + g, cx + u / 2, cy + u * 1.5f + g);
            dir[3].set(cx - u * 1.5f - g, cy - u / 2, cx - u / 2 - g, cy + u / 2);
            dir[1].set(cx + u / 2 + g, cy - u / 2, cx + u * 1.5f + g, cy + u / 2);
            float rx = w - u * 2.3f;
            run.set(rx, hh - u * 3.9f, rx + u * 2.0f, hh - u * 3.1f);
            hide.set(rx, hh - u * 2.9f, rx + u * 2.0f, hh - u * 2.1f);
            decoy.set(rx, hh - u * 1.9f, rx + u * 2.0f, hh - u * 1.1f);
        }

        @Override public boolean onTouchEvent(MotionEvent ev) {
            int a = ev.getActionMasked(), i = ev.getActionIndex();
            if (a == MotionEvent.ACTION_DOWN || a == MotionEvent.ACTION_POINTER_DOWN) {
                float x = ev.getX(i), y = ev.getY(i);
                for (int d = 0; d < 4; d++) if (dir[d].contains(x, y)) { held = d; heldPointer = ev.getPointerId(i); }
                if (run.contains(x, y)) act(TraceActions.SET_RUN, e.isRunning(0) ? 0 : 1);
                if (hide.contains(x, y)) act(e.isHidden(0) ? TraceActions.UNHIDE : TraceActions.HIDE, 0);
                if (decoy.contains(x, y)) act(TraceActions.DECOY, 0);
            } else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_POINTER_UP || a == MotionEvent.ACTION_CANCEL) {
                if (a == MotionEvent.ACTION_CANCEL || ev.getPointerId(i) == heldPointer) { held = -1; heldPointer = -1; }
            }
            return true;
        }

        private void button(Canvas c, RectF r, String t, int fill) {
            p.setStyle(Paint.Style.FILL); p.setColor(fill); c.drawRoundRect(r, 24, 24, p);
            p.setColor(Color.WHITE); p.setTextAlign(Paint.Align.CENTER); p.setTextSize(Ui.dp(getContext(), 16)); p.setTypeface(Typeface.create("sans-serif-rounded", Typeface.BOLD));
            c.drawText(t, r.centerX(), r.centerY() + Ui.dp(getContext(), 5), p);
        }
        static final String[] ARROW = {"^", ">", "v", "<"};

        @Override protected void onDraw(Canvas c) {
            Context ctx = getContext();
            int W = getWidth(), H = getHeight();
            c.drawColor(0xFF0A0A14);
            float u = Ui.dp(ctx, 1);
            float cs = Math.min(W * 0.58f / TraceEngine.W, H * 0.80f / TraceEngine.H);
            float ox = (W - cs * TraceEngine.W) / 2f + u * 36, oy = u * 56;
            p.setStyle(Paint.Style.FILL); p.setColor(0xFF14172A);
            c.drawRect(ox, oy, ox + cs * TraceEngine.W, oy + cs * TraceEngine.H, p);
            int mx = e.cellX(0), my = e.cellY(0);
            boolean hid = e.isHidden(0);
            // lockers, key parts, gate
            for (int y = 0; y < TraceEngine.H; y++) for (int x = 0; x < TraceEngine.W; x++) if (e.isLocker(x, y)) { p.setColor(0xFF3A5A7A); c.drawRect(ox + x * cs + cs * 0.2f, oy + y * cs + cs * 0.2f, ox + (x + 1) * cs - cs * 0.2f, oy + (y + 1) * cs - cs * 0.2f, p); }
            p.setColor(0xFFFFE066);
            for (int[] k : e.keyPartCells()) c.drawCircle(ox + (k[0] + 0.5f) * cs, oy + (k[1] + 0.5f) * cs, cs * 0.22f, p);
            double[] g = e.gate();
            p.setColor(e.gateOpen() ? 0xFF4DE08A : 0xFFAA4455); c.drawRect((float) (ox + g[0] * cs * TraceEngine.W - cs * 0.35f), (float) (oy + g[1] * cs * TraceEngine.H - cs * 0.35f), (float) (ox + g[0] * cs * TraceEngine.W + cs * 0.35f), (float) (oy + g[1] * cs * TraceEngine.H + cs * 0.35f), p);
            // footprints and sounds
            p.setColor(0x66FFFFFF);
            for (int[] f : e.footprints()) c.drawCircle(ox + (f[0] + 0.5f) * cs, oy + (f[1] + 0.5f) * cs, cs * 0.12f, p);
            // walls
            p.setStrokeWidth(Math.max(2f, cs * 0.09f)); p.setStrokeCap(Paint.Cap.ROUND);
            for (int y = 0; y < TraceEngine.H; y++) for (int x = 0; x < TraceEngine.W; x++) for (int d = 0; d < 4; d++) {
                int st = e.edgeState(x, y, d);
                if (st == 1 || st == 3 || st == 4) continue;
                if ((d == 2 || d == 1) || st == 0 && ((d == 0 && y == 0) || (d == 3 && x == 0))) {
                    float x0 = ox + x * cs, y0 = oy + y * cs, x1 = x0 + cs, y1 = y0 + cs;
                    float ax, ay, bx, by;
                    if (d == 0) { ax = x0; ay = y0; bx = x1; by = y0; } else if (d == 1) { ax = x1; ay = y0; bx = x1; by = y1; }
                    else if (d == 2) { ax = x0; ay = y1; bx = x1; by = y1; } else { ax = x0; ay = y0; bx = x0; by = y1; }
                    p.setColor(st == 0 ? 0xFF7A80A8 : st == 2 ? 0xFFE0A030 : 0xFFAA4455);
                    c.drawLine(ax, ay, bx, by, p);
                }
            }
            // players: you, plus others you can currently see
            List<Integer> vis = e.visibleRunners(0);
            p.setStyle(Paint.Style.FILL);
            for (int s = e.players() - 1; s >= 0; s--) {
                boolean me = s == 0;
                if (!me && !(vis != null && vis.contains(s)) && e.role(s) != TraceEngine.ROLE_HUNTER) continue;
                if (!me && e.role(s) == TraceEngine.ROLE_HUNTER && !(vis != null && vis.contains(s)) && !e.nearbyMotion(0)) continue;
                if (!me && e.isHidden(s)) continue;
                float px = ox + (e.cellX(s) + 0.5f) * cs, py = oy + (e.cellY(s) + 0.5f) * cs;
                p.setColor(e.status(s) == TraceEngine.ST_CAUGHT ? 0xFF666666 : e.role(s) == TraceEngine.ROLE_HUNTER ? 0xFFFF4D4D : me ? 0xFF3DB8FF : 0xFF7CE0A0);
                c.drawCircle(px, py, cs * (hid && me ? 0.18f : 0.32f), p);
                if (me) { p.setStyle(Paint.Style.STROKE); p.setColor(Color.WHITE); p.setStrokeWidth(u * 2); c.drawCircle(px, py, cs * 0.4f, p); p.setStyle(Paint.Style.FILL); }
            }
            // HUD
            p.setTextAlign(Paint.Align.CENTER); p.setColor(Color.WHITE); p.setTextSize(u * 17); p.setTypeface(Typeface.create("sans-serif-rounded", Typeface.BOLD));
            String top = (e.timeLeftMs() / 1000) + "s   " + ctx.getString(R.string.tr_keys, e.keysCollected_(), TraceEngine.KEY_PARTS);
            if (e.hunterReleaseLeftMs() > 0) top += "   " + ctx.getString(R.string.tr_head_start, e.hunterReleaseLeftMs() / 1000);
            if (e.isBlackout()) top += "   " + ctx.getString(R.string.tr_blackout);
            c.drawText(top, W / 2f, u * 30, p);
            for (int d = 0; d < 4; d++) button(c, dir[d], ARROW[d], held == d ? 0xFF4A5AA0 : 0xFF2F3A66);
            button(c, run, ctx.getString(e.isRunning(0) ? R.string.tr_walk : R.string.tr_run), e.isRunning(0) ? 0xFFB5338A : 0xFF3A3F55);
            button(c, hide, ctx.getString(hid ? R.string.tr_leave : R.string.tr_hide), hid ? 0xFF2A9D5C : 0xFF3A3F55);
            button(c, decoy, ctx.getString(R.string.tr_decoy, e.decoyCharges(0)), 0xFF3A3F55);
            if (e.isOver()) {
                boolean win = e.status(0) == TraceEngine.ST_ESCAPED;
                p.setColor(0xCC000000); c.drawRoundRect(new RectF(W * 0.3f, H * 0.36f, W * 0.7f, H * 0.64f), 30, 30, p);
                p.setColor(win ? 0xFF7CE0A0 : 0xFFFF9A9A); p.setTextSize(Ui.dp(ctx, 26));
                c.drawText(ctx.getString(win ? R.string.tr_escaped : R.string.tr_caught), W / 2f, H * 0.50f, p);
                if (earned > 0) { p.setColor(0xFFFFC84A); p.setTextSize(Ui.dp(ctx, 18)); c.drawText(ctx.getString(R.string.coins_earned, earned), W / 2f, H * 0.58f, p); }
            }
        }
    }
}
