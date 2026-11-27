package com.aftermove.game;

import android.content.Context;
import android.graphics.*;
import android.view.MotionEvent;
import android.view.View;

/** Polished gold game button: glow, thick bottom rim, bevel, gloss, outlined label and a slow shine sweep. Drawn in code, scales with the screen. */
final class CollectButton extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG), tp = new Paint(Paint.ANTI_ALIAS_FLAG);
    private String text = ""; private boolean down;
    private final float d;
    CollectButton(Context c, String label, String tag) {
        super(c); d = c.getResources().getDisplayMetrics().density; text = label; setTag(tag); setClickable(true); setContentDescription(label);
        tp.setTypeface(Wz.heavy()); tp.setTextAlign(Paint.Align.CENTER);
        setLayerType(LAYER_TYPE_SOFTWARE, null);   // drawn by the CPU renderer: no GPU shader path can take the app down when the button appears
    }
    void setLabel(String t) { text = t; setContentDescription(t); invalidate(); }
    @Override protected void onMeasure(int w, int h) { setMeasuredDimension(resolveSize((int) (230 * d), w), resolveSize((int) (66 * d), h)); }
    @Override public boolean onTouchEvent(MotionEvent e) {
        switch (e.getAction()) {
            case MotionEvent.ACTION_DOWN: down = true; invalidate(); return true;
            case MotionEvent.ACTION_UP: if (down) { down = false; invalidate(); performClick(); } return true;
            case MotionEvent.ACTION_CANCEL: down = false; invalidate(); return true;
        }
        return true;
    }
    @Override protected void onDraw(Canvas cv) {
        try { draw1(cv); } catch (RuntimeException e) {
            CrashLog.note(getContext(), e);
            p.setShader(null); p.setStyle(Paint.Style.FILL); p.setColor(0xFF6B3FD4); cv.drawRoundRect(new RectF(0, 0, getWidth(), getHeight()), getHeight() / 2f, getHeight() / 2f, p);
            tp.setStyle(Paint.Style.FILL); tp.setColor(0xFFFFE27A); tp.setTextSize(getHeight() * 0.4f); cv.drawText(text, getWidth() / 2f, getHeight() * 0.62f, tp);
        }
    }
    private void draw1(Canvas cv) {
        int w = getWidth(), h = getHeight(); float t = (System.nanoTime() / 1e9f);
        float pad = 6 * d, rim = 6 * d, rad = (h - 2 * pad - rim) / 2f;
        RectF face = new RectF(pad, pad + (down ? rim * 0.6f : 0), w - pad, h - pad - rim + (down ? rim * 0.6f : 0));
        float pulse = 0.5f + 0.5f * (float) Math.sin(t * 2.6f);
        // outer glow
        p.setShader(new RadialGradient(w / 2f, h / 2f, w * 0.55f, Color.argb((int) (60 + 40 * pulse), 160, 110, 255), 0x00A06EFF, Shader.TileMode.CLAMP)); cv.drawRoundRect(new RectF(0, 0, w, h), h / 2f, h / 2f, p); p.setShader(null);
        // bottom rim (3D depth)
        RectF base = new RectF(face); base.offset(0, down ? rim * 0.4f : rim);
        p.setShader(new LinearGradient(0, base.top, 0, base.bottom, 0xFF3A1B8C, 0xFF21094F, Shader.TileMode.CLAMP)); cv.drawRoundRect(base, rad, rad, p); p.setShader(null);
        // face
        p.setShader(new LinearGradient(0, face.top, 0, face.bottom, new int[]{0xFF9B6BFF, 0xFF6B3FD4, 0xFF4A24A8}, new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP)); cv.drawRoundRect(face, rad, rad, p); p.setShader(null);
        // outer bright edge and inner bevel line
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3 * d); p.setShader(new LinearGradient(0, face.top, 0, face.bottom, 0xFFFFF0A0, 0xFFE2A200, Shader.TileMode.CLAMP)); cv.drawRoundRect(face, rad, rad, p); p.setShader(null);
        RectF in = new RectF(face); in.inset(4 * d, 4 * d); p.setStrokeWidth(1.2f * d); p.setColor(0x55FFE27A); cv.drawRoundRect(in, rad - 3 * d, rad - 3 * d, p); p.setStyle(Paint.Style.FILL);
        // gloss on the top half
        cv.save(); Path clip = new Path(); clip.addRoundRect(face, rad, rad, Path.Direction.CW); cv.clipPath(clip);
        RectF gl = new RectF(face.left + 6 * d, face.top + 3 * d, face.right - 6 * d, face.top + face.height() * 0.5f);
        p.setShader(new LinearGradient(0, gl.top, 0, gl.bottom, 0xA6FFFFFF, 0x1AFFFFFF, Shader.TileMode.CLAMP)); cv.drawRoundRect(gl, rad - 2 * d, rad - 2 * d, p); p.setShader(null);
        // shine sweep every 2.6 s
        float ph = (t % 2.6f) / 0.9f; if (ph < 1f) { float x = face.left - face.height() + ph * (face.width() + 2 * face.height()); cv.save(); cv.rotate(20, x, face.centerY()); p.setColor(0x44FFFFFF); cv.drawRect(x, face.top - h, x + face.height() * 0.35f, face.bottom + h, p); cv.restore(); }
        cv.restore();
        // label: dark outline, white fill, soft drop shadow
        float ts = face.height() * 0.46f; tp.setTextSize(ts); float ty = face.centerY() + ts * 0.34f; float tx = w / 2f;
        tp.setStyle(Paint.Style.STROKE); tp.setStrokeJoin(Paint.Join.ROUND); tp.setStrokeWidth(ts * 0.09f); tp.setColor(0xFF1E0A52); tp.setShadowLayer(2 * d, 0, 2 * d, 0x66000000); cv.drawText(text, tx, ty + 1.5f * d, tp);
        tp.clearShadowLayer(); tp.setStyle(Paint.Style.FILL); tp.setColor(0xFFFFE27A); cv.drawText(text, tx, ty, tp);
        if (isShown() && getAlpha() > 0.05f) postInvalidateOnAnimation();
    }
}
