package com.aftermove.game;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.view.View;

/** Two-second intro: the two halves of the W drop in and bounce, then the name fades in. */
final class SplashView extends View {
    static final int DURATION_MS = 2000;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final String name;
    private long ms;

    SplashView(Context c, String name) { super(c); this.name = name; }

    void setTime(long ms) { this.ms = Math.max(0, Math.min(DURATION_MS, ms)); invalidate(); }

    private static float bounce(float t) {
        if (t <= 0) return 0; if (t >= 1) return 1;
        if (t < 1 / 2.75f) return 7.5625f * t * t;
        if (t < 2 / 2.75f) { t -= 1.5f / 2.75f; return 7.5625f * t * t + .75f; }
        if (t < 2.5f / 2.75f) { t -= 2.25f / 2.75f; return 7.5625f * t * t + .9375f; }
        t -= 2.625f / 2.75f; return 7.5625f * t * t + .984375f;
    }

    @Override protected void onDraw(Canvas cv) {
        Context c = getContext();
        cv.drawColor(Ui.bg(c));
        float w = getWidth(), h = getHeight(), u = Math.min(w, h * .6f) * .55f / 108f;   // one logo unit in pixels
        float ox = w / 2f - 54 * u, oy = h * .40f - 54 * u - 4 * u;
        float dl = bounce((ms - 100) / 650f), dr = bounce((ms - 300) / 650f);
        drawStroke(cv, ox, oy - (1 - dl) * 70 * u, u, new float[]{24, 42, 38, 74, 54, 50}, 0xFF3CE1FF, 0);
        drawStroke(cv, ox, oy - (1 - dr) * 70 * u, u, new float[]{54, 50, 70, 74, 84, 42}, 0xFFFFC84A, -4);
        float a = Math.max(0, Math.min(1, (ms - 850) / 500f));
        p.setStyle(Paint.Style.FILL); p.setColor(Ui.text(c)); p.setAlpha((int) (255 * a));
        p.setTextAlign(Paint.Align.CENTER); p.setTextSize(w * .13f); p.setTypeface(Typeface.create("sans-serif-rounded", Typeface.BOLD));
        cv.drawText(name, w / 2f, h * .40f + 54 * u + h * .08f + (1 - a) * h * .02f, p);
    }

    private void drawStroke(Canvas cv, float ox, float oy, float u, float[] q, int col, float lift) {
        Path path = new Path();
        path.moveTo(ox + q[0] * u, oy + (q[1] + lift) * u);
        path.lineTo(ox + q[2] * u, oy + (q[3] + lift) * u);
        path.lineTo(ox + q[4] * u, oy + (q[5] + lift) * u);
        p.setStyle(Paint.Style.STROKE); p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeJoin(Paint.Join.ROUND); p.setStrokeWidth(13 * u);
        p.setColor(0x33000000); p.setAlpha(Ui.dark(getContext()) ? 0 : 60);
        cv.save(); cv.translate(0, 3 * u); cv.drawPath(path, p); cv.restore();
        p.setColor(col); cv.drawPath(path, p);
    }
}
