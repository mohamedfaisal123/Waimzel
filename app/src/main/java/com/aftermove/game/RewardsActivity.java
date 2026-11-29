package com.aftermove.game;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Rewards: one sideways row of offer cards in the app style. Coin and Diamond packs show their EGP price but cannot be bought yet: no payment
 * service is connected, so the buy buttons are drawn unavailable, say so when touched, and never charge anything. The last card is the test
 * rewarded ad (Ads.TEST_MODE): +100 Coins and +1 Diamond, up to 4 a day, with no counter shown.
 */
public class RewardsActivity extends BaseActivity implements WzDialog.OverPage {
    static final int[] COIN_PACKS = {2000, 5000, 20000, 100000};
    static final int[] COIN_PRICE = {49, 99, 199, 499};
    static final int[] GEM_PACKS = {100, 500};
    static final int[] GEM_PRICE = {299, 999};

    private LinearLayout row;
    private HomeShapes.RefLayout chrome;
    private static View flipP(View v, boolean f) { if (f) v.setScaleX(-1f); return v; }
    private void ar(View v, float x, float y, float w, float h) { chrome.addRef(v, x, y, w, h, HomeShapes.RefLayout.LEFT, 1.104f, HomeShapes.RefLayout.CHROME); }
    private android.graphics.Bitmap homeAsset(String n) { try (java.io.InputStream in = getAssets().open("home/" + n)) { return android.graphics.BitmapFactory.decodeStream(in); } catch (Exception e) { return null; } }
    private android.widget.ImageView refImg(String n) { android.widget.ImageView v = new android.widget.ImageView(this); v.setImageBitmap(homeAsset(n)); v.setScaleType(android.widget.ImageView.ScaleType.FIT_XY); return v; }
    @Override protected boolean padForSystemBars() { return false; }
    private View backV, titleV; private HorizontalScrollView offers; private TextView noteV;
    @Override protected void onBarsChanged() {
        if (chrome == null) return;
        Wz.toolbarInsets(this, titleV, backV, bars);
        offers.setPadding(bars[0], 0, bars[2], 0);
        { int a = Math.round(12.5f * getResources().getDisplayMetrics().density), b = Math.round(10f * getResources().getDisplayMetrics().density); boolean m = chrome.mirrored();   // mirrored in Arabic, like Home
          chrome.setInsets(bars[0] + (m ? b : a), bars[1], bars[2] + (m ? a : b), bars[3]); }
    }

