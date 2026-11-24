package com.aftermove.game;

import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Settings: language, player name, points (rewarded ad, wall boost, rules). */
public class SettingsActivity extends BaseActivity {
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
        v.setTextColor(selected ? Look.GOLD : 0xFFF0F4FF); v.setAlpha(enabled ? 1f : .45f);
        v.setBackgroundResource(R.drawable.btn_neon); v.setPadding(dp(10), dp(12), dp(10), dp(12));
        if (enabled) v.setOnClickListener(x -> r.run());
        return v;
    }

    private void build() {
        ScrollView sc = new ScrollView(this); sc.setBackgroundColor(Look.BG);
        root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(20), dp(16), dp(20)); root.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        TextView title = label(getString(R.string.settings_title), 26, Look.GOLD); title.setGravity(Gravity.CENTER); title.setTypeface(null, android.graphics.Typeface.BOLD);
        root.addView(title);

        root.addView(label(getString(R.string.language), 15, 0xFF8EA2BC));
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
        root.addView(grid);

        root.addView(label(getString(R.string.player_name), 15, 0xFF8EA2BC));
        EditText name = new EditText(this); name.setText(Points.playerName(this)); name.setTextColor(0xFFF0F4FF); name.setSingleLine(true);
        name.setBackgroundResource(R.drawable.panel_neon); name.setPadding(dp(12), dp(10), dp(12), dp(10));
        name.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b2, int c) { }
            public void onTextChanged(CharSequence s, int a, int b2, int c) { String t = s.toString().trim(); if (!t.isEmpty()) Points.setPlayerName(SettingsActivity.this, t); }
            public void afterTextChanged(android.text.Editable s) { }
        });
        root.addView(name);

        root.addView(label(getString(R.string.set_play), 17, Look.GOLD));
        root.addView(button(getString(R.string.set_sound) + ": " + getString(Feedback.sound(this) ? R.string.on : R.string.off), Feedback.sound(this), true, () -> { Feedback.setSound(this, !Feedback.sound(this)); rebuild(); }));
        root.addView(button(getString(R.string.set_haptics) + ": " + getString(Feedback.haptics(this) ? R.string.on : R.string.off), Feedback.haptics(this), true, () -> { Feedback.setHaptics(this, !Feedback.haptics(this)); rebuild(); }));
        root.addView(button(getString(R.string.set_level) + ": " + Feedback.level(this), false, true, () -> { Feedback.setLevel(this, Feedback.level(this) % 3 + 1); rebuild(); }));
        root.addView(button(getString(R.string.set_players) + ": " + Feedback.players(this), false, true, () -> { Feedback.setPlayers(this, Feedback.players(this) % 3 + 2); rebuild(); }));

        root.addView(label(getString(R.string.points_balance, Points.balance(this)), 20, Look.GOLD));
        root.addView(button(getString(R.string.ad_reward, "\u2066+" + Points.AD_REWARD + "\u2069"), false, Points.adsLeft(this) > 0, this::watchAd));
        root.addView(label(getString(R.string.ad_rule, "\u2066+" + Points.AD_REWARD + "\u2069", String.valueOf(Points.AD_DAILY_MAX)), 13, 0xFF8EA2BC));
        if (Points.BOOST_ENABLED) {
        int lvl = Points.wallBoost(this);
        root.addView(label(getString(R.string.boost_have, lvl, Points.BOOST_MAX), 17, 0xFFF0F4FF));
        int cost = lvl < Points.BOOST_MAX ? Points.BOOST_COST[lvl] : 0;
        root.addView(label(getString(R.string.boost_desc, cost == 0 ? Points.BOOST_COST[Points.BOOST_MAX - 1] : cost), 13, 0xFF8EA2BC));
        root.addView(button(lvl >= Points.BOOST_MAX ? getString(R.string.boost_max) : getString(R.string.boost_buy) + "  " + cost,
                false, lvl < Points.BOOST_MAX && Points.balance(this) >= cost, () -> { Points.buyWallBoost(this); rebuild(); }));
        }
        root.addView(button(getString(R.string.points_title), false, true, () -> { if (!Overlay.isShowing(this)) Overlay.show(this, getString(R.string.points_title), Points.info(this), R.string.close, null, 0, null); }));
        sc.addView(root); setContentView(sc);
    }

    private void rebuild() { build(); }

    private void watchAd() {
        if (Overlay.isShowing(this)) return;
        RewardedAds.provider.show(this, new RewardedAds.Result() {
            @Override public void onRewarded() { runOnUiThread(() -> { int add = Points.grantAd(SettingsActivity.this); rebuild(); if (add > 0) Overlay.show(SettingsActivity.this, getString(R.string.points_title), getString(R.string.ad_got, add), R.string.close, null, 0, null); }); }
            @Override public void onUnavailable() { runOnUiThread(() -> Overlay.show(SettingsActivity.this, getString(R.string.ad_title), getString(R.string.ad_body), R.string.close, null, 0, null)); }
        });
    }
}
