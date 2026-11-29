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
    static final float TB = 1.2f;
    /** Shared scene transform: cover scale, centered, but never crops more than 60 reference px off the left so the hero stays on screen. Returns {scale, offsetX, offsetY}. */
    static float[] sceneXform(float W, float H) {
        float kc = Math.max(W / 1280f, H / 720f);
        float ox = Math.max((W - 1280f * kc) / 2f, -60f * kc); if (ox > 0) ox = (W - 1280f * kc) / 2f;
        return new float[]{kc, ox, (H - 720f * kc) / 2f};
    }

    /** Full-screen scene: the picture scaled to cover the whole screen with the shared transform. Light depth on top of the unchanged picture: a very slow drift, soft clouds, a few leaves and a calm moving light. Off when the phone has animations removed. */
    static final class WideBg extends View {
        /** Test hook: when >= 0 the scene is drawn at this time in milliseconds and the loop is not started. */
        static long testTime = -1;
        private final android.graphics.Bitmap bm; private final android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG);
        private final android.graphics.Paint fx = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final boolean still, robo; private boolean running; private final long t0 = android.os.SystemClock.uptimeMillis();
        private final float[][] cloud = {{40, 70, 150, 8}, {420, 40, 190, 6}, {760, 110, 130, 10}, {1090, 60, 170, 7}};   // x, y, size (reference units), speed (units per second)
        private final float[][] leaf = new float[9][];
        private final android.graphics.RadialGradient puff = new android.graphics.RadialGradient(0, 0, 1f, new int[]{0x55FFFFFF, 0x22FFFFFF, 0x00FFFFFF}, new float[]{0f, .55f, 1f}, android.graphics.Shader.TileMode.CLAMP);
        private final Runnable tick = new Runnable() { @Override public void run() { if (!running) return; invalidate(); postDelayed(this, 33); } };
        WideBg(Context c, android.graphics.Bitmap b) {
            super(c); bm = b; still = Motion.reduced(c); robo = "robolectric".equals(android.os.Build.FINGERPRINT);
            java.util.Random r = new java.util.Random(7);
            for (int i = 0; i < leaf.length; i++) leaf[i] = new float[]{r.nextFloat() * 1280f, r.nextFloat() * 520f, 16f + r.nextFloat() * 14f, 0.8f + r.nextFloat() * 2.2f, r.nextFloat() * 6.28f, r.nextFloat() < .5f ? 1f : 0f};
        }
        private boolean live() { return !still && testTime < 0 && !robo; }
        @Override protected void onWindowVisibilityChanged(int v) { super.onWindowVisibilityChanged(v); start(v == View.VISIBLE); }
        @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); start(getWindowVisibility() == View.VISIBLE); }
        @Override protected void onDetachedFromWindow() { super.onDetachedFromWindow(); start(false); }
        private void start(boolean on) { if (on && live()) { if (!running) { running = true; post(tick); } } else running = false; }
        @Override protected void onDraw(android.graphics.Canvas c) {
            if (bm == null) return;
            float[] t = sceneXform(getWidth(), getHeight()); float kc = t[0]; float s = kc * 1280f / bm.getWidth();
            boolean anim = !still && (testTime >= 0 || !robo);
            float sec = anim ? (testTime >= 0 ? testTime : android.os.SystemClock.uptimeMillis() - t0) / 1000f : 0f;
            android.graphics.Matrix m = new android.graphics.Matrix(); m.setScale(s, s); m.postTranslate(t[1], t[2]);
            if (anim) {   // slow drift: 3 percent zoom about the centre plus a few pixels of sway
                m.postScale(1.03f, 1.03f, getWidth() / 2f, getHeight() / 2f);
                m.postTranslate((float) Math.sin(sec * 6.2832 / 40) * 9 * kc, (float) Math.sin(sec * 6.2832 / 55) * 3 * kc);
            }
            c.drawBitmap(bm, m, p);
            if (!anim) return;
            float left = -t[1] / kc, right = (getWidth() - t[1]) / kc, span = right - left + 400f;
            // clouds: soft white puffs drifting across the sky only
            for (float[] cl : cloud) {
                float x = left - 200f + ((cl[0] + sec * cl[3]) % span), y = cl[1] + (float) Math.sin(sec * .2 + cl[0]) * 4;
                for (int k = 0; k < 3; k++) {
                    float r = cl[2] * (k == 1 ? .8f : .55f), cx = x + (k - 1) * cl[2] * .55f, cy = y + (k == 1 ? -cl[2] * .1f : 0f);
                    c.save(); c.translate(t[1] + cx * kc, t[2] + cy * kc); c.scale(r * kc, r * kc * .55f); fx.setShader(puff); c.drawCircle(0, 0, 1f, fx); c.restore();
                }
            }
            fx.setShader(null);
            // leaves: a few small leaves slowly falling and turning
            for (float[] lf : leaf) {
                float fall = (lf[1] + sec * lf[2]) % 600f, x = left + ((lf[0] + sec * -lf[3] * 4 + (float) Math.sin(sec * .7 + lf[4]) * 16) % (right - left + 40f) + (right - left + 40f)) % (right - left + 40f);
                c.save(); c.translate(t[1] + x * kc, t[2] + (fall - 20f) * kc); c.rotate((float) Math.toDegrees(sec * .9 + lf[4]));
                fx.setColor(lf[5] > .5f ? 0xCC7DBE3C : 0xCCE8C24A); c.drawOval(new android.graphics.RectF(-5 * kc, -2.4f * kc, 5 * kc, 2.4f * kc), fx); c.restore();
            }
            // calm light: a warm soft band moving slowly across the scene
            float ph = (sec % 24f) / 24f, bx = -getWidth() * .3f + ph * getWidth() * 1.6f; float a = (float) (.5 - .5 * Math.cos(ph * 6.2832));
            fx.setShader(new android.graphics.LinearGradient(bx, 0, bx + getWidth() * .35f, getHeight() * .5f, new int[]{0x00FFE9B0, (int) (a * 34) << 24 | 0xFFE9B0, 0x00FFE9B0}, new float[]{0f, .5f, 1f}, android.graphics.Shader.TileMode.CLAMP));
            c.drawRect(0, 0, getWidth(), getHeight(), fx); fx.setShader(null);
        }
    }

    static final class RefLayout extends android.view.ViewGroup {
        /** Placement: CENTER = centered 16:9 area, LEFT / RIGHT = pinned to a safe edge, SCENE = bound to the scene picture. */
        static final int CENTER = 0, LEFT = 1, RIGHT = 2, SCENE = 3;
        /** Fit: NONE keeps its size; CHROME shrinks with the width budget (profile, coins, mail, nav); CARDS shrinks the right-hand block (game cards, Shop panel) so it clears the hero. */
        static final int NONE = 0, CHROME = 1, CARDS = 2;
        private final java.util.ArrayList<View> kids = new java.util.ArrayList<>(); private final java.util.ArrayList<float[]> rects = new java.util.ArrayList<>();
        private final java.util.ArrayList<int[]> modes = new java.util.ArrayList<>(); private final java.util.ArrayList<Float> baseText = new java.util.ArrayList<>();
        private int insL, insT, insR, insB;
        /** Off: the painted nav highlight and scene are not mirrored yet, so mirroring only the tab order breaks the Home highlight. */
        private boolean mirrorOn;
        /** Opt in: in right-to-left languages every item added after this call is placed mirrored (pictures are flipped by the caller). */
        void mirrorInRtl() { mirrorOn = true; }
        boolean mirrored() { return mirrorOn && mirror; }
        private final boolean mirror;
        RefLayout(Context c) { super(c); setClipChildren(false); mirror = c.getResources().getConfiguration().getLayoutDirection() == View.LAYOUT_DIRECTION_RTL; }
        void addRef(View v, float x, float y, float w, float h) { addRef(v, x, y, w, h, CENTER, 1f, NONE); }
        void addRef(View v, float x, float y, float w, float h, int mode) { addRef(v, x, y, w, h, mode, 1f, NONE); }
        /** k = design scale of this item about its anchor (left edge, right edge, bottom centre); fit = how it reacts to narrow screens. */
        void addRef(View v, float x, float y, float w, float h, int mode, float k, int fit) {
            if (mirrorOn && mirror && mode != SCENE && fit != CARDS) { x = 1280f - x - w; if (mode == LEFT) mode = RIGHT; else if (mode == RIGHT) mode = LEFT; }   // right-to-left languages, layers that opt in: the whole chrome mirrors (left side to right side, nav order reversed); scene art and the game cards stay
            kids.add(v); rects.add(new float[]{x, y, w, h, k}); modes.add(new int[]{mode, fit});
            baseText.add(v instanceof android.widget.TextView ? ((android.widget.TextView) v).getTextSize() : 0f); addView(v);
        }
        void setInsets(int l, int t, int r, int b) { if (l != insL || t != insT || r != insR || b != insB) { insL = l; insT = t; insR = r; insB = b; requestLayout(); } }
        private float unit(int H) { return Math.max(1, H - insT - insB) / 720f; }
        private float fit(int fit, int W, int H) {
            float avail = (W - insL - insR) / unit(H);
            if (fit == CHROME) return Math.max(0.7f, Math.min(1f, avail / 1120f));
            if (fit == CARDS) {
                float[] t = sceneXform(W, H); float heroRight = (t[1] + 445f * t[0]) / unit(H);   // right edge of the hero / wordmark / name pill zone, in ref units
                float room = (W - insR) / unit(H) - heroRight;
                return Math.max(0.5f, Math.min(1f, room / 870f));
            }
            return 1f;
        }
        /** Final rect in pixels: {x, y, w, h, factor}. */
        private float[] place(int i, int W, int H) {
            float[] q = rects.get(i); int m = modes.get(i)[0], f = modes.get(i)[1]; float s = unit(H), u = q[4] * fit(f, W, H), x, y, w, h;
            if (m == SCENE) { float[] t = sceneXform(W, H); x = t[1] + q[0] * t[0]; y = t[2] + q[1] * t[0]; w = q[2] * t[0]; h = q[3] * t[0]; return new float[]{x, y, w, h, 1f}; }
            float cx = ((W - insL - insR) - 1280f * s) / 2f + insL;
            if (f == CARDS) {            // scale about the right edge and the vertical middle of the block
                float xr = 1280f - (1280f - q[0]) * u, yy = 380f + (q[1] - 380f) * u;
                x = W - insR - (1280f - xr) * s; y = insT + yy * s; w = q[2] * u * s; h = q[3] * u * s; return new float[]{x, y, w, h, u};
            }
            w = q[2] * u * s; h = q[3] * u * s;
            if (m == LEFT) { x = insL + q[0] * u * s; y = insT + q[1] * u * s; }
            else if (m == RIGHT) { x = W - insR - (1280f - q[0]) * u * s; y = insT + q[1] * u * s; }
            else { x = cx + (640f + (q[0] - 640f) * u) * s; y = insT + (720f - (720f - q[1]) * u) * s; }
            return new float[]{x, y, w, h, u};
        }
        private void fitKid(int i, float[] q, int W, int H) {
            View v = kids.get(i);
            if (baseText.get(i) > 0 && modes.get(i)[1] != NONE && v instanceof android.widget.TextView && !(v.getTag() instanceof String && ((String) v.getTag()).startsWith("nav_"))) {
                float want = baseText.get(i) * fit(modes.get(i)[1], W, H);
                android.widget.TextView tv = (android.widget.TextView) v; CharSequence cs = tv.getText();
                android.graphics.Paint pp = new android.graphics.Paint(tv.getPaint()); pp.setTextSize(want);
                float avail = q[2] - tv.getPaddingLeft() - tv.getPaddingRight();
                if (cs != null && cs.length() > 0 && avail > 0) { float need = pp.measureText(cs.toString()); if (need > avail) want = Math.max(want * .4f, want * avail / need * .97f); }
                pp.setTextSize(want); android.graphics.Paint.FontMetrics fm = pp.getFontMetrics(); float hh = fm.bottom - fm.top;
                if (hh > q[3] && q[3] > 0) want = Math.max(want * .4f, want * q[3] / hh * .97f);
                if (Math.abs(tv.getTextSize() - want) > 0.5f) tv.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, want);
            }
        }
        @Override protected void onMeasure(int ws, int hs) {
            int W = MeasureSpec.getSize(ws), H = MeasureSpec.getSize(hs); setMeasuredDimension(W, H);
            for (int i = 0; i < kids.size(); i++) {
                float[] r = place(i, W, H); fitKid(i, r, W, H);
                kids.get(i).measure(MeasureSpec.makeMeasureSpec(Math.round(r[2]), MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(Math.round(r[3]), MeasureSpec.EXACTLY));
            }
        }
        @Override protected void onLayout(boolean ch, int l, int t, int r, int b) {
            int W = r - l, H = b - t;
            for (int i = 0; i < kids.size(); i++) {
                float[] q = place(i, W, H); View v = kids.get(i);
                fitKid(i, q, W, H);
                v.layout(Math.round(q[0]), Math.round(q[1]), Math.round(q[0]) + Math.round(q[2]), Math.round(q[1]) + Math.round(q[3]));
            }
        }
    }
}
