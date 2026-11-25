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
import com.aftermove.game.party.blinddriver.BlindDriverActions;
import com.aftermove.game.party.blinddriver.BlindDriverEngine;

/** BLIND DRIVER screen: you drive (seat 0) and see only your own junction; the computer navigator gives direction hints. Rules live in BlindDriverEngine. */
public class BlindDriverActivity extends BaseActivity {
    static final String EXTRA_PLAYERS = "players";
    private Road road;
    private int players = 2;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Look.apply(Points.skin(this));
        players = Math.max(2, Math.min(4, getIntent().getIntExtra(EXTRA_PLAYERS, 2)));
        FrameLayout root = new FrameLayout(this);
        road = new Road(this);
        root.addView(road, new FrameLayout.LayoutParams(-1, -1));
        TextView back = new TextView(this);
        back.setText("<"); back.setTextColor(Color.WHITE); back.setTextSize(18); back.setGravity(Gravity.CENTER); back.setTag("back");
        back.setBackground(Ui.shape(this, 0xFF3A3F55, 0x88FFFFFF, 1.5f, 18)); back.setOnClickListener(v -> GameChrome.confirmLeave(this));
        FrameLayout.LayoutParams bl = new FrameLayout.LayoutParams(Ui.dp(this, 48), Ui.dp(this, 40), Gravity.TOP | Gravity.START); bl.setMargins(Ui.dp(this, 10), Ui.dp(this, 8), 0, 0);
        root.addView(back, bl);
        GameChrome.addHelp(this, root, R.array.help_blinddriver);
        TextView nw = new TextView(this);
        nw.setText(R.string.bt_new); nw.setTextColor(Color.WHITE); nw.setTextSize(14); nw.setGravity(Gravity.CENTER); nw.setTag("new");
        nw.setTypeface(Typeface.create("sans-serif-rounded", Typeface.BOLD));
        nw.setBackground(Ui.shape(this, 0xFF2A9D5C, 0x88FFFFFF, 1.5f, 18)); nw.setOnClickListener(v -> road.begin(players, System.nanoTime()));
        FrameLayout.LayoutParams nl = new FrameLayout.LayoutParams(Ui.dp(this, 80), Ui.dp(this, 40), Gravity.TOP | Gravity.END); nl.setMargins(0, Ui.dp(this, 8), Ui.dp(this, 10), 0);
        root.addView(nw, nl);
        setContentView(root);
        road.begin(players, System.nanoTime());
    }
    @Override protected void onPause() { super.onPause(); road.running(false); }
    @Override protected void onResume() { super.onResume(); road.running(true); }

    static final class Road extends View {
        private static final int STEP = 50;
        final BlindDriverEngine e = new BlindDriverEngine();
        private final Handler h = new Handler(Looper.getMainLooper());
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private boolean on, paid;
        private int earned;
        private String matchKey = "0";
        private final RectF[] dir = new RectF[4];
        private final RectF[] spd = new RectF[3];
        private final RectF stop = new RectF();
        private final Runnable loop = new Runnable() { @Override public void run() { if (on) { step(); h.postDelayed(this, STEP); } } };

        Road(Context c) { super(c); setTag("road"); for (int i = 0; i < 4; i++) dir[i] = new RectF(); for (int i = 0; i < 3; i++) spd[i] = new RectF(); }

        void begin(int n, long seed) {
            boolean[] human = new boolean[n]; human[0] = true;
            e.configure(0); e.start(n, human, seed); paid = false; earned = 0; matchKey = Long.toString(seed); invalidate();
        }
        void running(boolean r) { on = r; h.removeCallbacks(loop); if (r) h.postDelayed(loop, STEP); }
        void step() {
            e.tick(STEP); for (int s = 1; s < e.players(); s++) e.aiStep(s);
            if (e.isOver() && !paid) {
                paid = true;
                java.util.Map<String, Integer> f = new java.util.HashMap<>();
                if (e.outcome()[0] == 1) {
                    f.put("delivered", 1);
                    if (e.crashCount() == 0) f.put("cleandrive", 1);               // assumption: excellent driving = no crash
                    if (e.timeLeftMs() * 2 >= e.timeLimitMs()) f.put("ontime", 1); // assumption: target time = half the limit left
                }
                earned = PartyRewards.pay(getContext(), "blinddriver", matchKey, f);
            }
            invalidate();
        }

        @Override protected void onSizeChanged(int w, int hh, int ow, int oh) {
            float u = Ui.dp(getContext(), 64), g = Ui.dp(getContext(), 8), cx = u * 1.9f, cy = hh - u * 1.9f;
            dir[0].set(cx - u / 2, cy - u * 1.5f - g, cx + u / 2, cy - u / 2 - g);
            dir[2].set(cx - u / 2, cy + u / 2 + g, cx + u / 2, cy + u * 1.5f + g);
            dir[3].set(cx - u * 1.5f - g, cy - u / 2, cx - u / 2 - g, cy + u / 2);
            dir[1].set(cx + u / 2 + g, cy - u / 2, cx + u * 1.5f + g, cy + u / 2);
            float rx = w - u * 2.2f;
            for (int i = 0; i < 3; i++) spd[i].set(rx, hh - u * 4.2f + i * (u * 0.9f), rx + u * 1.9f, hh - u * 3.4f + i * (u * 0.9f));
            stop.set(rx, hh - u * 1.4f, rx + u * 1.9f, hh - u * 0.5f);
        }

        @Override public boolean onTouchEvent(MotionEvent ev) {
            if (ev.getActionMasked() != MotionEvent.ACTION_DOWN && ev.getActionMasked() != MotionEvent.ACTION_POINTER_DOWN) return true;
            int i = ev.getActionIndex(); float x = ev.getX(i), y = ev.getY(i);
            for (int d = 0; d < 4; d++) if (dir[d].contains(x, y)) e.act(0, BlindDriverActions.TURN, d);
            for (int s = 0; s < 3; s++) if (spd[s].contains(x, y)) e.act(0, BlindDriverActions.SPEED, s);
            if (stop.contains(x, y)) e.act(0, BlindDriverActions.STOP, 0);
            invalidate();
            return true;
        }

        private void button(Canvas c, RectF r, String t, int fill) {
            p.setStyle(Paint.Style.FILL); p.setColor(fill); c.drawRoundRect(r, 24, 24, p);
            p.setColor(Color.WHITE); p.setTextAlign(Paint.Align.CENTER); p.setTextSize(Ui.dp(getContext(), 18)); p.setTypeface(Typeface.create("sans-serif-rounded", Typeface.BOLD));
            c.drawText(t, r.centerX(), r.centerY() + Ui.dp(getContext(), 6), p);
        }
        static final String[] ARROW = {"^", ">", "v", "<"};

        @Override protected void onDraw(Canvas c) {
            int W = getWidth(), H = getHeight();
            c.drawColor(0xFF0A0A14);
            float u = Ui.dp(getContext(), 1);
            // the driver sees only the car's junction and the streets leaving it
            int nd = e.carOnEdge() ? e.carTo() : e.carNode();
            float cx = W / 2f, cy = H * 0.5f, len = H * 0.30f;
            for (int d = 0; d < 4; d++) {
                int nb = BlindDriverEngine.neighbor(nd, d);
                float ex = cx + (d == 1 ? len : d == 3 ? -len : 0), ey = cy + (d == 2 ? len : d == 0 ? -len : 0);
                if (nb < 0) { p.setColor(0xFF331111); p.setStrokeWidth(u * 6); c.drawLine(cx, cy, (cx + ex) / 2, (cy + ey) / 2, p); continue; }
                int st = e.edgeState(nd, d);
                boolean ok = e.moveAllowed(nd, d);
                p.setStrokeWidth(u * 26); p.setColor(ok ? 0xFF4A4F66 : st == BlindDriverEngine.E_CLOSED ? 0xFF3A1515 : 0xFF5A3A15);
                c.drawLine(cx, cy, ex, ey, p);
                p.setTextAlign(Paint.Align.CENTER); p.setTextSize(u * 20); p.setColor(Color.WHITE);
                float mx = (cx + ex) / 2, my = (cy + ey) / 2 + u * 7;
                if (st == BlindDriverEngine.E_CLOSED) c.drawText("X", mx, my, p);
                else if (!ok && st == BlindDriverEngine.E_OPEN) { p.setColor(0xFFFFC84A); c.drawText("!", mx, my, p); }
                else if (st == BlindDriverEngine.E_ONEWAY_INC || st == BlindDriverEngine.E_ONEWAY_DEC) {
                    boolean outward = st == BlindDriverEngine.E_ONEWAY_INC ? (d == 1 || d == 2) : (d == 0 || d == 3);
                    c.drawText(outward ? ARROW[d] : ARROW[(d + 2) % 4], mx, my, p);
                }
            }
            p.setColor(0xFF6A6F8C); p.setStyle(Paint.Style.FILL); c.drawCircle(cx, cy, u * 24, p);
            // car (drawn at the junction, or moving between)
            float carX = cx, carY = cy;
            if (e.carOnEdge()) { float fx = BlindDriverEngine.nodeX(e.carNode()), fy = BlindDriverEngine.nodeY(e.carNode()), tx = BlindDriverEngine.nodeX(e.carTo()), ty = BlindDriverEngine.nodeY(e.carTo()); float fr = (e.carX() - fx) / Math.max(0.0001f, tx - fx + (tx == fx ? 1 : 0)); if (tx == fx) fr = (e.carY() - fy) / (ty - fy); carX = cx + (fx - tx) * 0 ; float back = 1f - Math.max(0f, Math.min(1f, fr)); int hd = e.carHeading(); carX = cx + (hd == 1 ? -len * back : hd == 3 ? len * back : 0); carY = cy + (hd == 2 ? -len * back : hd == 0 ? len * back : 0); }
            p.setColor(e.carStalled() ? 0xFFFF4D4D : 0xFF3DB8FF); c.drawRoundRect(new RectF(carX - u * 18, carY - u * 28, carX + u * 18, carY + u * 28), 14, 14, p);
            if (e.packageInCar()) { p.setColor(0xFFFFE066); c.drawRect(carX - u * 8, carY - u * 8, carX + u * 8, carY + u * 8, p); }
            // navigator hint
            int hint = e.hint();
            p.setTextAlign(Paint.Align.CENTER); p.setColor(0xFF7CE0A0); p.setTextSize(u * 22); p.setTypeface(Typeface.create("sans-serif-rounded", Typeface.BOLD));
            c.drawText(hint < 0 ? getContext().getString(R.string.bd_no_hint) : getContext().getString(R.string.bd_hint, ARROW[hint]), cx, u * 36, p);
            // HUD
            p.setColor(Color.WHITE); p.setTextSize(u * 16);
            c.drawText((e.timeLeftMs() / 1000) + "s", cx, u * 60, p);
            if (e.reversedControls()) { p.setColor(0xFFFF9A9A); p.setTextSize(u * 22); c.drawText(getContext().getString(R.string.bd_reversed), cx, H - u * 22, p); }
            if (e.fogActive()) { p.setColor(0xFFBFD7FF); p.setTextSize(u * 18); c.drawText(getContext().getString(R.string.bd_fog), cx, H - u * 48, p); }
            if (!e.packageInCar()) { p.setColor(0xFFFFE066); p.setTextSize(u * 16); c.drawText(getContext().getString(R.string.bd_dropped), cx, H - u * 72, p); }
            for (int d = 0; d < 4; d++) button(c, dir[d], ARROW[d], 0xFF2F3A66);
            String[] sn = {getContext().getString(R.string.bd_slow), getContext().getString(R.string.bd_normal), getContext().getString(R.string.bd_fast)};
            for (int s = 0; s < 3; s++) button(c, spd[s], sn[s], e.carSpeed() == s ? 0xFF2A9D5C : 0xFF3A3F55);
            button(c, stop, getContext().getString(R.string.bd_stop), 0xFFB5338A);
            if (e.isOver()) {
                p.setColor(0xCC000000); c.drawRoundRect(new RectF(W * 0.3f, H * 0.38f, W * 0.7f, H * 0.62f), 30, 30, p);
                p.setColor(Color.WHITE); p.setTextSize(Ui.dp(getContext(), 28));
                c.drawText(getContext().getString(e.outcome()[0] == 1 ? R.string.bd_win : R.string.bd_lose), W / 2f, H * 0.50f, p);
                if (earned > 0) { p.setColor(0xFFFFC84A); p.setTextSize(Ui.dp(getContext(), 18)); c.drawText(getContext().getString(R.string.coins_earned, earned), W / 2f, H * 0.58f, p); }
            }
        }
    }
}