    private TextView status, coinsTv, gemsTv;
    private int dp(float v) { return Ui.dp(this, v); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Look.apply(Points.skin(this));
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0xFF14122A);
        android.graphics.Bitmap bg = Wz.asset(this, "home/bg_blur.webp", 1400);
        if (bg != null) { android.widget.ImageView iv = new android.widget.ImageView(this); iv.setImageBitmap(bg); iv.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP); root.addView(iv, new FrameLayout.LayoutParams(-1, -1)); }
        TextView title = Wz.text(this, getString(R.string.rewards), 26, 0xFFFFE27A);
        View back = Wz.back(this); backV = back; titleV = title;
        Wz.toolbar(this, root, title, back);
        // Coin and Diamond pills: the same pictures, sizes and reference positions as Home, in the same layout with the same side insets.
        final float S = getResources().getDisplayMetrics().heightPixels / 720f;
        chrome = new HomeShapes.RefLayout(this); chrome.setTag("chrome"); chrome.mirrorInRtl(); final boolean rtlP = chrome.mirrored();
        coinsTv = new TextView(this); gemsTv = new TextView(this);
        for (TextView t : new TextView[]{coinsTv, gemsTv}) { t.setTextColor(Color.WHITE); t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, HomeShapes.TB * 24 * 0.92f * S); t.setGravity(Gravity.CENTER); t.setTypeface(Typeface.create("sans-serif-rounded", Typeface.BOLD)); }
        coinsTv.setTag("coins"); gemsTv.setTag("diamonds"); coinsTv.setContentDescription(getString(R.string.a11y_coins)); gemsTv.setContentDescription(getString(R.string.a11y_diamonds));
        ar(flipP(refImg("rc_coinpill.webp"), rtlP), 347.8f, 18.1f, 152, 44); ar(refImg("refcoin.webp"), 332.8f, 16.1f, 46, 46); ar(coinsTv, 381.8f, 22.1f, 76, 36);
        ar(flipP(refImg("rc_gempill.webp"), rtlP), 547.8f, 18.1f, 152, 44); ar(refImg("refgem.webp"), 530.8f, 14.1f, 52, 50); ar(gemsTv, 581.8f, 22.1f, 76, 36);
        for (int k = 0; k < 2; k++) {
            View plus = new View(this); plus.setTag(k == 0 ? "coins_plus" : "diamonds_plus"); final boolean gem = k == 1;
            plus.setOnClickListener(v -> { View c = row.findViewWithTag(gem ? "gem_pack_0" : "coin_pack_0"); if (c != null) ((HorizontalScrollView) row.getParent()).smoothScrollTo(Math.max(0, c.getLeft() - dp(16)), 0); });
            ar(plus, k == 0 ? 459.8f : 659.8f, 20.1f, 36, 38);
        }
        root.addView(chrome, new FrameLayout.LayoutParams(-1, -1));
        HorizontalScrollView hs = new HorizontalScrollView(this); offers = hs; hs.setHorizontalScrollBarEnabled(false); hs.setTag("offers"); hs.setClipToPadding(false);
        row = new LinearLayout(this); row.setOrientation(LinearLayout.HORIZONTAL); row.setGravity(Gravity.CENTER_VERTICAL); row.setPadding(dp(16), 0, dp(16), 0);
        hs.addView(row, new FrameLayout.LayoutParams(-2, -1));
        FrameLayout.LayoutParams hl = new FrameLayout.LayoutParams(-1, dp(250), Gravity.CENTER_VERTICAL);   // vertically centred on the screen
        root.addView(hs, hl);
        status = Wz.text(this, "", 14, 0xFF7CE0A0); status.setTag("status"); status.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams sl = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL); sl.bottomMargin = dp(30);
        root.addView(status, sl);
        TextView note = new TextView(this); note.setText(R.string.rewards_note); note.setTextColor(0xFFBFD7FF); note.setTextSize(11); note.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams nl = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL); nl.bottomMargin = dp(8);
        root.addView(note, nl);
        setContentView(root);
        if (bg != null) getWindow().setBackgroundDrawable(new android.graphics.drawable.BitmapDrawable(getResources(), bg));
        onBarsChanged();
        build();
    }

    private LinearLayout shell(String tag) {
        LinearLayout c = new LinearLayout(this); c.setOrientation(LinearLayout.VERTICAL); c.setGravity(Gravity.CENTER_HORIZONTAL); c.setTag(tag);
        // the same card art the Shop uses for outfits and dances (purple; green for the free ad card)
        android.graphics.drawable.BitmapDrawable bd = new android.graphics.drawable.BitmapDrawable(getResources(), Wz.asset(this, "ui/" + (tag.equals("ad_card") ? "card_green" : "card_purple") + ".webp", 400));
        bd.setFilterBitmap(true); bd.setAlpha(204); c.setBackground(bd); c.setPadding(dp(14), dp(14), dp(14), dp(14));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(156), dp(246)); lp.setMargins(dp(7), 0, dp(7), 0); c.setLayoutParams(lp);
        return c;
    }

    private TextView title(String amount, String unit) {
        android.text.SpannableString sp = new android.text.SpannableString(amount + " " + unit);
        sp.setSpan(new android.text.style.ForegroundColorSpan(0xFFFFD34D), 0, amount.length(), 0);
        sp.setSpan(new android.text.style.ForegroundColorSpan(Color.WHITE), amount.length(), sp.length(), 0);
        sp.setSpan(new android.text.style.RelativeSizeSpan(0.62f), amount.length(), sp.length(), 0);
        TextView t = Wz.text(this, "", 21, Color.WHITE); t.setText(sp); t.setGravity(Gravity.CENTER); t.setSingleLine(true); return t;
    }

    /** Glossy gold button. Unavailable ones are the same shape in a faded, desaturated gold. */
    private TextView glossy(String label, boolean on, String tag) {
        TextView v = Wz.text(this, label, 18, on ? 0xFF3A2200 : 0xFF5A4A2A); v.setTag(tag); v.setGravity(Gravity.CENTER); v.setShadowLayer(0, 0, 0, 0);
        v.setBackground(on ? Wz.button(this, 0xFFFFD34D, 0xFFF2A81D, 0xFFB86A0A, 16) : Wz.button(this, 0xFFB7A66E, 0xFF8C7A48, 0xFF5E5030, 16));
        v.setAlpha(on ? 1f : 0.75f); return v;
    }

    private int bonus(int amount, int price, int baseAmount, int basePrice) {
        return (int) Math.round(((double) amount / price) / ((double) baseAmount / basePrice) * 100.0 - 100.0);
    }

    private View pack(boolean gems, int i) {
        int[] am = gems ? GEM_PACKS : COIN_PACKS, pr = gems ? GEM_PRICE : COIN_PRICE;
        int amount = am[i], price = pr[i], pct = bonus(amount, price, am[0], pr[0]);
        String tag = (gems ? "gem_pack_" : "coin_pack_") + i;
        LinearLayout c = shell(tag);
        c.addView(title(String.format(java.util.Locale.US, "%,d", amount), getString(gems ? R.string.pack_gems : R.string.pack_coins).toUpperCase()), new LinearLayout.LayoutParams(-1, -2));
        GoldArt.Art art = new GoldArt.Art(this, gems, i + 1, gems ? 0x6636B4FF : 0x66FFB020); art.setTag(tag + "_art");
        c.addView(art, new LinearLayout.LayoutParams(-1, 0, 1f));
        View rb;
        if (pct > 0) { rb = new GoldArt.Ribbon(this, getString(R.string.bonus_pct, pct)); rb.setTag(tag + "_bonus"); } else rb = new View(this);
        LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(-1, dp(24)); rl.setMargins(dp(4), dp(2), dp(4), dp(4)); c.addView(rb, rl);
        TextView pt = Wz.text(this, getString(R.string.price_egp, price), 20, Color.WHITE); pt.setTag(tag + "_price"); pt.setGravity(Gravity.CENTER); pt.setPadding(0, 0, 0, dp(5));
        c.addView(pt);
        TextView buy = glossy(getString(R.string.store_buy), false, tag + "_buy");
        final String pid = gems ? Billing.gemProduct(amount) : Billing.coinProduct(amount);
        buy.setOnClickListener(x -> Billing.provider.purchase(this, pid, new Billing.Result() {
            @Override public void onVerifiedPurchase(String id) { build(); }
            @Override public void onUnavailable() { say(getString(R.string.buy_unavailable)); }
            @Override public void onCancelled() { say(""); }
        }));
        buy.setContentDescription(getString(R.string.store_buy) + ", " + getString(R.string.buy_soon));
        c.addView(buy, new LinearLayout.LayoutParams(-1, dp(38)));
        TextView soon = Wz.text(this, getString(R.string.buy_soon), 10, 0xFFCFD3F0); soon.setGravity(Gravity.CENTER); soon.setPadding(0, dp(3), 0, 0); c.addView(soon);
        return c;
    }

    private View adCard() {
        boolean left = Wallet.coinAdsLeft(this) > 0 && Store.canEarn(this); RewardConfig rc = RewardConfig.get(this);
        LinearLayout c = shell("ad_card");
        c.addView(title("+" + rc.coinAdReward(), getString(R.string.pack_coins).toUpperCase()), new LinearLayout.LayoutParams(-1, -2));
        TextView g2 = title("+" + rc.diamondAdReward(), getString(R.string.pack_gems).toUpperCase().replaceAll("S$", "")); c.addView(g2, new LinearLayout.LayoutParams(-1, -2));
        android.widget.FrameLayout art = new android.widget.FrameLayout(this);
        art.addView(new GoldArt.Art(this, false, 2, 0x6648E070), new android.widget.FrameLayout.LayoutParams(-1, -1));
        c.addView(art, new LinearLayout.LayoutParams(-1, 0, 1f));
        View rb = new GoldArt.Ribbon(this, getString(R.string.free_tag)); LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(-1, dp(24)); rl.setMargins(dp(4), dp(2), dp(4), dp(4)); c.addView(rb, rl);
        TextView pt = Wz.text(this, getString(R.string.ad_card_title), 13, Color.WHITE); pt.setGravity(Gravity.CENTER); pt.setPadding(0, 0, 0, dp(8)); c.addView(pt);
        TextView go = glossy(getString(R.string.watch).toUpperCase(), left, "ad_watch");
        if (left) go.setOnClickListener(x -> watch());
        else if (!Store.canEarn(this)) go.setOnClickListener(x -> say(getString(R.string.session_need_account, getString(R.string.rewards))));
        c.addView(go, new LinearLayout.LayoutParams(-1, dp(38)));
        return c;
    }

    private void build() {
        row.removeAllViews();
        coinsTv.setText(String.valueOf(Wallet.coins(this))); gemsTv.setText(String.valueOf(Wallet.diamonds(this)));
        {
            LinearLayout c = shell("daily_card"); TextView t = Wz.text(this, getString(R.string.daily_card), 16, Color.WHITE); t.setGravity(Gravity.CENTER);
            c.setGravity(Gravity.CENTER); c.addView(t);
            c.setOnClickListener(v -> { if (!Store.canEarn(this)) say(getString(R.string.session_need_account, getString(R.string.daily_title))); else startActivity(new android.content.Intent(this, DailyActivity.class)); });
            row.addView(c);
        }
        {
            LinearLayout c = shell("tasks_card_entry"); TextView t = Wz.text(this, getString(R.string.tasks_title), 16, Color.WHITE); t.setGravity(Gravity.CENTER);
            c.setGravity(Gravity.CENTER); c.addView(t);
            c.setOnClickListener(v -> { if (!Store.canEarn(this)) say(getString(R.string.session_need_account, getString(R.string.tasks_title))); else startActivity(new android.content.Intent(this, TasksActivity.class)); });
            row.addView(c);
        }
        {
            LinearLayout c = shell("invite_card_entry"); TextView t = Wz.text(this, getString(R.string.invite_title), 16, Color.WHITE); t.setGravity(Gravity.CENTER);
            c.setGravity(Gravity.CENTER); c.addView(t);
            c.setOnClickListener(v -> { if (!Store.canEarn(this)) say(getString(R.string.session_need_account, getString(R.string.invite_title))); else startActivity(new android.content.Intent(this, InviteActivity.class)); });
            row.addView(c);
        }
        {
            LinearLayout c = shell("board_card_entry"); TextView t = Wz.text(this, getString(R.string.wk_board_title), 16, Color.WHITE); t.setGravity(Gravity.CENTER);
            c.setGravity(Gravity.CENTER); c.addView(t);
            c.setOnClickListener(v -> { if (!Store.canEarn(this)) say(getString(R.string.session_need_account, getString(R.string.wk_board_title))); else startActivity(new android.content.Intent(this, BoardActivity.class)); });
            row.addView(c);
        }
        for (int i = 0; i < COIN_PACKS.length; i++) row.addView(pack(false, i));
        for (int i = 0; i < GEM_PACKS.length; i++) row.addView(pack(true, i));
        row.addView(adCard());
    }
    private void say(String s) { if (status != null) status.setText(s); }

    private void watch() {
        final String tx = "ad:" + java.util.UUID.randomUUID();
        RewardedAds.provider.show(this, new RewardedAds.Result() {
            @Override public void onRewarded() {
                // the credit goes through the application context, so it lands even if this page was recreated or closed while the ad was on screen
                final Context app = getApplicationContext();
                new Thread(() -> {
                    final int g = Wallet.grantAd(app, tx);
                    runOnUiThread(() -> { if (isFinishing() || isDestroyed()) return;
                        try { build(); say(g > 0 ? getString(R.string.ad_card_got, g, RewardConfig.get(app).diamondAdReward()) : getString(R.string.ad_not_paid)); } catch (RuntimeException e) { CrashLog.note(app, e); } });
                }).start();
            }
            @Override public void onUnavailable() { if (!isFinishing() && !isDestroyed()) say(getString(R.string.ad_unavailable)); }
        });
    }

    @Override public void finish() { super.finish(); overridePendingTransition(R.anim.page_back_in, R.anim.page_out); }
}
