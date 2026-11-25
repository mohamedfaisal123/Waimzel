package com.aftermove.game;

import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Settings: language, player name, points (rewarded ad, wall boost, rules). */
public class SettingsActivity extends BaseActivity implements Ui.Themed {
    private LinearLayout root;
    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Look.apply(Points.skin(this));
        build();
    }

    private TextView label(String t, int size, int color) {
        TextView v = new TextView(this); v.setText(t); v.setTextSize(size); v.setTextColor(color);
        v.setPadding(0, dp(10), 0, dp(4)); return v;
    }

    private TextView button(String t, boolean selected, boolean enabled, Runnable r) {
        TextView v = new TextView(this); v.setText(t); v.setTextSize(17); v.setGravity(Gravity.CENTER);
        v.setTextColor(selected ? Ui.gold(this) : Ui.text(this)); v.setAlpha(enabled ? 1f : .45f);
        v.setBackground(Ui.button(this, selected ? Ui.gold(this) : Ui.cyan(this))); v.setPadding(dp(10), dp(12), dp(10), dp(12));
        if (enabled) v.setOnClickListener(x -> r.run());
        return v;
    }

    private void build() {
        ScrollView sc = new ScrollView(this); sc.setBackgroundColor(Ui.bg(this));
        root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(20), dp(16), dp(20)); root.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        TextView title = label(getString(R.string.settings_title), 26, Ui.gold(this)); title.setGravity(Gravity.CENTER); title.setTypeface(null, android.graphics.Typeface.BOLD);
        root.addView(title);
        LinearLayout cols = new LinearLayout(this); cols.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout lc = new LinearLayout(this); lc.setOrientation(LinearLayout.VERTICAL); lc.setTag("col_left");
        LinearLayout rc = new LinearLayout(this); rc.setOrientation(LinearLayout.VERTICAL); rc.setTag("col_right");
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0, -2, 1f); cp.setMargins(dp(8), 0, dp(8), 0);
        cols.addView(lc, cp); cols.addView(rc, new LinearLayout.LayoutParams(cp));
        root.addView(cols);

        lc.addView(label(getString(R.string.language), 15, Ui.muted(this)));
        String cur = Lang.get(this);
        LinearLayout grid = new LinearLayout(this); grid.setOrientation(LinearLayout.VERTICAL);
        for (int r = 0; r < 3; r++) {
            LinearLayout row = new LinearLayout(this);
            for (int c = 0; c < 2; c++) {
                final int i = r * 2 + c;
                TextView t = button(Lang.NAMES[i], Lang.CODES[i].equals(cur), true, () -> { Lang.set(this, Lang.CODES[i]); recreate(); });
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f); lp.setMargins(dp(3), dp(3), dp(3), dp(3));
                row.addView(t, lp);
            }
            grid.addView(row);
        }
        lc.addView(grid);

        lc.addView(label(getString(R.string.player_name), 15, Ui.muted(this)));
        EditText name = new EditText(this); name.setText(Points.playerName(this)); name.setTextColor(Ui.text(this)); name.setSingleLine(true);
        name.setBackground(Ui.shape(this, Ui.card(this), Ui.stroke(this), 2f, 16)); name.setPadding(dp(12), dp(10), dp(12), dp(10));
        name.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b2, int c) { }
            public void onTextChanged(CharSequence s, int a, int b2, int c) { String t = s.toString().trim(); if (!t.isEmpty()) Points.setPlayerName(SettingsActivity.this, t); }
            public void afterTextChanged(android.text.Editable s) { }
        });
        lc.addView(name);

        rc.addView(label(getString(R.string.set_play), 17, Ui.gold(this)));
        rc.addView(button(getString(R.string.set_sound) + ": " + getString(Feedback.sound(this) ? R.string.on : R.string.off), Feedback.sound(this), true, () -> { Feedback.setSound(this, !Feedback.sound(this)); rebuild(); }));
        rc.addView(button(getString(R.string.set_haptics) + ": " + getString(Feedback.haptics(this) ? R.string.on : R.string.off), Feedback.haptics(this), true, () -> { Feedback.setHaptics(this, !Feedback.haptics(this)); rebuild(); }));
        rc.addView(button(getString(R.string.set_level) + ": " + Feedback.level(this), false, true, () -> { Feedback.setLevel(this, Feedback.level(this) % 3 + 1); rebuild(); }));
        rc.addView(button(getString(R.string.set_players) + ": " + Feedback.players(this), false, true, () -> { Feedback.setPlayers(this, Feedback.players(this) % 3 + 2); rebuild(); }));

        sc.addView(root); setContentView(sc); Ads.attachBanner(this);
    }

    private void rebuild() { build(); }
}
