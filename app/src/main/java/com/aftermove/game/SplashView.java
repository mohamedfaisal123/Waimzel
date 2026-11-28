package com.aftermove.game;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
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

    private android.graphics.Bitmap bg, mark;
    private android.graphics.Bitmap load(String f) {
        try (java.io.InputStream in = getContext().getAssets().open(f)) { return android.graphics.BitmapFactory.decodeStream(in); } catch (java.io.IOException e) { return null; }
    }

    /** Castle backdrop, the Waimzel logo scaling in, . Pure intro animation: no loading indicator, because nothing is loaded here. */
    /** Loading bar and word under the logo, driven by the intro time. The bar is honest about being the intro, not real loading work. */
    private void drawLoading(Canvas cv, float w, float h) {
        float bw = w * .3f, bh = Math.max(6f, h * .014f), x = w / 2f - bw / 2f, y = h * .8f, f = Math.min(1f, ms / (float) DURATION_MS);
        p.setStyle(Paint.Style.FILL); p.setColor(0x55FFFFFF); cv.drawRoundRect(new android.graphics.RectF(x, y, x + bw, y + bh), bh, bh, p);
        p.setColor(0xFFFFD34D); cv.drawRoundRect(new android.graphics.RectF(x, y, x + bw * f, y + bh), bh, bh, p);
        p.setColor(Color.WHITE); p.setTextAlign(Paint.Align.CENTER); p.setTextSize(h * .05f); p.setTypeface(Typeface.DEFAULT_BOLD); cv.drawText(getContext().getString(R.string.loading), w / 2f, y + bh + h * .07f, p);
    }

    @Override protected void onDraw(Canvas cv) {
        Context c = getContext();
        if (bg == null) bg = Wz.asset(getContext(), "home/bg2.webp", 1280);
        if (mark == null) mark = load("home/wordmark.webp");
        float w = getWidth(), h = getHeight();
        cv.drawColor(0xFF1C1747);
        if (bg != null) {
            float s = Math.max(w / bg.getWidth(), h / bg.getHeight()); float dw = bg.getWidth() * s, dh = bg.getHeight() * s;
            p.setAlpha(255); cv.drawBitmap(bg, null, new android.graphics.RectF((w - dw) / 2, (h - dh) / 2, (w + dw) / 2, (h + dh) / 2), p);
        }
        p.setStyle(Paint.Style.FILL); p.setColor(0x33102040); cv.drawRect(0, 0, w, h, p);
        float t = Math.min(1f, ms / 700f), a = Math.max(0f, Math.min(1f, ms / 400f));
        if (mark != null) {
            float mw = Math.min(w * .5f, h * .8f * mark.getWidth() / mark.getHeight()) * (.85f + .15f * bounce(t)), mh = mw * mark.getHeight() / mark.getWidth();
            p.setAlpha((int) (255 * a));
            cv.drawBitmap(mark, null, new android.graphics.RectF(w / 2 - mw / 2, h * .42f - mh / 2, w / 2 + mw / 2, h * .42f + mh / 2), p);
        } else {
            p.setColor(Color.WHITE); p.setAlpha((int) (255 * a)); p.setTextAlign(Paint.Align.CENTER); p.setTextSize(w * .1f); p.setTypeface(Typeface.create("sans-serif-rounded", Typeface.BOLD));
            cv.drawText(name, w / 2f, h * .45f, p);
        }
        drawLoading(cv, w, h);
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
