package com.aftermove.game;

import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * Game entry for WALL WAR: goal, how to play (against the computer, on this device, by Bluetooth), seats, the board, then Play.
 * Online rooms are not built yet; the Online chip says so instead of pretending.
 */
public class WallWarEntryActivity extends BaseActivity implements Ui.Themed {
    static final int LOCAL = 1, BT = 2, ONLINE = 3;
    private int mode = LOCAL, template = -1;
    private final TextView[] modeChips = new TextView[4];
    private LinearLayout options, boardCard;
    private final TemplateThumb[] thumbs = new TemplateThumb[InkGame.TEMPLATE_COUNT + 1];
    private BoyView boy;

    private int dp(float v) { return Wz.dp(this, v); }

    private TextView chip(String label, boolean on, Runnable r, String tag) {
        TextView t = Wz.text(this, label, 12, on ? 0xFF3A2200 : Color.WHITE); t.setGravity(Gravity.CENTER); t.setSingleLine(true); t.setIncludeFontPadding(false);
        t.setBackground(on ? Wz.button(this, 0xFFFFD84A, 0xFFFFA81C, 0xFFB86A00, 14) : Wz.button(this, 0xFF5A47B8, 0xFF3B2B8A, 0xFF1E1450, 14));
        if (on) t.setShadowLayer(0, 0, 0, 0);
        t.setPadding(dp(10), dp(6), dp(10), dp(9)); t.setTag(tag); t.setClickable(true); t.setOnClickListener(v -> r.run());
        return t;
    }

    private LinearLayout card(String title) {
        LinearLayout c = new LinearLayout(this); c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(Wz.panel(this, 0xDD1C1747, 0x66FFC93C, 16)); c.setPadding(dp(10), dp(6), dp(10), dp(8));
        TextView t = Wz.text(this, title, 11, 0xFFFFD84A); c.addView(t, new LinearLayout.LayoutParams(-2, -2));
        return c;
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Look.apply(Points.skin(this));
        FrameLayout root = new FrameLayout(this); root.setBackgroundColor(0xFF1C1747);
        ImageView bg = new ImageView(this); bg.setImageBitmap(Wz.asset(this, "home/bg_blur.webp", 1280)); bg.setScaleType(ImageView.ScaleType.CENTER_CROP);
        bg.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        root.addView(bg, new FrameLayout.LayoutParams(-1, -1));

        // top bar: back, game plate, how to play
        FrameLayout.LayoutParams bp = new FrameLayout.LayoutParams(dp(42), dp(42), Gravity.TOP | Gravity.START); bp.setMargins(dp(10), dp(8), 0, 0);
        root.addView(Wz.back(this), bp);
        TextView plate = Wz.text(this, getString(R.string.game_inkwar), 20, Color.WHITE); plate.setGravity(Gravity.CENTER);
        plate.setBackground(Wz.panel(this, 0xF03F1E96, 0xFFFFC93C, 18)); plate.setPadding(dp(26), dp(6), dp(26), dp(8)); plate.setTag("plate");
        FrameLayout.LayoutParams pl = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.CENTER_HORIZONTAL); pl.topMargin = dp(8);
        root.addView(plate, pl);
        ImageView info = new ImageView(this); info.setImageResource(R.drawable.ic_info); info.setPadding(dp(9), dp(9), dp(9), dp(12));
        info.setBackground(Wz.button(this, Wz.PURPLE, Wz.PURPLE_D, 0xFF241060, 20)); info.setContentDescription(getString(R.string.how_to_play)); info.setTag("info");
        info.setOnClickListener(v -> { if (!Overlay.isShowing(this)) Overlay.showView(this, new InkUi.Legend(this), R.string.close, null); });
        FrameLayout.LayoutParams ip = new FrameLayout.LayoutParams(dp(42), dp(42), Gravity.TOP | Gravity.END); ip.setMargins(0, dp(8), dp(10), 0);
        root.addView(info, ip);

