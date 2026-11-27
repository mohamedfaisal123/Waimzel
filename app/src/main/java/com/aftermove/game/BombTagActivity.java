package com.aftermove.game;

import android.app.Activity;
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
import android.widget.LinearLayout;
import android.widget.TextView;
import com.aftermove.game.party.bombtag.BombTagActions;
import com.aftermove.game.party.bombtag.BombTagEngine;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

/** BOMB TAG screen: one human (seat 0) and computer seats pass a hidden-fuse bomb. All rules live in BombTagEngine. */
public class BombTagActivity extends BaseActivity {
    static final String EXTRA_PLAYERS = "players", EXTRA_MODE = "mode";
    private Arena arena;
    private TextView playersBtn, modeBtn;
    private int players = 4, mode = BombTagEngine.MODE_LAST_MAN;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Look.apply(Points.skin(this));
        players = Math.max(2, Math.min(10, getIntent().getIntExtra(EXTRA_PLAYERS, 4)));
        mode = Math.max(0, Math.min(2, getIntent().getIntExtra(EXTRA_MODE, BombTagEngine.MODE_LAST_MAN)));
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0xFF0B0B10);
        arena = new Arena(this);
        root.addView(arena, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL); top.setGravity(Gravity.CENTER_VERTICAL);
        View back = Wz.back(this, () -> GameChrome.confirmLeave(this));
        playersBtn = pill("", 0xFF2F6FD6, () -> { players = players >= 10 ? 2 : players + 1; restart(); }); playersBtn.setTag("players");
        modeBtn = pill("", 0xFFB5338A, () -> { mode = (mode + 1) % 3; restart(); }); modeBtn.setTag("mode");
        TextView reverse = pill("<->", 0xFFC27A1A, () -> arena.reverse()); reverse.setTag("reverse");
        TextView again = pill("New", 0xFF2A9D5C, () -> restart()); again.setTag("again");
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2); lp.setMargins(dp(4), 0, dp(4), 0);
        top.addView(back, new LinearLayout.LayoutParams(dp(44), dp(44))); { TextView hb = GameChrome.helpButton(this, R.array.help_bombtag); top.addView(hb, new LinearLayout.LayoutParams(dp(40), dp(40))); ((LinearLayout.LayoutParams) hb.getLayoutParams()).setMargins(dp(4), 0, dp(4), 0); } top.addView(playersBtn, lp); top.addView(modeBtn, lp);
        top.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
        top.addView(reverse, lp); top.addView(again, lp);
        FrameLayout.LayoutParams tlp = new FrameLayout.LayoutParams(-1, -2, Gravity.TOP); tlp.setMargins(dp(8), dp(8), dp(8), 0);
        root.addView(top, tlp);
        setContentView(root);
        restart();
    }

    private int dp(float v) { return Ui.dp(this, v); }

    private TextView pill(String t, int fill, Runnable r) {
        TextView v = new TextView(this);
        v.setText(t); v.setTextColor(Color.WHITE); v.setTextSize(13); v.setGravity(Gravity.CENTER); v.setSingleLine(true);
        v.setTypeface(Typeface.create("sans-serif-rounded", Typeface.BOLD));
        v.setBackground(Ui.shape(this, fill, 0x88FFFFFF, 1.5f, 18)); v.setPadding(dp(14), dp(8), dp(14), dp(8));
        v.setOnClickListener(x -> r.run());
        return v;
    }

    private void restart() {
        playersBtn.setText(getString(R.string.bt_players, players));
        modeBtn.setText(getString(mode == BombTagEngine.MODE_LAST_MAN ? R.string.bt_mode_last : mode == BombTagEngine.MODE_POINTS ? R.string.bt_mode_points : R.string.bt_mode_team));
        arena.begin(players, mode, System.nanoTime());
    }

    @Override protected void onPause() { super.onPause(); arena.running(false); }
    @Override protected void onResume() { super.onResume(); arena.running(true); }

    /** The playing field. Drives the engine on a 50 ms tick and draws seats, the bomb and the explosion. */
    static final class Arena extends View {
        private static final int STEP = 50;
        final BombTagEngine e = new BombTagEngine();
        private final Handler h = new Handler(Looper.getMainLooper());
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final Map<Integer, Bitmap> sprites = new HashMap<>();
        private Bitmap bg;
        private boolean on;
        private long clock;               // ms of simulated time since start
        private long boomUntil = -1; private int boomSeat = -1;
        private int lastPhase, lastFizz, lastHolder = -2;
        private long fizzUntil = -1;
        int mode, players;
        private final Runnable loop = new Runnable() { @Override public void run() { if (on) { step(); h.postDelayed(this, STEP); } } };

        Arena(Context c) { super(c); setTag("arena"); }

        private boolean paid;
        private int earned;
        private String matchKey = "0";
        void begin(int n, int m, long seed) {
            paid = false; earned = 0; matchKey = Long.toString(seed);
            players = n; mode = m;
            boolean[] human = new boolean[n]; human[0] = true;
            e.configure(m, BombTagEngine.DEFAULT_ROUNDS);
            e.start(n, human, seed);
            clock = 0; boomUntil = -1; boomSeat = -1; lastPhase = e.phase(); lastFizz = e.fizzleCount(); lastHolder = e.holder();
            invalidate();
        }
        void running(boolean r) { on = r; h.removeCallbacks(loop); if (r) h.postDelayed(loop, STEP); }
        void reverse() { e.act(0, BombTagActions.REVERSE, 0); invalidate(); }

        /** One tick of simulated time. Public to tests so they can run a match without real waiting. */
        void step() {
            e.tick(STEP); clock += STEP;
            if (e.phase() == BombTagEngine.PHASE_LIVE && e.holder() >= 0) {
                int iv = Math.max(120, e.tickIntervalMs());
                if (clock / iv != (clock - STEP) / iv) Feedback.move(getContext(), this);
            }
            for (int s = 1; s < e.players(); s++) if (!e.isHuman(s)) e.aiStep(s);
            int ph = e.phase();
            if (ph != lastPhase && (ph == BombTagEngine.PHASE_PAUSE || ph == BombTagEngine.PHASE_OVER) && e.lastExploded() >= 0) {
                boomUntil = clock + 1200; boomSeat = e.lastExploded();
            }
            if (e.fizzleCount() != lastFizz) { lastFizz = e.fizzleCount(); fizzUntil = clock + 900; }
            lastPhase = ph; lastHolder = e.holder();
            if (e.isOver() && !paid) {
                paid = true;
                java.util.Map<String, Integer> f = new java.util.HashMap<>();
                int o = e.outcome()[0];
                if (o == 1) f.put("first", 1);   // only a real win is paid as first place; the engine has no 2nd/other placing, so those pay nothing extra
                earned = PartyRewards.pay(getContext(), "bombtag", matchKey, f);
            }
            invalidate();
        }

        private int outfitOf(int seat) {
            int cur = Outfits.current(getContext());
            return seat == 0 ? cur : (cur + seat) % (Outfits.COUNT + 1);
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
        private Bitmap bg() {
            if (bg == null) {
                try (InputStream in = getContext().getAssets().open("home/bg.webp")) { bg = BitmapFactory.decodeStream(in); } catch (Exception ex) { return null; }
            }
            return bg;
        }

        /** Field rectangle (below the top bar). */
        private RectF field() { float top = Ui.dp(getContext(), 56); return new RectF(0, top, getWidth(), getHeight() - Ui.dp(getContext(), 40)); }
        /** Two rows: bottom row seats 0..b-1 left to right, top row continues right to left. Never overlaps. */
        private float[] slot(int s) {
            RectF f = field(); int n = e.players(), bot = (n + 1) / 2, top = n - bot;
            boolean isBot = s < bot; int cnt = isBot ? bot : top; int idx = isBot ? s : (n - 1 - s);
            float x = f.left + f.width() * (idx + 0.5f) / cnt;
            float y = f.top + f.height() * (isBot || top == 0 ? 0.70f : 0.27f);
            return new float[]{x, y};
        }
        float seatPx(int s) { return slot(s)[0]; }
        float seatPy(int s) { return slot(s)[1]; }
        private float spriteH() { RectF f = field(); float base = f.height() * (players > 6 ? 0.30f : 0.34f); return base; }
        RectF seatRect(int s) {
            float hh = spriteH(), ww = hh * 352f / 520f, cx = seatPx(s), cy = seatPy(s);
            return new RectF(cx - ww / 2, cy - hh / 2, cx + ww / 2, cy + hh / 2);
        }

        @Override protected void onDraw(Canvas c) {
            int W = getWidth(), H = getHeight();
            Bitmap b = bg();
            if (b != null) {
                float sc = Math.max(W / (float) b.getWidth(), H / (float) b.getHeight());
                float bw = b.getWidth() * sc, bh = b.getHeight() * sc;
                c.drawBitmap(b, null, new RectF((W - bw) / 2, (H - bh) / 2, (W + bw) / 2, (H + bh) / 2), p);
            } else c.drawColor(0xFF1A1830);
            p.setColor(0x66000000); c.drawRect(0, 0, W, H, p);
            int holder = e.holder();
            for (int s = 0; s < e.players(); s++) {
                RectF r = seatRect(s);
                Bitmap sp = sprite(outfitOf(s));
                boolean alive = e.isAlive(s);
                p.setAlpha(alive ? 255 : 70);
                if (sp != null) c.drawBitmap(sp, null, r, p);
                p.setAlpha(255);
                if (s == holder) { p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(Ui.dp(getContext(), 3)); p.setColor(0xFFFFC84A); c.drawOval(new RectF(r.left, r.bottom - r.height() * 0.1f, r.right, r.bottom + r.height() * 0.04f), p); p.setStyle(Paint.Style.FILL); }
                p.setTextAlign(Paint.Align.CENTER); p.setTypeface(Typeface.create("sans-serif-rounded", Typeface.BOLD));
                p.setTextSize(Ui.dp(getContext(), 12)); p.setColor(Color.WHITE);
                String name = s == 0 ? getContext().getString(R.string.bt_you) : "CPU " + s;
                if (mode == BombTagEngine.MODE_POINTS) name += "  " + e.score(s);
                else if (mode == BombTagEngine.MODE_TEAM) name += "  T" + (BombTagEngine.teamOf(s) + 1);
                c.drawText(name, r.centerX(), r.bottom + Ui.dp(getContext(), 14), p);
            }
            if (holder >= 0) drawBomb(c, holder);
            if (boomSeat >= 0 && clock < boomUntil) {
                RectF r = seatRect(boomSeat); float k = 1f - (boomUntil - clock) / 1200f;
                p.setColor(0xCCFF5A1F); c.drawCircle(r.centerX(), r.centerY(), r.height() * (0.3f + 0.9f * k), p);
                p.setColor(0xCCFFD23F); c.drawCircle(r.centerX(), r.centerY(), r.height() * (0.15f + 0.5f * k), p);
                p.setColor(Color.WHITE); p.setTextSize(Ui.dp(getContext(), 34)); c.drawText("BOOM", r.centerX(), r.centerY(), p);
            }
            if (clock < fizzUntil) { p.setColor(Color.WHITE); p.setTextSize(Ui.dp(getContext(), 22)); c.drawText(getContext().getString(R.string.bt_fizzle), W / 2f, H - Ui.dp(getContext(), 14), p); }
            if (e.isOver()) {
                int[] out = e.outcome();
                String msg = out[0] == 1 ? getContext().getString(R.string.bt_win) : out[0] == 2 ? getContext().getString(R.string.bt_draw) : getContext().getString(R.string.bt_lose);
                p.setColor(0xCC000000); c.drawRoundRect(new RectF(W * 0.3f, H * 0.4f, W * 0.7f, H * 0.6f), 30, 30, p);
                p.setColor(Color.WHITE); p.setTextSize(Ui.dp(getContext(), 30)); c.drawText(msg, W / 2f, H * 0.50f, p);
                if (earned > 0) { p.setColor(0xFFFFC84A); p.setTextSize(Ui.dp(getContext(), 18)); c.drawText(getContext().getString(R.string.coins_earned, earned), W / 2f, H * 0.57f, p); }
            } else if (holder == 0) {
                p.setColor(0xFFFFC84A); p.setTextSize(Ui.dp(getContext(), 16));
                c.drawText(getContext().getString(R.string.bt_tap_to_pass), W / 2f, H - Ui.dp(getContext(), 14), p);
            }
        }

        private void drawBomb(Canvas c, int holder) {
            RectF r = seatRect(holder);
            int iv = Math.max(120, e.tickIntervalMs());
            float pulse = 1f + 0.12f * (float) Math.abs(Math.sin(Math.PI * (clock % iv) / iv));
            float rad = r.width() * 0.22f * pulse, cx = r.centerX() + r.width() * 0.42f, cy = r.top + r.height() * 0.30f;
            p.setColor(e.bombLooksFast() ? 0xFFD63B3B : 0xFF15151C); c.drawCircle(cx, cy, rad, p);
            p.setColor(0x55FFFFFF); c.drawCircle(cx - rad * 0.3f, cy - rad * 0.3f, rad * 0.25f, p);
            p.setColor(0xFFFFC84A); p.setStrokeWidth(Ui.dp(getContext(), 2.5f));
            c.drawLine(cx, cy - rad, cx + rad * 0.4f, cy - rad * 1.5f, p);
            p.setColor(0xFFFF7A1A); c.drawCircle(cx + rad * 0.4f, cy - rad * 1.5f, rad * 0.18f, p);
        }

        @Override public boolean onTouchEvent(MotionEvent ev) {
            if (ev.getActionMasked() != MotionEvent.ACTION_UP) return true;
            int s = seatAt(ev.getX(), ev.getY());
            if (s > 0 && e.holder() == 0 && e.isAlive(s) && e.act(0, BombTagActions.PASS, s)) { invalidate(); performClick(); }
            return true;
        }
        @Override public boolean performClick() { return super.performClick(); }
        int seatAt(float x, float y) {
            for (int s = 0; s < e.players(); s++) { RectF r = seatRect(s); if (r.contains(x, y)) return s; }
            return -1;
        }
    }
}
