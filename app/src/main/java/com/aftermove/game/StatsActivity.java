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
import android.widget.ImageView;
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
public class StatsActivity extends BaseActivity implements WzDialog.OverPage {
    private String histGame = null, histOpp = null;
    private int histRes = Integer.MIN_VALUE;
    private int dp(float v) { return Ui.dp(this, v); }
    private Locale loc() { return getResources().getConfiguration().locale; }
    private String num(long n) { return NumberFormat.getInstance(loc()).format(n); }
    private String date(long t) { return t <= 0 ? getString(R.string.stats_never) : DateFormat.getDateInstance(DateFormat.MEDIUM, loc()).format(new Date(t)); }
    private String dateTime(long t) { return DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT, loc()).format(new Date(t)); }


    private int tab = 0, gameSel = 0; private boolean editing;
    private org.json.JSONObject prof, friendsData;   // the server's profile of this player and the friend lists; null until loaded
    private HomeShapes.RefLayout chrome;
    private LinearLayout body;
    private View backV, titleV;
    private TextView coinsTv, gemsTv;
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
        if (!Session.hasAccount(this)) { startActivity(new android.content.Intent(this, ProfileActivity.class)); finish(); return; }
        Look.apply(Points.skin(this));
        FrameLayout root = new FrameLayout(this); root.setBackgroundColor(0xFF14122A);
        android.graphics.Bitmap bg = Wz.asset(this, "home/bg_blur.webp", 1400);
        if (bg != null) { ImageView iv = new ImageView(this); iv.setImageBitmap(bg); iv.setScaleType(ImageView.ScaleType.CENTER_CROP); root.addView(iv, new FrameLayout.LayoutParams(-1, -1)); }
        float d = getResources().getDisplayMetrics().density;
        TextView title = Wz.text(this, getString(R.string.stats_title), 26, GOLD);
        View back = Wz.back(this); backV = back; titleV = title;
        Wz.toolbar(this, root, title, back);
        final float S = getResources().getDisplayMetrics().heightPixels / 720f;
        chrome = new HomeShapes.RefLayout(this); chrome.setTag("chrome");
        coinsTv = new TextView(this); gemsTv = new TextView(this);
        root.addView(chrome, new FrameLayout.LayoutParams(-1, -1));
        body = new LinearLayout(this); body.setOrientation(LinearLayout.HORIZONTAL); body.setTag("stats_body");
        FrameLayout.LayoutParams hl = new FrameLayout.LayoutParams(-1, -1); hl.topMargin = Math.round(80 * S); hl.bottomMargin = dp(10);
        root.addView(body, hl);
        setContentView(root);
        onBarsChanged();
        render();
        loadProfile();
    }

    void setDataForTest(org.json.JSONObject p, org.json.JSONObject f, int tabNo) { prof = p; friendsData = f; tab = tabNo; render(); }
    /** Reads the player's server profile (username, avatar) and the friend lists, then redraws. */
    private void loadProfile() {
        CloudAuth.call(this, "GET", "/acct/profile", null, true, false, (ok, err, r) -> { if (ok && !isFinishing()) { prof = r; render(); } });
        CloudAuth.call(this, "GET", "/acct/friends", null, true, false, (ok, err, r) -> { if (ok && !isFinishing()) { friendsData = r; if (tab == 5) render(); } });
    }
    private String shownName() { String u = prof == null ? "" : prof.optString("username"); return u.isEmpty() ? PlayerStats.nickname(this) : u; }
    private int myAvatar() { return prof == null ? Outfits.current(this) : (prof.optString("username").isEmpty() && prof.optInt("avatar") == 0 ? Outfits.current(this) : prof.optInt("avatar")); }

    /** Back from another screen, or first open after a sign-in: take the server's credits and show the newest balance and numbers at once. */
    private boolean shownOnce;
    @Override protected void onResume() {
        super.onResume();
        if (coinsTv == null || !Session.hasAccount(this)) return;
        if (shownOnce) render();   // coming back from another screen: the balance may have changed there
        shownOnce = true;
        CloudAuth.pullAsync(this, () -> { if (!isFinishing()) render(); });
    }

    // ---- small view helpers
    private LinearLayout.LayoutParams lp(int w, int h, float wt, int l, int t, int r, int b) { LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h, wt); p.setMargins(dp(l), dp(t), dp(r), dp(b)); p.setMarginStart(dp(l)); p.setMarginEnd(dp(r)); return p; }   // start/end, so the gap stays on the correct side in right-to-left
    private LinearLayout box(boolean vertical) { LinearLayout l = new LinearLayout(this); l.setOrientation(vertical ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL); return l; }
    private TextView tv(String s, float sp, int color) { TextView t = Wz.text(this, s, sp, color); t.setGravity(Gravity.START); t.setSingleLine(false); return t; }
    private void cardBg(View v, int padDp) {
        android.graphics.drawable.BitmapDrawable bd = new android.graphics.drawable.BitmapDrawable(getResources(), Wz.asset(this, "ui/card_purple.webp", 400));
        v.setBackground(null); v.setPadding(dp(padDp), dp(padDp), dp(padDp), dp(padDp));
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
        LinearLayout t = box(true); t.setGravity(Gravity.CENTER); t.setPadding(dp(6), dp(5), dp(6), dp(6));
        TextView v = Wz.text(this, value, valueSp, Color.WHITE); v.setGravity(Gravity.CENTER); v.setSingleLine(true); if (tag != null) v.setTag(tag);
        TextView l = Wz.text(this, label, 13, SOFT); l.setGravity(Gravity.CENTER); l.setSingleLine(true); l.setShadowLayer(0, 0, 0, 0);
        t.addView(v, new LinearLayout.LayoutParams(-2, -2)); t.addView(l, lp(-2, -2, 0, 0, 2, 0, 0));
        return t;
    }

    private String gameName(String g) { return getString(R.string.stats_game_wallwar); }
    private String rate(long[] g) { int w = PlayerStats.winRate(g); return w < 0 ? "-" : NumberFormat.getPercentInstance(loc()).format(w / 100.0); }
    private String time(long ms) { long m = ms / 60000; return m >= 60 ? (m / 60) + "h " + (m % 60) + "m" : m + " min"; }
    private String aiName(int l) { return getString(l == 1 ? R.string.stats_ai_easy : l == 2 ? R.string.stats_ai_medium : R.string.stats_ai_hard); }
    private String nMatches(int n) { return getResources().getQuantityString(R.plurals.stats_matches_n, n, n); }
    private String nWins(int n) { return getResources().getQuantityString(R.plurals.stats_wins_n, n, n); }
    private String bidi(String s) { return android.text.BidiFormatter.getInstance(loc()).unicodeWrap(s); }
    private String modeName(String m) {
        return getString(PlayerStats.BLUETOOTH.equals(m) ? R.string.stats_mode_bluetooth : PlayerStats.INVITE.equals(m) ? R.string.stats_mode_invite
            : PlayerStats.RANDOM.equals(m) ? R.string.stats_mode_random : R.string.stats_mode_local);
    }
    private String oppText(PlayerStats.Rec r) {
        return (PlayerStats.VS_AI.equals(r.opponent) ? getString(R.string.stats_vs_ai, aiName(Math.max(1, Math.min(3, r.ai)))) : getString(R.string.stats_vs_human)) + " / " + modeName(r.mode);
    }

    private void render() {
        if (coinsTv.getParent() instanceof android.view.ViewGroup) ((android.view.ViewGroup) coinsTv.getParent()).removeView(coinsTv);
        if (gemsTv.getParent() instanceof android.view.ViewGroup) ((android.view.ViewGroup) gemsTv.getParent()).removeView(gemsTv);
        PlayerStats.checkAchievements(this);
        body.removeAllViews();
        View left = buildLeft();
        body.addView(left, lp(0, -1, 28, 0, 0, 6, 0));
        LinearLayout right = box(true); right.setTag("stats_right");
        body.addView(right, lp(0, -1, 72, 6, 0, 0, 0));
        LinearLayout tabs = box(false); tabs.setTag("stats_tabs");
        int[] names = {R.string.stats_tab_overview, R.string.stats_tab_games, R.string.stats_tab_achievements, R.string.stats_tab_history, R.string.stats_tab_levels, R.string.prof_tab_friends, R.string.prof_tab_settings};
        String[] tags = {"tab_overview", "tab_games", "tab_achievements", "tab_history", "tab_levels", "tab_friends", "tab_settings"};
        for (int i = 0; i < 7; i++) {
            final int k = i; LinearLayout cell = box(true); cell.setGravity(Gravity.CENTER_HORIZONTAL);
            TextView t = Wz.text(this, getString(names[i]), 12, tab == i ? GOLD : SOFT); t.setTag(tags[i]); t.setGravity(Gravity.CENTER); t.setSingleLine(true); t.setClickable(true); t.setOnClickListener(x -> { tab = k; render(); });
            t.setPadding(dp(8), 0, dp(8), 0);
            cell.addView(t, lp(-2, 0, 1, 0, 0, 0, 0));
            View ul = new View(this); ul.setBackgroundColor(tab == i ? GOLD : 0x33FFFFFF); cell.addView(ul, lp(-1, Math.max(2, dp(2)), 0, 0, 2, 0, 0));
            tabs.addView(cell, lp(-2, -1, 0, 3, 0, 3, 0));
        }
        android.widget.HorizontalScrollView tsv = new android.widget.HorizontalScrollView(this); tsv.setHorizontalScrollBarEnabled(false); tsv.setTag("stats_tabs_scroll"); tsv.setFillViewport(true);
        tsv.addView(tabs, new FrameLayout.LayoutParams(-2, -1));
        right.addView(tsv, lp(-1, dp(34), 0, 0, 0, 0, 7));
        View content = tab == 0 ? buildOverview() : tab == 1 ? buildGames() : tab == 2 ? buildAchievements() : tab == 3 ? buildHistory() : tab == 4 ? buildLevels() : tab == 5 ? buildFriends() : buildSettingsTab();
        right.addView(content, lp(-1, 0, 1, 0, 0, 0, 0));
    }

    // ---- left column: always visible player card
    private View buildLeft() {
        final Context c = this;
        LinearLayout col = box(true); col.setTag("card_id"); cardBg(col, 12); col.setGravity(Gravity.CENTER_HORIZONTAL);
        BoyView boy = new BoyView(this); boy.setTag("stats_boy"); boy.setOutfit(Outfits.current(this));
        LinearLayout hd = box(false); hd.setGravity(Gravity.CENTER); hd.setTag("profile_header");
        hd.addView(Avatar.view(this, myAvatar(), 56), lp(dp(56), dp(56), 0, 0, 0, 0, 0));
        col.addView(hd, lp(-1, -2, 0, 0, 0, 0, 4));
        col.addView(boy, lp(-1, dp(150), 0, 0, 0, 0, 2));
        LinearLayout nr = box(false); nr.setGravity(Gravity.CENTER);
        if (editing) {
            EditText et = new EditText(this); et.setTag("stats_nick"); et.setSingleLine(true); et.setText(shownName()); et.setTextColor(Color.WHITE); et.setTextSize(15);
            et.setInputType(InputType.TYPE_CLASS_TEXT); et.setBackground(Wz.panel(this, 0xCC0C1446, 0xFF6A5BD8, 12)); et.setPadding(dp(10), dp(4), dp(10), dp(4));
            nr.addView(et, lp(0, -2, 1, 0, 0, 4, 0));
            nr.addView(btn(getString(R.string.stats_save), "stats_nick_save", true, () -> saveName(et.getText().toString())), lp(-2, -2, 0, 0, 0, 0, 0));
        } else {
            TextView nm = Wz.text(this, shownName(), 18, Color.WHITE); nm.setTag("stats_name"); nm.setSingleLine(true); nm.setEllipsize(android.text.TextUtils.TruncateAt.END); nm.setGravity(Gravity.CENTER);
            nr.addView(nm, lp(-2, -2, 0, 0, 0, 0, 0));
            ImageView ed = new ImageView(this); ed.setImageResource(android.R.drawable.ic_menu_edit); ed.setColorFilter(GOLD); ed.setTag("stats_edit"); ed.setContentDescription(getString(R.string.stats_nickname));
            ed.setOnClickListener(x -> { editing = true; render(); });
            nr.addView(ed, lp(dp(22), dp(22), 0, 6, 0, 0, 0));
        }
        col.addView(nr, lp(-1, -2, 0, 0, 0, 0, 2));
        int lv = Level.level(c);
        TextView lt = Wz.text(this, getString(R.string.box_title_level, lv, getString(Level.titleRes(lv))), 14, GOLD);
        lt.setTag("stats_level"); lt.setGravity(Gravity.CENTER); lt.setSingleLine(true);
        col.addView(lt, lp(-1, -2, 0, 0, 0, 0, 3));
        int xp = Math.round(Level.fraction(c) * 1000), need = 1000;
        FrameLayout barF = new FrameLayout(this); barF.setTag("stats_xpbar"); barF.setBackground(Wz.panel(this, 0xCC0C1446, 0xFF6A5BD8, 9));
        LinearLayout bar = box(false); bar.setPadding(dp(2), dp(2), dp(2), dp(2));
        View fillV = new View(this); fillV.setBackground(Wz.fill(this, 0xFFFFD34D, 0xFFE59A12, 7));
        bar.addView(fillV, lp(0, -1, Math.max(0.001f, xp), 0, 0, 0, 0)); bar.addView(new View(this), lp(0, -1, Math.max(0.001f, need - xp), 0, 0, 0, 0));
        barF.addView(bar, new FrameLayout.LayoutParams(-1, -1));
        
        col.addView(barF, lp(-1, dp(18), 0, 0, 0, 0, 4));
        LinearLayout wal = box(false); wal.setGravity(Gravity.CENTER); wal.setTag("stats_wallet");
        ImageView ci = refImg("refcoin.webp"); wal.addView(ci, lp(dp(22), dp(22), 0, 0, 0, 4, 0));
        coinsTv.setTextColor(Color.WHITE); coinsTv.setTextSize(15); coinsTv.setTag("coins"); coinsTv.setTypeface(android.graphics.Typeface.create("sans-serif-rounded", android.graphics.Typeface.BOLD)); coinsTv.setText(String.valueOf(Wallet.coins(c))); wal.addView(coinsTv, lp(-2, -2, 0, 0, 0, 0, 0));
        View dv = new View(this); dv.setBackgroundColor(0x66FFFFFF); wal.addView(dv, lp(Math.max(1, dp(1)), dp(16), 0, 10, 0, 10, 0));
        ImageView gi = refImg("refgem.webp"); wal.addView(gi, lp(dp(22), dp(22), 0, 0, 0, 4, 0));
        gemsTv.setTextColor(Color.WHITE); gemsTv.setTextSize(15); gemsTv.setTag("diamonds"); gemsTv.setTypeface(android.graphics.Typeface.create("sans-serif-rounded", android.graphics.Typeface.BOLD)); gemsTv.setText(String.valueOf(Wallet.diamonds(c))); wal.addView(gemsTv, lp(-2, -2, 0, 0, 0, 0, 0));
        col.addView(wal, lp(-1, -2, 0, 0, 0, 0, 4));
        PlayerStats.Ach at = PlayerStats.activeTitle(c);
        TextView tt = tv(getString(R.string.stats_title_label, at == null ? getString(R.string.stats_no_title) : getString(at.titleRes)), 13, Color.WHITE); tt.setTag("stats_title_line");
        if (PlayerStats.titlesEarned(c).size() > 1) {
            tt.setClickable(true); tt.setText(tt.getText() + "  (" + getString(R.string.stats_tap_title) + ")");
            tt.setOnClickListener(x -> {
                List<PlayerStats.Ach> e = PlayerStats.titlesEarned(c); PlayerStats.Ach cu = PlayerStats.activeTitle(c); int i = 0;
                for (int k = 0; k < e.size(); k++) if (cu != null && e.get(k).id.equals(cu.id)) i = k;
                PlayerStats.setActiveTitle(c, e.get((i + 1) % e.size()).id); render();
            });
        }
        col.addView(tt, lp(-1, -2, 0, 0, 0, 0, 2));
        String fav = PlayerStats.favoriteGame(c);
        TextView fv = tv(fav.isEmpty() ? getString(R.string.stats_favorite_none) : getString(R.string.stats_favorite, gameName(fav)), 13, Color.WHITE); fv.setTag("stats_fav"); fv.setClickable(true);
        fv.setOnClickListener(x -> { String cu = PlayerStats.favoriteGame(c); int i = -1; for (int k = 0; k < PlayerStats.GAMES.length; k++) if (PlayerStats.GAMES[k].equals(cu)) i = k; PlayerStats.setFavoriteGame(c, PlayerStats.GAMES[(i + 1) % PlayerStats.GAMES.length]); render(); });
        col.addView(fv, lp(-1, -2, 0, 0, 0, 0, 2));
        LinearLayout ir = box(false); ir.setGravity(Gravity.CENTER_VERTICAL);
        TextView idv = tv(getString(R.string.stats_local_id, PlayerStats.playerId(c)), 13, Color.WHITE); idv.setTag("stats_id"); idv.setLayoutDirection(View.LAYOUT_DIRECTION_LTR); idv.setSingleLine(true);
        ir.addView(idv, lp(0, -2, 1, 0, 0, 4, 0));
        TextView cp = btn(getString(R.string.stats_copy), "stats_copy", false, () -> {
            ClipboardManager cm = (ClipboardManager) c.getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("id", PlayerStats.playerId(c)));
            Toast.makeText(c, R.string.stats_copied, Toast.LENGTH_SHORT).show();
        }); cp.setTextSize(12); cp.setPadding(dp(8), dp(3), dp(8), dp(5));
        ir.addView(cp, lp(-2, -2, 0, 0, 0, 0, 0));
        col.addView(ir, lp(-1, -2, 0, 0, 0, 0, 1));
        TextView note = tv(getString(R.string.stats_id_note), 10.5f, SOFT); note.setTag("stats_id_note"); note.setShadowLayer(0, 0, 0, 0); col.addView(note, lp(-1, -2, 0, 0, 0, 0, 3));
        TextView jd = tv(getString(R.string.stats_joined, bidi(date(PlayerStats.createdAt(c)))), 13, Color.WHITE); jd.setTag("stats_joined"); col.addView(jd, lp(-1, -2, 0, 0, 0, 0, 1));
        TextView lpd = tv(getString(R.string.stats_last_played, bidi(date(PlayerStats.lastPlayed(c)))), 13, Color.WHITE); lpd.setTag("stats_lastplayed"); col.addView(lpd, lp(-1, -2, 0, 0, 0, 0, 0));
        ScrollView ls = vscroll("card_idscroll", col); return ls;
    }


    /** Saves the name: on the server when signed in (unique), always on this phone. */
    private void saveName(final String raw) {
        final String n = raw == null ? "" : raw.trim();
        if (!n.matches("[A-Za-z0-9_]{3,16}")) { Toast.makeText(this, R.string.prof_err_bad_name, Toast.LENGTH_LONG).show(); return; }
        Busy.show(this, R.string.busy_server);
        try {
            org.json.JSONObject o = new org.json.JSONObject(); o.put("username", n);
            CloudAuth.call(this, "POST", "/acct/profile", o, true, false, (ok, err, r) -> {
                Busy.hide(this);
                if (ok) { PlayerStats.setNickname(this, n); editing = false; if (prof != null) try { prof.put("username", n); } catch (org.json.JSONException ignored) { } loadProfile(); render(); }
                else Toast.makeText(this, "name_taken".equals(err) ? R.string.prof_err_taken : "bad_name".equals(err) ? R.string.prof_err_bad_name : "rate_limited".equals(err) ? R.string.profile_err_rate : R.string.profile_err_net, Toast.LENGTH_LONG).show();
            });
        } catch (org.json.JSONException e) { Busy.hide(this); }
    }
    private void saveAvatar(final int id) {
        Busy.show(this, R.string.busy_server);
        try {
            org.json.JSONObject o = new org.json.JSONObject(); o.put("avatar", id); if (prof == null || prof.optString("username").isEmpty()) o.put("username", PlayerStats.nickname(this).matches("[A-Za-z0-9_]{3,16}") ? PlayerStats.nickname(this) : "Player" + (1000 + (int) (Math.random() * 8999)));
            CloudAuth.call(this, "POST", "/acct/profile", o, true, false, (ok, err, r) -> { Busy.hide(this); if (ok) loadProfile(); else Toast.makeText(this, "name_taken".equals(err) ? R.string.prof_err_taken : R.string.profile_err_net, Toast.LENGTH_LONG).show(); });
        } catch (org.json.JSONException e) { Busy.hide(this); }
    }

    // ---- Friends: by username, with the requests waiting for me
    private View buildFriends() {
        LinearLayout page = box(true); page.setTag("page_friends");
        LinearLayout add = box(false); add.setGravity(Gravity.CENTER_VERTICAL);
        final EditText et = new EditText(this); et.setTag("friend_name"); et.setSingleLine(true); et.setHint(R.string.prof_friend_hint); et.setHintTextColor(0xFFB9B2E0); et.setTextColor(Color.WHITE); et.setTextSize(14);
        et.setBackground(Wz.panel(this, 0xCC0C1446, 0xFF6A5BD8, 12)); et.setPadding(dp(10), dp(4), dp(10), dp(4)); et.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        add.addView(et, lp(0, -2, 1, 0, 0, 6, 0));
        add.addView(btn(getString(R.string.prof_friend_add), "friend_add", true, () -> sendFriend(et.getText().toString().trim())), lp(-2, -2, 0, 0, 0, 0, 0));
        page.addView(add, lp(-1, -2, 0, 0, 0, 0, 8));
        LinearLayout list = box(true);
        if (friendsData == null) list.addView(tv(getString(R.string.prof_loading), 14, SOFT));
        else {
            org.json.JSONArray in = friendsData.optJSONArray("incoming"), fr = friendsData.optJSONArray("friends");
            if (in != null && in.length() > 0) { list.addView(tv(getString(R.string.prof_requests), 16, GOLD), lp(-1, -2, 0, 0, 0, 0, 4)); for (int i = 0; i < in.length(); i++) list.addView(friendRow(in.optJSONObject(i), true), lp(-1, -2, 0, 0, 0, 0, 4)); }
            list.addView(tv(getString(R.string.prof_friends_n, fr == null ? 0 : fr.length()), 16, GOLD), lp(-1, -2, 0, 0, 6, 0, 4));
            if (fr == null || fr.length() == 0) { TextView e = tv(getString(R.string.prof_friends_none), 14, SOFT); e.setTag("friends_empty"); list.addView(e); }
            else for (int i = 0; i < fr.length(); i++) list.addView(friendRow(fr.optJSONObject(i), false), lp(-1, -2, 0, 0, 0, 0, 4));
        }
        ScrollView sv = vscroll("card_friends", list); cardBg(sv, 14); page.addView(sv, lp(-1, 0, 1, 0, 0, 0, 0));
        return page;
    }
    private View friendRow(final org.json.JSONObject f, boolean request) {
        final String name = f.optString("username"), code = f.optString("code");
        LinearLayout row = box(false); row.setGravity(Gravity.CENTER_VERTICAL); row.setTag((request ? "request_" : "friend_") + (name.isEmpty() ? code : name));
        row.addView(Avatar.view(this, f.optInt("avatar"), 34), lp(dp(34), dp(34), 0, 0, 0, 8, 0));
        TextView n = Wz.text(this, name.isEmpty() ? code : name, 15, Color.WHITE); n.setSingleLine(true); n.setGravity(Gravity.START); row.addView(n, lp(0, -2, 1, 0, 0, 4, 0));
        if (request) row.addView(btn(getString(R.string.prof_accept), "accept_" + code, true, () -> friendCall("/acct/friends/accept", code)), lp(-2, -2, 0, 0, 0, 0, 0));
        else if (!name.isEmpty()) { row.setClickable(true); row.setOnClickListener(x -> openPlayer(name)); row.addView(btn(getString(R.string.prof_view), "view_" + name, false, () -> openPlayer(name)), lp(-2, -2, 0, 0, 0, 0, 0)); }
        return row;
    }
    private void openPlayer(String name) { startActivity(new android.content.Intent(this, PlayerActivity.class).putExtra("name", name)); }
    private void friendCall(String path, String code) {
        Busy.show(this, R.string.busy_server);
        try { org.json.JSONObject o = new org.json.JSONObject(); o.put("code", code);
            CloudAuth.call(this, "POST", path, o, true, false, (ok, err, r) -> { Busy.hide(this); if (ok) loadProfile(); else Toast.makeText(this, R.string.profile_err_net, Toast.LENGTH_SHORT).show(); });
        } catch (org.json.JSONException e) { Busy.hide(this); }
    }
    private void sendFriend(String name) {
        if (name.isEmpty()) return;
        Busy.show(this, R.string.busy_server);
        try { org.json.JSONObject o = new org.json.JSONObject(); o.put("name", name);
            CloudAuth.call(this, "POST", "/acct/friends/add", o, true, false, (ok, err, r) -> {
                Busy.hide(this);
                if (ok) { Toast.makeText(this, "friends".equals(r.optString("status")) ? R.string.prof_now_friends : R.string.prof_asked, Toast.LENGTH_SHORT).show(); loadProfile(); }
                else Toast.makeText(this, "bad_code".equals(err) ? R.string.prof_player_none : "own_code".equals(err) ? R.string.prof_own : "already_friends".equals(err) ? R.string.prof_now_friends : "already_asked".equals(err) ? R.string.prof_asked : R.string.profile_err_net, Toast.LENGTH_LONG).show();
            });
        } catch (org.json.JSONException e) { Busy.hide(this); }
    }

    // ---- Profile settings: the name, the picture, and sign out live here
    private View buildSettingsTab() {
        LinearLayout in = box(true); in.setTag("page_profile_settings");
        in.addView(tv(getString(R.string.prof_username), 16, GOLD), lp(-1, -2, 0, 0, 0, 0, 3));
        LinearLayout nr = box(false); nr.setGravity(Gravity.CENTER_VERTICAL);
        TextView nm = Wz.text(this, shownName(), 17, Color.WHITE); nm.setTag("prof_set_name"); nm.setGravity(Gravity.START); nm.setSingleLine(true); nr.addView(nm, lp(0, -2, 1, 0, 0, 6, 0));
        nr.addView(btn(getString(R.string.prof_change_name), "prof_change_name", false, () -> { editing = true; tab = 0; render(); }), lp(-2, -2, 0, 0, 0, 0, 0));
        in.addView(nr, lp(-1, -2, 0, 0, 0, 0, 8));
        in.addView(tv(getString(R.string.prof_avatar), 16, GOLD), lp(-1, -2, 0, 0, 0, 0, 3));
        LinearLayout grid = box(false); int shown = 0, cur = myAvatar();
        for (int id = 0; id <= Outfits.COUNT; id++) {
            if (!Outfits.owned(this, id)) continue;
            final int a = id; View av = Avatar.view(this, id, 44); av.setTag("avatar_" + id); av.setClickable(true); av.setOnClickListener(x -> saveAvatar(a));
            if (id == cur) av.setBackground(Wz.panel(this, 0x00000000, GOLD, 22));
            grid.addView(av, lp(dp(44), dp(44), 0, 0, 0, 6, 0)); shown++;
        }
        android.widget.HorizontalScrollView gs = new android.widget.HorizontalScrollView(this); gs.setHorizontalScrollBarEnabled(false); gs.addView(grid);
        in.addView(gs, lp(-1, dp(50), 0, 0, 0, 0, 10));
        in.addView(btn(getString(R.string.profile_sign_out), "prof_sign_out", false, () -> new WzDialog(this).title(getString(R.string.profile_sign_out)).message(getString(R.string.set_sign_out_ask))
            .no(getString(R.string.stats_reset_no)).yes(getString(R.string.profile_sign_out), () -> { Session.logout(this); finish(); }).show()), lp(-2, dp(40), 0, 0, 4, 0, 0));
        ScrollView sv = vscroll("card_prof_settings", in); cardBg(sv, 14);
        return sv;
    }

    // ---- Overview
    private View buildOverview() {
        final Context c = this;
        LinearLayout page = box(true); page.setTag("page_overview");
        long[] o = PlayerStats.overall(c);
        LinearLayout row = box(false);
        row.addView(tile("stats_overall", String.valueOf((int) o[0]), getString(R.string.lbl_matches), 30), lp(0, -1, 1, 0, 0, 5, 0));
        row.addView(tile("stats_wins", String.valueOf((int) o[1]), getString(R.string.lbl_wins), 30), lp(0, -1, 1, 5, 0, 5, 0));
        row.addView(tile("stats_rate", rate(o), getString(R.string.lbl_winrate), 30), lp(0, -1, 1, 5, 0, 5, 0));
        row.addView(tile("stats_time", o[6] <= 0 ? "0h" : time(o[6]), getString(R.string.lbl_time), 30), lp(0, -1, 1, 5, 0, 0, 0));
        page.addView(row, lp(-1, dp(66), 0, 0, 0, 0, 7));
        LinearLayout bottom = box(false);
        // game performance
        LinearLayout gp = box(true); gp.addView(tv(getString(R.string.stats_perf), 19, GOLD), lp(-1, -2, 0, 0, 0, 0, 5));
        for (String g : PlayerStats.GAMES) {
            long[] x = PlayerStats.game(c, g);
            LinearLayout r = box(false); r.setGravity(Gravity.CENTER_VERTICAL); r.setPadding(dp(2), dp(3), dp(2), dp(3)); r.setTag("perf_" + g);
            TextView n = tv(gameName(g), 15, Color.WHITE); n.setSingleLine(true); r.addView(n, lp(0, -2, 1, 0, 0, 4, 0));
            TextView v = tv(x[0] == 0 ? getString(R.string.stats_none) : getString(R.string.stats_perf_line, (int) x[1], (int) x[2], rate(x)), 13, x[0] == 0 ? SOFT : GOLD); v.setGravity(Gravity.END); v.setShadowLayer(0, 0, 0, 0);
            r.addView(v, lp(-2, -2, 0, 0, 0, 0, 0)); gp.addView(r, lp(-1, -2, 0, 0, 0, 0, 2));
            int wr = Math.max(0, PlayerStats.winRate(x));
            LinearLayout pb = box(false); pb.setTag("perf_bar_" + g); pb.setBackground(Wz.panel(this, 0x33FFFFFF, 0, 4));
            View pf = new View(this); pf.setBackground(Wz.panel(this, 0xFFFFC234, 0, 4));
            pb.addView(pf, lp(0, -1, Math.max(0.001f, wr), 0, 0, 0, 0)); pb.addView(new View(this), lp(0, -1, Math.max(0.001f, 100 - wr), 0, 0, 0, 0));
            gp.addView(pb, lp(-1, dp(5), 0, 0, 0, 0, 8));
        }
        ScrollView gs = vscroll("card_perf", gp); cardBg(gs, 14); bottom.addView(gs, lp(0, -1, 1, 0, 0, 5, 0));
        // recent activity
        LinearLayout ra = box(true); ra.addView(tv(getString(R.string.stats_recent), 19, GOLD), lp(-1, -2, 0, 0, 0, 0, 5));
        List<PlayerStats.Rec> h = PlayerStats.history(c, null, Integer.MIN_VALUE, null);
        if (h.isEmpty()) {
            ra.setGravity(Gravity.CENTER_HORIZONTAL);
            TextView e = tv(getString(R.string.stats_recent_empty), 14, Color.WHITE); e.setGravity(Gravity.CENTER); e.setTag("stats_hist_empty"); ra.addView(e, lp(-1, -2, 0, 0, 4, 0, 8));
            ra.addView(btn(getString(R.string.stats_play), "stats_play", true, () -> finish()), lp(-2, -2, 0, 0, 0, 0, 0));
        } else for (int i = 0; i < Math.min(3, h.size()); i++) ra.addView(histRow(h.get(i), "recent_" + i, true), lp(-1, -2, 0, 0, 0, 0, 5));
        ScrollView rs = vscroll("card_recent", ra); cardBg(rs, 14); bottom.addView(rs, lp(0, -1, 1, 5, 0, 0, 0));
        page.addView(bottom, lp(-1, 0, 1, 0, 0, 0, 0));
        return page;
    }

    private View histRow(PlayerStats.Rec r, String tag, boolean compact) {
        LinearLayout row = box(false); row.setGravity(Gravity.CENTER_VERTICAL); row.setTag(tag); row.setPadding(dp(2), dp(5), dp(2), dp(6));
        boolean win = r.result == PlayerStats.WIN, loss = r.result == PlayerStats.LOSS;
        TextView badge = Wz.text(this, getString(win ? R.string.stats_result_win : loss ? R.string.stats_result_loss : R.string.stats_result_draw), 12, Color.WHITE);
        badge.setGravity(Gravity.CENTER); badge.setSingleLine(true); badge.setBackground(Wz.panel(this, win ? 0xFF2E9B4F : loss ? 0xFFC0392B : 0xFF7A7F99, 0, 10)); badge.setPadding(dp(4), dp(2), dp(4), dp(3));
        row.addView(badge, lp(dp(46), -2, 0, 0, 0, 6, 0));
        LinearLayout mid = box(true);
        TextView g = Wz.text(this, gameName(r.game), 14, Color.WHITE); g.setGravity(Gravity.START); g.setSingleLine(true);
        TextView o = Wz.text(this, oppText(r), 12, SOFT); o.setGravity(Gravity.START); o.setSingleLine(true); o.setEllipsize(android.text.TextUtils.TruncateAt.END); o.setShadowLayer(0, 0, 0, 0);
        mid.addView(g, new LinearLayout.LayoutParams(-2, -2)); mid.addView(o, new LinearLayout.LayoutParams(-2, -2));
        row.addView(mid, lp(0, -2, 1, 0, 0, 4, 0));
        LinearLayout rt = box(true); rt.setGravity(Gravity.END);
        TextView dt = Wz.text(this, bidi(compact ? date(r.at) : dateTime(r.at)), 12, Color.WHITE); dt.setSingleLine(true); dt.setShadowLayer(0, 0, 0, 0);
        TextView du = Wz.text(this, time(r.durationMs), 12, SOFT); du.setSingleLine(true); du.setShadowLayer(0, 0, 0, 0);
        rt.addView(dt, new LinearLayout.LayoutParams(-2, -2, Gravity.END)); rt.addView(du, new LinearLayout.LayoutParams(-2, -2, Gravity.END));
        row.addView(rt, lp(-2, -2, 0, 0, 0, 0, 0));
        return row;
    }

    private TextView chip(String label, String tag, boolean on, Runnable r) {
        TextView t = btn(label, tag, on, r); t.setTextSize(13); t.setPadding(dp(6), dp(4), dp(6), dp(6)); t.setEllipsize(null); return t;
    }

    // ---- Games
    private View buildGames() {
        final Context c = this;
        LinearLayout in = box(true); in.setTag("page_games");
        LinearLayout sel = box(false);
        for (int i = 0; i < PlayerStats.GAMES.length; i++) { final int k = i; sel.addView(chip(gameName(PlayerStats.GAMES[i]), "f_g" + (i + 1), gameSel == i, () -> { gameSel = k; render(); }), lp(0, -2, 1, 0, 0, 5, 0)); }
        in.addView(sel, lp(-1, -2, 0, 0, 0, 0, 8));
        String g = PlayerStats.GAMES[Math.min(gameSel, PlayerStats.GAMES.length - 1)]; long[] x = PlayerStats.game(c, g);
        TextView gh = tv(gameName(g), 19, GOLD); gh.setTag("stats_game_" + g); in.addView(gh, lp(-1, -2, 0, 0, 0, 0, 6));
        LinearLayout r1 = box(false), r2 = box(false);
        r1.addView(tile(null, String.valueOf((int) x[0]), getString(R.string.lbl_matches), 24), lp(0, -1, 1, 0, 0, 4, 0));
        r1.addView(tile(null, String.valueOf((int) x[1]), getString(R.string.lbl_wins), 24), lp(0, -1, 1, 4, 0, 4, 0));
        r1.addView(tile(null, String.valueOf((int) x[2]), getString(R.string.lbl_losses), 24), lp(0, -1, 1, 4, 0, 4, 0));
        r1.addView(tile(null, String.valueOf((int) x[3]), getString(R.string.lbl_draws), 24), lp(0, -1, 1, 4, 0, 0, 0));
        r2.addView(tile(null, rate(x), getString(R.string.lbl_winrate), 24), lp(0, -1, 1, 0, 0, 4, 0));
        r2.addView(tile(null, String.valueOf((int) x[4]), getString(R.string.lbl_streak), 24), lp(0, -1, 1, 4, 0, 4, 0));
        r2.addView(tile(null, String.valueOf((int) x[5]), getString(R.string.lbl_best), 24), lp(0, -1, 1, 4, 0, 4, 0));
        r2.addView(tile(null, x[6] <= 0 ? "0h" : time(x[6]), getString(R.string.lbl_time), 24), lp(0, -1, 1, 4, 0, 0, 0));
        in.addView(r1, lp(-1, dp(58), 0, 0, 0, 0, 5)); in.addView(r2, lp(-1, dp(58), 0, 0, 0, 0, 8));
        // modes used (only modes with real matches)
        in.addView(tv(getString(R.string.stats_modes), 17, GOLD), lp(-1, -2, 0, 0, 0, 0, 3));
        boolean any = false;
        for (String m : new String[]{PlayerStats.LOCAL, PlayerStats.BLUETOOTH, PlayerStats.INVITE, PlayerStats.RANDOM}) {
            int[] a = PlayerStats.mode(c, m); if (a[0] == 0) continue; any = true;
            TextView t = tv(getString(R.string.stats_mode_line, modeName(m), nMatches(a[0]), nWins(a[1])), 14, Color.WHITE); t.setTag("stats_mode_" + m); in.addView(t, lp(-1, -2, 0, 0, 0, 0, 2));
        }
        if (!any) { TextView t = tv(getString(R.string.stats_none), 14, SOFT); t.setTag("stats_mode_none"); in.addView(t, lp(-1, -2, 0, 0, 0, 0, 2)); }
        in.addView(tv(getString(R.string.stats_ai), 17, GOLD), lp(-1, -2, 0, 0, 8, 0, 4));
        LinearLayout ai = box(false);
        for (int l = 1; l <= 3; l++) {
            int[] a = PlayerStats.ai(c, l);
            LinearLayout t = tile("stats_ai_" + l, nMatches(a[0]), aiName(l), 15);
            TextView w = Wz.text(this, nWins(a[1]), 13, GOLD); w.setGravity(Gravity.CENTER); w.setSingleLine(true); w.setShadowLayer(0, 0, 0, 0); t.addView(w, new LinearLayout.LayoutParams(-2, -2));
            ai.addView(t, lp(0, -2, 1, l == 1 ? 0 : 4, 0, l == 3 ? 0 : 4, 0));
        }
        in.addView(ai, lp(-1, -2, 0, 0, 0, 0, 2));
        ScrollView sv = vscroll("card_games", in); cardBg(sv, 14);
        return sv;
    }

    // ---- Achievements
    /** All 16 levels with their titles. No points are shown: passed levels are gold, the current one is framed, later ones are dim. */
    private View buildLevels() {
        final Context c = this; int cur = Level.level(c);
        LinearLayout in = box(true); in.setTag("page_levels");
        LinearLayout rowL = null;
        for (int l = 1; l <= Level.MAX; l++) {
            if ((l - 1) % 2 == 0) { rowL = box(false); in.addView(rowL, lp(-1, dp(44), 0, 0, 0, 0, 6)); }
            boolean done = l < cur, now = l == cur;
            LinearLayout t = box(false); t.setTag("level_" + l); t.setGravity(Gravity.CENTER_VERTICAL); t.setPadding(dp(10), dp(4), dp(10), dp(4));
            t.setBackground(Wz.panel(this, now ? 0x55FFC93C : done ? 0x33FFFFFF : 0x22000000, now ? GOLD : done ? 0x88FFE27A : 0x33FFFFFF, 12));
            TextView n = Wz.text(this, done ? "\u2713" : String.valueOf(l), 18, done || now ? GOLD : 0x88FFFFFF); n.setGravity(Gravity.CENTER); n.setTypeface(Wz.heavy()); n.setShadowLayer(0, 0, 0, 0);
            TextView nm = Wz.text(this, getString(Level.titleRes(l)), 14, now ? GOLD : done ? Color.WHITE : 0x88FFFFFF); nm.setGravity(Gravity.CENTER_VERTICAL); nm.setMaxLines(1); nm.setIncludeFontPadding(false); nm.setShadowLayer(0, 0, 0, 0);
            t.addView(n, lp(dp(26), -2, 0, 0, 0, 8, 0)); t.addView(nm, lp(0, -2, 1, 0, 0, 0, 0));
            rowL.addView(t, lp(0, -1, 1, 3, 0, 3, 0));
        }
        ScrollView sv = vscroll("card_levels", in); cardBg(sv, 14);
        return sv;
    }

    private View buildAchievements() {
        final Context c = this;
        LinearLayout in = box(true); in.setTag("page_ach");
        TextView hd = tv(getString(R.string.stats_achievements, PlayerStats.unlockedCount(c), PlayerStats.ACHS.length), 21, GOLD); hd.setTag("stats_ach_head"); in.addView(hd, lp(-1, -2, 0, 0, 0, 0, 3));
        TextView sm = tv(getString(R.string.stats_outfits, PlayerStats.outfitsOwned(c), PlayerStats.outfitsTotal()) + "   |   " + getString(R.string.stats_lifetime, Wallet.lifetimeCoins(c), Wallet.lifetimeDiamonds(c)), 13, SOFT);
        sm.setTag("stats_outfits"); sm.setShadowLayer(0, 0, 0, 0); in.addView(sm, lp(-1, -2, 0, 0, 0, 0, 8));
        LinearLayout rowL = null;
        for (int i = 0; i < PlayerStats.ACHS.length; i++) {
            PlayerStats.Ach a = PlayerStats.ACHS[i];
            if (i % 4 == 0) { rowL = box(false); in.addView(rowL, lp(-1, -2, 0, 0, 0, 0, 6)); }
            int p = Math.min(a.target, PlayerStats.progress(c, a.id)); long u = PlayerStats.unlockedAt(c, a.id);
            LinearLayout t = box(true); t.setTag("ach_" + a.id); t.setPadding(dp(8), dp(7), dp(8), dp(8)); t.setAlpha(u > 0 ? 1f : 0.7f);
            TextView n = Wz.text(this, getString(a.nameRes), 14, u > 0 ? GOLD : Color.WHITE); n.setGravity(Gravity.START); n.setMinLines(2); n.setMaxLines(2);
            TextView d = Wz.text(this, getString(a.descRes), 11, SOFT); d.setGravity(Gravity.START); d.setShadowLayer(0, 0, 0, 0); d.setMinLines(2);
            TextView pr = Wz.text(this, u > 0 ? getString(R.string.stats_unlocked_on, bidi(date(u))) : ("\u202A" + p + " / " + a.target + "\u202C"), 12, u > 0 ? Color.WHITE : GOLD); pr.setGravity(Gravity.START); pr.setShadowLayer(0, 0, 0, 0);
            t.addView(n, new LinearLayout.LayoutParams(-1, -2)); t.addView(d, lp(-1, -2, 0, 0, 2, 0, 2)); t.addView(pr, new LinearLayout.LayoutParams(-1, -2));
            rowL.addView(t, lp(0, -1, 1, 3, 0, 3, 0));
        }
        if (rowL != null) for (int k = PlayerStats.ACHS.length % 4; k != 0 && k < 4; k++) rowL.addView(new View(this), lp(0, 1, 1, 3, 0, 3, 0));
        ScrollView sv = vscroll("card_ach", in); cardBg(sv, 14);
        return sv;
    }

    // ---- History
    private View buildHistory() {
        final Context c = this;
        LinearLayout in = box(true); in.setTag("page_history");
        LinearLayout fr = box(false), fr2 = box(false);
        fr.addView(chip(getString(R.string.stats_filter_all), "f_all", histGame == null && histOpp == null && histRes == Integer.MIN_VALUE, () -> { histGame = null; histOpp = null; histRes = Integer.MIN_VALUE; render(); }), lp(0, -2, 1, 0, 0, 4, 0));
        fr.addView(chip(getString(R.string.stats_filter_win), "f_win", histRes == PlayerStats.WIN, () -> { histRes = histRes == PlayerStats.WIN ? Integer.MIN_VALUE : PlayerStats.WIN; render(); }), lp(0, -2, 1, 0, 0, 4, 0));
        fr.addView(chip(getString(R.string.stats_filter_loss), "f_loss", histRes == PlayerStats.LOSS, () -> { histRes = histRes == PlayerStats.LOSS ? Integer.MIN_VALUE : PlayerStats.LOSS; render(); }), lp(0, -2, 1, 0, 0, 4, 0));
        fr.addView(chip(getString(R.string.stats_filter_draw), "f_draw", histRes == PlayerStats.DRAW, () -> { histRes = histRes == PlayerStats.DRAW ? Integer.MIN_VALUE : PlayerStats.DRAW; render(); }), lp(0, -2, 1, 0, 0, 0, 0));
        fr2.addView(chip(getString(R.string.stats_game_wallwar), "f_g2", "wallwar".equals(histGame), () -> { histGame = "wallwar".equals(histGame) ? null : "wallwar"; render(); }), lp(0, -2, 1.3f, 0, 0, 4, 0));
        fr2.addView(chip(getString(R.string.stats_filter_ai), "f_ai", PlayerStats.VS_AI.equals(histOpp), () -> { histOpp = PlayerStats.VS_AI.equals(histOpp) ? null : PlayerStats.VS_AI; render(); }), lp(0, -2, 1.5f, 0, 0, 4, 0));
        fr2.addView(chip(getString(R.string.stats_filter_human), "f_human", PlayerStats.VS_HUMAN.equals(histOpp), () -> { histOpp = PlayerStats.VS_HUMAN.equals(histOpp) ? null : PlayerStats.VS_HUMAN; render(); }), lp(0, -2, 1, 0, 0, 0, 0));
        in.addView(fr, lp(-1, -2, 0, 0, 0, 0, 5)); in.addView(fr2, lp(-1, -2, 0, 0, 0, 0, 8));
        List<PlayerStats.Rec> h = PlayerStats.history(c, histGame, histRes, histOpp);
        if (h.isEmpty()) { TextView e = tv(getString(R.string.stats_hist_empty), 15, Color.WHITE); e.setTag("stats_hist_empty"); e.setGravity(Gravity.CENTER); in.addView(e, lp(-1, -2, 0, 0, 14, 0, 14)); }
        for (int i = 0; i < Math.min(50, h.size()); i++) in.addView(histRow(h.get(i), "hist_" + i, false), lp(-1, -2, 0, 0, 0, 0, 5));
        TextView rs = btn(getString(R.string.stats_reset), "stats_reset", false, () -> new WzDialog(this).title(getString(R.string.stats_reset)).message(getString(R.string.stats_reset_ask))
            .no(getString(R.string.stats_reset_no)).yes(getString(R.string.stats_reset_yes), () -> { PlayerStats.resetStats(c); render(); }).show());
        in.addView(rs, lp(-1, -2, 0, 0, 8, 0, 2));
        ScrollView sv = vscroll("card_hist", in); cardBg(sv, 14);
        return sv;
    }

    @Override public void finish() { super.finish(); overridePendingTransition(R.anim.page_back_in, R.anim.page_out); }
}