        LinearLayout body = new LinearLayout(this); body.setOrientation(LinearLayout.HORIZONTAL);
        FrameLayout.LayoutParams bl = new FrameLayout.LayoutParams(-1, -1); bl.topMargin = dp(58); bl.bottomMargin = dp(6);
        root.addView(body, bl);
        // left: hero in the equipped outfit (stands still, drag to turn) and Play
        LinearLayout left = new LinearLayout(this); left.setOrientation(LinearLayout.VERTICAL); left.setGravity(Gravity.CENTER_HORIZONTAL);
        boy = new BoyView(this); boy.setTag("boy"); boy.setOutfit(Outfits.current(this));
        left.addView(boy, new LinearLayout.LayoutParams(-1, 0, 1f));
        FrameLayout play = new FrameLayout(this) {
            @Override protected void onMeasure(int w, int h) { int ww = MeasureSpec.getSize(w); super.onMeasure(MeasureSpec.makeMeasureSpec(ww, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(Math.round(ww * 286f / 684f), MeasureSpec.EXACTLY)); }
        };
        play.setTag("play"); play.setClickable(true); play.setContentDescription(getString(R.string.lobby_start)); play.setOnClickListener(v -> play());
        ImageView pi = new ImageView(this); pi.setImageBitmap(Wz.asset(this, "home/rc_play.webp", 684)); pi.setScaleType(ImageView.ScaleType.FIT_XY);
        pi.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO); play.addView(pi, new FrameLayout.LayoutParams(-1, -1));
        TextView pt = Wz.text(this, getString(R.string.lobby_start), 20, Color.WHITE); pt.setGravity(Gravity.CENTER); pt.setSingleLine(true); pt.setIncludeFontPadding(false);
        pt.setTypeface(android.graphics.Typeface.create("sans-serif-black", android.graphics.Typeface.NORMAL)); pt.setTag("play_label");
        LinearLayout ptRow = new LinearLayout(this); ptRow.setOrientation(LinearLayout.HORIZONTAL); ptRow.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        ptRow.addView(new View(this), new LinearLayout.LayoutParams(0, -1, 33f)); ptRow.addView(pt, new LinearLayout.LayoutParams(0, -1, 62f)); ptRow.addView(new View(this), new LinearLayout.LayoutParams(0, -1, 5f));
        FrameLayout.LayoutParams ptl = new FrameLayout.LayoutParams(-1, -1); ptl.bottomMargin = dp(6); play.addView(ptRow, ptl);
        play.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(-1, -2); pp.setMargins(dp(10), dp(4), dp(10), dp(4));
        left.addView(play, pp);
        body.addView(left, new LinearLayout.LayoutParams(0, -1, 36f));

