package com.aftermove.game;

import android.app.Activity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;
import android.graphics.Color;

/** In-app neon panel (XML layout) used instead of system dialogs, so it matches the game's look. */
final class Overlay {
    private Overlay() {}

    /** Shows a panel over the activity. Pass null label for secondary to hide that button. Returns the panel root. */
    static View show(Activity a, CharSequence title, CharSequence body, int primaryLabel, Runnable primary,
                     int secondaryLabel, Runnable secondary) {
        final ViewGroup content = a.findViewById(android.R.id.content);
        final View root = LayoutInflater.from(a).inflate(R.layout.overlay_panel, content, false);
        ((TextView) root.findViewById(R.id.overlay_title)).setText(title);
        TextView bodyView = root.findViewById(R.id.overlay_body);
        bodyView.setText(body);
        bind(root, content, R.id.overlay_primary, primaryLabel, primary);
        bind(root, content, R.id.overlay_secondary, secondaryLabel, secondary);
        style(root);
        content.addView(root);
        return root;
    }

    /** Dialog A look (glass panel, gold primary, glass secondary), the same on every screen. */
    static void style(View root) {
        android.content.Context c = root.getContext(); float d = c.getResources().getDisplayMetrics().density;
        ViewGroup panel = (ViewGroup) ((ViewGroup) root).getChildAt(0);
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM, new int[]{0xE02A1B6B, 0xEA160F40});
        bg.setCornerRadius(22 * d); bg.setStroke(Math.max(1, Math.round(1.5f * d)), 0xAAFFFFFF);
        panel.setBackground(bg); panel.setPadding((int) (26 * d), (int) (24 * d), (int) (26 * d), (int) (20 * d));
        root.setBackgroundColor(0x80060418);
        for (int i = 0; i < panel.getChildCount(); i++) {
            View v = panel.getChildAt(i);
            if (v.getId() == R.id.overlay_title) { TextView t = (TextView) v; t.setTextColor(0xFFFFE27A); t.setTypeface(Wz.heavy()); }
            else if (v instanceof Button) {
                Button b = (Button) v; boolean gold = b.getId() == R.id.overlay_primary;
                b.setAllCaps(false); b.setTextSize(16); b.setTypeface(Wz.heavy()); b.setMinHeight((int) (46 * d)); b.setMinimumHeight((int) (46 * d)); b.setStateListAnimator(null);
                if (gold) { b.setBackground(Wz.button(c, 0xFFFFD34D, 0xFFE59A12, 0xFF7A4A00, 23)); b.setTextColor(0xFF4A2400); b.setCompoundDrawableTintList(android.content.res.ColorStateList.valueOf(0xFF4A2400)); }
                else { android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable(); g.setColor(0x33FFFFFF); g.setCornerRadius(23 * d); g.setStroke(Math.max(1, Math.round(1.5f * d)), 0x99FFFFFF); b.setBackground(g); b.setTextColor(Color.WHITE); b.setCompoundDrawableTintList(android.content.res.ColorStateList.valueOf(Color.WHITE)); }
            } else if (v instanceof android.widget.ScrollView) { for (int k = 0; k < ((ViewGroup) v).getChildCount(); k++) { View x = ((ViewGroup) v).getChildAt(k); if (x instanceof TextView) { ((TextView) x).setTextColor(Color.WHITE); ((TextView) x).setShadowLayer(2 * d, 0, d, 0xCC000000); ((TextView) x).setGravity(android.view.Gravity.CENTER_HORIZONTAL); } } }
        }
    }

    private static void bind(final View root, final ViewGroup content, int id, int label, final Runnable action) {
        Button b = root.findViewById(id);
        if (label == 0) { b.setVisibility(View.GONE); return; }
        b.setText(label);
        b.setContentDescription(b.getContext().getString(label));
        int ic = label == R.string.play_again ? R.drawable.ic_restart : label == R.string.menu ? R.drawable.ic_home
                : label == R.string.close ? R.drawable.ic_check : label == R.string.start ? R.drawable.ic_pass : 0;
        if (ic != 0) { b.setCompoundDrawablesRelativeWithIntrinsicBounds(ic, 0, 0, 0); b.setCompoundDrawablePadding((int) (10 * b.getResources().getDisplayMetrics().density)); }
        b.setOnClickListener(v -> {
            content.removeView(root);
            if (action != null) action.run();
        });
    }

    /** Panel with a custom body view (used for the wordless legend). */
    static View showView(Activity a, View body, int primaryLabel, Runnable primary) {
        final ViewGroup content = a.findViewById(android.R.id.content);
        final View root = LayoutInflater.from(a).inflate(R.layout.overlay_panel, content, false);
        root.findViewById(R.id.overlay_title).setVisibility(View.GONE);
        ViewGroup sv = (ViewGroup) root.findViewById(R.id.overlay_body).getParent();
        ViewGroup holder = (ViewGroup) sv.getParent();
        int idx = holder.indexOfChild(sv);
        holder.removeView(sv);
        holder.addView(body, idx, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        bind(root, content, R.id.overlay_primary, primaryLabel, primary);
        bind(root, content, R.id.overlay_secondary, 0, null);
        style(root);
        content.addView(root);
        return root;
    }

    static boolean isShowing(Activity a) {
        return a.findViewById(R.id.overlay_root) != null;
    }

    static void dismiss(Activity a) {
        View v = a.findViewById(R.id.overlay_root);
        if (v != null) ((ViewGroup) v.getParent()).removeView(v);
    }
}
