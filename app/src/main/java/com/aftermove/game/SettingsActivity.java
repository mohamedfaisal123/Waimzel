package com.aftermove.game;

import android.graphics.Color;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Settings in the game's own landscape style (same chrome and purple cards as Rewards and the Player Profile). */
public class SettingsActivity extends BaseActivity {
    private HomeShapes.RefLayout chrome;
    private LinearLayout body;
    private int dp(float v) { return Ui.dp(this, v); }
    private View backV;
    private TextView coinsTv, gemsTv;
    private static final int GOLD = 0xFFFFE27A, SOFT = 0xFFD6CCFF;
    private void ar(View v, float x, float y, float w, float h) { chrome.addRef(v, x, y, w, h, HomeShapes.RefLayout.LEFT, 1.104f, HomeShapes.RefLayout.CHROME); }
    private android.graphics.Bitmap homeAsset(String n) { try (java.io.InputStream in = getAssets().open("home/" + n)) { return android.graphics.BitmapFactory.decodeStream(in); } catch (Exception e) { return null; } }
    private ImageView refImg(String n) { ImageView v = new ImageView(this); v.setImageBitmap(homeAsset(n)); v.setScaleType(ImageView.ScaleType.FIT_XY); return v; }
    @Override protected boolean padForSystemBars() { return false; }
    @Override protected void onBarsChanged() {
        if (chrome == null) return;
        float d = getResources().getDisplayMetrics().density;
        FrameLayout.LayoutParams bl = (FrameLayout.LayoutParams) backV.getLayoutParams(); int lm = bars[0] + Math.round(12.5f * d), tm = bars[1] + dp(10);
        if (bl.leftMargin != lm || bl.topMargin != tm) { bl.leftMargin = lm; bl.topMargin = tm; backV.setLayoutParams(bl); }
        body.setPadding(bars[0] + Math.round(12.5f * d), 0, bars[2] + Math.round(10f * d), 0);
        chrome.setInsets(bars[0] + Math.round(12.5f * d), bars[1], bars[2] + Math.round(10f * d), bars[3]);
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Look.apply(Points.skin(this));
        FrameLayout root = new FrameLayout(this); root.setBackgroundColor(0xFF14122A);
        android.graphics.Bitmap bg = Wz.asset(this, "home/bg_blur.webp", 1400);
        if (bg != null) { ImageView iv = new ImageView(this); iv.setImageBitmap(bg); iv.setScaleType(ImageView.ScaleType.CENTER_CROP); root.addView(iv, new FrameLayout.LayoutParams(-1, -1)); }
        float d = getResources().getDisplayMetrics().density;
        TextView title = Wz.text(this, getString(R.string.settings_title), 26, GOLD);
        FrameLayout.LayoutParams tl = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.END); tl.topMargin = dp(17); tl.setMarginEnd(Math.round(10f * d) + dp(8));
        root.addView(title, tl);
        View back = Wz.back(this); backV = back;
        FrameLayout.LayoutParams bl = new FrameLayout.LayoutParams(dp(46), dp(42), Gravity.TOP | Gravity.START); bl.setMargins(Math.round(12.5f * d), dp(10), 0, 0);
        root.addView(back, bl);
        final float S = getResources().getDisplayMetrics().heightPixels / 720f;
        chrome = new HomeShapes.RefLayout(this); chrome.setTag("chrome");
        coinsTv = new TextView(this); gemsTv = new TextView(this);
        for (TextView t : new TextView[]{coinsTv, gemsTv}) { t.setTextColor(Color.WHITE); t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, HomeShapes.TB * 24 * 0.92f * S); t.setGravity(Gravity.CENTER); t.setTypeface(android.graphics.Typeface.create("sans-serif-rounded", android.graphics.Typeface.BOLD)); }
        coinsTv.setTag("coins"); gemsTv.setTag("diamonds");
        ar(refImg("rc_coinpill.webp"), 358, 27, 152, 44); ar(refImg("refcoin.webp"), 343, 25, 46, 46); ar(coinsTv, 392, 31, 76, 36);
        ar(refImg("rc_gempill.webp"), 558, 27, 152, 44); ar(refImg("refgem.webp"), 541, 23, 52, 50); ar(gemsTv, 592, 31, 76, 36);
        root.addView(chrome, new FrameLayout.LayoutParams(-1, -1));
        body = new LinearLayout(this); body.setOrientation(LinearLayout.HORIZONTAL); body.setTag("settings_body");
        FrameLayout.LayoutParams hl = new FrameLayout.LayoutParams(-1, -1); hl.topMargin = Math.round(80 * S); hl.bottomMargin = dp(10);
        root.addView(body, hl);
        setContentView(root);
        onBarsChanged();
        render();
    }

    // ---- small view helpers
    private LinearLayout.LayoutParams lp(int w, int h, float wt, int l, int t, int r, int b) { LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h, wt); p.setMargins(dp(l), dp(t), dp(r), dp(b)); return p; }
    private LinearLayout box(boolean vertical) { LinearLayout l = new LinearLayout(this); l.setOrientation(vertical ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL); return l; }
    private TextView tv(String s, float sp, int color) { TextView t = Wz.text(this, s, sp, color); t.setGravity(Gravity.START); t.setSingleLine(false); return t; }
    private void cardBg(View v, int padDp) {
        android.graphics.drawable.BitmapDrawable bd = new android.graphics.drawable.BitmapDrawable(getResources(), Wz.asset(this, "ui/card_purple.webp", 400));
        bd.setFilterBitmap(true); bd.setAlpha(204); v.setBackground(bd); v.setPadding(dp(padDp), dp(padDp), dp(padDp), dp(padDp));
    }
    private ScrollView vscroll(String tag, LinearLayout inner) {
        ScrollView sv = new ScrollView(this); sv.setVerticalScrollBarEnabled(false); sv.setTag(tag); sv.setClipToPadding(true);
        sv.addView(inner, new FrameLayout.LayoutParams(-1, -2)); return sv;
    }
    private TextView btn(String label, String tag, boolean gold, Runnable r) {
        TextView v = Wz.text(this, label, 14, gold ? 0xFF3A2200 : Color.WHITE); v.setTag(tag); v.setGravity(Gravity.CENTER); v.setSingleLine(true); v.setShadowLayer(0, 0, 0, 0);
        v.setBackground(gold ? Wz.button(this, 0xFFFFD34D, 0xFFE59A12, 0xFF7A4A00, 14) : Wz.button(this, Wz.PURPLE, Wz.PURPLE_D, 0xFF241060, 14)); v.setPadding(dp(10), dp(5), dp(10), dp(8));
        v.setClickable(true); v.setOnClickListener(x -> r.run()); return v;
    }
    private LinearLayout tile(String tag, String value, String label, float valueSp) {
        LinearLayout t = box(true); t.setGravity(Gravity.CENTER); t.setBackground(Wz.panel(this, 0x66201060, 0xFF8E6BFF, 14)); t.setPadding(dp(6), dp(5), dp(6), dp(6));
        TextView v = Wz.text(this, value, valueSp, Color.WHITE); v.setGravity(Gravity.CENTER); v.setSingleLine(true); if (tag != null) v.setTag(tag);
        TextView l = Wz.text(this, label, 13, SOFT); l.setGravity(Gravity.CENTER); l.setSingleLine(true); l.setShadowLayer(0, 0, 0, 0);
        t.addView(v, new LinearLayout.LayoutParams(-2, -2)); t.addView(l, lp(-2, -2, 0, 0, 2, 0, 0));
        return t;
    }


    private LinearLayout toggleRow(String tag, String label, boolean on, Runnable flip) {
        LinearLayout r = box(false); r.setGravity(Gravity.CENTER_VERTICAL); r.setTag(tag); r.setBackground(Wz.panel(this, 0x66201060, 0xFF8E6BFF, 14)); r.setPadding(dp(12), dp(5), dp(12), dp(5));
        TextView t = tv(label, 17, Color.WHITE); t.setSingleLine(true); r.addView(t, lp(0, -2, 1, 0, 0, 6, 0));
        TextView st = Wz.text(this, getString(on ? R.string.on : R.string.off), 14, on ? GOLD : SOFT); st.setShadowLayer(0, 0, 0, 0); r.addView(st, lp(-2, -2, 0, 0, 0, 8, 0));
        FrameLayout track = new FrameLayout(this); track.setBackground(Wz.panel(this, on ? 0xFF35B56A : 0xFF4A3E7A, on ? 0xFF1E7A44 : 0xFF2A2250, 14));
        View knob = new View(this); knob.setBackground(Wz.panel(this, 0xFFFFFFFF, 0xFFD0C8F0, 12));
        track.addView(knob, new FrameLayout.LayoutParams(dp(22), dp(22), (on ? Gravity.END : Gravity.START) | Gravity.CENTER_VERTICAL));
        ((FrameLayout.LayoutParams) knob.getLayoutParams()).setMargins(dp(3), 0, dp(3), 0);
        r.addView(track, lp(dp(50), dp(28), 0, 0, 0, 0, 0));
        r.setClickable(true); r.setOnClickListener(x -> flip.run()); return r;
    }
    private LinearLayout segRow(String tag, String label, String[] names, int sel, java.util.function.IntConsumer pick) {
        LinearLayout r = box(true); r.setTag(tag); r.setBackground(Wz.panel(this, 0x66201060, 0xFF8E6BFF, 14)); r.setPadding(dp(12), dp(6), dp(12), dp(7));
        r.addView(tv(label, 15, Color.WHITE), lp(-1, -2, 0, 0, 0, 0, 5));
        LinearLayout seg = box(false);
        for (int i = 0; i < names.length; i++) { final int k = i; TextView c = btn(names[i], tag + "_" + i, sel == i, () -> { pick.accept(k); render(); }); c.setTextSize(13); c.setPadding(dp(4), dp(4), dp(4), dp(6)); seg.addView(c, lp(0, -2, 1, 0, 0, i == names.length - 1 ? 0 : 5, 0)); }
        r.addView(seg, lp(-1, -2, 0, 0, 0, 0, 0)); return r;
    }

    private void render() {
        coinsTv.setText(String.valueOf(Wallet.coins(this))); gemsTv.setText(String.valueOf(Wallet.diamonds(this)));
        body.removeAllViews();
        // left card: language and name
        LinearLayout lc = box(true); lc.setTag("col_left");
        lc.addView(tv(getString(R.string.language), 19, GOLD), lp(-1, -2, 0, 0, 0, 0, 6));
        String cur = Lang.get(this);
        for (int r = 0; r < 3; r++) {
            LinearLayout row = box(false);
            for (int c = 0; c < 2; c++) {
                final int i = r * 2 + c;
                TextView t = btn(Lang.NAMES[i], "lang_" + Lang.CODES[i], Lang.CODES[i].equals(cur), () -> { Lang.set(this, Lang.CODES[i]); recreate(); });
                t.setTextSize(16); t.setPadding(dp(8), dp(8), dp(8), dp(10)); row.addView(t, lp(0, -2, 1, 0, 0, c == 0 ? 6 : 0, 0));
            }
            lc.addView(row, lp(-1, -2, 0, 0, 0, 0, 6));
        }
        lc.addView(tv(getString(R.string.player_name), 19, GOLD), lp(-1, -2, 0, 0, 8, 0, 6));
        EditText name = new EditText(this); name.setTag("set_name"); name.setText(Points.playerName(this)); name.setTextColor(Color.WHITE); name.setTextSize(17); name.setSingleLine(true);
        name.setInputType(InputType.TYPE_CLASS_TEXT); name.setBackground(Wz.panel(this, 0xCC0C1446, 0xFF6A5BD8, 14)); name.setPadding(dp(14), dp(8), dp(14), dp(8));
        name.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b2, int c) { }
            public void onTextChanged(CharSequence s, int a, int b2, int c) { String t = s.toString().trim(); if (!t.isEmpty()) Points.setPlayerName(SettingsActivity.this, t); }
            public void afterTextChanged(android.text.Editable s) { }
        });
        lc.addView(name, lp(-1, -2, 0, 0, 0, 0, 0));
        ScrollView ls = vscroll("card_lang", lc); cardBg(ls, 14); body.addView(ls, lp(0, -1, 1, 0, 0, 0, 0));
        // middle card: sound and new-game defaults
        LinearLayout rc = box(true); rc.setTag("col_right");
        rc.addView(tv(getString(R.string.set_play), 19, GOLD), lp(-1, -2, 0, 0, 0, 0, 6));
        rc.addView(toggleRow("set_sound", getString(R.string.set_sound), Feedback.sound(this), () -> { Feedback.setSound(this, !Feedback.sound(this)); render(); }), lp(-1, -2, 0, 0, 0, 0, 5));
        rc.addView(segRow("set_volume", getString(R.string.set_volume), new String[]{getString(R.string.vol_low), getString(R.string.vol_med), getString(R.string.vol_high)}, Feedback.volume(this) - 1, k -> { Feedback.setVolume(this, k + 1); Sfx.tab(this); }), lp(-1, -2, 0, 0, 0, 0, 5));
        rc.addView(toggleRow("set_haptics", getString(R.string.set_haptics), Feedback.haptics(this), () -> { Feedback.setHaptics(this, !Feedback.haptics(this)); render(); }), lp(-1, -2, 0, 0, 0, 0, 5));
        rc.addView(segRow("set_level", getString(R.string.set_level), new String[]{getString(R.string.stats_ai_easy), getString(R.string.stats_ai_medium), getString(R.string.stats_ai_hard)}, Feedback.level(this) - 1, k -> Feedback.setLevel(this, k + 1)), lp(-1, -2, 0, 0, 0, 0, 5));
        rc.addView(segRow("set_players", getString(R.string.set_players), new String[]{"2", "3", "4"}, Feedback.players(this) - 2, k -> Feedback.setPlayers(this, k + 2)), lp(-1, -2, 0, 0, 0, 0, 0));
        ScrollView rs = vscroll("card_play", rc); cardBg(rs, 14); body.addView(rs, lp(0, -1, 1.15f, 6, 0, 6, 0));
        // right card: account and data
        LinearLayout ac = box(true); ac.setTag("col_account");
        ac.addView(tv(getString(R.string.set_account), 19, GOLD), lp(-1, -2, 0, 0, 0, 0, 6));
        boolean in = Session.hasAccount(this);
        TextView st = tv(getString(in ? R.string.profile_signed_in : R.string.set_guest), 15, in ? 0xFF7CE6A0 : SOFT); st.setTag("set_account_state"); st.setShadowLayer(0, 0, 0, 0); ac.addView(st, lp(-1, -2, 0, 0, 0, 0, 6));
        TextView prof = btn(getString(in ? R.string.set_open_profile : R.string.set_sign_in), "set_open_account", !in, () -> startActivity(new android.content.Intent(this, ProfileActivity.class))); prof.setTextSize(16); ac.addView(prof, lp(-1, -2, 0, 0, 0, 0, 8));
        TextView sts = btn(getString(R.string.stats_open), "set_open_stats", false, () -> startActivity(new android.content.Intent(this, StatsActivity.class))); sts.setTextSize(16); ac.addView(sts, lp(-1, -2, 0, 0, 0, 0, 8));
        TextView rst = btn(getString(R.string.stats_reset), "set_reset_stats", false, () -> Overlay.show(this, getString(R.string.stats_reset), getString(R.string.stats_reset_ask),
            R.string.stats_reset_yes, () -> { PlayerStats.resetStats(this); android.widget.Toast.makeText(this, R.string.set_stats_cleared, android.widget.Toast.LENGTH_SHORT).show(); }, R.string.stats_reset_no, null));
        rst.setTextSize(16); ac.addView(rst, lp(-1, -2, 0, 0, 0, 0, 10));
        String ver = "";
        try { ver = getPackageManager().getPackageInfo(getPackageName(), 0).versionName; } catch (Exception ignored) { }
        TextView vv = tv(getString(R.string.set_version, ver == null ? "" : ver), 13, SOFT); vv.setTag("set_version"); vv.setShadowLayer(0, 0, 0, 0); ac.addView(vv, lp(-1, -2, 0, 0, 0, 0, 0));
        ScrollView as = vscroll("card_account", ac); cardBg(as, 14); body.addView(as, lp(0, -1, 1, 6, 0, 0, 0));
    }

    @Override public void finish() { super.finish(); overridePendingTransition(R.anim.page_back_in, R.anim.page_out); }
}
