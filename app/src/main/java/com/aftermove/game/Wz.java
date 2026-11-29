package com.aftermove.game;

import android.app.Activity;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.io.InputStream;

/** Shared look for the new home, entry and room screens: warm glossy panels, chunky buttons, small labels under icon buttons. */
final class Wz {
    private Wz() {}
    static final int PURPLE = 0xFF6B3FD4, PURPLE_D = 0xFF3F1E96, GOLD = 0xFFFFC93C, GOLD_D = 0xFFE08A00, NAVY = 0xE61C1747, GREEN = 0xFF38C172, GREEN_D = 0xFF1C8A4C;

    static int dp(Context c, float v) { return (int) (v * c.getResources().getDisplayMetrics().density + .5f); }

    static Bitmap asset(Context c, String path, int maxW) {
        try (InputStream in = c.getAssets().open(path)) {
            BitmapFactory.Options o = new BitmapFactory.Options(); o.inSampleSize = 1;
            if (maxW > 0) { BitmapFactory.Options b = new BitmapFactory.Options(); b.inJustDecodeBounds = true; try (InputStream i2 = c.getAssets().open(path)) { BitmapFactory.decodeStream(i2, null, b); } while (b.outWidth / (o.inSampleSize * 2) >= maxW) o.inSampleSize *= 2; }
            return BitmapFactory.decodeStream(in, null, o);
        } catch (Exception e) { return null; }
    }

    static Typeface heavy() { return Typeface.create("sans-serif-black", Typeface.NORMAL); }

