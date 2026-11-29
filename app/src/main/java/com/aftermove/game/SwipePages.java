package com.aftermove.game;

import android.content.Context;
import android.graphics.Rect;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;

/**
 * Page container for the home tabs. A clear sideways finger swipe asks for the next page (finger moving left: next page, moving right: previous),
 * but only when the touch did not start on the hero (which turns with the finger) or on a sideways list (which scrolls). Test hook: {@link #swipeForTest}.
 */
final class SwipePages extends FrameLayout {
    interface Listener { void onSwipe(int step); }   // +1 next page, -1 previous page
    private final Listener listener; private final int slop, trigger;
    private float downX, downY; private boolean tracking, taken;

    SwipePages(Context c, Listener l) {
        super(c); listener = l;
        slop = ViewConfiguration.get(c).getScaledTouchSlop();
        trigger = (int) (72 * c.getResources().getDisplayMetrics().density);
    }

    /** True when the touch point is over a view that owns horizontal drags. */
    static boolean ownsHorizontal(View root, float x, float y) {
        if (!(root instanceof ViewGroup)) return root instanceof BoyView || root instanceof HorizontalScrollView;
        if (root instanceof HorizontalScrollView) return true;
        ViewGroup g = (ViewGroup) root; Rect r = new Rect();
        for (int i = g.getChildCount() - 1; i >= 0; i--) {
            View ch = g.getChildAt(i);
            if (ch.getVisibility() != View.VISIBLE) continue;
            ch.getHitRect(r);
            if (!r.contains((int) x, (int) y)) continue;
            float cx = x - ch.getLeft() + ch.getScrollX(), cy = y - ch.getTop() + ch.getScrollY();
            if (ch instanceof BoyView || ch instanceof HorizontalScrollView) return true;
            if (ch instanceof ViewGroup && ownsHorizontal(ch, cx, cy)) return true;
        }
        return false;
    }

    @Override public boolean onInterceptTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = e.getX(); downY = e.getY(); taken = false;
                tracking = !ownsHorizontal(this, downX, downY);
                return false;
            case MotionEvent.ACTION_MOVE:
                if (!tracking) return false;
                float dx = e.getX() - downX, dy = e.getY() - downY;
                if (Math.abs(dx) > slop * 2 && Math.abs(dx) > 2 * Math.abs(dy)) { taken = true; return true; }
                return false;
            default: return false;
        }
    }

    /** Reached when no child took the touch (empty area) or after we intercepted it. */
    @Override public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = e.getX(); downY = e.getY(); taken = false;
                tracking = !ownsHorizontal(this, downX, downY);
                return tracking;
            case MotionEvent.ACTION_MOVE: {
                if (!tracking) return false;
                float dx = e.getX() - downX, dy = e.getY() - downY;
                if (Math.abs(dx) > slop * 2 && Math.abs(dx) > 2 * Math.abs(dy)) taken = true;
                return true;
            }
            case MotionEvent.ACTION_UP: {
                boolean t = taken; taken = false;
                float dx = e.getX() - downX;
                if (t && Math.abs(dx) >= trigger) listener.onSwipe((dx > 0 ? -1 : 1) * (getResources().getConfiguration().getLayoutDirection() == View.LAYOUT_DIRECTION_RTL ? -1 : 1));   // right-to-left: the tabs run the other way, so does the swipe
                return tracking;
            }
            default: taken = false; return tracking;
        }
    }

    void swipeForTest(float fromX, float fromY, float toX, float toY) {
        long t = android.os.SystemClock.uptimeMillis();
        dispatchTouchEvent(MotionEvent.obtain(t, t, MotionEvent.ACTION_DOWN, fromX, fromY, 0));
        for (int i = 1; i <= 6; i++) {
            float f = i / 6f;
            dispatchTouchEvent(MotionEvent.obtain(t, t + i * 16, MotionEvent.ACTION_MOVE, fromX + (toX - fromX) * f, fromY + (toY - fromY) * f, 0));
        }
        dispatchTouchEvent(MotionEvent.obtain(t, t + 120, MotionEvent.ACTION_UP, toX, toY, 0));
    }
}
