package com.emb.test;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.View;

/** Virtual joystick. Reports a steering vector in [-1, 1] (x: right, y: up). Releasing the stick returns to (0, 0). */
public class JoystickView extends View {
    public interface Listener { void onMove(float x, float y); }

    private final Paint basePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint knobPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float knobX, knobY;           // offset from the centre, in pixels
    private int pointerId = -1;
    private Listener listener;

    public JoystickView(Context c) {
        super(c);
        basePaint.setColor(0x55FFFFFF);
        ringPaint.setColor(0xCCFFD700); ringPaint.setStyle(Paint.Style.STROKE); ringPaint.setStrokeWidth(6);
        knobPaint.setColor(0xDD7B2FD0);
    }

    public void setListener(Listener l) { listener = l; }

    private float radius() { return Math.min(getWidth(), getHeight()) / 2f; }

    @Override protected void onDraw(Canvas c) {
        float cx = getWidth() / 2f, cy = getHeight() / 2f, r = radius();
        c.drawCircle(cx, cy, r - 4, basePaint);
        c.drawCircle(cx, cy, r - 4, ringPaint);
        c.drawCircle(cx + knobX, cy + knobY, r * 0.38f, knobPaint);
        c.drawCircle(cx + knobX, cy + knobY, r * 0.38f, ringPaint);
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                pointerId = e.getPointerId(0);
                update(e.getX(), e.getY());
                return true;
            case MotionEvent.ACTION_MOVE: {
                int i = e.findPointerIndex(pointerId);
                if (i >= 0) update(e.getX(i), e.getY(i));
                return true;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                pointerId = -1; knobX = 0; knobY = 0; invalidate();
                if (listener != null) listener.onMove(0f, 0f);
                return true;
            default:
                return true;
        }
    }

    private void update(float x, float y) {
        float cx = getWidth() / 2f, cy = getHeight() / 2f, r = radius() * 0.62f;
        float dx = x - cx, dy = y - cy;
        float len = (float) Math.hypot(dx, dy);
        if (len > r) { dx = dx / len * r; dy = dy / len * r; }
        knobX = dx; knobY = dy; invalidate();
        if (listener != null) listener.onMove(dx / r, -dy / r);
    }
}
