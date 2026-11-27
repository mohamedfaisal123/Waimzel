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
    private LinearLayout box;
    private String histGame = null, histOpp = null;
    private int histRes = Integer.MIN_VALUE;
    private int dp(float v) { return Ui.dp(this, v); }
    private Locale loc() { return getResources().getConfiguration().locale; }
    private String num(long n) { return NumberFormat.getInstance(loc()).format(n); }
    private String date(long t) { return t <= 0 ? getString(R.string.stats_never) : DateFormat.getDateInstance(DateFormat.MEDIUM, loc()).format(new Date(t)); }
    private String dateTime(long t) { return DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT, loc()).format(new Date(t)); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Look.apply(Points.skin(this));
        FrameLayout root = new FrameLayout(this); root.setBackgroundColor(0xFF14122A);
        android.graphics.Bitmap bg = Wz.asset(this, "home/bg_blur.webp", 1400);
        if (bg != null) { android.widget.ImageView iv = new android.widget.ImageView(this); iv.setImageBitmap(bg); iv.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP); root.addView(iv, new FrameLayout.LayoutParams(-1, -1)); }
        ScrollView sv = new ScrollView(this); sv.setTag("stats_scroll"); sv.setFillViewport(false);
        box = new LinearLayout(this); box.setOrientation(LinearLayout.VERTICAL); box.setTag("stats_box");
        android.graphics.Bitmap card = Wz.asset(this, "ui/card_purple.webp", 1000);
        if (card != null) { android.graphics.drawable.BitmapDrawable bd = new android.graphics.drawable.BitmapDrawable(getResources(), card); bd.setFilterBitmap(true); bd.setAlpha(230); box.setBackground(bd); }
        box.setPadding(dp(26), dp(18), dp(26), dp(18));
        FrameLayout.LayoutParams sl = new FrameLayout.LayoutParams(dp(560), -1, Gravity.CENTER_HORIZONTAL);
        sl.topMargin = dp(56); sl.bottomMargin = dp(10);
        sv.addView(box, new FrameLayout.LayoutParams(-1, -2));
        root.addView(sv, sl);
        TextView title = Wz.text(this, getString(R.string.stats_title), 24, Color.WHITE);
        FrameLayout.LayoutParams tl = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.END); tl.topMargin = dp(14); tl.rightMargin = dp(18);
        root.addView(title, tl);
        FrameLayout.LayoutParams bl = new FrameLayout.LayoutParams(dp(46), dp(42), Gravity.TOP | Gravity.START); bl.setMargins(dp(12), dp(10), 0, 0);
        root.addView(Wz.back(this), bl);
        setContentView(root);
        render();
    }

    private LinearLayout.LayoutParams row(int top) { LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-1, -2); l.topMargin = dp(top); return l; }
    private TextView head(String s) { TextView h = Wz.text(this, s, 19, 0xFFFFE27A); h.setGravity(Gravity.START); box.addView(h, row(16)); return h; }
    private TextView line(String s, String tag) { TextView t = Wz.text(this, s, 14, Color.WHITE); t.setSingleLine(false); t.setGravity(Gravity.START); if (tag != null) t.setTag(tag); box.addView(t, row(4)); return t; }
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
        box.removeAllViews();
        final Context c = this;
        PlayerStats.checkAchievements(c);
        // identity
        head(getString(R.string.stats_nickname));
        LinearLayout nr = new LinearLayout(this); nr.setOrientation(LinearLayout.HORIZONTAL); nr.setGravity(Gravity.CENTER_VERTICAL);
        EditText et = new EditText(this); et.setTag("stats_nick"); et.setSingleLine(true); et.setText(PlayerStats.nickname(c)); et.setTextColor(Color.WHITE); et.setTextSize(16);
        et.setInputType(InputType.TYPE_CLASS_TEXT); et.setBackground(Wz.panel(this, 0xCC0C1446, 0xFF6A5BD8, 12)); et.setPadding(dp(12), dp(6), dp(12), dp(6));
        nr.addView(et, new LinearLayout.LayoutParams(0, -2, 1f));
        LinearLayout.LayoutParams sb = new LinearLayout.LayoutParams(-2, -2); sb.setMarginStart(dp(8));
        nr.addView(btn(getString(R.string.stats_save), "stats_nick_save", () -> { PlayerStats.setNickname(c, et.getText().toString()); et.setText(PlayerStats.nickname(c)); Toast.makeText(c, R.string.stats_save, Toast.LENGTH_SHORT).show(); }), sb);
        box.addView(nr, row(6));
        LinearLayout ir = new LinearLayout(this); ir.setOrientation(LinearLayout.HORIZONTAL); ir.setGravity(Gravity.CENTER_VERTICAL);
        TextView idv = Wz.text(this, getString(R.string.stats_local_id, PlayerStats.playerId(c)), 14, Color.WHITE); idv.setTag("stats_id"); idv.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        ir.addView(idv, new LinearLayout.LayoutParams(0, -2, 1f));
        ir.addView(btn(getString(R.string.stats_copy), "stats_copy", () -> {
            ClipboardManager cm = (ClipboardManager) c.getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("id", PlayerStats.playerId(c)));
            Toast.makeText(c, R.string.stats_copied, Toast.LENGTH_SHORT).show();
        }), new LinearLayout.LayoutParams(-2, -2));
        box.addView(ir, row(8));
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

        // overall + per game
        head(getString(R.string.stats_overall));
        long[] o = PlayerStats.overall(c);
        line(o[0] == 0 ? getString(R.string.stats_none) : getString(R.string.stats_line, (int) o[0], (int) o[1], (int) o[2], (int) o[3]) + "  -  " + getString(R.string.stats_winrate, rate(o)) + "  -  " + getString(R.string.stats_playtime, time(o[6])), "stats_overall");
        for (String g : PlayerStats.GAMES) {
            long[] x = PlayerStats.game(c, g);
            TextView gh = Wz.text(this, gameName(g), 16, 0xFFFFE27A); box.addView(gh, row(10));
            line(x[0] == 0 ? getString(R.string.stats_none) : getString(R.string.stats_line, (int) x[0], (int) x[1], (int) x[2], (int) x[3]) + "  -  " + getString(R.string.stats_winrate, rate(x)), "stats_game_" + g);
            if (x[0] > 0) line(getString(R.string.stats_streak, (int) x[4], (int) x[5]) + "  -  " + getString(R.string.stats_playtime, time(x[6])), "stats_streak_" + g);
        }

        // progress
        head(getString(R.string.stats_progress));
        line(getString(R.string.stats_balances, Points.balance(c), Wallet.coins(c), Wallet.diamonds(c)), "stats_balances");
        line(getString(R.string.stats_lifetime, Wallet.lifetimeCoins(c), Wallet.lifetimeDiamonds(c)), "stats_lifetime");

        // achievements
        head(getString(R.string.stats_achievements, PlayerStats.unlockedCount(c), PlayerStats.ACHS.length));
        for (PlayerStats.Ach a : PlayerStats.ACHS) {
            int p = Math.min(a.target, PlayerStats.progress(c, a.id)); long u = PlayerStats.unlockedAt(c, a.id);
            TextView t = line(getString(R.string.stats_ach_line, getString(a.nameRes), u > 0 ? a.target : p, a.target) + (u > 0 ? "  -  " + getString(R.string.stats_unlocked_on, date(u)) : ""), "ach_" + a.id);
            t.setAlpha(u > 0 ? 1f : 0.65f);
            TextView d = Wz.text(this, getString(a.descRes), 11, 0xFFD6CCFF); d.setGravity(Gravity.START); box.addView(d, row(0));
        }

        // collection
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

        // history
        head(getString(R.string.stats_history));
        LinearLayout fr = new LinearLayout(this); fr.setOrientation(LinearLayout.HORIZONTAL);
        addFilter(fr, R.string.stats_filter_all, "f_all", () -> { histGame = null; histOpp = null; histRes = Integer.MIN_VALUE; });
        addFilter(fr, R.string.stats_filter_win, "f_win", () -> histRes = PlayerStats.WIN);
        addFilter(fr, R.string.stats_filter_loss, "f_loss", () -> histRes = PlayerStats.LOSS);
        addFilter(fr, R.string.stats_filter_draw, "f_draw", () -> histRes = PlayerStats.DRAW);
        box.addView(fr, row(6));
        LinearLayout fr2 = new LinearLayout(this); fr2.setOrientation(LinearLayout.HORIZONTAL);
        addFilter(fr2, R.string.stats_game_aftermove, "f_g1", () -> histGame = "aftermove");
        addFilter(fr2, R.string.stats_game_wallwar, "f_g2", () -> histGame = "wallwar");
        addFilter(fr2, R.string.stats_filter_ai, "f_ai", () -> histOpp = PlayerStats.VS_AI);
        addFilter(fr2, R.string.stats_filter_human, "f_human", () -> histOpp = PlayerStats.VS_HUMAN);
        box.addView(fr2, row(6));
        List<PlayerStats.Rec> h = PlayerStats.history(c, histGame, histRes, histOpp);
        if (h.isEmpty()) line(getString(R.string.stats_hist_empty), "stats_hist_empty");
        for (int i = 0; i < Math.min(30, h.size()); i++) {
            PlayerStats.Rec r = h.get(i);
            String res = getString(r.result == PlayerStats.WIN ? R.string.stats_result_win : r.result == PlayerStats.LOSS ? R.string.stats_result_loss : R.string.stats_result_draw);
            String opp = PlayerStats.VS_AI.equals(r.opponent) ? getString(R.string.stats_vs_ai, aiName(Math.max(1, Math.min(3, r.ai)))) : getString(R.string.stats_vs_human);
            line(getString(R.string.stats_hist_line, res, gameName(r.game), opp + " / " + modeName(r.mode), dateTime(r.at) + " / " + time(r.durationMs)), "hist_" + i);
        }

        // reset
        TextView rs = btn(getString(R.string.stats_reset), "stats_reset", () -> Overlay.show(this, getString(R.string.stats_reset), getString(R.string.stats_reset_ask),
            R.string.stats_reset_yes, () -> { PlayerStats.resetStats(c); render(); }, R.string.stats_reset_no, null));
        box.addView(rs, row(18));
    }

    private void addFilter(LinearLayout parent, int label, String tag, Runnable set) {
        TextView t = btn(getString(label), tag, () -> { set.run(); render(); });
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(0, -2, 1f); l.setMarginEnd(dp(6)); parent.addView(t, l);
    }

    @Override public void finish() { super.finish(); overridePendingTransition(R.anim.page_back_in, R.anim.page_out); }
}
