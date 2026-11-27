package com.aftermove.game;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Color;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.text.DateFormat;
import java.text.NumberFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Offline player record screen: identity, overall and per-game stats, progress, achievements, collection, computer and mode stats,
 * match history with filters, and a safe statistics reset. Reads only {@link PlayerStats}, {@link Account}, {@link Wallet}, {@link Points}
 * and {@link Outfits}. Same cards and buttons as the Profile page; no new visual style.
 */
public class StatsActivity extends BaseActivity {
    private String histGame = null, histOpp = null;
    private int histRes = Integer.MIN_VALUE;
    private int dp(float v) { return Ui.dp(this, v); }
    private Locale loc() { return getResources().getConfiguration().locale; }
    private String num(long n) { return NumberFormat.getInstance(loc()).format(n); }
    private String date(long t) { return t <= 0 ? getString(R.string.stats_never) : DateFormat.getDateInstance(DateFormat.MEDIUM, loc()).format(new Date(t)); }
    private String dateTime(long t) { return DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT, loc()).format(new Date(t)); }

    private LinearLayout cardRow, cur;
    private android.widget.HorizontalScrollView hs;
    private HomeShapes.RefLayout chrome;
    private View backV;
    private TextView coinsTv, gemsTv;
    private void ar(View v, float x, float y, float w, float h) { chrome.addRef(v, x, y, w, h, HomeShapes.RefLayout.LEFT, 1.104f, HomeShapes.RefLayout.CHROME); }
    private android.graphics.Bitmap homeAsset(String n) { try (java.io.InputStream in = getAssets().open("home/" + n)) { return android.graphics.BitmapFactory.decodeStream(in); } catch (Exception e) { return null; } }
    private android.widget.ImageView refImg(String n) { android.widget.ImageView v = new android.widget.ImageView(this); v.setImageBitmap(homeAsset(n)); v.setScaleType(android.widget.ImageView.ScaleType.FIT_XY); return v; }
    @Override protected boolean padForSystemBars() { return false; }
    @Override protected void onBarsChanged() {
        if (chrome == null) return;
        float d = getResources().getDisplayMetrics().density;
        FrameLayout.LayoutParams bl = (FrameLayout.LayoutParams) backV.getLayoutParams(); int lm = bars[0] + Math.round(12.5f * d), tm = bars[1] + dp(10);
        if (bl.leftMargin != lm || bl.topMargin != tm) { bl.leftMargin = lm; bl.topMargin = tm; backV.setLayoutParams(bl); }
        hs.setPadding(bars[0], 0, bars[2], 0);
        chrome.setInsets(bars[0] + Math.round(12.5f * d), bars[1], bars[2] + Math.round(10f * d), bars[3]);
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Look.apply(Points.skin(this));
        FrameLayout root = new FrameLayout(this); root.setBackgroundColor(0xFF14122A);
        android.graphics.Bitmap bg = Wz.asset(this, "home/bg_blur.webp", 1400);
        if (bg != null) { android.widget.ImageView iv = new android.widget.ImageView(this); iv.setImageBitmap(bg); iv.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP); root.addView(iv, new FrameLayout.LayoutParams(-1, -1)); }
        float d = getResources().getDisplayMetrics().density;
        TextView title = Wz.text(this, getString(R.string.stats_title), 24, Color.WHITE);
        FrameLayout.LayoutParams tl = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.END); tl.topMargin = dp(18); tl.setMarginEnd(Math.round(10f * d) + dp(8));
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
        hs = new android.widget.HorizontalScrollView(this); hs.setHorizontalScrollBarEnabled(false); hs.setTag("stats_scroll"); hs.setClipToPadding(false);
        cardRow = new LinearLayout(this); cardRow.setOrientation(LinearLayout.HORIZONTAL); cardRow.setGravity(Gravity.CENTER_VERTICAL); cardRow.setPadding(dp(16), 0, dp(16), 0); cardRow.setTag("stats_row");
        hs.addView(cardRow, new FrameLayout.LayoutParams(-2, -1));
        FrameLayout.LayoutParams hl = new FrameLayout.LayoutParams(-1, dp(282), Gravity.BOTTOM); hl.bottomMargin = dp(12);
        root.addView(hs, hl);
        setContentView(root);
        onBarsChanged();
        render();
    }

    /** Starts one card (the same purple card art as the Shop and Rewards) and makes it the target of head/line. */
    private LinearLayout card(String tag, int widthDp) {
        ScrollView sv = new ScrollView(this); sv.setVerticalScrollBarEnabled(false); sv.setTag(tag);
        LinearLayout c = new LinearLayout(this); c.setOrientation(LinearLayout.VERTICAL); c.setTag(tag + "_body");
        sv.addView(c, new FrameLayout.LayoutParams(-1, -2));
        android.graphics.drawable.BitmapDrawable bd = new android.graphics.drawable.BitmapDrawable(getResources(), Wz.asset(this, "ui/card_purple.webp", 400));
        bd.setFilterBitmap(true); bd.setAlpha(204); sv.setBackground(bd); sv.setPadding(dp(16), dp(14), dp(16), dp(14)); sv.setClipToPadding(true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(widthDp), dp(274)); lp.setMargins(dp(7), 0, dp(7), 0);
        cardRow.addView(sv, lp);
        cur = c; return c;
    }

    private LinearLayout.LayoutParams row(int top) { LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-1, -2); l.topMargin = dp(top); return l; }
    private TextView head(String s) { TextView h = Wz.text(this, s, 19, 0xFFFFE27A); h.setGravity(Gravity.START); cur.addView(h, row(10)); return h; }
    private TextView line(String s, String tag) { TextView t = Wz.text(this, s, 14, Color.WHITE); t.setSingleLine(false); t.setGravity(Gravity.START); if (tag != null) t.setTag(tag); cur.addView(t, row(3)); return t; }
    private TextView btn(String label, String tag, Runnable r) {
        TextView v = Wz.text(this, label, 15, Color.WHITE); v.setTag(tag); v.setGravity(Gravity.CENTER); v.setShadowLayer(0, 0, 0, 0);
        v.setBackground(Wz.button(this, Wz.PURPLE, Wz.PURPLE_D, 0xFF241060, 14)); v.setPadding(dp(12), dp(6), dp(12), dp(8));
        v.setClickable(true); v.setOnClickListener(x -> r.run()); return v;
    }
    private String gameName(String g) { return getString("wallwar".equals(g) ? R.string.stats_game_wallwar : R.string.stats_game_aftermove); }
    private String rate(long[] g) { int w = PlayerStats.winRate(g); return w < 0 ? "-" : NumberFormat.getPercentInstance(loc()).format(w / 100.0); }
    private String time(long ms) { long m = ms / 60000; return m >= 60 ? (m / 60) + ":" + String.format(Locale.US, "%02d", m % 60) + " h" : m + " min"; }
    private String aiName(int l) { return getString(l == 1 ? R.string.stats_ai_easy : l == 2 ? R.string.stats_ai_medium : R.string.stats_ai_hard); }
    private String modeName(String m) {
        return getString(PlayerStats.BLUETOOTH.equals(m) ? R.string.stats_mode_bluetooth : PlayerStats.INVITE.equals(m) ? R.string.stats_mode_invite
            : PlayerStats.RANDOM.equals(m) ? R.string.stats_mode_random : R.string.stats_mode_local);
    }

    private void render() {
        int keep = hs.getScrollX(); cardRow.removeAllViews(); coinsTv.setText(String.valueOf(Wallet.coins(this))); gemsTv.setText(String.valueOf(Wallet.diamonds(this)));
        final Context c = this;
        PlayerStats.checkAchievements(c);
        // card 1: identity
        card("card_id", 330);
        head(getString(R.string.stats_nickname));
        LinearLayout nr = new LinearLayout(this); nr.setOrientation(LinearLayout.HORIZONTAL); nr.setGravity(Gravity.CENTER_VERTICAL);
        EditText et = new EditText(this); et.setTag("stats_nick"); et.setSingleLine(true); et.setText(PlayerStats.nickname(c)); et.setTextColor(Color.WHITE); et.setTextSize(16);
        et.setInputType(InputType.TYPE_CLASS_TEXT); et.setBackground(Wz.panel(this, 0xCC0C1446, 0xFF6A5BD8, 12)); et.setPadding(dp(12), dp(6), dp(12), dp(6));
        nr.addView(et, new LinearLayout.LayoutParams(0, -2, 1f));
        LinearLayout.LayoutParams sb = new LinearLayout.LayoutParams(-2, -2); sb.setMarginStart(dp(8));
        nr.addView(btn(getString(R.string.stats_save), "stats_nick_save", () -> { PlayerStats.setNickname(c, et.getText().toString()); et.setText(PlayerStats.nickname(c)); Toast.makeText(c, R.string.stats_save, Toast.LENGTH_SHORT).show(); }), sb);
        cur.addView(nr, row(6));
        LinearLayout ir = new LinearLayout(this); ir.setOrientation(LinearLayout.HORIZONTAL); ir.setGravity(Gravity.CENTER_VERTICAL);
        TextView idv = Wz.text(this, getString(R.string.stats_local_id, PlayerStats.playerId(c)), 14, Color.WHITE); idv.setTag("stats_id"); idv.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        ir.addView(idv, new LinearLayout.LayoutParams(0, -2, 1f));
        ir.addView(btn(getString(R.string.stats_copy), "stats_copy", () -> {
            ClipboardManager cm = (ClipboardManager) c.getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("id", PlayerStats.playerId(c)));
            Toast.makeText(c, R.string.stats_copied, Toast.LENGTH_SHORT).show();
        }), new LinearLayout.LayoutParams(-2, -2));
        cur.addView(ir, row(8));
        line(getString(R.string.stats_id_note), "stats_id_note").setTextSize(11);
        int lv = Account.level(c);
        line(getString(R.string.stats_level_xp, lv, Account.xpInLevel(c), Account.need(lv), Account.totalXp(c)), "stats_level");
        PlayerStats.Ach at = PlayerStats.activeTitle(c);
        TextView tt = line(getString(R.string.stats_title_label, at == null ? getString(R.string.stats_no_title) : getString(at.titleRes)), "stats_title_line");
        if (PlayerStats.titlesEarned(c).size() > 1) {
            tt.setClickable(true); tt.setText(tt.getText() + "  (" + getString(R.string.stats_tap_title) + ")");
            tt.setOnClickListener(x -> {
                List<PlayerStats.Ach> e = PlayerStats.titlesEarned(c); PlayerStats.Ach cur = PlayerStats.activeTitle(c); int i = 0;
                for (int k = 0; k < e.size(); k++) if (cur != null && e.get(k).id.equals(cur.id)) i = k;
                PlayerStats.setActiveTitle(c, e.get((i + 1) % e.size()).id); render();
            });
        }
        String fav = PlayerStats.favoriteGame(c);
        TextView fv = line(fav.isEmpty() ? getString(R.string.stats_favorite_none) : getString(R.string.stats_favorite, gameName(fav)), "stats_fav");
        fv.setClickable(true);
        fv.setOnClickListener(x -> { String cur = PlayerStats.favoriteGame(c); int i = -1; for (int k = 0; k < PlayerStats.GAMES.length; k++) if (PlayerStats.GAMES[k].equals(cur)) i = k; PlayerStats.setFavoriteGame(c, PlayerStats.GAMES[(i + 1) % PlayerStats.GAMES.length]); render(); });
        line(getString(R.string.stats_joined, date(PlayerStats.createdAt(c))) + "  -  " + getString(R.string.stats_last_played, date(PlayerStats.lastPlayed(c))), "stats_dates");
        line(getString(R.string.stats_guest), "stats_status");

        // card 2: overall and per game
        card("card_overall", 300);
        head(getString(R.string.stats_overall));
        long[] o = PlayerStats.overall(c);
        line(o[0] == 0 ? getString(R.string.stats_none) : getString(R.string.stats_line, (int) o[0], (int) o[1], (int) o[2], (int) o[3]) + "  -  " + getString(R.string.stats_winrate, rate(o)) + "  -  " + getString(R.string.stats_playtime, time(o[6])), "stats_overall");
        for (String g : PlayerStats.GAMES) {
            long[] x = PlayerStats.game(c, g);
            TextView gh = Wz.text(this, gameName(g), 16, 0xFFFFE27A); cur.addView(gh, row(10));
            line(x[0] == 0 ? getString(R.string.stats_none) : getString(R.string.stats_line, (int) x[0], (int) x[1], (int) x[2], (int) x[3]) + "  -  " + getString(R.string.stats_winrate, rate(x)), "stats_game_" + g);
            if (x[0] > 0) line(getString(R.string.stats_streak, (int) x[4], (int) x[5]) + "  -  " + getString(R.string.stats_playtime, time(x[6])), "stats_streak_" + g);
        }

        // card 3: progress, collection, computer, modes
        card("card_progress", 300);
        head(getString(R.string.stats_progress));
        line(getString(R.string.stats_balances, Points.balance(c), Wallet.coins(c), Wallet.diamonds(c)), "stats_balances");
        line(getString(R.string.stats_lifetime, Wallet.lifetimeCoins(c), Wallet.lifetimeDiamonds(c)), "stats_lifetime");

        // card 4: achievements
        card("card_ach", 320);
        head(getString(R.string.stats_achievements, PlayerStats.unlockedCount(c), PlayerStats.ACHS.length));
        for (PlayerStats.Ach a : PlayerStats.ACHS) {
            int p = Math.min(a.target, PlayerStats.progress(c, a.id)); long u = PlayerStats.unlockedAt(c, a.id);
            TextView t = line(getString(R.string.stats_ach_line, getString(a.nameRes), u > 0 ? a.target : p, a.target) + (u > 0 ? "  -  " + getString(R.string.stats_unlocked_on, date(u)) : ""), "ach_" + a.id);
            t.setAlpha(u > 0 ? 1f : 0.65f);
            TextView d = Wz.text(this, getString(a.descRes), 11, 0xFFD6CCFF); d.setGravity(Gravity.START); cur.addView(d, row(0));
        }

        // collection (card 3)
        cur = (LinearLayout) cardRow.findViewWithTag("card_progress_body");
        head(getString(R.string.stats_collection));
        line(getString(R.string.stats_outfits, PlayerStats.outfitsOwned(c), PlayerStats.outfitsTotal()), "stats_outfits");

        // computer
        head(getString(R.string.stats_ai));
        for (int l = 1; l <= 3; l++) { int[] a = PlayerStats.ai(c, l); line(getString(R.string.stats_ai_line, aiName(l), a[0], a[1]), "stats_ai_" + l); }
        int hb = PlayerStats.hardestAiBeaten(c);
        line(getString(R.string.stats_ai_hardest, hb == 0 ? getString(R.string.stats_ai_none) : aiName(hb)), "stats_ai_hardest");

        // modes (online modes show only when real matches were played)
        head(getString(R.string.stats_modes));
        for (String m : new String[]{PlayerStats.LOCAL, PlayerStats.BLUETOOTH, PlayerStats.INVITE, PlayerStats.RANDOM}) {
            int[] a = PlayerStats.mode(c, m);
            if (a[0] == 0 && !PlayerStats.LOCAL.equals(m) && !PlayerStats.BLUETOOTH.equals(m)) continue;
            line(getString(R.string.stats_mode_line, modeName(m), a[0], a[1]), "stats_mode_" + m);
        }

        // card 5: history
        card("card_hist", 360);
        head(getString(R.string.stats_history));
        LinearLayout fr = new LinearLayout(this); fr.setOrientation(LinearLayout.HORIZONTAL);
        addFilter(fr, R.string.stats_filter_all, "f_all", () -> { histGame = null; histOpp = null; histRes = Integer.MIN_VALUE; });
        addFilter(fr, R.string.stats_filter_win, "f_win", () -> histRes = PlayerStats.WIN);
        addFilter(fr, R.string.stats_filter_loss, "f_loss", () -> histRes = PlayerStats.LOSS);
        addFilter(fr, R.string.stats_filter_draw, "f_draw", () -> histRes = PlayerStats.DRAW);
        cur.addView(fr, row(6));
        LinearLayout fr2 = new LinearLayout(this); fr2.setOrientation(LinearLayout.HORIZONTAL);
        addFilter(fr2, R.string.stats_game_aftermove, "f_g1", () -> histGame = "aftermove");
        addFilter(fr2, R.string.stats_game_wallwar, "f_g2", () -> histGame = "wallwar");
        addFilter(fr2, R.string.stats_filter_ai, "f_ai", () -> histOpp = PlayerStats.VS_AI);
        addFilter(fr2, R.string.stats_filter_human, "f_human", () -> histOpp = PlayerStats.VS_HUMAN);
        cur.addView(fr2, row(6));
        List<PlayerStats.Rec> h = PlayerStats.history(c, histGame, histRes, histOpp);
        if (h.isEmpty()) line(getString(R.string.stats_hist_empty), "stats_hist_empty");
        for (int i = 0; i < Math.min(30, h.size()); i++) {
            PlayerStats.Rec r = h.get(i);
            String res = getString(r.result == PlayerStats.WIN ? R.string.stats_result_win : r.result == PlayerStats.LOSS ? R.string.stats_result_loss : R.string.stats_result_draw);
            String opp = PlayerStats.VS_AI.equals(r.opponent) ? getString(R.string.stats_vs_ai, aiName(Math.max(1, Math.min(3, r.ai)))) : getString(R.string.stats_vs_human);
            line(getString(R.string.stats_hist_line, res, gameName(r.game), opp + " / " + modeName(r.mode), dateTime(r.at) + " / " + time(r.durationMs)), "hist_" + i);
        }

        // reset sits at the end of the history card
        TextView rs = btn(getString(R.string.stats_reset), "stats_reset", () -> Overlay.show(this, getString(R.string.stats_reset), getString(R.string.stats_reset_ask),
            R.string.stats_reset_yes, () -> { PlayerStats.resetStats(c); render(); }, R.string.stats_reset_no, null));
        cur.addView(rs, row(14));
        final int k2 = keep; hs.post(() -> hs.scrollTo(k2, 0));
    }

    private void addFilter(LinearLayout parent, int label, String tag, Runnable set) {
        TextView t = btn(getString(label), tag, () -> { set.run(); render(); });
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(0, -2, 1f); l.setMarginEnd(dp(6)); parent.addView(t, l);
    }

    @Override public void finish() { super.finish(); overridePendingTransition(R.anim.page_back_in, R.anim.page_out); }
}
