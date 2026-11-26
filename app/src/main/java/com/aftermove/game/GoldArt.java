package com.aftermove.game;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.View;

/** Drawn art for the Rewards cards: gold coin stacks with a loose crown coin, faceted gem clusters, and the bonus ribbon. No image files. */
final class GoldArt {
    private GoldArt() {}

    /** Coin and gem art for a card. tier 1..4 for coins (bigger pile), 1..2 for gems. */
    static final class Art extends View {
        private final boolean gems; private final int tier; private final int glow;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Art(Context c, boolean gems, int tier, int glow) { super(c); this.gems = gems; this.tier = tier; this.glow = glow; }

        @Override protected void onDraw(Canvas cv) {
            int w = getWidth(), h = getHeight();
            p.setColor(0xFF000000); p.setShader(new RadialGradient(w / 2f, h * 0.62f, Math.min(w, h) * 0.58f, glow, 0x00000000, Shader.TileMode.CLAMP));
            cv.drawRect(0, 0, w, h, p); p.setShader(null);
            if (gems) drawGems(cv, w, h, tier); else drawCoins(cv, w, h, tier);
            sparkle(cv, w * 0.17f, h * 0.22f, Math.min(w, h) * 0.10f);
            sparkle(cv, w * 0.84f, h * 0.14f, Math.min(w, h) * 0.07f);
            if (tier >= 2) sparkle(cv, w * 0.9f, h * 0.55f, Math.min(w, h) * 0.06f);
        }

        private void sparkle(Canvas cv, float x, float y, float r) {
            Path s = new Path(); s.moveTo(x, y - r); s.quadTo(x, y, x + r, y); s.quadTo(x, y, x, y + r); s.quadTo(x, y, x - r, y); s.quadTo(x, y, x, y - r);
            p.setColor(0xCCFFFFFF); p.setStyle(Paint.Style.FILL); cv.drawPath(s, p);
        }

        // ---- coins
        private void drawCoins(Canvas cv, int w, int h, int tier) {
            int[][] sets = {{3, 4}, {3, 5, 4}, {3, 5, 7, 5, 4}, {3, 5, 7, 9, 7, 5, 4}};
            int[] hs = sets[Math.min(tier, 4) - 1]; int cnt = hs.length;
            float step = w / (cnt + 0.7f), rx = Math.min(step * 0.62f, w * 0.30f);
            float ry = rx * 0.38f, t = rx * 0.30f; int tall = 0; for (int v : hs) tall = Math.max(tall, v);
            float maxH = h * 0.80f - ry * 2; if (tall * t > maxH) t = maxH / tall;
            Integer[] order = new Integer[cnt]; for (int i = 0; i < cnt; i++) order[i] = i;
            final float mid = (cnt - 1) / 2f; java.util.Arrays.sort(order, (a, b) -> Float.compare(Math.abs(b - mid), Math.abs(a - mid)) * -1);
            float baseY = h * 0.80f;
            for (int k = 0; k < cnt; k++) {
                int i = order[k]; float cx = w / 2f + (i - mid) * step; float by = baseY - (1f - Math.abs(i - mid) / Math.max(1f, mid)) * h * 0.07f;
                stack(cv, cx, by, rx, ry, t, hs[i]);
            }
            if (tier >= 2) { float r = Math.min(w, h) * (0.17f + 0.03f * tier); faceCoin(cv, w * 0.5f, h * 0.84f - r * 0.1f, r, true); }
        }

        private void stack(Canvas cv, float cx, float baseY, float rx, float ry, float t, int n) {
            for (int i = 0; i < n; i++) {
                float yb = baseY - i * t;                       // bottom of this coin's side
                RectF bottom = new RectF(cx - rx, yb - ry, cx + rx, yb + ry), top = new RectF(cx - rx, yb - t - ry, cx + rx, yb - t + ry);
                p.setStyle(Paint.Style.FILL);
                p.setColor(0xFF000000); p.setShader(new LinearGradient(cx - rx, 0, cx + rx, 0, new int[]{0xFF8A5208, 0xFFE9A92A, 0xFFFFE27A, 0xFFD98E14, 0xFF7A4606}, new float[]{0f, 0.25f, 0.5f, 0.78f, 1f}, Shader.TileMode.CLAMP));
                cv.drawOval(bottom, p); cv.drawRect(cx - rx, yb - t, cx + rx, yb, p);
                p.setShader(null); p.setColor(0x55703C00); p.setStrokeWidth(Math.max(1f, t * 0.08f)); p.setStyle(Paint.Style.STROKE);
                cv.drawArc(bottom, 0, 180, false, p);
                p.setStyle(Paint.Style.FILL);
                p.setColor(0xFF000000); p.setShader(new LinearGradient(cx - rx, yb - t - ry, cx + rx, yb - t + ry, 0xFFFFF0A0, 0xFFE3A21C, Shader.TileMode.CLAMP));
                cv.drawOval(top, p); p.setShader(null);
                p.setStyle(Paint.Style.STROKE); p.setColor(0xFFB8741A); p.setStrokeWidth(Math.max(1f, rx * 0.07f)); cv.drawOval(top, p);
                RectF in = new RectF(top); in.inset(rx * 0.28f, ry * 0.28f); p.setColor(0x88B8741A); p.setStrokeWidth(Math.max(1f, rx * 0.04f)); cv.drawOval(in, p);
            }
        }

