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

    /** Flat top view of the real board: same sandstone tiles, wooden rim, gold star plate, walls and seat colours as the game. */
    private void drawInk(Canvas cv, float s, float pad) {
        InkGame.State st = InkGame.newGame(4, index);
        int n = st.cols, rn = st.rows; float rim = s * .035f, ts = (s - 2 * pad - 2 * rim) / n, o = pad + rim, oy = (s - rn * ts) / 2f;
        boolean skin0 = Points.skin(getContext()) == 0;
        int a = skin0 ? 0xFFE9C894 : Look.TILE, b = skin0 ? 0xFFDDB57C : Look.TILE2;
        fill.setStyle(Paint.Style.FILL); fill.setColor(0xFF5C3A1E);
        cv.drawRoundRect(pad, oy - rim, s - pad, oy + rn * ts + rim, s * .03f, s * .03f, fill);
        for (int c = 0; c < n; c++) for (int r = 0; r < rn; r++) {
            fill.setColor(((c + r) & 1) == 0 ? a : b);
            cv.drawRect(o + c * ts + .4f, oy + r * ts + .4f, o + (c + 1) * ts - .4f, oy + (r + 1) * ts - .4f, fill);
        }
        int m = InkGame.centreC(n), mr = InkGame.centreR(rn);
        fill.setColor(0xFFFFC93C); cv.drawCircle(o + (m + .5f) * ts, oy + (mr + .5f) * ts, ts * .36f, fill);
        fill.setColor(0xFFE08A00); cv.drawCircle(o + (m + .5f) * ts, oy + (mr + .5f) * ts, ts * .16f, fill);
        line.setStyle(Paint.Style.STROKE); line.setStrokeWidth(Math.max(2f, ts * .2f)); line.setStrokeCap(Paint.Cap.ROUND);
        for (int c = 0; c < n; c++) for (int r = 1; r < rn; r++) if (st.h[c][r] != 0) { line.setColor(st.h[c][r] == InkGame.NEUTRAL ? 0xFFB7C0D2 : Look.COLORS[st.h[c][r] - 1]); cv.drawLine(o + c * ts, oy + r * ts, o + (c + 1) * ts, oy + r * ts, line); }
        for (int c = 1; c < n; c++) for (int r = 0; r < rn; r++) if (st.v[c][r] != 0) { line.setColor(st.v[c][r] == InkGame.NEUTRAL ? 0xFFB7C0D2 : Look.COLORS[st.v[c][r] - 1]); cv.drawLine(o + c * ts, oy + r * ts, o + c * ts, oy + (r + 1) * ts, line); }
        for (int i = 0; i < 4; i++) {
            float x = o + (st.pos[i][0] + .5f) * ts, y = oy + (st.pos[i][1] + .5f) * ts;
            fill.setColor(0x66000000); cv.drawCircle(x, y + ts * .06f, ts * .4f, fill);
            fill.setColor(0xFF3A2D8A); cv.drawCircle(x, y, ts * .38f, fill);
            line.setStyle(Paint.Style.STROKE); line.setStrokeWidth(ts * .16f); line.setColor(Look.COLORS[i]); cv.drawCircle(x, y, ts * .38f, line);
        }
    }
}
