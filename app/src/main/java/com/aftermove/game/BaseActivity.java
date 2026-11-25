package com.aftermove.game;

import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.os.Build;
import android.view.DisplayCutout;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.FrameLayout;

/**
 * Applies the language chosen in Settings and rebuilds the screen when it changes.
 * Also draws the app edge to edge: the status bar and navigation bar are transparent, the screen's own
 * background continues behind them, and a soft translucent scrim keeps the system icons readable.
 * This is a translucent scrim, not a real blur of the content behind the bars.
 */
public class BaseActivity extends Activity {
    private String lang;
    /** Current system bar insets in px: left, top, right, bottom (cutouts included). */
    public final int[] bars = new int[4];
    private View content;
    private int[] basePad;
    private BarScrim top, bottom;

    @Override protected void attachBaseContext(Context base) { lang = Lang.get(base); super.attachBaseContext(Lang.wrap(base)); }
    @Override protected void onResume() { super.onResume(); if (!lang.equals(Lang.get(this))) recreate(); }

    /** Screens that lay out under the bars themselves (the board) return false and read {@link #bars}. */
    protected boolean padForSystemBars() { return true; }
    private View bannerCol;
    /** The ad banner sits at the bottom of the screen, so the navigation bar inset goes on the column that holds it. */
    void bannerColumn(View col) { bannerCol = col; }
    View contentForTest() { return content; }
    /** Called after insets change. */
    protected void onBarsChanged() { }

    @Override public void setContentView(int id) { setContentView(getLayoutInflater().inflate(id, null)); }
    @Override public void setContentView(View v, ViewGroup.LayoutParams p) { setContentView(v); }
    @Override public void setContentView(View v) {
        content = v;
        basePad = new int[]{v.getPaddingLeft(), v.getPaddingTop(), v.getPaddingRight(), v.getPaddingBottom()};
        FrameLayout shell = new FrameLayout(this);
        shell.addView(v, new FrameLayout.LayoutParams(-1, -1));
        top = new BarScrim(this, true);
        bottom = new BarScrim(this, false);
        shell.addView(top, new FrameLayout.LayoutParams(-1, 0));
        shell.addView(bottom, new FrameLayout.LayoutParams(-1, 0, android.view.Gravity.BOTTOM));
        shell.setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        shell.setOnApplyWindowInsetsListener((view, in) -> { applyBars(in); return in; });
        super.setContentView(shell);
        shell.requestApplyInsets();
    }

    @SuppressWarnings("deprecation")
    private void applyBars(WindowInsets in) {
        int l = in.getSystemWindowInsetLeft(), t = in.getSystemWindowInsetTop();
        int r = in.getSystemWindowInsetRight(), b = in.getSystemWindowInsetBottom();
        if (Build.VERSION.SDK_INT >= 28) {
            DisplayCutout c = in.getDisplayCutout();
            if (c != null) { l = Math.max(l, c.getSafeInsetLeft()); t = Math.max(t, c.getSafeInsetTop());
                r = Math.max(r, c.getSafeInsetRight()); b = Math.max(b, c.getSafeInsetBottom()); }
        }
        bars[0] = l; bars[1] = t; bars[2] = r; bars[3] = b;
        if (content != null && padForSystemBars())
            content.setPadding(basePad[0] + l, basePad[1] + t, basePad[2] + r, basePad[3] + (bannerCol != null ? 0 : b));
        if (bannerCol != null) bannerCol.setPadding(0, 0, 0, b);
        if (top != null) { top.getLayoutParams().height = t; top.requestLayout(); }
        if (bottom != null) { bottom.getLayoutParams().height = b; bottom.requestLayout(); }
        onBarsChanged();
    }

    /** Frosted-look strip: dark translucent gradient over the app picture behind a system bar. */
    static final class BarScrim extends View {
        private final boolean atTop;
        private final Paint p = new Paint();
        BarScrim(Context c, boolean atTop) { super(c); this.atTop = atTop; setClickable(false); }
        @Override protected void onDraw(Canvas cv) {
            int h = getHeight(); if (h <= 0) return;
            p.setShader(new LinearGradient(0, atTop ? 0 : h, 0, atTop ? h : 0,
                    0x59000000, 0x00000000, Shader.TileMode.CLAMP));
            cv.drawRect(0, 0, getWidth(), h, p);
        }
    }
}
