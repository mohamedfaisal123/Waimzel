package com.aftermove.game;

import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Rewards: daily login, test rewarded ads for Coins and Diamonds (Ads.TEST_MODE, no real money anywhere). */
public class RewardsActivity extends BaseActivity {
    private LinearLayout col;
    private TextView status;
    private int dp(float v) { return Ui.dp(this, v); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Look.apply(Points.skin(this));
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0xFF14122A);
        TextView title = new TextView(this);
        title.setText(R.string.rewards); title.setTextColor(Color.WHITE); title.setTextSize(22); title.setTypeface(Typeface.create("sans-serif-rounded", Typeface.BOLD));
        FrameLayout.LayoutParams tl = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.CENTER_HORIZONTAL); tl.topMargin = dp(12);
        root.addView(title, tl);
        TextView back = new TextView(this);
        back.setText("<"); back.setTextColor(Color.WHITE); back.setTextSize(18); back.setGravity(Gravity.CENTER); back.setTag("back");
        back.setBackground(Ui.shape(this, 0xFF3A3F55, 0x88FFFFFF, 1.5f, 18)); back.setOnClickListener(v -> finish());
        FrameLayout.LayoutParams bl = new FrameLayout.LayoutParams(dp(48), dp(40), Gravity.TOP | Gravity.START); bl.setMargins(dp(10), dp(8), 0, 0);
        root.addView(back, bl);
        android.widget.ScrollView sv = new android.widget.ScrollView(this);
        col = new LinearLayout(this); col.setOrientation(LinearLayout.VERTICAL); col.setGravity(Gravity.CENTER_HORIZONTAL);
        sv.addView(col, new FrameLayout.LayoutParams(-1, -2));
        FrameLayout.LayoutParams sl = new FrameLayout.LayoutParams(dp(520), -1, Gravity.CENTER_HORIZONTAL); sl.topMargin = dp(58);
        root.addView(sv, sl);
        setContentView(root);
        build();
    }

    private TextView card(String text, int fill, String tag, boolean enabled, Runnable r) {
        TextView v = new TextView(this);
        v.setText(text); v.setTextColor(Color.WHITE); v.setTextSize(16); v.setGravity(Gravity.CENTER); v.setTag(tag);
        v.setTypeface(Typeface.create("sans-serif-rounded", Typeface.BOLD));
        v.setBackground(Ui.shape(this, enabled ? fill : 0xFF2A2D3E, 0x88FFFFFF, 1.5f, 20)); v.setPadding(dp(14), dp(14), dp(14), dp(14));
        v.setAlpha(enabled ? 1f : 0.55f);
        if (enabled) v.setOnClickListener(x -> r.run());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2); lp.setMargins(0, dp(6), 0, dp(6));
        v.setLayoutParams(lp);
        return v;
    }

    private void build() {
        col.removeAllViews();
        RewardConfig rc = RewardConfig.get(this);
        TextView bal = new TextView(this);
        bal.setTag("balance"); bal.setTextColor(0xFFFFC84A); bal.setTextSize(18); bal.setGravity(Gravity.CENTER);
        bal.setText(getString(R.string.balance_line, Wallet.coins(this), Wallet.diamonds(this)));
        col.addView(bal);
        String login = Wallet.dailyLoginClaimed(this) ? getString(R.string.login_claimed) : Wallet.dailyLoginReady(this) ? getString(R.string.login_claim, rc.dailyLogin()) : getString(R.string.login_locked, rc.dailyLogin());
        col.addView(card(login, 0xFF2A9D5C, "login", Wallet.dailyLoginReady(this), () -> { int g = Wallet.claimDailyLogin(this); say(g > 0 ? getString(R.string.coins_earned, g) : ""); build(); }));
        int ca = Wallet.coinAdsLeft(this), da = Wallet.diamondAdsLeft(this);
        col.addView(card(getString(R.string.ad_coins, rc.coinAdReward(), ca, rc.coinAdDaily()), 0xFFC27A1A, "ad_coins", ca > 0, () -> watch(true)));
        col.addView(card(getString(R.string.ad_diamond, rc.diamondAdReward(), da, rc.diamondAdDaily()), 0xFF2F6FD6, "ad_diamond", da > 0, () -> watch(false)));
        status = new TextView(this); status.setTag("status"); status.setTextColor(0xFF7CE0A0); status.setTextSize(16); status.setGravity(Gravity.CENTER); status.setPadding(0, dp(8), 0, 0);
        col.addView(status);
        TextView note = new TextView(this);
        note.setText(R.string.ads_test_note); note.setTextColor(0xFFBFD7FF); note.setTextSize(12); note.setGravity(Gravity.CENTER); note.setPadding(0, dp(10), 0, dp(10));
        col.addView(note);
    }
    private void say(String s) { if (status != null) status.setText(s); }

    private void watch(boolean coins) {
        final String tx = "ad:" + java.util.UUID.randomUUID();
        RewardedAds.provider.show(this, new RewardedAds.Result() {
            @Override public void onRewarded() {
                int g = coins ? Wallet.grantCoinAd(RewardsActivity.this, tx) : Wallet.grantDiamondAd(RewardsActivity.this, tx);
                build(); say(g > 0 ? (coins ? getString(R.string.coins_earned, g) : getString(R.string.diamonds_earned, g)) : getString(R.string.ad_limit));
            }
            @Override public void onUnavailable() { say(getString(R.string.ad_unavailable)); }
        });
    }
}
