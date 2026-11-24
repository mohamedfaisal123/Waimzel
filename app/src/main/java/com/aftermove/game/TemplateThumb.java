package com.aftermove.game;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

/** Mini picture of a board template; locked ones show a lock and their point cost. index -1 = random. */
public class TemplateThumb extends View {
    public final int index;
    public boolean locked, selected;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), line = new Paint(Paint.ANTI_ALIAS_FLAG);

    public TemplateThumb(Context c, int index) { super(c); this.index = index; setClickable(true); }

    @Override protected void onMeasure(int w, int h) {
        int s = (int) (84 * getResources().getDisplayMetrics().density);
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
        Game.Template t = Game.TEMPLATES[index];
        fill.setAlpha(locked ? 90 : 255);
        for (int c = 0; c < Game.N; c++) for (int r = 0; r < Game.N; r++) if (t.wall[c][r]) {
            fill.setColor(Look.WALL); if (locked) fill.setAlpha(90);
            cv.drawRect(pad + c * ts + 1, pad + r * ts + 1, pad + (c + 1) * ts - 1, pad + (r + 1) * ts - 1, fill);
        }
        for (int[] b : t.beacons) { fill.setColor(Look.GOLD); if (locked) fill.setAlpha(90); cv.drawCircle(pad + (b[0] + .5f) * ts, pad + (b[1] + .5f) * ts, ts * .38f, fill); }
        fill.setAlpha(255);
        for (int i = 0; i < 4; i++) {
            fill.setColor(Look.COLORS[i]); if (locked) fill.setAlpha(90);
            Look.marker(cv, i, pad + (Game.STARTS[i][0] + .5f) * ts, pad + (Game.STARTS[i][1] + .5f) * ts, ts * .45f, fill);
        }
        fill.setAlpha(255);
        if (locked) {
            fill.setColor(0xFFF0F4FF);
            cv.drawRoundRect(s * .36f, s * .44f, s * .64f, s * .68f, s * .04f, s * .04f, fill);
            line.setColor(0xFFF0F4FF); line.setStrokeWidth(s * .04f); line.setStyle(Paint.Style.STROKE);
            cv.drawArc(s * .4f, s * .28f, s * .6f, s * .56f, 180, 180, false, line);
        }
    }
}
