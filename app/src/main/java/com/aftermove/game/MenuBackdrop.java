package com.aftermove.game;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;

/** Slowly pulsing neon board used behind the menu title. */
public class MenuBackdrop extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Matrix m = new Matrix();
    private float t;
    private ValueAnimator a;

    public MenuBackdrop(Context c) { super(c); }
    public MenuBackdrop(Context c, AttributeSet s) { super(c, s); }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        a = ValueAnimator.ofFloat(0, 1);
        a.setDuration(1000); a.setRepeatCount(ValueAnimator.INFINITE);
        a.addUpdateListener(v -> { t += 1f / 60f; invalidate(); });
        a.start();
    }

    @Override protected void onDetachedFromWindow() { if (a != null) a.cancel(); super.onDetachedFromWindow(); }

    @Override protected void onDraw(Canvas cv) {
        float w = getWidth(), h = getHeight(), d = getResources().getDisplayMetrics().density;
        float topW = w * 0.5f, botW = w * 0.9f, y0 = h * 0.08f, y1 = h * 0.92f;
        float[] src = {0, 0, 7, 0, 7, 7, 0, 7};
        float[] dst = {(w - topW) / 2, y0, (w + topW) / 2, y0, (w + botW) / 2, y1, (w - botW) / 2, y1};
        m.setPolyToPoly(src, 0, dst, 0, 4);
        float[] b = new float[2];
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(d * 1.2f);
        for (int i = 0; i <= 7; i++) {
            float a = 0.15f + 0.1f * (float) Math.sin(t * 2 + i);
            p.setColor(((int) (a * 255) << 24) | 0x3CE1FF);
            b[0] = i; b[1] = 0; m.mapPoints(b); float x0 = b[0], yy0 = b[1];
            b[0] = i; b[1] = 7; m.mapPoints(b); cv.drawLine(x0, yy0, b[0], b[1], p);
            b[0] = 0; b[1] = i; m.mapPoints(b); x0 = b[0]; yy0 = b[1];
            b[0] = 7; b[1] = i; m.mapPoints(b); cv.drawLine(x0, yy0, b[0], b[1], p);
        }
        // a cyan and a red orb that orbit slowly
        p.setStyle(Paint.Style.FILL);
        for (int k = 0; k < 2; k++) {
            float ang = t * 0.9f + k * (float) Math.PI;
            b[0] = 3.5f + 2.2f * (float) Math.cos(ang); b[1] = 3.5f + 2.2f * (float) Math.sin(ang);
            m.mapPoints(b);
            int col = k == 0 ? 0x3CE1FF : 0xFF465C;
            for (int g = 5; g >= 1; g--) { p.setColor(((int) (0.07f * (6 - g) * 255) << 24) | col); cv.drawCircle(b[0], b[1], d * (10 + g * 7), p); }
            p.setColor(0xFF000000 | col); cv.drawCircle(b[0], b[1], d * 11, p);
            p.setColor(0xFFFFFFFF); cv.drawCircle(b[0], b[1], d * 4, p);
        }
    }
}
