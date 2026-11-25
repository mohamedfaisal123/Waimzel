package com.aftermove.game;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;

/** Top bar: one chip per runner with its shape, its computer level (bars) and the beacons it holds. No words. */
public class HudView extends View {
    private Game.State state;
    private int[] seatTypes = new int[4];   // 0 human, 1..3 computer level
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), line = new Paint(Paint.ANTI_ALIAS_FLAG);

    public HudView(Context c) { super(c); }
    public HudView(Context c, AttributeSet a) { super(c, a); }

    public void set(Game.State s, int[] types) { state = s; seatTypes = types; invalidate(); }

    @Override protected void onMeasure(int w, int h) {
        int dp = (int) getResources().getDisplayMetrics().density;
        setMeasuredDimension(MeasureSpec.getSize(w), 64 * dp);
    }

    @Override protected void onDraw(Canvas cv) {
        if (state == null) return;
        int n = state.players;
        float gap = getWidth() * .02f, cw = (getWidth() - gap * (n - 1)) / n, h = getHeight();
        for (int p = 0; p < n; p++) {
            float l = p * (cw + gap);
            fill.setStyle(Paint.Style.FILL); fill.setColor(0xCC0A1220);
            cv.drawRoundRect(l, 2, l + cw, h - 2, h * .22f, h * .22f, fill);
            line.setStyle(Paint.Style.STROKE); line.setColor(Look.COLORS[p]);
            boolean active = state.turn == p && state.winner < 0;
            line.setStrokeWidth(active ? h * .07f : h * .03f); line.setAlpha(active ? 255 : 130);
            cv.drawRoundRect(l, 2, l + cw, h - 2, h * .22f, h * .22f, line);
            fill.setColor(Look.COLORS[p]);
            Look.marker(cv, p, l + h * .42f, h * .38f, h * .2f, fill);
            // computer level bars (human: none)
            for (int i = 0; i < seatTypes[p]; i++) {
                float bh = h * (.1f + .06f * i);
                cv.drawRect(l + h * .22f + i * h * .12f, h * .78f - bh, l + h * .22f + i * h * .12f + h * .08f, h * .78f, fill);
            }
            // beacon pips
            float px = l + h * .85f, step = Math.min(h * .3f, (cw - h * .95f) / Game.TARGET);
            for (int i = 0; i < Game.TARGET; i++) {
                float x = px + i * step + step * .4f, y = h * .5f;
                if (i < state.score[p]) { fill.setColor(Look.GOLD); Look.star(cv, x, y, step * .42f, fill); }
                else { line.setColor(0xFF4A5876); line.setAlpha(255); line.setStrokeWidth(2); Look.star(cv, x, y, step * .42f, line); }
            }
        }
    }
}
