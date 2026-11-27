package com.aftermove.game;

import android.app.Activity;
import android.content.Context;
import android.os.Build;
import android.view.DisplayCutout;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.FrameLayout;

/**
 * Applies the language chosen in Settings and rebuilds the screen when it changes.
 * Also draws the app edge to edge: the status bar and navigation bar are transparent, the screen's own
 * background continues behind them. No blur or scrim, and no top or bottom margin is reserved for the bars.
 */
public class BaseActivity extends Activity {
    private String lang;
    /** Current system bar insets in px: left, top, right, bottom (cutouts included). */
    public final int[] bars = new int[4];
    private View content;
    private int[] basePad;

    @Override protected void attachBaseContext(Context base) { lang = Lang.get(base); super.attachBaseContext(Lang.wrap(base)); }
    /** Draw into the camera cutout in landscape (the notch side), whatever the theme says; buttons stay clear through {@link #bars}. */
    @Override protected void onCreate(android.os.Bundle b) {
        super.onCreate(b);
        CrashLog.install(this);
        if (Build.VERSION.SDK_INT >= 28) {
            android.view.WindowManager.LayoutParams lp = getWindow().getAttributes();
            lp.layoutInDisplayCutoutMode = Build.VERSION.SDK_INT >= 30 ? android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS : android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            getWindow().setAttributes(lp);
        }
    }
    /** Every page change (Profile, Settings, games, rooms) makes the page sound, unless the caller already played one. */
    @Override public void startActivityForResult(android.content.Intent i, int rc, android.os.Bundle o) { if (!Sfx.quiet) Sfx.tab(this); super.startActivityForResult(i, rc, o); }
    @Override public void onBackPressed() { Sfx.tab(this); super.onBackPressed(); }
    @Override protected void onResume() { super.onResume(); Music.screenShown(this); if (!lang.equals(Lang.get(this))) recreate(); }
    @Override protected void onPause() { super.onPause(); Music.screenHidden(); }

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
        getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0xFF14122A));   // never the light theme colour behind a cutout or bar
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
        shell.setSystemUiVisibility(IMMERSIVE_FLAGS);
        shell.setOnApplyWindowInsetsListener((view, in) -> { applyBars(in); return in; });
        super.setContentView(shell);
        shell.getViewTreeObserver().addOnGlobalLayoutListener(() -> Wz.fit(shell));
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
        // Full edge to edge: the status bar and navigation bar areas are used by the game, nothing is reserved there.
        // Only the camera cutout side (left/right in landscape) keeps a safe inset.
        t = 0; b = 0;
        bars[0] = l; bars[1] = t; bars[2] = r; bars[3] = b;
        if (content != null && padForSystemBars())
            content.setPadding(basePad[0] + l, basePad[1] + t, basePad[2] + r, basePad[3] + b);
        if (bannerCol instanceof ViewGroup && ((ViewGroup) bannerCol).getChildCount() > 1) {
            View ad = ((ViewGroup) bannerCol).getChildAt(1);
            ViewGroup.MarginLayoutParams mp = (ViewGroup.MarginLayoutParams) ad.getLayoutParams(); mp.bottomMargin = b; ad.setLayoutParams(mp);
        }
        onBarsChanged();
    }
}
