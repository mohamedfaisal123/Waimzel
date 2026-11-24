package com.aftermove.game;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Home screen: all games. AFTERMOVE is playable; INK WAR and ten more slots are not available yet. */
public class HubActivity extends BaseActivity {
    private TextView points;
    private View continueBtn;

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Look.apply(Points.skin(this));
        ScrollView sc = new ScrollView(this);
        sc.setBackgroundColor(Look.BG);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(20), dp(16), dp(16));
        root.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);

        android.widget.ImageView logo = new android.widget.ImageView(this);
        logo.setImageResource(R.drawable.ic_launcher);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(dp(76), dp(76));
        llp.gravity = Gravity.CENTER_HORIZONTAL;
        root.addView(logo, llp);
        TextView title = new TextView(this);
        title.setText(R.string.app_name); title.setTextColor(Look.GOLD); title.setTextSize(28); title.setTypeface(null, android.graphics.Typeface.BOLD);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, dp(4), 0, 0);
        root.addView(title);
        TextView sub = new TextView(this);
        sub.setText(R.string.hub_name); sub.setTextColor(0xFF8EA2BC); sub.setTextSize(14); sub.setGravity(Gravity.CENTER);
        root.addView(sub);
        points = new TextView(this);
        points.setTextColor(Look.GOLD); points.setTextSize(18); points.setGravity(Gravity.CENTER);
        points.setPadding(0, dp(4), 0, dp(12));
        points.setOnClickListener(v -> {
            if (!Overlay.isShowing(this)) Overlay.show(this, getString(R.string.points_title),
                    Points.info(this),
                    R.string.close, null, 0, null);
        });
        root.addView(points);
        TextView gear = new TextView(this);
        gear.setText("\u2699 " + getString(R.string.settings_title)); gear.setTextColor(0xFFF0F4FF); gear.setTextSize(16); gear.setGravity(Gravity.CENTER);
        gear.setBackgroundResource(R.drawable.btn_neon); gear.setPadding(dp(12), dp(10), dp(12), dp(10));
        gear.setOnClickListener(v -> startActivity(new Intent(this, SettingsActivity.class)));
        LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(-1, -2); glp.bottomMargin = dp(10);
        root.addView(gear, glp);

        TextView cont = new TextView(this);
        cont.setText(R.string.continue_match); cont.setTextColor(0xFFF0F4FF); cont.setTextSize(17);
        cont.setGravity(Gravity.CENTER); cont.setBackgroundResource(R.drawable.btn_neon); cont.setPadding(dp(12), dp(14), dp(12), dp(14));
        cont.setOnClickListener(v -> startActivity(new Intent(this, GameActivity.class).putExtra(GameActivity.EXTRA_RESUME, true)));
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-1, -2); clp.bottomMargin = dp(12);
        root.addView(cont, clp);
        continueBtn = cont;

        GridLayout grid = new GridLayout(this);
        grid.setColumnCount(2);
        for (int i = 0; i < 12; i++) {
            final int slot = i;
            TextView t = new TextView(this);
            t.setGravity(Gravity.CENTER);
            t.setTextColor(0xFFF0F4FF); t.setTextSize(18); t.setTypeface(null, android.graphics.Typeface.BOLD);
            t.setBackgroundResource(R.drawable.card_cyan);
            if (i == 0) { t.setText(R.string.game_aftermove); android.graphics.drawable.Drawable ic = getResources().getDrawable(R.drawable.ic_aftermove, null).mutate(); int sz = (int) (64 * getResources().getDisplayMetrics().density); ic.setBounds(0, 0, sz, sz); t.setCompoundDrawables(null, ic, null, null); }
            else if (i == 1) { t.setText(R.string.game_inkwar); t.setTextColor(Look.COLORS[1]); android.graphics.drawable.Drawable ic = getResources().getDrawable(R.drawable.ic_ink, null).mutate(); int sz = (int) (64 * getResources().getDisplayMetrics().density); ic.setBounds(0, 0, sz, sz); t.setCompoundDrawables(null, ic, null, null); }
            else { t.setText("?"); t.setTextColor(0xFF8EA2BC); t.setCompoundDrawablesWithIntrinsicBounds(0, R.drawable.ic_lock, 0, 0); }
            t.setCompoundDrawablePadding(dp(6));
            t.setSingleLine(false); t.setMaxLines(2); t.setEllipsize(null);
            t.addOnLayoutChangeListener((v, l, tp, r, bt, ol, ot, or, ob) -> fit((TextView) v, r - l));
            t.setPadding(dp(8), dp(14), dp(8), dp(14));
            t.setOnClickListener(v -> open(slot));
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams(GridLayout.spec(i / 2, 1f), GridLayout.spec(i % 2, 1f));
            lp.width = 0; lp.height = dp(150); lp.setMargins(dp(6), dp(6), dp(6), dp(6));
            grid.addView(t, lp);
        }
        root.addView(grid, new LinearLayout.LayoutParams(-1, -2));
        sc.addView(root);
        setContentView(sc);
    }

    @Override protected void onResume() {
        super.onResume();
        points.setText("\u2605 " + Points.balance(this));
        continueBtn.setVisibility(GameActivity.hasSaved(this) ? View.VISIBLE : View.GONE);
    }

    /** Shrinks a one-line title until it fits its tile, never below about 11sp-equivalent, leaving the user's font setting in place elsewhere. */
    private void fit(TextView t, int width) {
        int avail = width - t.getPaddingLeft() - t.getPaddingRight();
        String txt = t.getText().toString();
        if (avail <= 0 || txt.length() == 0) return;
        float px = t.getTextSize(), min = 14 * getResources().getDisplayMetrics().scaledDensity;
        t.getPaint().setTextSize(px);
        while (px > min && !fits(t, txt, avail)) { px -= 1; t.getPaint().setTextSize(px); }
        if (px != t.getTextSize()) t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, px);
    }

    private boolean fits(TextView t, String txt, int avail) {
        float longest = 0;
        for (String w : txt.split("\\s+")) longest = Math.max(longest, t.getPaint().measureText(w));
        return longest <= avail && t.getPaint().measureText(txt) <= avail * 1.8f;
    }

    private void open(int slot) {
        if (Overlay.isShowing(this)) return;
        if (slot == 0) startActivity(new Intent(this, SetupActivity.class));
        else if (slot == 1) startActivity(new Intent(this, SetupActivity.class).putExtra("game", 1));
        else Overlay.show(this, slot == 1 ? getString(R.string.game_inkwar) : getString(R.string.coming_soon),
                getString(R.string.soon_body), R.string.close, null, 0, null);
    }
}
