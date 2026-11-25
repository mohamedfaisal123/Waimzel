package com.aftermove.game;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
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
import com.aftermove.game.party.rooftop.RooftopActions;
import com.aftermove.game.party.rooftop.RooftopEngine;
import java.io.InputStream;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** ROOFTOP RUMBLE screen: you are seat 0, computer seats fill the rest. Left half of the screen is a move stick, tap the right half to use the weapon. Rules live in RooftopEngine. */
public class RooftopActivity extends BaseActivity {
    static final String EXTRA_PLAYERS = "players", EXTRA_MODE = "mode", EXTRA_STAGE = "stage";
    private Arena arena;
    private int players = 4, mode = RooftopEngine.MODE_FFA, stage = 0;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Look.apply(Points.skin(this));
        players = Math.max(RooftopEngine.MIN_PLAYERS, Math.min(RooftopEngine.MAX_PLAYERS, getIntent().getIntExtra(EXTRA_PLAYERS, 4)));
        mode = getIntent().getIntExtra(EXTRA_MODE, RooftopEngine.MODE_FFA);
        stage = getIntent().getIntExtra(EXTRA_STAGE, 0);
        FrameLayout root = new FrameLayout(this);
        arena = new Arena(this);
        root.addView(arena, new FrameLayout.LayoutParams(-1, -1));
        TextView back = new TextView(this);
        back.setText("<"); back.setTextColor(Color.WHITE); back.setTextSize(18); back.setGravity(Gravity.CENTER); back.setTag("back");
        back.setBackground(Ui.shape(this, 0xFF3A3F55, 0x88FFFFFF, 1.5f, 18)); back.setOnClickListener(v -> GameChrome.confirmLeave(this));
        FrameLayout.LayoutParams bl = new FrameLayout.LayoutParams(Ui.dp(this, 48), Ui.dp(this, 40), Gravity.TOP | Gravity.START); bl.setMargins(Ui.dp(this, 10), Ui.dp(this, 8), 0, 0);
        root.addView(back, bl);
        GameChrome.addHelp(this, root, R.array.help_rooftop);
        TextView nw = new TextView(this);
        nw.setText(R.string.bt_new); nw.setTextColor(Color.WHITE); nw.setTextSize(14); nw.setGravity(Gravity.CENTER); nw.setTag("new");
        nw.setTypeface(Typeface.create("sans-serif-rounded", Typeface.BOLD));
        nw.setBackground(Ui.shape(this, 0xFF2A9D5C, 0x88FFFFFF, 1.5f, 18)); nw.setOnClickListener(v -> arena.begin(players, mode, stage, System.nanoTime()));
        FrameLayout.LayoutParams nl = new FrameLayout.LayoutParams(Ui.dp(this, 80), Ui.dp(this, 40), Gravity.TOP | Gravity.END); nl.setMargins(0, Ui.dp(this, 8), Ui.dp(this, 10), 0);
        root.addView(nw, nl);
        setContentView(root);
        arena.begin(players, mode, stage, System.nanoTime());
    }
    @Override protected void onPause() { super.onPause(); arena.running(false); }
    @Override protected void onResume() { super.onResume(); arena.running(true); }

    static final class Arena extends View {
        private static final int STEP = 50;
        final RooftopEngine e = new RooftopEngine();
        private final Handler h = new Handler(Looper.getMainLooper());
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final Map<Integer, Bitmap> sprites = new HashMap<>();
        private boolean on;
        private int moveDir;
        private float stickX, stickY, curX, curY; private int stickId = -1;
        private String banner = "";
        private long bannerUntil, clock;
        private final Runnable loop = new Runnable() { @Override public void run() { if (on) { step(); h.postDelayed(this, STEP); } } };

        Arena(Context c) { super(c); setTag("arena"); }

        private boolean paid;
        private int earned, deliveries;
        private String matchKey = "0";
        void begin(int n, int m, int st, long seed) {
            paid = false; earned = 0; deliveries = 0; matchKey = Long.toString(seed);
            boolean[] human = new boolean[n]; human[0] = true;
            e.startMode(n, human, seed, m, st, false);
            moveDir = 0; banner = ""; invalidate();
        }
        void running(boolean r) { on = r; h.removeCallbacks(loop); if (r) h.postDelayed(loop, STEP); }
        void step() {
            e.tick(STEP); clock += STEP;
            for (int s = 1; s < e.players(); s++) e.aiStep(s);
            for (String ev : e.pollEvents()) if (ev.startsWith("point")) {
                String[] w = ev.split(" ");
                if (w.length >= 3 && w[2].equals("deliver") && w[1].equals(Integer.toString(e.team(0)))) deliveries++;
                banner = getContext().getString(R.string.rr_point); bannerUntil = clock + 1200; }
            if (e.isOver() && !paid) {
                paid = true;
                java.util.Map<String, Integer> f = new java.util.HashMap<>();
                if (e.outcome()[0] == 1) f.put("win", 1);
                if (deliveries > 0) f.put("delivery", deliveries);
                earned = PartyRewards.pay(getContext(), "rooftop", matchKey, f);
            }
            invalidate();
        }
        /** 8-way direction code (1 = N, 2 = NE ... clockwise) from a stick offset, 0 inside the dead zone. */
        static int dirOf(float dx, float dy, float dead) {
            if (dx * dx + dy * dy < dead * dead) return 0;
            double a = Math.toDegrees(Math.atan2(dx, -dy)); if (a < 0) a += 360;
            return ((int) Math.round(a / 45.0)) % 8 + 1;
        }
        void sendMove(int d) { if (d != moveDir) { moveDir = d; e.act(0, RooftopActions.MOVE, d); } }

        @Override public boolean onTouchEvent(MotionEvent ev) {
            int act = ev.getActionMasked(), idx = ev.getActionIndex();
            float dead = Ui.dp(getContext(), 14);
            if (act == MotionEvent.ACTION_DOWN || act == MotionEvent.ACTION_POINTER_DOWN) {
                float x = ev.getX(idx), y = ev.getY(idx);
                if (x > getWidth() / 2f) { e.act(0, RooftopActions.USE, 0); invalidate(); }
                else if (stickId < 0) { stickId = ev.getPointerId(idx); stickX = curX = x; stickY = curY = y; }
            } else if (act == MotionEvent.ACTION_MOVE) {
                for (int i = 0; i < ev.getPointerCount(); i++) if (ev.getPointerId(i) == stickId) {
                    curX = ev.getX(i); curY = ev.getY(i); sendMove(dirOf(curX - stickX, curY - stickY, dead));
                }
            } else if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_POINTER_UP || act == MotionEvent.ACTION_CANCEL) {
                if (ev.getPointerId(idx) == stickId || act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL) { stickId = -1; sendMove(0); }
            }
            invalidate();
            return true;
        }

        private Bitmap sprite(int outfit) {
            Bitmap b = sprites.get(outfit);
            if (b == null) {
                try (InputStream in = getContext().getAssets().open("boy/" + (outfit > 0 ? "o" + outfit + "/" : "") + "front.webp")) { b = BitmapFactory.decodeStream(in); }
                catch (Exception ex) { return null; }
                sprites.put(outfit, b);
            }
            return b;
        }

        static final int[] TEAM = {0xFF3DB8FF, 0xFFFF4D6A, 0xFF5CE08A, 0xFFFFC84A, 0xFFB57CFF, 0xFFFF9A3D};
        static final String[] WNAME = {"", "Slipper", "Fan", "Water bomb", "Pillow", "Mop", "Balloon"};

        @Override protected void onDraw(Canvas c) {
            int W = getWidth(), H = getHeight();
            c.drawColor(0xFF14122A);
            float top = Ui.dp(getContext(), 56), bottom = Ui.dp(getContext(), 30);
            float ts = Math.min(W / (float) RooftopEngine.W, (H - top - bottom) / (RooftopEngine.H + 1.7f));
            float ox = (W - ts * RooftopEngine.W) / 2f, oy = top + 1.7f * ts + (H - top - bottom - ts * (RooftopEngine.H + 1.7f)) / 2f;
            for (int ty = 0; ty < RooftopEngine.H; ty++) for (int tx = 0; tx < RooftopEngine.W; tx++) {
                int t = e.tileType(tx, ty); int col;
                switch (t) { case RooftopEngine.T_VOID: col = 0xFF05040D; break; case RooftopEngine.T_WALL: col = 0xFF6A6F8C; break; case RooftopEngine.T_CRATE: col = 0xFFB07A3C; break; case RooftopEngine.T_TANK: col = 0xFF3B8FBF; break; default: col = ((tx + ty) & 1) == 0 ? 0xFF3A3556 : 0xFF343050; }
                if (t == RooftopEngine.T_FLOOR && e.isDelivery(tx, ty)) col = 0xFF2E7D4F;
                p.setColor(col); c.drawRect(ox + tx * ts, oy + ty * ts, ox + (tx + 1) * ts, oy + (ty + 1) * ts, p);
            }
            for (int[] z : e.slipperyZones()) { p.setColor(0x6637C7FF); c.drawCircle(ox + z[0] / 1000f * ts, oy + z[1] / 1000f * ts, 1.2f * ts, p); }
            p.setTextAlign(Paint.Align.CENTER); p.setTypeface(Typeface.create("sans-serif-rounded", Typeface.BOLD));
            for (int[] it : e.itemSpots()) {
                if (it[2] == 0) continue;
                float cx = ox + (it[0] + 0.5f) * ts, cy = oy + (it[1] + 0.5f) * ts;
                p.setColor(0xFFFFE066); c.drawCircle(cx, cy, ts * 0.32f, p);
                p.setColor(0xFF222222); p.setTextSize(ts * 0.34f); c.drawText(WNAME[it[2]].substring(0, 1), cx, cy + ts * 0.12f, p);
            }
            if (e.bagOnField()) { double[] bp = e.bagPos(); drawBag(c, ox + (float) bp[0] * ts * RooftopEngine.W, oy + (float) bp[1] * ts * RooftopEngine.H, ts); }
            int cur = Outfits.current(getContext());
            for (int s = 0; s < e.players(); s++) {
                if (e.status(s) != RooftopEngine.ST_ALIVE) continue;
                float cx = ox + (float) e.x(s) * ts * RooftopEngine.W, cy = oy + (float) e.y(s) * ts * RooftopEngine.H;
                p.setColor(TEAM[e.team(s) % 6]); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(Ui.dp(getContext(), 3));
                c.drawOval(new RectF(cx - ts * 0.5f, cy - ts * 0.12f, cx + ts * 0.5f, cy + ts * 0.32f), p); p.setStyle(Paint.Style.FILL);
                Bitmap sp = sprite(s == 0 ? cur : (cur + s) % (Outfits.COUNT + 1));
                float hh = ts * 1.8f, ww = hh * 352f / 520f;
                p.setAlpha(e.isShielded(s) ? 140 : 255);
                if (sp != null) c.drawBitmap(sp, null, new RectF(cx - ww / 2, cy + ts * 0.25f - hh, cx + ww / 2, cy + ts * 0.25f), p);
                p.setAlpha(255);
                if (e.bagCarrier() == s) drawBag(c, cx, cy - hh * 0.95f, ts * 0.7f);
                p.setColor(Color.WHITE); p.setTextSize(ts * 0.34f);
                c.drawText(s == 0 ? getContext().getString(R.string.bt_you) : String.valueOf(s), cx, cy - hh + ts * 0.1f, p);
                if (e.weapon(s) != 0) { p.setColor(0xFFFFE066); c.drawText(WNAME[e.weapon(s)].substring(0, 1) + "x" + e.charges(s), cx, cy + ts * 0.62f, p); }
            }
            for (int[] pr : e.projectiles()) { p.setColor(0xFFFFFFFF); c.drawCircle(ox + pr[2] / 1000f * ts, oy + pr[3] / 1000f * ts, ts * 0.22f, p); }
            // HUD
            p.setColor(Color.WHITE); p.setTextSize(Ui.dp(getContext(), 16));
            StringBuilder sb = new StringBuilder();
            for (int t = 0; t < 6; t++) { boolean present = false; for (int s = 0; s < e.players(); s++) if (e.team(s) == t) present = true; if (present) sb.append(t == e.team(0) ? "* " : "").append(e.teamScore(t)).append("   "); }
            c.drawText(sb.toString() + "|  " + (e.timeLeftMs() / 1000) + "s", W / 2f, Ui.dp(getContext(), 32), p);
            if (e.bagCarrier() >= 0) { p.setTextSize(Ui.dp(getContext(), 14)); c.drawText(getContext().getString(R.string.rr_hold, e.holdLeftMs() / 1000), W / 2f, Ui.dp(getContext(), 50), p); }
            if (clock < bannerUntil) { p.setColor(0xFFFFC84A); p.setTextSize(Ui.dp(getContext(), 26)); c.drawText(banner, W / 2f, H / 2f, p); }
            if (stickId >= 0) {
                p.setColor(0x33FFFFFF); c.drawCircle(stickX, stickY, Ui.dp(getContext(), 56), p);
                p.setColor(0x88FFFFFF); c.drawCircle(curX, curY, Ui.dp(getContext(), 24), p);
            }
            p.setColor(0x22FFFFFF); c.drawRect(W / 2f, top, W, H, p);
            p.setColor(0x99FFFFFF); p.setTextSize(Ui.dp(getContext(), 13));
            c.drawText(getContext().getString(R.string.rr_use_hint), W * 0.75f, H - Ui.dp(getContext(), 14), p);
            c.drawText(getContext().getString(R.string.rr_move_hint), W * 0.25f, H - Ui.dp(getContext(), 14), p);
            if (e.isOver()) {
                int[] out = e.outcome();
                p.setColor(0xCC000000); c.drawRoundRect(new RectF(W * 0.3f, H * 0.38f, W * 0.7f, H * 0.62f), 30, 30, p);
                p.setColor(Color.WHITE); p.setTextSize(Ui.dp(getContext(), 30));
                c.drawText(getContext().getString(out[0] == 1 ? R.string.bt_win : out[0] == 2 ? R.string.bt_draw : R.string.bt_lose), W / 2f, H * 0.50f, p);
                if (earned > 0) { p.setColor(0xFFFFC84A); p.setTextSize(Ui.dp(getContext(), 18)); c.drawText(getContext().getString(R.string.coins_earned, earned), W / 2f, H * 0.57f, p); }
            }
        }
        private void drawBag(Canvas c, float cx, float cy, float ts) {
            p.setColor(0xFF8A5A2B); c.drawRoundRect(new RectF(cx - ts * 0.32f, cy - ts * 0.3f, cx + ts * 0.32f, cy + ts * 0.3f), 8, 8, p);
            p.setColor(0xFFFFE066); p.setTextSize(ts * 0.42f); c.drawText("?", cx, cy + ts * 0.15f, p);
        }
    }
}
