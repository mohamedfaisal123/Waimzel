package com.aftermove.game;

import android.app.Activity;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

/** Loading state for a server action: the whole screen darkens, every button under it stops reacting, and a gold spinner with a short message shows until the answer is here. */
final class Busy {
    private Busy() {}
    static final String TAG = "busy_overlay";

    static void show(Activity a, int labelRes) {
        final ViewGroup content = a.findViewById(android.R.id.content);
        if (content == null) return;
        View old = content.findViewWithTag(TAG);
        if (old != null) { TextView t = old.findViewWithTag("busy_label"); if (t != null) t.setText(labelRes); return; }
        float d = a.getResources().getDisplayMetrics().density;
        FrameLayout scrim = new FrameLayout(a); scrim.setTag(TAG); scrim.setBackgroundColor(0xB3080614);
        scrim.setClickable(true); scrim.setFocusable(true); scrim.setOnClickListener(v -> { });   // takes every touch: the buttons below stay dark and dead
        scrim.setElevation(100 * d);
        LinearLayout card = new LinearLayout(a); card.setOrientation(LinearLayout.VERTICAL); card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.setPadding((int) (28 * d), (int) (20 * d), (int) (28 * d), (int) (20 * d));
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM, new int[]{0xFF4B2A9A, 0xFF2A1466});
        bg.setCornerRadius(20 * d); bg.setStroke(Math.max(1, Math.round(1.5f * d)), 0xAAFFFFFF); card.setBackground(bg);
        ProgressBar pb = new ProgressBar(a); pb.setIndeterminate(true); pb.setTag("busy_spinner");
        pb.getIndeterminateDrawable().setColorFilter(0xFFFFE27A, android.graphics.PorterDuff.Mode.SRC_IN);
        card.addView(pb, new LinearLayout.LayoutParams((int) (40 * d), (int) (40 * d)));
        TextView t = Wz.text(a, a.getString(labelRes), 16, 0xFFFFE27A); t.setTag("busy_label"); t.setGravity(Gravity.CENTER); t.setSingleLine(false);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2); lp.topMargin = (int) (12 * d); card.addView(t, lp);
        scrim.addView(card, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
        content.addView(scrim, new FrameLayout.LayoutParams(-1, -1));
    }

    static void hide(Activity a) {
        final ViewGroup content = a.findViewById(android.R.id.content);
        if (content == null) return;
        View v = content.findViewWithTag(TAG);
        if (v != null) content.removeView(v);
    }
}
