package com.aftermove.game;

import android.app.Activity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;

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
        if (a instanceof Ui.Themed) Ui.skinPanel(root);
        content.addView(root);
        return root;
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
        if (a instanceof Ui.Themed) Ui.skinPanel(root);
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