        private void faceCoin(Canvas cv, float cx, float cy, float r, boolean crown) {
            p.setStyle(Paint.Style.FILL); p.setColor(0xFF000000); p.setShader(new LinearGradient(cx - r, cy - r, cx + r, cy + r, 0xFF7A4606, 0xFFE9A92A, Shader.TileMode.CLAMP));
            cv.drawCircle(cx + r * 0.05f, cy + r * 0.07f, r, p);
            p.setColor(0xFF000000); p.setShader(new LinearGradient(cx - r, cy - r, cx + r, cy + r, 0xFFFFF0A0, 0xFFD98E14, Shader.TileMode.CLAMP)); cv.drawCircle(cx, cy, r, p); p.setShader(null);
            p.setStyle(Paint.Style.STROKE); p.setColor(0xFFB8741A); p.setStrokeWidth(r * 0.12f); cv.drawCircle(cx, cy, r * 0.93f, p);
            p.setStrokeWidth(r * 0.05f); p.setColor(0xAAB8741A); cv.drawCircle(cx, cy, r * 0.66f, p);
            if (crown) {
                float s = r * 0.42f; Path c = new Path();
                c.moveTo(cx - s, cy + s * 0.55f); c.lineTo(cx - s, cy - s * 0.35f); c.lineTo(cx - s * 0.5f, cy + s * 0.05f); c.lineTo(cx, cy - s * 0.6f); c.lineTo(cx + s * 0.5f, cy + s * 0.05f); c.lineTo(cx + s, cy - s * 0.35f); c.lineTo(cx + s, cy + s * 0.55f); c.close();
                p.setStyle(Paint.Style.FILL); p.setColor(0xFFC77D0C); cv.drawPath(c, p);
                p.setColor(0xFFFFE27A); cv.save(); cv.translate(-s * 0.06f, -s * 0.08f); cv.drawPath(c, p); cv.restore();
            }
        }

        // ---- gems
        private void drawGems(Canvas cv, int w, int h, int tier) {
            float[][] a = {{0.30f, 0.66f, 0.40f}, {0.70f, 0.68f, 0.36f}, {0.5f, 0.50f, 0.52f}};
            float[][] b = {{0.20f, 0.74f, 0.30f}, {0.80f, 0.74f, 0.30f}, {0.38f, 0.66f, 0.38f}, {0.64f, 0.66f, 0.38f}, {0.30f, 0.44f, 0.34f}, {0.70f, 0.44f, 0.34f}, {0.5f, 0.40f, 0.46f}};
            float[][] g = tier == 1 ? a : b; float u = Math.min(w, h);
            for (float[] q : g) gem(cv, w * q[0], h * q[1], u * q[2] * 1.45f);
        }

        private void gem(Canvas cv, float cx, float cy, float s) {
            float[][] P = {{-0.28f, -0.5f}, {0.28f, -0.5f}, {-0.5f, -0.15f}, {0.5f, -0.15f}, {0f, 0.5f}, {-0.12f, -0.15f}, {0.12f, -0.15f}};
            int[][] tri = {{0, 1, 6, 5}, {0, 2, 5}, {1, 3, 6}, {2, 5, 4}, {5, 6, 4}, {3, 6, 4}};
            int[] col = {0xFFC9F4FF, 0xFF8EE3FF, 0xFF4FC3F7, 0xFF2D9CDB, 0xFF5CCBF5, 0xFF1F78B8};
            p.setStyle(Paint.Style.FILL);
            for (int i = 0; i < tri.length; i++) {
                Path q = new Path();
                for (int k = 0; k < tri[i].length; k++) { float x = cx + P[tri[i][k]][0] * s, y = cy + P[tri[i][k]][1] * s; if (k == 0) q.moveTo(x, y); else q.lineTo(x, y); }
                q.close(); p.setColor(col[i]); cv.drawPath(q, p);
                p.setStyle(Paint.Style.STROKE); p.setColor(0x884A9FD0); p.setStrokeWidth(Math.max(1f, s * 0.015f)); cv.drawPath(q, p); p.setStyle(Paint.Style.FILL);
            }
        }
    }

    /** Gold ribbon with notched ends and dark text ("+24% BONUS"). */
    static final class Ribbon extends View {
        private final String text; private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Ribbon(Context c, String text) { super(c); this.text = text; }
        @Override protected void onDraw(Canvas cv) {
            int w = getWidth(), h = getHeight(); float n = h * 0.30f;
            Path r = new Path(); r.moveTo(0, 0); r.lineTo(w, 0); r.lineTo(w - n, h / 2f); r.lineTo(w, h); r.lineTo(0, h); r.lineTo(n, h / 2f); r.close();
            p.setStyle(Paint.Style.FILL); p.setColor(0xFF000000); p.setShader(new LinearGradient(0, 0, 0, h, 0xFFFFE27A, 0xFFE9A52A, Shader.TileMode.CLAMP)); cv.drawPath(r, p); p.setShader(null);
            p.setStyle(Paint.Style.STROKE); p.setColor(0xFF9A5A0A); p.setStrokeWidth(Math.max(1.5f, h * 0.05f)); cv.drawPath(r, p);
            p.setStyle(Paint.Style.FILL); p.setColor(0xFF4A2A00); p.setTypeface(Typeface.create("sans-serif-black", Typeface.NORMAL)); p.setTextAlign(Paint.Align.CENTER);
            p.setTextSize(h * 0.52f); while (p.measureText(text) > w - 2 * n && p.getTextSize() > 6) p.setTextSize(p.getTextSize() - 1);
            cv.drawText(text, w / 2f, h / 2f - (p.ascent() + p.descent()) / 2f, p);
        }
    }
}
