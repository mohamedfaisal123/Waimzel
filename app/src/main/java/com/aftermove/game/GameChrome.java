package com.aftermove.game;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Shared in-game chrome for the party games: a leave dialog for the back button and a small round help button with a rules card. */
final class GameChrome {
    private GameChrome() {}

    /** Back asks first so a stray tap never throws the match away. */
    static void confirmLeave(Activity a) {
        if (Overlay.isShowing(a)) return;
        Overlay.show(a, a.getString(R.string.ww_leave_title), a.getString(R.string.ww_leave_body), R.string.ww_leave, a::finish, R.string.ww_stay, null);
    }

    /** Small round "?" button, tagged "help". It opens a card of short rules. */
    static TextView helpButton(Activity a, int linesArray) {
        TextView v = new TextView(a);
        v.setText("?"); v.setTextColor(Color.WHITE); v.setTextSize(16); v.setGravity(Gravity.CENTER); v.setTag("help");
        v.setTypeface(Typeface.create("sans-serif-rounded", Typeface.BOLD));
        v.setContentDescription(a.getString(R.string.ink_help));
        v.setBackground(Ui.shape(a, 0xFF6B3FD4, 0x88FFFFFF, 1.5f, 20));
        v.setOnClickListener(x -> showHelp(a, linesArray));
        return v;
    }

    /** Places the help button next to the back button, top left. */
    static void addHelp(Activity a, FrameLayout root, int linesArray) {
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(Ui.dp(a, 40), Ui.dp(a, 40), Gravity.TOP | Gravity.START);
        lp.setMargins(Ui.dp(a, 64), Ui.dp(a, 8), 0, 0);
        root.addView(helpButton(a, linesArray), lp);
    }

    static void showHelp(Activity a, int linesArray) {
        if (Overlay.isShowing(a)) return;
        String[] lines = a.getResources().getStringArray(linesArray);
        LinearLayout col = new LinearLayout(a); col.setOrientation(LinearLayout.VERTICAL); col.setTag("helpcard");
        for (int i = 0; i < lines.length; i++) {
            LinearLayout row = new LinearLayout(a); row.setOrientation(LinearLayout.HORIZONTAL); row.setGravity(Gravity.CENTER_VERTICAL); row.setTag("hl" + i);
            TextView n = Wz.text(a, String.valueOf(i + 1), 14, Color.WHITE); n.setGravity(Gravity.CENTER); n.setShadowLayer(0, 0, 0, 0);
            n.setBackground(Wz.button(a, 0xFF8A63F0, 0xFF6B3FD4, 0xFF202020, 12));
            row.addView(n, new LinearLayout.LayoutParams(Wz.dp(a, 30), Wz.dp(a, 30)));
            TextView t = Wz.text(a, lines[i], 13, Color.WHITE); t.setShadowLayer(0, 0, 0, 0);
            LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(0, -2, 1f); tl.setMarginStart(Wz.dp(a, 10)); row.addView(t, tl);
            LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(-1, -2); rl.bottomMargin = Wz.dp(a, 6); col.addView(row, rl);
        }
        Overlay.showView(a, col, R.string.close, null);
    }
}
