package com.aftermove.game;

import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;

/**
 * Theme for the menu screens (hub, settings, game setup and their panels). Follows the phone's dark or light mode.
 * The game boards keep their own look and do not use this.
 */
final class Ui {
    private Ui() {}
    /** Marker for activities that use the menu theme. */
    interface Themed {}

    static boolean dark(Context c) {
        return (c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
    }
    static int bg(Context c)     { return dark(c) ? 0xFF121214 : 0xFFFFFFFF; }
    static int card(Context c)   { return dark(c) ? 0xFF1E1F24 : 0xFFF3F4F8; }
    static int stroke(Context c) { return dark(c) ? 0xFF383A44 : 0xFFD9DCE6; }
    static int text(Context c)   { return dark(c) ? 0xFFF4F4F6 : 0xFF16171B; }
    static int muted(Context c)  { return dark(c) ? 0xFF9A9CA6 : 0xFF6B6E7A; }
    static int gold(Context c)   { return dark(c) ? 0xFFFFC84A : 0xFFE08E00; }
    static int cyan(Context c)   { return dark(c) ? 0xFF3CE1FF : 0xFF0097BE; }
    static int coral(Context c)  { return dark(c) ? 0xFFFF6B6B : 0xFFE8465A; }

    static int dp(Context c, float v) { return (int) (v * c.getResources().getDisplayMetrics().density + .5f); }

    static GradientDrawable shape(Context c, int fill, int stroke, float strokeDp, float radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill); g.setCornerRadius(dp(c, radiusDp));
        if (strokeDp > 0) g.setStroke(dp(c, strokeDp), stroke);
        return g;
    }

    /** Rounded card with a coloured rim. */
    static GradientDrawable card(Context c, int rim) { return shape(c, card(c), rim, 2.5f, 24); }

    /** Rounded pill button, rim in the given colour, darker fill while pressed. */
    static StateListDrawable button(Context c, int rim) {
        StateListDrawable s = new StateListDrawable();
        s.addState(new int[]{android.R.attr.state_pressed}, shape(c, (rim & 0x00FFFFFF) | 0x44000000, rim, 2.5f, 20));
        s.addState(new int[]{}, shape(c, card(c), rim, 2.5f, 20));
        return s;
    }

    /** Re-colours a panel inflated from the overlay layout for the menu theme. */
    static void skinPanel(View root) {
        Context c = root.getContext();
        ViewGroup panel = (ViewGroup) ((ViewGroup) root).getChildAt(0);
        panel.setBackground(shape(c, bg(c), gold(c), 2.5f, 24));
        for (int i = 0; i < panel.getChildCount(); i++) skinChild(panel.getChildAt(i), c);
        root.setBackgroundColor(dark(c) ? 0xCC000000 : 0x99000000);
    }
    private static void skinChild(View v, Context c) {
        if (v instanceof Button) {
            Button b = (Button) v; b.setBackground(button(c, cyan(c))); b.setTextColor(text(c));
            b.setCompoundDrawableTintList(ColorStateList.valueOf(text(c)));
        } else if (v instanceof TextView) {
            TextView t = (TextView) v; t.setTextColor(v.getId() == R.id.overlay_title ? gold(c) : text(c));
        } else if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v; for (int i = 0; i < g.getChildCount(); i++) skinChild(g.getChildAt(i), c);
        }
    }
}
