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
public class SettingsActivity extends BaseActivity implements WzDialog.OverPage {
    private HomeShapes.RefLayout chrome;
    private LinearLayout body;
    private int dp(float v) { return Ui.dp(this, v); }
    private View backV, titleV;
    private static final int GOLD = 0xFFFFE27A, SOFT = 0xFFD6CCFF;
    private void ar(View v, float x, float y, float w, float h) { chrome.addRef(v, x, y, w, h, HomeShapes.RefLayout.LEFT, 1.104f, HomeShapes.RefLayout.CHROME); }
    private android.graphics.Bitmap homeAsset(String n) { try (java.io.InputStream in = getAssets().open("home/" + n)) { return android.graphics.BitmapFactory.decodeStream(in); } catch (Exception e) { return null; } }
    private ImageView refImg(String n) { ImageView v = new ImageView(this); v.setImageBitmap(homeAsset(n)); v.setScaleType(ImageView.ScaleType.FIT_XY); return v; }
    @Override protected boolean padForSystemBars() { return false; }
    @Override protected void onBarsChanged() {
        if (chrome == null) return;
        float d = getResources().getDisplayMetrics().density;
        Wz.toolbarInsets(this, titleV, backV, bars);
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
        View back = Wz.back(this); backV = back; titleV = title;
        Wz.toolbar(this, root, title, back);
        final float S = getResources().getDisplayMetrics().heightPixels / 720f;
        chrome = new HomeShapes.RefLayout(this); chrome.setTag("chrome");
        root.addView(chrome, new FrameLayout.LayoutParams(-1, -1));
        body = new LinearLayout(this); body.setOrientation(LinearLayout.VERTICAL); body.setTag("settings_body");
        ScrollView sc = new ScrollView(this); sc.setTag("settings_scroll"); sc.setVerticalScrollBarEnabled(false); sc.addView(body, new FrameLayout.LayoutParams(-1, -2));
        FrameLayout.LayoutParams hl = new FrameLayout.LayoutParams(-1, -1); hl.topMargin = dp(54); hl.bottomMargin = dp(8);
        root.addView(sc, hl);
        setContentView(root);
        onBarsChanged();
        render();
    }

