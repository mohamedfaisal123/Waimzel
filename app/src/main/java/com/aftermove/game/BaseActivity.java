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
    /** Draw into the camera cutout in landscape (the notch side), whatever the theme says; buttons stay clear through {@link #bars}. */
    @Override protected void onCreate(android.os.Bundle b) {
        super.onCreate(b);
        if (Build.VERSION.SDK_INT >= 28) {
            android.view.WindowManager.LayoutParams lp = getWindow().getAttributes();
            lp.layoutInDisplayCutoutMode = Build.VERSION.SDK_INT >= 30 ? android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS : android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            getWindow().setAttributes(lp);
        }
    }
    @Override protected void onResume() { super.onResume(); if (!lang.equals(Lang.get(this))) recreate(); }

    /** Screens that lay out under the bars themselves (the board) return false and read {@link #bars}. */
    protected boolean padForSystemBars() { return true; }
    private View bannerCol;
    /** The ad banner sits at the bottom of the screen, so the navigation bar inset goes on the column that holds it. */
    void bannerColumn(View col) { bannerCol = col; col.setBackgroundColor(0xFF14122A); }
    View contentForTest() { return content; }
    /** Called after insets change. */
    protected void onBarsChanged() { }

    @Override public void setContentView(int id) { setContentView(getLayoutInflater().inflate(id, null)); }
    @Override public void setContentView(View v, ViewGroup.LayoutParams p) { setContentView(v); }
    @Override public void setContentView(View v) {
        content = v;
        basePad = new int[]{v.getPaddingLeft(), v.getPaddingTop(), v.getPaddingRight(), v.getPaddingBottom()};
        FrameLayout shell = new FrameLayout(this);
        // The scene (background colour and full-screen background picture) fills the whole screen, under the bars.
        // Only the controls on top are padded clear of the bars.
        FrameLayout scene = new FrameLayout(this);
        if (v.getBackground() != null) { scene.setBackground(v.getBackground()); v.setBackground(null); }
        if (v instanceof FrameLayout && ((ViewGroup) v).getChildCount() > 0 && ((ViewGroup) v).getChildAt(0) instanceof android.widget.ImageView) {
            View bg = ((ViewGroup) v).getChildAt(0);
            ViewGroup.LayoutParams blp = bg.getLayoutParams();
            if (blp != null && blp.width == -1 && blp.height == -1) { ((ViewGroup) v).removeViewAt(0); scene.addView(bg, new FrameLayout.LayoutParams(-1, -1)); }
        }
        scene.addView(v, new FrameLayout.LayoutParams(-1, -1));
        shell.addView(scene, new FrameLayout.LayoutParams(-1, -1));
        top = new BarScrim(this, true);
        bottom = new BarScrim(this, false);
        top.setSource(scene); bottom.setSource(scene);
        shell.addView(top, new FrameLayout.LayoutParams(-1, 0));
        shell.addView(bottom, new FrameLayout.LayoutParams(-1, 0, android.view.Gravity.BOTTOM));
        shell.setSystemUiVisibility(IMMERSIVE_FLAGS);
        shell.setOnApplyWindowInsetsListener((view, in) -> { applyBars(in); return in; });
        super.setContentView(shell);
        shell.requestApplyInsets();
    }

    /** Sticky immersive: status bar and navigation buttons stay hidden; a swipe from the edge shows them for a moment, then they hide again. */
    @SuppressWarnings("deprecation")
    static final int IMMERSIVE_FLAGS = View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
            | View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY;

    @SuppressWarnings("deprecation")
    @Override public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus && getWindow() != null) getWindow().getDecorView().setSystemUiVisibility(IMMERSIVE_FLAGS);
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
            content.setPadding(basePad[0] + l, basePad[1] + t, basePad[2] + r, basePad[3] + b);
        if (bannerCol instanceof ViewGroup && ((ViewGroup) bannerCol).getChildCount() > 1) {
            View ad = ((ViewGroup) bannerCol).getChildAt(1);
            ViewGroup.MarginLayoutParams mp = (ViewGroup.MarginLayoutParams) ad.getLayoutParams(); mp.bottomMargin = b; ad.setLayoutParams(mp);
        }
        if (top != null) { top.getLayoutParams().height = t; top.requestLayout(); }
        if (bottom != null) { bottom.getLayoutParams().height = b; bottom.requestLayout(); }
        onBarsChanged();
    }

    /** Frosted strip: a downscaled, box-blurred snapshot of the app picture behind the bar, plus a light tint.
     *  Works on every API level (software blur, refreshed at most every 120 ms). */
    static final class BarScrim extends View {
        private final boolean atTop;
        private final Paint p = new Paint(Paint.FILTER_BITMAP_FLAG);
        private View source;
        private android.graphics.Bitmap bmp;
        private long last;
        private boolean blurred;
        private static final int DS = 8;
        BarScrim(Context c, boolean atTop) { super(c); this.atTop = atTop; setClickable(false); }
        void setSource(View v) {
            source = v;
            v.getViewTreeObserver().addOnDrawListener(() -> {
                if (getHeight() > 0 && android.os.SystemClock.uptimeMillis() - last > 120) postInvalidateOnAnimation();
            });
        }
        boolean isBlurred() { return blurred; }
        private void snapshot(int w, int h) {
            int bw = Math.max(1, w / DS), bh = Math.max(1, h / DS + 2);
            if (bmp == null || bmp.getWidth() != bw || bmp.getHeight() != bh)
                bmp = android.graphics.Bitmap.createBitmap(bw, bh, android.graphics.Bitmap.Config.ARGB_8888);
            bmp.eraseColor(0);
            Canvas c = new Canvas(bmp);
            c.scale(bw / (float) w, bh / (float) (h + 2f * DS));
            int srcH = source.getHeight();
            float y0 = atTop ? -DS : srcH - h - DS;
            c.translate(0, -y0 - 0f);
            c.translate(0, 0);
            c.save();
            c.clipRect(0, y0, w, y0 + h + 2 * DS);
            source.draw(c);
            c.restore();
            boxBlur(bmp, 2, 2);
            blurred = true;
        }
        static void boxBlur(android.graphics.Bitmap b, int r, int passes) {
            int w = b.getWidth(), h = b.getHeight();
            int[] px = new int[w * h], tmp = new int[w * h];
            b.getPixels(px, 0, w, 0, 0, w, h);
            for (int k = 0; k < passes; k++) { pass(px, tmp, w, h, r, true); pass(tmp, px, w, h, r, false); }
            b.setPixels(px, 0, w, 0, 0, w, h);
        }
        private static void pass(int[] in, int[] out, int w, int h, int r, boolean horiz) {
            int n = horiz ? h : w, len = horiz ? w : h;
            for (int a = 0; a < n; a++) {
                for (int i = 0; i < len; i++) {
                    int sa = 0, sr = 0, sg = 0, sb = 0, cnt = 0;
                    for (int j = Math.max(0, i - r); j <= Math.min(len - 1, i + r); j++) {
                        int v = horiz ? in[a * w + j] : in[j * w + a];
                        sa += v >>> 24; sr += (v >> 16) & 255; sg += (v >> 8) & 255; sb += v & 255; cnt++;
                    }
                    int o = ((sa / cnt) << 24) | ((sr / cnt) << 16) | ((sg / cnt) << 8) | (sb / cnt);
                    if (horiz) out[a * w + i] = o; else out[i * w + a] = o;
                }
            }
        }
        @Override protected void onDraw(Canvas cv) {
            int w = getWidth(), h = getHeight(); if (h <= 0 || w <= 0) return;
            if (source != null && source.getHeight() > 0) {
                last = android.os.SystemClock.uptimeMillis();
                try { snapshot(w, h); } catch (RuntimeException e) { bmp = null; }
            }
            if (bmp != null) {
                cv.save(); cv.clipRect(0, 0, w, h);
                cv.drawBitmap(bmp, null, new android.graphics.Rect(0, -DS, w, h + DS), p);
                cv.restore();
            }
            Paint t = new Paint();
            t.setShader(new LinearGradient(0, atTop ? 0 : h, 0, atTop ? h : 0, 0x66101830, 0x1A101830, Shader.TileMode.CLAMP));
            cv.drawRect(0, 0, w, h, t);
        }
    }
}
