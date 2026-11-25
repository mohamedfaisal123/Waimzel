package com.aftermove.game;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;

/** One setup seat: shape and colour of the runner plus what controls it. Tap cycles the type. */
public class SeatView extends View {
    public int seat, type;     // type: -1 empty, 0 person, 1..3 computer level
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), line = new Paint(Paint.ANTI_ALIAS_FLAG);

    public SeatView(Context c, int seat) { super(c); this.seat = seat; setClickable(true); }
    public SeatView(Context c, AttributeSet a) { super(c, a); }

    @Override protected void onMeasure(int w, int h) {
        setMeasuredDimension(MeasureSpec.getSize(w), (int) (64 * getResources().getDisplayMetrics().density));
    }

    @Override protected void onDraw(Canvas cv) {
        float w = getWidth(), h = getHeight();
        line.setStyle(Paint.Style.STROKE); line.setStrokeWidth(h * .04f);
        line.setColor(type < 0 ? 0xFF4A5876 : Look.COLORS[seat]);
        if (type < 0) line.setPathEffect(new DashPathEffect(new float[]{h * .12f, h * .1f}, 0)); else line.setPathEffect(null);
        fill.setStyle(Paint.Style.FILL); fill.setColor(Ui.card(getContext()));
        cv.drawRoundRect(2, 2, w - 2, h - 2, h * .22f, h * .22f, fill);
        cv.drawRoundRect(2, 2, w - 2, h - 2, h * .22f, h * .22f, line);
        line.setPathEffect(null);
        float cy = h / 2f;
        int col = type < 0 ? 0xFF4A5876 : Look.COLORS[seat];
        fill.setColor(col); Look.marker(cv, seat, h * .6f, cy, h * .26f, fill);
        float x = w - h * 1.1f;
        if (type == 0) {   // person
            cv.drawCircle(x, cy - h * .14f, h * .12f, fill);
            cv.drawRoundRect(x - h * .2f, cy + h * .02f, x + h * .2f, cy + h * .3f, h * .1f, h * .1f, fill);
        } else if (type > 0) {   // computer: square head with eyes + level bars
            cv.drawRoundRect(x - h * .22f, cy - h * .22f, x + h * .22f, cy + h * .16f, h * .06f, h * .06f, fill);
            fill.setColor(Ui.card(getContext())); cv.drawCircle(x - h * .09f, cy - h * .04f, h * .05f, fill); cv.drawCircle(x + h * .09f, cy - h * .04f, h * .05f, fill);
            fill.setColor(col);
            for (int i = 0; i < 3; i++) {
                fill.setAlpha(i < type ? 255 : 70);
                float bh = h * (.1f + .07f * i);
                cv.drawRect(x + h * .4f + i * h * .13f, cy + h * .26f - bh, x + h * .4f + i * h * .13f + h * .08f, cy + h * .26f, fill);
            }
            fill.setAlpha(255);
        } else {   // empty: plus-less dash
            cv.drawRect(x - h * .18f, cy - h * .03f, x + h * .18f, cy + h * .03f, fill);
        }
    }
}
