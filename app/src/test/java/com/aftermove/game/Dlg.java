package com.aftermove.game;

import android.app.Dialog;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import org.robolectric.shadows.ShadowDialog;

/** Test helpers for the unified WzDialog (simulation only). */
final class Dlg {
    static Dialog latest() { return ShadowDialog.getLatestDialog(); }
    static void click(Dialog d, String tag) { d.findViewById(android.R.id.content).findViewWithTag(tag).performClick(); }
    static String title(Dialog d) { return firstText((View) d.findViewById(android.R.id.content).findViewWithTag("wz_dialog")); }
    private static String firstText(View v) {
        if (v instanceof TextView) return ((TextView) v).getText().toString();
        if (v instanceof ViewGroup) { ViewGroup g = (ViewGroup) v; for (int i = 0; i < g.getChildCount(); i++) { String t = firstText(g.getChildAt(i)); if (t != null) return t; } }
        return null;
    }
    static View find(Dialog d, String tag) { return d.findViewById(android.R.id.content).findViewWithTag(tag); }
}
