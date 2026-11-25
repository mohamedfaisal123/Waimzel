package com.aftermove.game;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;

/** Wordless how-to-play: six small pictures, one per rule. */
public class LegendView extends View {
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final int ROWS = 6;

    public LegendView(Context c) { super(c); }
    public LegendView(Context c, AttributeSet a) { super(c, a); }

    @Override protected void onMeasure(int w, int h) {
        int width = MeasureSpec.getSize(w);
        setMeasuredDimension(width, (int) (width * 0.2f * ROWS));
    }

    private void tile(Canvas c, float x, float y, float s, int col) {
        fill.setStyle(Paint.Style.FILL); fill.setColor(col);
        c.drawRoundRect(x - s * .45f, y - s * .45f, x + s * .45f, y + s * .45f, s * .12f, s * .12f, fill);
    }
    private void runner(Canvas c, int p, float x, float y, float s) {
        fill.setStyle(Paint.Style.FILL); fill.setColor(Look.COLORS[p]); Look.marker(c, p, x, y, s * .3f, fill);
        fill.setColor(Look.BG); Look.marker(c, p, x, y, s * .12f, fill);
    }
    private void ghost(Canvas c, int p, float x, float y, float s, int dir, int dots) {
        line.setStyle(Paint.Style.STROKE); line.setStrokeWidth(s * .06f); line.setColor(Look.COLORS[p]);
        line.setPathEffect(new DashPathEffect(new float[]{s * .12f, s * .1f}, 0));
        Look.marker(c, p, x, y, s * .3f, line); line.setPathEffect(null);
        fill.setStyle(Paint.Style.FILL); fill.setColor(Look.COLORS[p]);
        Look.arrow(c, dir, x, y, s * .16f, fill);
        for (int i = 0; i < dots; i++) c.drawCircle(x + (i - (dots - 1) / 2f) * s * .16f, y + s * .36f, s * .045f, fill);
    }
    private void arrowRight(Canvas c, float x, float y, float s) {
        fill.setStyle(Paint.Style.FILL); fill.setColor(0xFF8EA2BC); Look.arrow(c, 3, x, y, s * .2f, fill);
    }

    @Override protected void onDraw(Canvas cv) {
        float w = getWidth(), rowH = w * .2f, s = rowH * .9f;
        float[] col = new float[6];
        for (int i = 0; i < 6; i++) col[i] = w * (.1f + .16f * i);
        // 1. move: runner, arrow with 3 dots, tile
        float y = rowH * .5f;
        runner(cv, 0, col[0], y, s); arrowRight(cv, col[1], y, s);
        tile(cv, col[2], y, s, 0xFF1D3A55); fill.setColor(Look.COLORS[0]); Look.arrow(cv, 3, col[2], y - s * .04f, s * .22f, fill);
        for (int i = 0; i < 3; i++) cv.drawCircle(col[2] + (i - 1) * s * .14f, y + s * .32f, s * .04f, fill);
        // 2. echo: runner, then dashed copy of the move with dots (1 = next turn, 2 = the turn after)
        y = rowH * 1.5f;
        runner(cv, 1, col[0], y, s); arrowRight(cv, col[1], y, s);
        ghost(cv, 1, col[2], y, s, 3, 1); ghost(cv, 1, col[3], y, s, 3, 2);
        // 3. shove
        y = rowH * 2.5f;
        ghost(cv, 0, col[0], y, s, 3, 1); arrowRight(cv, col[1], y, s);
        runner(cv, 0, col[2], y, s); runner(cv, 1, col[3], y, s);
        fill.setColor(Look.COLORS[1]); Look.arrow(cv, 3, col[4], y, s * .2f, fill); runner(cv, 1, col[5], y, s);
        // 4. beacon: runner ends on star = +1
        y = rowH * 3.5f;
        fill.setColor(Look.GOLD); Look.star(cv, col[0], y, s * .27f, fill); arrowRight(cv, col[1], y, s);
        runner(cv, 2, col[2], y, s); fill.setColor(Look.GOLD); Look.star(cv, col[3], y, s * .27f, fill);
        // 5. wall blocks
        y = rowH * 4.5f;
        runner(cv, 3, col[0], y, s); arrowRight(cv, col[1], y, s);
        tile(cv, col[2], y, s, Look.WALL);
        line.setStyle(Paint.Style.STROKE); line.setColor(0xFFFF465C); line.setStrokeWidth(s * .08f);
        cv.drawLine(col[2] - s * .2f, y - s * .2f, col[2] + s * .2f, y + s * .2f, line);
        cv.drawLine(col[2] - s * .2f, y + s * .2f, col[2] + s * .2f, y - s * .2f, line);
        // 6. goal: four stars
        y = rowH * 5.5f;
        for (int i = 0; i < Game.TARGET; i++) { fill.setColor(Look.GOLD); Look.star(cv, col[i], y, s * .3f, fill); }
        arrowRight(cv, col[4], y, s);
        fill.setColor(Look.GOLD); cv.drawCircle(col[5], y, s * .3f, fill); fill.setColor(Look.BG); Look.star(cv, col[5], y, s * .2f, fill);
    }
}