    /** Chunky vertical gradient with a darker bottom rim, like a game button. */
    static GradientDrawable fill(Context c, int top, int bottom, float radiusDp) {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{top, bottom});
        g.setCornerRadius(dp(c, radiusDp)); return g;
    }
    static LayerDrawable button(Context c, int top, int bottom, int rim, float radiusDp) {
        GradientDrawable base = new GradientDrawable(); base.setColor(rim); base.setCornerRadius(dp(c, radiusDp));
        GradientDrawable face = fill(c, top, bottom, radiusDp);
        LayerDrawable l = new LayerDrawable(new android.graphics.drawable.Drawable[]{base, face});
        l.setLayerInset(1, 0, 0, 0, dp(c, 3));
        return l;
    }
    static GradientDrawable panel(Context c, int color, int stroke, float radiusDp) {
        GradientDrawable g = new GradientDrawable(); g.setColor(color); g.setCornerRadius(dp(c, radiusDp)); if (stroke != 0) g.setStroke(dp(c, 2), stroke); return g;
    }

    /** TextView whose wrapped width has 2dp spare at the end of the line: the heavy font's glyphs (Arabic joins, italic Latin) overhang their advance and were cut at the edge. */
    static class WzText extends TextView {
        WzText(Context c) { super(c); }
        /** a one-line label is width-bounded (max 1 line + ellipsis): the plain single-line mode lays text out 1M px wide, which cut centred Arabic at the edge */
        @Override public void setSingleLine(boolean single) { if (single) { setMaxLines(1); setEllipsize(android.text.TextUtils.TruncateAt.END); } else super.setSingleLine(false); }
        @Override protected void onMeasure(int wSpec, int hSpec) {
            super.onMeasure(wSpec, hSpec);
            if (View.MeasureSpec.getMode(wSpec) != View.MeasureSpec.EXACTLY) {
                int extra = Math.round(2 * getResources().getDisplayMetrics().density), w = getMeasuredWidth() + extra;
                if (View.MeasureSpec.getMode(wSpec) == View.MeasureSpec.AT_MOST) w = Math.min(w, View.MeasureSpec.getSize(wSpec));
                setMeasuredDimension(w, getMeasuredHeight());
            }
        }
    }
    /** margins in start/end terms so they mirror with the language */
    static void mg(android.view.ViewGroup.MarginLayoutParams p, int l, int t, int r, int b) { p.setMargins(l, t, r, b); p.setMarginStart(l); p.setMarginEnd(r); }
    static TextView text(Context c, CharSequence s, float sp, int color) {
        TextView t = new WzText(c); t.setText(s); t.setTextSize(sp); t.setTextColor(color); t.setTypeface(heavy());
        t.setShadowLayer(dp(c, 1.5f), 0, dp(c, 1.2f), 0xAA000000); t.setIncludeFontPadding(false); return t;
    }

    /** Round icon button with a small label under it. */
    static LinearLayout iconButton(Context c, int iconRes, int label, int top, int bottom, String tag, Runnable r) { return iconButton(c, iconRes, label, top, bottom, tag, r, 46); }

    /** Icon button with its label underneath; sizeDp is the square icon plate. */
    static LinearLayout iconButton(Context c, int iconRes, int label, int top, int bottom, String tag, Runnable r, int sizeDp) {
        LinearLayout col = new LinearLayout(c); col.setOrientation(LinearLayout.VERTICAL); col.setGravity(Gravity.CENTER_HORIZONTAL);
        ImageView iv = new ImageView(c); iv.setImageResource(iconRes); iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        iv.setPadding(dp(c, sizeDp * 9 / 46), dp(c, sizeDp * 9 / 46), dp(c, sizeDp * 9 / 46), dp(c, sizeDp * 12 / 46)); iv.setBackground(button(c, top, bottom, bottom & 0xFF7F7F7F | 0xFF202020, 14));
        iv.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        col.addView(iv, new LinearLayout.LayoutParams(dp(c, sizeDp), dp(c, sizeDp)));
        TextView t = text(c, c.getString(label), 9.5f, Color.WHITE); t.setGravity(Gravity.CENTER); t.setSingleLine(true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2); lp.topMargin = dp(c, 2); col.addView(t, lp);
        col.setTag(tag); col.setContentDescription(c.getString(label)); col.setClickable(true);
        col.setOnClickListener(v -> r.run());
        return col;
    }

    /** Big call-to-action button (Play / Start). */
    static TextView cta(Context c, int label, String tag, Runnable r) {
        TextView t = text(c, c.getString(label), 20, 0xFF3A2200); t.setShadowLayer(0, 0, 0, 0); t.setGravity(Gravity.CENTER);
        t.setBackground(button(c, 0xFFFFD84A, 0xFFFFA81C, 0xFFB86A00, 26)); t.setPadding(dp(c, 18), dp(c, 8), dp(c, 18), dp(c, 12));
        t.setTag(tag); t.setClickable(true); t.setOnClickListener(v -> r.run()); return t;
    }

    /** Counter text for the coin and gem pills: plain up to 99999, then 123K, 1.2M, 2.1B so it stays big and readable instead of shrinking. */
    static String count(long v) {
        if (v < 100000L) return String.valueOf(v);
        double d; String u;
        if (v < 1000000L) { d = v / 1000.0; u = "K"; } else if (v < 1000000000L) { d = v / 1000000.0; u = "M"; } else { d = v / 1000000000.0; u = "B"; }
        String t = d >= 100 ? String.valueOf((long) d) : String.format(java.util.Locale.US, "%.1f", Math.floor(d * 10) / 10.0).replaceAll("\\.0$", "");
        return t + u;
    }

    /** Purple glossy button face used by the castle-style screens. */
    static LayerDrawable pbtn(Context c) { return button(c, 0xFF8A5CF0, PURPLE, PURPLE_D, 14); }
    /** Wraps a screen in the blurred castle background the other menu screens use. */
    static android.widget.FrameLayout castle(Activity a, View content) {
        android.widget.FrameLayout f = new android.widget.FrameLayout(a); f.setBackgroundColor(0xFF14122A);
        Bitmap bg = asset(a, "home/bg_blur.webp", 1400);
        if (bg != null) { ImageView iv = new ImageView(a); iv.setImageBitmap(bg); iv.setScaleType(ImageView.ScaleType.CENTER_CROP); f.addView(iv, new android.widget.FrameLayout.LayoutParams(-1, -1)); }
        f.addView(content, new android.widget.FrameLayout.LayoutParams(-1, -1)); return f;
    }

    /** Retry button for error states: reopens the same screen. */
    static TextView retry(final Activity a) {
        TextView v = text(a, a.getString(R.string.retry), 16, 0xFF3A2200); v.setTag("retry_btn"); v.setGravity(android.view.Gravity.CENTER);
        int p = (int) (14 * a.getResources().getDisplayMetrics().density); v.setPadding(p * 2, p / 2, p * 2, p / 2);
        v.setBackground(button(a, 0xFFFFD34D, 0xFFF2A81D, 0xFFB86A0A, 16)); v.setOnClickListener(x -> a.recreate()); return v;
    }

    /** Round glossy purple back button with a light rim and a gold arrow; the arrow flips in right-to-left languages. */
    static View back(Activity a) { return back(a, a::finish); }
    static View back(Activity a, Runnable onBack) {
        ImageView b = new ImageView(a); b.setImageResource(R.drawable.ic_back_arrow); b.setScaleType(ImageView.ScaleType.FIT_CENTER);
        int p = dp(a, 10); b.setPadding(p, p, p, p + dp(a, 2));
        android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM, new int[]{0xFF8A5CF0, PURPLE, PURPLE_D});
        g.setShape(android.graphics.drawable.GradientDrawable.OVAL); g.setStroke(dp(a, 2), 0xCCFFFFFF);
        b.setBackground(g); b.setTag("back"); b.setContentDescription(a.getString(R.string.menu)); b.setElevation(dp(a, 3));
        b.setOnClickListener(v -> { Sfx.tab(a); onBack.run(); });
        // the arrow points toward the screen corner the button sits in (left corner: left arrow, right corner: right arrow), whatever the language
        b.addOnLayoutChangeListener((v, l, t, r, bt, ol, ot, or, ob) -> { View par = (View) v.getParent(); if (par == null || par.getWidth() == 0) return; v.setScaleX((l + r) / 2f < par.getWidth() / 2f ? 1f : -1f); });
        return b;
    }

    /** Page toolbar: the title sits at the start of the screen and the back button at the end (so in English the title is left and back is right; in Arabic the reverse). */
    static void toolbar(Activity a, android.widget.FrameLayout root, TextView title, View back) {
        android.widget.FrameLayout.LayoutParams tl = new android.widget.FrameLayout.LayoutParams(-2, -2, android.view.Gravity.TOP | android.view.Gravity.START); tl.topMargin = dp(a, 17);
        root.addView(title, tl);
        android.widget.FrameLayout.LayoutParams bl = new android.widget.FrameLayout.LayoutParams(dp(a, 44), dp(a, 44), android.view.Gravity.TOP | android.view.Gravity.END); bl.topMargin = dp(a, 10);
        root.addView(back, bl); toolbarInsets(a, title, back, new int[4]);
    }
    /** bars = left, top, right, bottom px. Keeps the toolbar clear of the notch and the navigation bar on whichever side they are. */
    static void toolbarInsets(Activity a, View title, View back, int[] bars) {
        boolean rtl = a.getResources().getConfiguration().getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
        int st = (rtl ? bars[2] : bars[0]) + dp(a, 16), en = (rtl ? bars[0] : bars[2]) + dp(a, 12);
        android.widget.FrameLayout.LayoutParams tl = (android.widget.FrameLayout.LayoutParams) title.getLayoutParams(), bl = (android.widget.FrameLayout.LayoutParams) back.getLayoutParams();
        tl.setMarginStart(st); tl.topMargin = bars[1] + dp(a, 17); bl.setMarginEnd(en); bl.topMargin = bars[1] + dp(a, 10);
        title.setLayoutParams(tl); back.setLayoutParams(bl);
    }

    /**
     * Card and label text rule: text starts from the language's own side (right in Arabic, left in English),
     * and a label that is too wide for its box scrolls like a news ticker (loops from the start) instead of being cut.
     * Safe to call again and again; it only touches single-line labels.
     */
    static void fit(View v) {
        mirrorMargins(v);
        if (v instanceof TextView && !(v instanceof android.widget.EditText)) fitOne((TextView) v);
        if (v instanceof android.view.ViewGroup) { android.view.ViewGroup g = (android.view.ViewGroup) v; for (int i = 0; i < g.getChildCount(); i++) fit(g.getChildAt(i)); }
    }
    /**
     * In a right-to-left screen a child placed with Gravity.START or END lands on the opposite side, but plain setMargins(left, ..., right) keeps the numbers on the old sides,
     * so the child sat flush against the screen edge (clipped chips and back arrows). Swap the two margins once per child. Children that already use start/end margins are left alone.
     */
    private static void mirrorMargins(View v) {
        if (v.getLayoutDirection() != View.LAYOUT_DIRECTION_RTL || v.getTag(R.id.mirrored_margins) != null) return;
        android.view.ViewGroup.LayoutParams lp = v.getLayoutParams();
        if (!(lp instanceof android.widget.FrameLayout.LayoutParams)) return;
        android.widget.FrameLayout.LayoutParams f = (android.widget.FrameLayout.LayoutParams) lp;
        if ((f.gravity & android.view.Gravity.RELATIVE_LAYOUT_DIRECTION) == 0 || (f.gravity & 6) == 0 || f.isMarginRelative()) return;
        int l = f.leftMargin; f.leftMargin = f.rightMargin; f.rightMargin = l;
        v.setTag(R.id.mirrored_margins, Boolean.TRUE); v.setLayoutParams(f);
    }
    private static void fitOne(TextView t) {
        if (t.getWidth() <= 0 || t.getText() == null || t.getText().length() == 0) return;
        t.setTextDirection(View.TEXT_DIRECTION_LOCALE);
        boolean one = t.getMaxLines() == 1 || t.getLineCount() <= 1;
        if (!one && t.getEllipsize() == null) return;                     // a wrapping paragraph, not a label
        if (t.getEllipsize() == android.text.TextUtils.TruncateAt.MARQUEE) return;
        float avail = t.getWidth() - t.getCompoundPaddingLeft() - t.getCompoundPaddingRight();
        float need = t.getPaint().measureText(t.getText().toString());
        boolean cut = need > avail + 1 || (t.getLayout() != null && t.getLayout().getEllipsisCount(0) > 0);
        if (!cut) return;
        t.setMaxLines(1); t.setHorizontallyScrolling(true);
        t.setEllipsize(android.text.TextUtils.TruncateAt.MARQUEE); t.setMarqueeRepeatLimit(-1);
        t.setGravity((t.getGravity() & ~android.view.Gravity.HORIZONTAL_GRAVITY_MASK) | android.view.Gravity.START);
        t.setSelected(true);
    }
}