        // right: goal, how to play, seats, board
        LinearLayout col = new LinearLayout(this); col.setOrientation(LinearLayout.VERTICAL);
        LinearLayout goal = new LinearLayout(this); goal.setOrientation(LinearLayout.HORIZONTAL); goal.setGravity(Gravity.CENTER_VERTICAL);
        goal.setBackground(Wz.panel(this, 0xDD1C1747, 0x66FFC93C, 16)); goal.setPadding(dp(8), dp(6), dp(10), dp(6));
        ImageView castle = new ImageView(this); castle.setImageBitmap(Wz.asset(this, "home/wallwar_card.webp", 440)); castle.setScaleType(ImageView.ScaleType.FIT_CENTER); castle.setTag("castle");
        castle.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        goal.addView(castle, new LinearLayout.LayoutParams(dp(78), dp(83)));
        LinearLayout gtc = new LinearLayout(this); gtc.setOrientation(LinearLayout.VERTICAL);
        TextView gh = Wz.text(this, getString(R.string.game_inkwar), 14, 0xFFFFD84A); gtc.addView(gh, new LinearLayout.LayoutParams(-2, -2));
        TextView gt = Wz.text(this, getString(R.string.ww_goal), 12, Color.WHITE); gt.setShadowLayer(0, 0, 0, 0); gt.setTag("goal");
        gtc.addView(gt, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout.LayoutParams gl = new LinearLayout.LayoutParams(0, -2, 1f); gl.leftMargin = dp(10); goal.addView(gtc, gl);
        col.addView(goal, cardLp());
        LinearLayout modeCard = card("");
        LinearLayout modes = new LinearLayout(this); modes.setOrientation(LinearLayout.HORIZONTAL);
        String[] mn = {"", getString(R.string.ww_mode_local), getString(R.string.ww_mode_bt), getString(R.string.ww_mode_online)};
        String[] mt = {"", "mode_local", "mode_bt", "mode_online"};
        for (int i = 1; i < 4; i++) {
            final int m = i;
            modeChips[i] = chip(mn[i], i == mode, () -> setMode(m), mt[i]);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f); lp.setMargins(dp(2), 0, dp(2), 0);
            modes.addView(modeChips[i], lp);
        }
        modeCard.removeViewAt(0);
        modeCard.addView(modes, new LinearLayout.LayoutParams(-1, -2));
        options = new LinearLayout(this); options.setOrientation(LinearLayout.HORIZONTAL); options.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams ol = new LinearLayout.LayoutParams(-1, -2); ol.topMargin = dp(6);
        modeCard.addView(options, ol);
        col.addView(modeCard, cardLp());
        boardCard = card(getString(R.string.ww_board));
        HorizontalScrollView hs = new HorizontalScrollView(this); hs.setHorizontalScrollBarEnabled(false);
        LinearLayout strip = new LinearLayout(this);
        for (int i = -1; i < InkGame.TEMPLATE_COUNT; i++) {
            final TemplateThumb th = new TemplateThumb(this, i); th.ink = true; th.sizeDp = 62; thumbs[i + 1] = th;
            th.setOnClickListener(v -> pickBoard(th));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2); lp.rightMargin = dp(6); strip.addView(th, lp);
        }
        hs.addView(strip);
        boardCard.addView(hs, new LinearLayout.LayoutParams(-1, -2));
        col.addView(boardCard, cardLp());
        ScrollView sv = new ScrollView(this); sv.setFillViewport(true); sv.addView(col);
        LinearLayout.LayoutParams svp = new LinearLayout.LayoutParams(0, -1, 64f); svp.setMargins(0, 0, dp(10), 0);
        body.addView(sv, svp);
        setContentView(root); Ads.attachBanner(this);
        setMode(mode);
    }

    private LinearLayout.LayoutParams cardLp() { LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-1, -2); l.bottomMargin = dp(6); return l; }

    private void setMode(int m) {
        mode = m;
        for (int i = 1; i < 4; i++) { TextView c = modeChips[i]; boolean on = i == m; c.setTextColor(on ? 0xFF3A2200 : Color.WHITE); c.setShadowLayer(on ? 0 : dp(1.5f), 0, dp(1.2f), 0xAA000000);
            c.setBackground(on ? Wz.button(this, 0xFFFFD84A, 0xFFFFA81C, 0xFFB86A00, 14) : Wz.button(this, 0xFF5A47B8, 0xFF3B2B8A, 0xFF1E1450, 14)); c.setPadding(dp(10), dp(6), dp(10), dp(9)); }
        options.removeAllViews();
        TextView t = Wz.text(this, getString(m == BT ? R.string.ww_bt_hint : m == ONLINE ? R.string.ww_online_hint : R.string.ww_local_hint), 12, Color.WHITE); t.setShadowLayer(0, 0, 0, 0); t.setTag("mode_hint");
        options.addView(t, new LinearLayout.LayoutParams(-1, -2));
        boardCard.setVisibility(m == BT ? View.GONE : View.VISIBLE);
        refreshBoards();
    }

    interface Pick { void on(int i); }
    private void addPicker(String title, String[] labels, int sel, Pick p, String tag) {
        LinearLayout box = new LinearLayout(this); box.setOrientation(LinearLayout.HORIZONTAL); box.setGravity(Gravity.CENTER_VERTICAL);
        TextView t = Wz.text(this, title, 11, 0xFFFFD84A); box.addView(t, new LinearLayout.LayoutParams(-2, -2));
        final TextView[] cs = new TextView[labels.length];
        for (int i = 0; i < labels.length; i++) {
            final int k = i;
            cs[i] = chip(labels[i], i == sel, () -> { p.on(k); for (int j = 0; j < cs.length; j++) { boolean on = j == k; cs[j].setTextColor(on ? 0xFF3A2200 : Color.WHITE); cs[j].setShadowLayer(on ? 0 : dp(1.5f), 0, dp(1.2f), 0xAA000000);
                cs[j].setBackground(on ? Wz.button(this, 0xFFFFD84A, 0xFFFFA81C, 0xFFB86A00, 14) : Wz.button(this, 0xFF5A47B8, 0xFF3B2B8A, 0xFF1E1450, 14)); cs[j].setPadding(dp(10), dp(6), dp(10), dp(9)); } }, tag + i);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2); lp.leftMargin = dp(6); box.addView(cs[i], lp);
        }
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(-2, -2); bl.rightMargin = dp(14); options.addView(box, bl);
    }

    private void refreshBoards() {
        for (TemplateThumb th : thumbs) { if (th == null) continue; th.locked = th.index >= 0 && !Points.isUnlocked(this, th.index); th.selected = th.index == template; th.invalidate(); }
    }

    private void pickBoard(final TemplateThumb th) {
        if (Overlay.isShowing(this)) return;
        if (th.index >= 0 && th.locked) {
            Overlay.show(this, getString(R.string.unlock_title), getString(R.string.unlock_body), R.string.watch_ad, () -> RewardedAds.provider.show(this, new RewardedAds.Result() {
                @Override public void onRewarded() { runOnUiThread(() -> { Points.unlockTemplate(WallWarEntryActivity.this, th.index); template = th.index; refreshBoards(); }); }
                @Override public void onUnavailable() { runOnUiThread(() -> Overlay.show(WallWarEntryActivity.this, getString(R.string.ad_title), getString(R.string.ad_body), R.string.close, null, 0, null)); }
            }), R.string.not_now, null);
            return;
        }
        template = th.index; refreshBoards();
    }

    /** Chosen board; "random" picks one of the unlocked boards. */
    int chosenTemplate() {
        if (template >= 0) return template;
        java.util.List<Integer> ok = new java.util.ArrayList<>();
        for (int t = 0; t < InkGame.TEMPLATE_COUNT; t++) if (Points.isUnlocked(this, t)) ok.add(t);
        return ok.get(new java.util.Random().nextInt(ok.size()));
    }
    private void play() {
        if (Overlay.isShowing(this)) return;
        if (mode == ONLINE) { if (Session.hasAccount(this)) quickMenu(); else guestMenu(); return; }
        if (mode == BT) { startActivity(new Intent(this, BluetoothActivity.class).putExtra("game", 1)); return; }
        startActivity(new Intent(this, LobbyActivity.class).putExtra(LobbyActivity.EXTRA_TEMPLATE, chosenTemplate()).putExtra(LobbyActivity.EXTRA_MODE, mode));
    }

    private final java.util.concurrent.atomic.AtomicBoolean quickStop = new java.util.concurrent.atomic.AtomicBoolean();
    static QuickPlay.Net testNet;
    private void quickMenu() {
        new WzDialog(this).title(getString(R.string.ww_mode_online)).message(getString(R.string.ww_quick_msg))
            .yes(getString(R.string.ww_play_now), this::quickPlay)
            .extra(getString(R.string.ww_rooms), this::onlineMenu)
            .no(getString(R.string.not_now), null).show();
    }
    private void guestMenu() {
        new WzDialog(this).title(getString(R.string.ww_guest)).message(getString(R.string.ww_guest_msg))
            .yes(getString(R.string.ww_guest), this::guestPlay)
            .extra(getString(R.string.guest_create), () -> startActivity(new Intent(this, ProfileActivity.class)))
            .no(getString(R.string.not_now), null).show();
    }
    /** Lobby states while looking for a player: searching with a countdown, then found / no player (computer, no rewards) / cancelled. */
    private void countdown(final android.app.Dialog d, final long waitMs, final LobbyGate gate) {
        final android.widget.TextView m = (android.widget.TextView) d.getWindow().getDecorView().findViewWithTag("dialog_msg");
        if (m == null) return;
        final long end = android.os.SystemClock.elapsedRealtime() + waitMs; final android.os.Handler h = new android.os.Handler(android.os.Looper.getMainLooper());
        h.post(new Runnable() { public void run() {
            if (gate.isSettled() || !d.isShowing()) return; long left = Math.max(0, (end - android.os.SystemClock.elapsedRealtime() + 999) / 1000);
            m.setText(getString(R.string.ww_searching) + "\n" + getString(R.string.lobby_countdown, (int) left)); h.postDelayed(this, 500); } });
    }
    private void foundThen(final Runnable go) {
        final android.app.Dialog f = new WzDialog(this).title(getString(R.string.ww_play_now)).message(getString(R.string.lobby_found)).show();
        View dv = f.getWindow() == null ? null : f.getWindow().getDecorView();
        if (dv != null && !Motion.reduced(this)) { dv.setScaleX(.9f); dv.setScaleY(.9f); dv.animate().scaleX(1.04f).scaleY(1.04f).setDuration(260).withEndAction(() -> dv.animate().scaleX(1f).scaleY(1f).setDuration(140).start()).start(); }
        if (dv != null) { dv.performHapticFeedback(android.view.HapticFeedbackConstants.CONFIRM); }
        new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> { f.dismiss(); if (!isFinishing()) go.run(); }, 700);
    }
    static final long GUEST_WAIT_MS = 8000;
    void guestPlay() {
        quickStop.set(false);
        final android.app.Dialog d = new WzDialog(this).title(getString(R.string.ww_guest)).message(getString(R.string.ww_searching)).no(getString(R.string.cancel_search), () -> { quickStop.set(true); }).show(); final LobbyGate gate = new LobbyGate(); countdown(d, GUEST_WAIT_MS, gate);
        final QuickPlay.Net net = testNet != null ? testNet : QuickPlay.net(this);
        new Thread(() -> {
            final String code = GuestSession.ensure(this) ? QuickPlay.find(net, GUEST_WAIT_MS, QuickPlay.POLL_MS, quickStop) : null;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed() || !gate.settle()) return;
                d.dismiss();
                if (code != null) startActivity(new Intent(this, OnlineInkActivity.class).putExtra(OnlineInkActivity.EXTRA_CODE, code));
                else if (!quickStop.get()) {
                    int lvl = GuestSession.botLevel(this);
                    new WzDialog(this).title(getString(R.string.ww_guest)).message(getString(R.string.ww_guest_cpu)).yes(getString(android.R.string.ok), () -> {
                        GuestSession.markPlayed(this);
                        startActivity(new Intent(this, InkActivity.class).putExtra(InkActivity.EXTRA_SEATS, new int[]{0, lvl, -1, -1}).putExtra(InkActivity.EXTRA_TEMPLATE, chosenTemplate()).putExtra(InkActivity.EXTRA_GUEST, true)); }).show();
                }
            });
        }).start();
    }
    private void quickPlay() {
        quickStop.set(false);
        final android.app.Dialog d = new WzDialog(this).title(getString(R.string.ww_play_now)).message(getString(R.string.ww_searching)).no(getString(R.string.not_now), () -> { quickStop.set(true); }).show(); final LobbyGate gate = new LobbyGate(); countdown(d, QuickPlay.WAIT_MS, gate);
        final QuickPlay.Net net = testNet != null ? testNet : QuickPlay.net(this);
        new Thread(() -> {
            final String code = QuickPlay.find(net, QuickPlay.WAIT_MS, QuickPlay.POLL_MS, quickStop);
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed() || !gate.settle()) return;
                d.dismiss();
                if (code != null) foundThen(() -> startActivity(new Intent(this, OnlineInkActivity.class).putExtra(OnlineInkActivity.EXTRA_CODE, code)));
                else if (!quickStop.get()) new WzDialog(this).title(getString(R.string.hud_computer)).message(getString(R.string.ww_guest_cpu)).yes(getString(android.R.string.ok), () ->
                    startActivity(new Intent(this, InkActivity.class).putExtra(InkActivity.EXTRA_SEATS, new int[]{0, 2, -1, -1}).putExtra(InkActivity.EXTRA_TEMPLATE, chosenTemplate()))).show();
            });
        }).start();
    }

    private void onlineMenu() {
        new WzDialog(this).title(getString(R.string.ww_mode_online)).message(getString(R.string.ww_online_menu))
            .yes(getString(R.string.ww_create_room), () -> startActivity(new Intent(this, OnlineInkActivity.class).putExtra(OnlineInkActivity.EXTRA_CREATE, true).putExtra(OnlineInkActivity.EXTRA_TEMPLATE, chosenTemplate())))
            .extra(getString(R.string.ww_join_room), () -> new WzDialog(this).title(getString(R.string.ww_join_room)).message(getString(R.string.ww_join_msg)).input("ABC123", code -> {
                String c = code == null ? "" : code.trim().toUpperCase(java.util.Locale.ROOT);
                if (!c.isEmpty()) joinRoom(c); }).yes(getString(android.R.string.ok), null).show())
            .no(getString(R.string.not_now), null).show();
    }

    private void joinRoom(final String c) {
        new Thread(() -> { org.json.JSONObject r = WwApi.join(this, c); runOnUiThread(() -> {
            if (r.has("error")) { new WzDialog(this).title(getString(R.string.ww_mode_online)).message(getString(R.string.ww_join_failed)).yes(getString(android.R.string.ok), null).show(); return; }
            startActivity(new Intent(this, OnlineInkActivity.class).putExtra(OnlineInkActivity.EXTRA_CODE, c)); }); }).start();
    }
}