    // ---- small view helpers
    private LinearLayout.LayoutParams lp(int w, int h, float wt, int l, int t, int r, int b) { LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h, wt); p.setMargins(dp(l), dp(t), dp(r), dp(b)); p.setMarginStart(dp(l)); p.setMarginEnd(dp(r)); return p; }   // start/end, so the gap stays on the correct side in right-to-left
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
    /** shrink the text until it fits its fixed-width button (long words in Arabic, German) instead of being cut */
    private void fit(TextView v) {
        v.addOnLayoutChangeListener((x, l, t, r, bt, ol, ot, or2, ob) -> {
            int avail = (r - l) - v.getPaddingLeft() - v.getPaddingRight(); if (avail <= 0) return;
            float sp = 14f, min = 9f, d = v.getResources().getDisplayMetrics().scaledDensity;
            android.text.TextPaint tp = new android.text.TextPaint(v.getPaint()); CharSequence txt = v.getText();
            while (sp > min) { tp.setTextSize(sp * d); if (tp.measureText(txt, 0, txt.length()) <= avail) break; sp -= 0.5f; }
            if (Math.abs(v.getTextSize() - sp * d) > 0.5f) v.setTextSize(sp);
        });
    }
    /** Long words (Arabic, German) shrink to fit two lines instead of being cut. */
    private void fitLabel(TextView v) { v.setEllipsize(null); v.setSingleLine(false); v.setMaxLines(2); if (android.os.Build.VERSION.SDK_INT >= 26) v.setAutoSizeTextTypeUniformWithConfiguration(10, 14, 1, android.util.TypedValue.COMPLEX_UNIT_SP); }
    private TextView btn(String label, String tag, boolean gold, Runnable r) {
        TextView v = Wz.text(this, label, 14, gold ? 0xFF3A2200 : Color.WHITE); v.setTag(tag); v.setGravity(Gravity.CENTER); v.setMaxLines(1); v.setEllipsize(android.text.TextUtils.TruncateAt.END); v.setTextAlignment(View.TEXT_ALIGNMENT_CENTER); v.setShadowLayer(0, 0, 0, 0);
        v.setBackground(gold ? Wz.button(this, 0xFFFFD34D, 0xFFE59A12, 0xFF7A4A00, 14) : Wz.button(this, Wz.PURPLE, Wz.PURPLE_D, 0xFF241060, 14)); v.setPadding(dp(8), dp(5), dp(8), dp(8));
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
        LinearLayout r = box(false); r.setGravity(Gravity.CENTER_VERTICAL); r.setTag(tag); r.setPadding(dp(4), dp(2), dp(10), dp(2));
        TextView t = tv(label, 15, Color.WHITE); t.setSingleLine(true); r.addView(t, lp(0, -2, 1, 0, 0, 6, 0));
        TextView st = Wz.text(this, getString(on ? R.string.on : R.string.off), 14, on ? GOLD : SOFT); st.setShadowLayer(0, 0, 0, 0); r.addView(st, lp(-2, -2, 0, 0, 0, 8, 0));
        FrameLayout track = new FrameLayout(this); track.setBackground(Wz.panel(this, on ? 0xFF35B56A : 0xFF4A3E7A, on ? 0xFF1E7A44 : 0xFF2A2250, 14));
        View knob = new View(this); knob.setBackground(Wz.panel(this, 0xFFFFFFFF, 0xFFD0C8F0, 12));
        track.addView(knob, new FrameLayout.LayoutParams(dp(22), dp(22), (on ? Gravity.END : Gravity.START) | Gravity.CENTER_VERTICAL));
        ((FrameLayout.LayoutParams) knob.getLayoutParams()).setMargins(dp(3), 0, dp(3), 0);
        r.addView(track, lp(dp(50), dp(28), 0, 0, 0, 0, 0));
        r.setClickable(true); r.setOnClickListener(x -> flip.run()); return r;
    }
    private LinearLayout segRow(String tag, String label, String[] names, int sel, java.util.function.IntConsumer pick) {
        LinearLayout r = box(true); r.setTag(tag); r.setPadding(dp(4), dp(2), dp(10), dp(2));
        r.addView(tv(label, 14, Color.WHITE), lp(-1, -2, 0, 0, 0, 0, 2));
        LinearLayout seg = box(false);
        for (int i = 0; i < names.length; i++) { final int k = i; TextView c = btn(names[i], tag + "_" + i, sel == i, () -> { pick.accept(k); render(); }); c.setTextSize(13); c.setPadding(dp(4), dp(2), dp(4), dp(4)); seg.addView(c, lp(0, -2, 1, 0, 0, i == names.length - 1 ? 0 : 5, 0)); }
        r.addView(seg, lp(-1, -2, 0, 0, 0, 0, 0)); return r;
    }

    private LinearLayout band(String tag, String title) {
        View line = new View(this); line.setBackgroundColor(0xAAFFE27A); body.addView(line, new LinearLayout.LayoutParams(-1, Math.max(1, dp(1))));
        LinearLayout b = box(true); b.setTag(tag); b.setBackgroundColor(0x99140C42); b.setPadding(dp(14), dp(3), dp(14), dp(5));
        b.addView(tv(title.toUpperCase(java.util.Locale.getDefault()), 12, GOLD), lp(-1, -2, 0, 0, 0, 0, 2));
        body.addView(b, new LinearLayout.LayoutParams(-1, -2)); return b;
    }

    private void render() {
        body.removeAllViews();
        // band 1: language and player name
        LinearLayout b1 = band("band_language", getString(R.string.language));
        String cur = Lang.get(this);
        LinearLayout chips = box(false);
        for (int i = 0; i < Lang.NAMES.length; i++) {
            final int k = i;
            TextView t = btn(Lang.NAMES[i], "lang_" + Lang.CODES[i], Lang.CODES[i].equals(cur), () -> { Lang.set(this, Lang.CODES[k]); recreate(); });
            t.setTextSize(14); t.setPadding(dp(3), dp(3), dp(3), dp(5)); fit(t); chips.addView(t, lp(0, -2, 1, 0, 0, i == Lang.NAMES.length - 1 ? 0 : 6, 0));
        }
        b1.addView(chips, lp(-1, -2, 0, 0, 0, 0, 3));
        LinearLayout nameRow = box(false); nameRow.setGravity(Gravity.CENTER_VERTICAL);
        nameRow.addView(tv(getString(R.string.player_name), 16, Color.WHITE), lp(-2, -2, 0, 0, 0, 12, 0));
        EditText name = new EditText(this); name.setTag("set_name"); boolean defName = "Player".equals(Points.playerName(this)); name.setText(defName ? getString(R.string.player_default) : Points.playerName(this)); name.setTextColor(Color.WHITE); name.setTextSize(15); name.setSingleLine(true);
        name.setInputType(InputType.TYPE_CLASS_TEXT); name.setBackground(Wz.panel(this, 0xCC0C1446, 0xFF6A5BD8, 14)); name.setPadding(dp(12), dp(2), dp(12), dp(2));
        name.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b2, int c) { }
            public void onTextChanged(CharSequence s, int a, int b2, int c) { String t = s.toString().trim(); if (!t.isEmpty()) Points.setPlayerName(SettingsActivity.this, t); }
            public void afterTextChanged(android.text.Editable s) { }
        });
        nameRow.addView(name, lp(0, -2, 1, 0, 0, 0, 0));
        b1.addView(nameRow, lp(-1, -2, 0, 0, 0, 0, 0));
        // band 2: sound and vibration
        LinearLayout b2 = band("band_sound", getString(R.string.set_sound_band));
        LinearLayout r2 = box(false); r2.setGravity(Gravity.CENTER_VERTICAL);
        r2.addView(toggleRow("set_sound", getString(R.string.set_sound), Feedback.sound(this), () -> { Feedback.setSound(this, !Feedback.sound(this)); render(); }), lp(0, -2, 1, 0, 0, 14, 0));
        r2.addView(toggleRow("set_haptics", getString(R.string.set_haptics), Feedback.haptics(this), () -> { Feedback.setHaptics(this, !Feedback.haptics(this)); render(); }), lp(0, -2, 1, 0, 0, 14, 0));
        r2.addView(toggleRow("set_music", getString(R.string.set_music), Feedback.music(this), () -> { Feedback.setMusic(this, !Feedback.music(this)); Music.sync(this); render(); }), lp(0, -2, 1, 0, 0, 14, 0));
        LinearLayout r3 = box(false); r3.setGravity(Gravity.CENTER_VERTICAL);
        r3.addView(segRow("set_volume", getString(R.string.set_volume), new String[]{getString(R.string.vol_low), getString(R.string.vol_med), getString(R.string.vol_high)}, Feedback.volume(this) - 1, k -> { Feedback.setVolume(this, k + 1); Sfx.tab(this); }), lp(0, -2, 1, 0, 0, 14, 0));
        r3.addView(segRow("set_music_volume", getString(R.string.set_music_volume), new String[]{getString(R.string.vol_low), getString(R.string.vol_med), getString(R.string.vol_high)}, Feedback.musicVolume(this) - 1, k -> { Feedback.setMusicVolume(this, k + 1); Music.sync(this); }), lp(0, -2, 1, 0, 0, 0, 0));
        b2.addView(r2, lp(-1, -2, 0, 0, 0, 0, 0));
        b2.addView(r3, lp(-1, -2, 0, 8, 0, 0, 0));
        // band 4: account and data
        LinearLayout b4 = band("band_account", getString(R.string.set_account));
        boolean in = Session.hasAccount(this);
        LinearLayout r4 = box(false); r4.setGravity(Gravity.CENTER_VERTICAL);
        TextView st = tv(getString(in ? R.string.profile_signed_in : R.string.set_guest), 15, in ? 0xFF7CE6A0 : SOFT); st.setTag("set_account_state"); st.setShadowLayer(0, 0, 0, 0); r4.addView(st, lp(0, -2, 1, 0, 0, 8, 0));
        if (in) { TextView so = btn(getString(R.string.profile_sign_out), "set_sign_out", false, () -> new WzDialog(this).title(getString(R.string.profile_sign_out)).message(getString(R.string.set_sign_out_ask))
            .no(getString(R.string.stats_reset_no)).yes(getString(R.string.profile_sign_out), () -> { Session.logout(this); render(); }).show()); so.setMaxLines(2); so.setMinHeight(dp(44)); fitLabel(so); r4.addView(so, lp(0, -2, 1, 0, 0, 6, 0)); }
        TextView sts = btn(getString(R.string.stats_open), "set_open_stats", false, () -> startActivity(new android.content.Intent(this, StatsActivity.class))); sts.setMaxLines(2); sts.setMinHeight(dp(44)); fitLabel(sts); r4.addView(sts, lp(0, -2, 1, 0, 0, 6, 0));
        TextView rst = btn(getString(R.string.stats_reset), "set_reset_stats", false, () -> new WzDialog(this).title(getString(R.string.stats_reset)).message(getString(R.string.stats_reset_ask))
            .no(getString(R.string.stats_reset_no)).yes(getString(R.string.stats_reset_yes), () -> { PlayerStats.resetStats(this); android.widget.Toast.makeText(this, R.string.set_stats_cleared, android.widget.Toast.LENGTH_SHORT).show(); }).show());
        rst.setMaxLines(2); rst.setMinHeight(dp(44)); fitLabel(rst); r4.addView(rst, lp(0, -2, 1, 0, 0, 0, 0));
        b4.addView(r4, lp(-1, -2, 0, 0, 0, 0, 4));
        if (CrashLog.last(this) != null) {   // shown only after the app crashed: copy the report so the cause can be read
            TextView cr = btn("Copy last crash report", "set_copy_crash", false, () -> { ((android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(android.content.ClipData.newPlainText("crash", CrashLog.last(this))); android.widget.Toast.makeText(this, "Copied", android.widget.Toast.LENGTH_SHORT).show(); });
            cr.setTextSize(13); b4.addView(cr, lp(-2, -2, 0, 0, 0, 0, 4));
        }
        String ver = "";
        try { ver = getPackageManager().getPackageInfo(getPackageName(), 0).versionName; } catch (Exception ignored) { }
        TextView vv = tv(getString(R.string.set_version, ver == null ? "" : ver), 12, SOFT); vv.setTag("set_version"); vv.setShadowLayer(0, 0, 0, 0); vv.setGravity(Gravity.END); b4.addView(vv, lp(-1, -2, 0, 0, 0, 0, 0));
        View end = new View(this); end.setBackgroundColor(0xAAFFE27A); body.addView(end, new LinearLayout.LayoutParams(-1, Math.max(1, dp(1))));
    }

    @Override public void finish() { super.finish(); overridePendingTransition(R.anim.page_back_in, R.anim.page_out); }
}
