package com.aftermove.game;

import android.graphics.*;

/** Coin and diamond pictures drawn in code at any size (crisp gradients, rim, facets, shine). Used on the reward cards. */
final class CurrencyArt {
    private CurrencyArt() {}
    private static void sh(Paint q, Shader x) { q.setColor(0xFF000000); q.setShader(x); }
    private static Paint p() { Paint q = new Paint(Paint.ANTI_ALIAS_FLAG); q.setFilterBitmap(true); return q; }
    private static Path poly(float s, float... xy) { Path q = new Path(); q.moveTo(xy[0] * s, xy[1] * s); for (int i = 2; i < xy.length; i += 2) q.lineTo(xy[i] * s, xy[i + 1] * s); q.close(); return q; }
    private static void star4(Canvas c, float x, float y, float r, int color) {
        Paint q = p(); q.setColor(color); Path s = new Path(); s.moveTo(x, y - r); s.quadTo(x, y, x + r, y); s.quadTo(x, y, x, y + r); s.quadTo(x, y, x - r, y); s.quadTo(x, y, x, y - r); s.close(); c.drawPath(s, q);
    }

    static Bitmap coin(int size) {
        Bitmap b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888); Canvas c = new Canvas(b); float s = size, m = s / 2f; Paint q = p();
        // soft drop shadow
        q.setColor(0x44000000); c.drawOval(new RectF(s * 0.14f, s * 0.80f, s * 0.86f, s * 0.95f), q);
        // outer disc with metal gradient
        sh(q, new RadialGradient(s * 0.38f, s * 0.32f, s * 0.62f, new int[]{0xFFFFF3A6, 0xFFFFCF33, 0xFFE59200, 0xFFB86A00}, new float[]{0f, 0.4f, 0.8f, 1f}, Shader.TileMode.CLAMP));
        c.drawCircle(m, m * 0.97f, s * 0.46f, q); q.setShader(null);
        // reeded edge
        q.setColor(0x55A85C00); q.setStrokeWidth(s * 0.012f); q.setStyle(Paint.Style.STROKE);
        for (int i = 0; i < 56; i++) { double a = i * Math.PI * 2 / 56; float cx = m, cy = m * 0.97f; c.drawLine(cx + (float) Math.cos(a) * s * 0.405f, cy + (float) Math.sin(a) * s * 0.405f, cx + (float) Math.cos(a) * s * 0.455f, cy + (float) Math.sin(a) * s * 0.455f, q); }
        q.setStyle(Paint.Style.FILL);
        // bright rim line
        q.setStyle(Paint.Style.STROKE); q.setStrokeWidth(s * 0.018f); sh(q, new LinearGradient(0, 0, 0, s, 0xFFFFF8C8, 0xFFB86A00, Shader.TileMode.CLAMP)); c.drawCircle(m, m * 0.97f, s * 0.455f, q); q.setShader(null); q.setStyle(Paint.Style.FILL);
        // inner face
        sh(q, new LinearGradient(0, s * 0.18f, 0, s * 0.78f, 0xFFFFD83F, 0xFFF0A000, Shader.TileMode.CLAMP)); c.drawCircle(m, m * 0.97f, s * 0.35f, q); q.setShader(null);
        q.setStyle(Paint.Style.STROKE); q.setStrokeWidth(s * 0.022f); sh(q, new LinearGradient(0, s * 0.15f, 0, s * 0.8f, 0xFFB36300, 0xFFFFF1A0, Shader.TileMode.CLAMP)); c.drawCircle(m, m * 0.97f, s * 0.35f, q); q.setShader(null); q.setStyle(Paint.Style.FILL);
        // embossed star: dark offset, then light face
        Path st = new Path(); float R = s * 0.22f, r = s * 0.095f, cx = m, cy = m * 0.99f;
        for (int i = 0; i < 10; i++) { double a = -Math.PI / 2 + i * Math.PI / 5; float rr = i % 2 == 0 ? R : r; float x = cx + (float) Math.cos(a) * rr, y = cy + (float) Math.sin(a) * rr; if (i == 0) st.moveTo(x, y); else st.lineTo(x, y); } st.close();
        q.setColor(0xFFB06600); c.save(); c.translate(s * 0.012f, s * 0.02f); c.drawPath(st, q); c.restore();
        sh(q, new LinearGradient(0, cy - R, 0, cy + R, 0xFFFFF8C0, 0xFFFFC62E, Shader.TileMode.CLAMP)); c.drawPath(st, q); q.setShader(null);
        q.setStyle(Paint.Style.STROKE); q.setStrokeWidth(s * 0.008f); q.setColor(0x88FFFFFF); c.drawPath(st, q); q.setStyle(Paint.Style.FILL);
        // glossy crescent at the top left
        Path g = new Path(); g.addArc(new RectF(s * 0.1f, s * 0.08f, s * 0.9f, s * 0.88f), 200, 80); 
        q.setStyle(Paint.Style.STROKE); q.setStrokeWidth(s * 0.035f); q.setStrokeCap(Paint.Cap.ROUND); q.setColor(0xB3FFFFFF); c.drawPath(g, q); q.setStyle(Paint.Style.FILL);
        star4(c, s * 0.80f, s * 0.22f, s * 0.07f, 0xFFFFFFFF);
        return b;
    }

    static Bitmap gem(int size) {
        Bitmap b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888); Canvas c = new Canvas(b); float s = size; Paint q = p();
        q.setColor(0x44000000); c.drawOval(new RectF(s * 0.2f, s * 0.86f, s * 0.8f, s * 0.98f), q);
        // glow
        sh(q, new RadialGradient(s * 0.5f, s * 0.5f, s * 0.5f, 0x5538D8FF, 0x0038D8FF, Shader.TileMode.CLAMP)); c.drawCircle(s * 0.5f, s * 0.5f, s * 0.5f, q); q.setShader(null);
        float top = 0.14f, mid = 0.38f, bot = 0.9f;
        // facets: table, left crown, right crown, centre pavilion, left pavilion, right pavilion
        int[][] cols = {{0xFFE6FBFF, 0xFFA9EEFF}, {0xFF8FE3FF, 0xFF45C0F5}, {0xFF52C4F7, 0xFF1E93DD}, {0xFF39B0F2, 0xFF1678D0}, {0xFF2C9BE6, 0xFF1058B5}, {0xFF1B73CF, 0xFF0B3F96}};
        Path[] f = {poly(s, .30f, top, .70f, top, .62f, mid, .38f, mid), poly(s, .30f, top, .38f, mid, .10f, mid), poly(s, .70f, top, .90f, mid, .62f, mid),
                poly(s, .38f, mid, .62f, mid, .5f, bot), poly(s, .10f, mid, .38f, mid, .5f, bot), poly(s, .90f, mid, .62f, mid, .5f, bot)};
        for (int i = 0; i < f.length; i++) { sh(q, new LinearGradient(0, top * s, 0, bot * s, cols[i][0], cols[i][1], Shader.TileMode.CLAMP)); c.drawPath(f[i], q); }
        q.setShader(null);
        q.setStyle(Paint.Style.STROKE); q.setStrokeWidth(s * 0.012f); q.setColor(0xCCFFFFFF); q.setStrokeJoin(Paint.Join.ROUND);
        for (Path x : f) c.drawPath(x, q);
        q.setStrokeWidth(s * 0.025f); q.setColor(0xFF0B3F96); Path out = poly(s, .30f, top, .70f, top, .90f, mid, .5f, bot, .10f, mid); c.drawPath(out, q);
        q.setStyle(Paint.Style.FILL);
        // glints
        q.setColor(0xB3FFFFFF); c.drawPath(poly(s, .34f, .19f, .44f, .19f, .36f, .33f, .30f, .33f), q);
        star4(c, s * 0.76f, s * 0.20f, s * 0.08f, 0xFFFFFFFF); star4(c, s * 0.22f, s * 0.62f, s * 0.045f, 0xCCFFFFFF);
        return b;
    }
}
