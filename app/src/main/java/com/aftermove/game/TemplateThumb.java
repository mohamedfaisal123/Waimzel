package com.aftermove.game;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

/** Mini picture of a board template; locked ones show a lock and their point cost. index -1 = random. */
public class TemplateThumb extends View {
    public final int index;
    public float sizeDp = 84;
    public boolean locked, selected, ink;   // ink: draw the INK WAR board template instead of the AFTERMOVE one
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), line = new Paint(Paint.ANTI_ALIAS_FLAG);

    public TemplateThumb(Context c, int index) { super(c); this.index = index; setClickable(true); }

    @Override protected void onMeasure(int w, int h) {
        int s = (int) (sizeDp * getResources().getDisplayMetrics().density);
        setMeasuredDimension(s, s);
    }

    @Override protected void onDraw(Canvas cv) {
        float s = getWidth(), pad = s * .1f, ts = (s - 2 * pad) / Game.N;
        line.setStyle(Paint.Style.STROKE); line.setStrokeWidth(selected ? s * .05f : s * .02f);
        line.setColor(selected ? Look.GOLD : 0xFF4A5876);
        fill.setStyle(Paint.Style.FILL); fill.setColor(0xCC0A1220);
        cv.drawRoundRect(2, 2, s - 2, s - 2, s * .12f, s * .12f, fill);
        cv.drawRoundRect(2, 2, s - 2, s - 2, s * .12f, s * .12f, line);
        if (index < 0) {   // random: a die with three dots
            fill.setColor(0xFFF0F4FF);
            cv.drawRoundRect(s * .25f, s * .25f, s * .75f, s * .75f, s * .1f, s * .1f, fill);
            fill.setColor(Look.BG);
            cv.drawCircle(s * .36f, s * .36f, s * .05f, fill); cv.drawCircle(s * .5f, s * .5f, s * .05f, fill); cv.drawCircle(s * .64f, s * .64f, s * .05f, fill);
            return;
        }
        if (ink) { drawInk(cv, s, pad); if (locked) lockLook(cv, s); return; }
        Game.Template t = Game.TEMPLATES[index];
        fill.setAlpha(255);
        for (int c = 0; c < Game.N; c++) for (int r = 0; r < Game.N; r++) if (t.wall[c][r]) {
            fill.setColor(Look.WALL); 
            cv.drawRect(pad + c * ts + 1, pad + r * ts + 1, pad + (c + 1) * ts - 1, pad + (r + 1) * ts - 1, fill);
        }
        for (int[] b : t.beacons) { fill.setColor(Look.GOLD);  cv.drawCircle(pad + (b[0] + .5f) * ts, pad + (b[1] + .5f) * ts, ts * .38f, fill); }
        fill.setAlpha(255);
        for (int i = 0; i < 4; i++) {
            fill.setColor(Look.COLORS[i]); 
            Look.marker(cv, i, pad + (Game.STARTS[i][0] + .5f) * ts, pad + (Game.STARTS[i][1] + .5f) * ts, ts * .45f, fill);
        }
        fill.setAlpha(255);
        if (locked) lockLook(cv, s);
    }

    private void lockLook(Canvas cv, float s) {
        {   // premium look: gold rim, glass sheen, small lock badge
            line.setStyle(Paint.Style.STROKE); line.setStrokeWidth(s * .05f);
            line.setShader(new android.graphics.LinearGradient(0, 0, s, s, new int[]{0xFFFFF1B0, 0xFFE0A526, 0xFFFFF1B0, 0xFFB97A10}, null, android.graphics.Shader.TileMode.CLAMP));
            cv.drawRoundRect(3, 3, s - 3, s - 3, s * .12f, s * .12f, line);
            line.setShader(null);
            fill.setStyle(Paint.Style.FILL);
            fill.setShader(new android.graphics.LinearGradient(0, 0, s, s, new int[]{0x00FFFFFF, 0x55FFFFFF, 0x00FFFFFF}, new float[]{.25f, .45f, .65f}, android.graphics.Shader.TileMode.CLAMP));
            cv.drawRoundRect(3, 3, s - 3, s - 3, s * .12f, s * .12f, fill);
            fill.setShader(null);
            fill.setColor(0xFFE0A526); cv.drawCircle(s * .82f, s * .82f, s * .13f, fill);
            android.graphics.drawable.Drawable d = getResources().getDrawable(R.drawable.ic_lock, null); d.setBounds((int) (s * .72f), (int) (s * .72f), (int) (s * .92f), (int) (s * .92f)); d.draw(cv);
        }
    }

    private void drawInk(Canvas cv, float s, float pad) {
        InkGame.State st = InkGame.newGame(4, index);
        int n = st.n; float ts = (s - 2 * pad) / n;
        fill.setStyle(Paint.Style.FILL);
        for (int c = 0; c < n; c++) for (int r = 0; r < n; r++) {
            fill.setColor(((c + r) & 1) == 0 ? Look.TILE : Look.TILE2);
            cv.drawRect(pad + c * ts + .5f, pad + r * ts + .5f, pad + (c + 1) * ts - .5f, pad + (r + 1) * ts - .5f, fill);
        }
        int m = InkGame.centre(n);
        line.setStyle(Paint.Style.STROKE); line.setStrokeWidth(ts * .14f); line.setColor(Look.GOLD);
        cv.drawCircle(pad + (m + .5f) * ts, pad + (m + .5f) * ts, ts * .36f, line);
        line.setColor(0xFF8EA2BC); line.setStrokeWidth(ts * .2f); line.setStrokeCap(Paint.Cap.ROUND);
        for (int c = 0; c < n; c++) for (int r = 1; r < n; r++) if (st.h[c][r] != 0) cv.drawLine(pad + c * ts, pad + r * ts, pad + (c + 1) * ts, pad + r * ts, line);
        for (int c = 1; c < n; c++) for (int r = 0; r < n; r++) if (st.v[c][r] != 0) cv.drawLine(pad + c * ts, pad + r * ts, pad + c * ts, pad + (r + 1) * ts, line);
        fill.setStyle(Paint.Style.FILL);
        for (int i = 0; i < 4; i++) { fill.setColor(Look.COLORS[i]); cv.drawCircle(pad + (st.pos[i][0] + .5f) * ts, pad + (st.pos[i][1] + .5f) * ts, ts * .38f, fill); }
    }
}
