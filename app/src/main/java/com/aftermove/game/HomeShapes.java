package com.aftermove.game;

import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.view.View;

/** Canvas-drawn pieces of the Home screen: slanted tab shapes, the glowing pedestal and the castle wall corner behind it. */
final class HomeShapes {
    private HomeShapes() {}

    /** Panel with optional slanted left/right ends, vertical gradient, light rim and optional outer glow. */
    static final class Slant extends Drawable {
        final int top, bottom, rim, glow; final float slantL, slantR, radius, stroke;
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Slant(int top, int bottom, int rim, int glow, float slantL, float slantR, float radius, float stroke) {
            this.top = top; this.bottom = bottom; this.rim = rim; this.glow = glow; this.slantL = slantL; this.slantR = slantR; this.radius = radius; this.stroke = stroke;
        }
        private Path path(Rect b) {
            float l = b.left + stroke + (glow != 0 ? stroke * 2 : 0), r = b.right - stroke - (glow != 0 ? stroke * 2 : 0), t = b.top + stroke + (glow != 0 ? stroke * 2 : 0), bt = b.bottom - stroke - (glow != 0 ? stroke * 2 : 0);
            Path q = new Path();
            q.moveTo(l + slantL + radius, t); q.lineTo(r - slantR - radius, t); q.quadTo(r - slantR, t, r - slantR + radius * .4f, t + radius);
            q.lineTo(r - radius * .3f, bt - radius); q.quadTo(r, bt, r - radius, bt);
            q.lineTo(l + radius, bt); q.quadTo(l, bt, l + radius * .3f, bt - radius);
            q.lineTo(l + slantL - radius * .4f, t + radius); q.quadTo(l + slantL, t, l + slantL + radius, t); q.close();
            return q;
        }
        @Override public void draw(Canvas c) {
            Rect b = getBounds(); Path q = path(b);
            if (glow != 0) { p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(stroke * 3); p.setColor(glow & 0x55FFFFFF | 0x33000000); p.setMaskFilter(new BlurMaskFilter(stroke * 2.5f, BlurMaskFilter.Blur.NORMAL)); c.drawPath(q, p); p.setMaskFilter(null); }
            p.setStyle(Paint.Style.FILL); p.setShader(null); p.setColor(((top >>> 24) << 24) | ((((top >> 16 & 255) + (bottom >> 16 & 255)) / 2) << 16) | ((((top >> 8 & 255) + (bottom >> 8 & 255)) / 2) << 8) | (((top & 255) + (bottom & 255)) / 2)); c.drawPath(q, p);
            p.setShader(new LinearGradient(0, b.top, 0, b.bottom, top, bottom, Shader.TileMode.CLAMP)); c.drawPath(q, p); p.setShader(null);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(stroke); p.setColor(rim); c.drawPath(q, p);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(stroke * .7f); p.setColor(0x33FFFFFF);
            Path hl = new Path(); hl.moveTo(b.left + slantL + radius + stroke * 3, b.top + stroke * 2.4f); hl.lineTo(b.right - slantR - radius - stroke * 3, b.top + stroke * 2.4f); c.drawPath(hl, p);
        }
        @Override public void setAlpha(int a) {}
        @Override public void setColorFilter(ColorFilter f) {}
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    /** Glowing blue-white ring pedestal seen from slightly above: stone slab, inner glowing ring, outer ring on the floor. */
    static final class Pedestal extends View {
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Pedestal(Context c) { super(c); setTag("pedestal"); }
        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), cx = w / 2f, d = getResources().getDisplayMetrics().density;
            float rx = w * .46f, ry = h * .30f, topY = h * .46f, th = h * .22f;
            // floor glow ring (outer)
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2.4f * d); p.setColor(0xFF6FC3FF); p.setMaskFilter(new BlurMaskFilter(3 * d, BlurMaskFilter.Blur.NORMAL));
            c.drawOval(new RectF(cx - rx * 1.06f, topY + th - ry * .95f, cx + rx * 1.06f, topY + th + ry * 1.05f), p); p.setMaskFilter(null);
            p.setStrokeWidth(1f * d); p.setColor(0xCCDFF4FF); c.drawOval(new RectF(cx - rx * 1.06f, topY + th - ry * .95f, cx + rx * 1.06f, topY + th + ry * 1.05f), p);
            // blue haze above the slab
            p.setStyle(Paint.Style.FILL); p.setShader(new RadialGradient(cx, topY, rx * 1.1f, 0x3370C8FF, 0x0070C8FF, Shader.TileMode.CLAMP)); c.drawOval(new RectF(cx - rx * 1.15f, topY - ry * 1.5f, cx + rx * 1.15f, topY + ry * 1.3f), p); p.setShader(null);
            // slab side (stone, cool grey-lavender, lit from the upper right like the castle)
            RectF topR = new RectF(cx - rx, topY - ry, cx + rx, topY + ry), botR = new RectF(cx - rx, topY - ry + th, cx + rx, topY + ry + th);
            Path side = new Path(); side.moveTo(topR.left, topY); side.lineTo(botR.left, topY + th); side.arcTo(botR, 180, -180, false); side.lineTo(topR.right, topY); side.arcTo(topR, 0, 180, false); side.close();
            p.setShader(new LinearGradient(cx - rx, 0, cx + rx, 0, new int[]{0xFF4C4A78, 0xFF7C7AA6, 0xFF5E5C8A}, null, Shader.TileMode.CLAMP)); c.drawPath(side, p); p.setShader(null);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1f * d); p.setColor(0x884A4870); c.drawPath(side, p);
            // top face
            p.setStyle(Paint.Style.FILL); p.setShader(new LinearGradient(0, topR.top, 0, topR.bottom, 0xFF9C9BC6, 0xFF6C6A9A, Shader.TileMode.CLAMP)); c.drawOval(topR, p); p.setShader(null);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.4f * d); p.setColor(0xFFD7E3FF); c.drawOval(topR, p);
            // inner glowing ring
            RectF in = new RectF(cx - rx * .8f, topY - ry * .78f, cx + rx * .8f, topY + ry * .78f);
            p.setStrokeWidth(4.2f * d); p.setColor(0xFF2F8CFF); p.setMaskFilter(new BlurMaskFilter(3.5f * d, BlurMaskFilter.Blur.NORMAL)); c.drawOval(in, p); p.setMaskFilter(null);
            p.setStrokeWidth(2f * d); p.setColor(0xFF9FD8FF); c.drawOval(in, p);
            p.setStrokeWidth(.9f * d); p.setColor(0xFFFFFFFF); c.drawOval(in, p);
            // inner plate
            p.setStyle(Paint.Style.FILL); p.setShader(new RadialGradient(cx, topY, rx * .7f, 0xFF8D93C6, 0xFF6A6FA2, Shader.TileMode.CLAMP));
            c.drawOval(new RectF(cx - rx * .7f, topY - ry * .66f, cx + rx * .7f, topY + ry * .66f), p); p.setShader(null);
            // sparkles
            p.setColor(0xFFFFFFFF); float[][] sp = {{-.9f, -.1f}, {.85f, -.3f}, {.5f, .75f}, {-.55f, .8f}, {.15f, -.95f}};
            for (float[] s : sp) c.drawCircle(cx + s[0] * rx, topY + s[1] * ry, 1.3f * d, p);
        }
    }

    /** A low stone wall corner, part of the castle courtyard: front face and a receding side face, lit from the upper right. */
    static final class WallCorner extends View {
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        WallCorner(Context c) { super(c); setTag("wall_corner"); }
        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), d = getResources().getDisplayMetrics().density;
            float cornerX = w * .72f, capH = h * .16f, wallTop = h * .10f, wallBot = h * .90f;
            // front face (runs left from the corner)
            Path front = new Path(); front.moveTo(0, wallTop + capH); front.lineTo(cornerX, wallTop + capH); front.lineTo(cornerX, wallBot); front.lineTo(0, wallBot - h * .04f); front.close();
            p.setStyle(Paint.Style.FILL); p.setShader(new LinearGradient(0, wallTop, 0, wallBot, 0xFFC9B79F, 0xFF9C8C7F, Shader.TileMode.CLAMP)); c.drawPath(front, p); p.setShader(null);
            // side face (receding to the right, in shade)
            Path sideP = new Path(); sideP.moveTo(cornerX, wallTop + capH); sideP.lineTo(w, wallTop + capH * .2f); sideP.lineTo(w, wallBot - h * .1f); sideP.lineTo(cornerX, wallBot); sideP.close();
            p.setShader(new LinearGradient(cornerX, 0, w, 0, 0xFF8E7F78, 0xFF6F6670, Shader.TileMode.CLAMP)); c.drawPath(sideP, p); p.setShader(null);
            p.setStyle(Paint.Style.FILL); p.setShader(new LinearGradient(0, wallBot - h * .12f, 0, h, 0x00000000, 0x66201830, Shader.TileMode.CLAMP)); c.drawRect(0, wallBot - h * .12f, w, h, p); p.setShader(null);
            // coping stones on top
            Path cap = new Path(); cap.moveTo(0, wallTop + capH); cap.lineTo(cornerX, wallTop + capH); cap.lineTo(w, wallTop + capH * .2f); cap.lineTo(w - w * .08f, wallTop - capH * .5f); cap.lineTo(cornerX - w * .04f, wallTop); cap.lineTo(0, wallTop); cap.close();
            p.setShader(new LinearGradient(0, wallTop - capH, 0, wallTop + capH, 0xFFE9DCC6, 0xFFC7B59B, Shader.TileMode.CLAMP)); c.drawPath(cap, p); p.setShader(null);
            // mortar lines
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1f * d); p.setColor(0x558A7767);
            float y0 = wallTop + capH;
            for (int r = 1; r < 5; r++) { float y = y0 + (wallBot - y0) * r / 5f; c.drawLine(0, y - (r == 4 ? h * .03f : 0), cornerX, y, p); c.drawLine(cornerX, y, w, y - (wallBot - y0) * .1f * (1 - r / 5f) - capH * .0f, p); }
            for (int r = 0; r < 5; r++) { float off = (r % 2 == 0) ? 0 : w * .09f; for (float x = w * .12f + off; x < cornerX; x += w * .18f) c.drawLine(x, y0 + (wallBot - y0) * r / 5f, x, y0 + (wallBot - y0) * (r + 1) / 5f, p); }
            p.setColor(0x66FFFFFF); p.setStrokeWidth(1.4f * d); c.drawLine(cornerX, wallTop + capH, cornerX, wallBot, p);
            p.setColor(0x33000000); p.setStrokeWidth(1f * d); c.drawLine(0, wallTop + capH, cornerX, wallTop + capH, p);
        }
    }

    /** Lays children out in a 1280x720 reference space scaled by screen height and centered horizontally. */
    /** Full-screen scene: the 16:9 picture fitted to the height in the middle, with mirrored copies of itself filling any extra width on both sides (continuous at the seam). */
    static final class WideBg extends View {
        private final android.graphics.Bitmap bm; private final android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG);
        WideBg(Context c, android.graphics.Bitmap b) { super(c); bm = b; }
        @Override protected void onDraw(android.graphics.Canvas c) {
            if (bm == null) return;
            float h = getHeight(), w = getWidth(), s = h / bm.getHeight(), pw = bm.getWidth() * s, x0 = (w - pw) / 2f;
            c.drawBitmap(bm, new android.graphics.Matrix() {{ setScale(s, s); postTranslate(x0, 0); }}, p);
            // left: bands cut from the picture's own left edge (kept narrow so the hero pedestal is never repeated); right: the right edge
            float bwL = bm.getWidth() * 100f / 1280f, bwR = bm.getWidth() * 150f / 1280f;
            side(c, s, h, x0, bwL, true); side(c, s, h, x0 + pw, bwR, false);
        }
        private void side(android.graphics.Canvas c, float s, float h, float edge, float bw, boolean left) {
            float dw = bw * s;
            android.graphics.Rect src = left ? new android.graphics.Rect(0, 0, Math.round(bw), bm.getHeight()) : new android.graphics.Rect(Math.round(bm.getWidth() - bw), 0, bm.getWidth(), bm.getHeight());
            float limit = left ? 0 : getWidth();
            for (int k = 1; left ? edge - (k - 1) * dw > limit : edge + (k - 1) * dw < limit; k++) {
                float dx0 = left ? edge - k * dw : edge + (k - 1) * dw;
                android.graphics.RectF dst = new android.graphics.RectF(dx0, 0, dx0 + dw, h);
                c.save();
                if (k % 2 == 1) c.scale(-1, 1, dst.centerX(), 0);
                c.drawBitmap(bm, src, dst, p);
                c.restore();
            }
        }
    }

    static final class RefLayout extends android.view.ViewGroup {
        private final java.util.ArrayList<View> kids = new java.util.ArrayList<>(); private final java.util.ArrayList<float[]> rects = new java.util.ArrayList<>();
        RefLayout(Context c) { super(c); setClipChildren(false); }
        void addRef(View v, float x, float y, float w, float h) { kids.add(v); rects.add(new float[]{x, y, w, h}); addView(v); }
        private float scale() { return getHeight() > 0 ? getHeight() / 720f : getResources().getDisplayMetrics().heightPixels / 720f; }
        @Override protected void onMeasure(int ws, int hs) {
            int w = MeasureSpec.getSize(ws), h = MeasureSpec.getSize(hs); setMeasuredDimension(w, h);
            float s = h / 720f;
            for (int i = 0; i < kids.size(); i++) { float[] r = rects.get(i); kids.get(i).measure(MeasureSpec.makeMeasureSpec(Math.round(r[2] * s), MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(Math.round(r[3] * s), MeasureSpec.EXACTLY)); }
        }
        @Override protected void onLayout(boolean ch, int l, int t, int r, int b) {
            float s = (b - t) / 720f, x0 = ((r - l) - 1280f * s) / 2f;
            for (int i = 0; i < kids.size(); i++) { float[] q = rects.get(i); int x = Math.round(x0 + q[0] * s), y = Math.round(q[1] * s); kids.get(i).layout(x, y, x + Math.round(q[2] * s), y + Math.round(q[3] * s)); }
        }
    }
}
