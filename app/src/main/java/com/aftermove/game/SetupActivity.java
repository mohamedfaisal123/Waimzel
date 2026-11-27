package com.aftermove.game;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.HorizontalScrollView;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Pick 2 to 4 seats (person on this phone or computer level) and a board, then start. */
public class SetupActivity extends BaseActivity implements Ui.Themed {
    private final SeatView[] seats = new SeatView[4];
    private final TemplateThumb[] thumbs = new TemplateThumb[Game.TEMPLATES.length + 1];
    private int template = -1;
    private boolean ink;
    private final SkinThumb[] skinThumbs = new SkinThumb[Look.SKINS.length];

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Look.apply(Points.skin(this));
        ink = getIntent().getIntExtra("game", 0) == 1;
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.bg(this));
        root.setPadding(dp(16), dp(16), dp(16), dp(16));
        root.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        // landscape: seats on the left, board and look pickers on the right
        LinearLayout body = new LinearLayout(this); body.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout left = new LinearLayout(this); left.setOrientation(LinearLayout.VERTICAL); left.setTag("setup_left");
        LinearLayout right = new LinearLayout(this); right.setOrientation(LinearLayout.VERTICAL); right.setTag("setup_right");
        LinearLayout.LayoutParams colp = new LinearLayout.LayoutParams(0, -1, 1f); colp.setMargins(dp(6), 0, dp(6), 0);
        android.widget.ScrollView leftScroll = new android.widget.ScrollView(this); leftScroll.addView(left); leftScroll.setFillViewport(true);
        body.addView(leftScroll, colp); body.addView(right, new LinearLayout.LayoutParams(colp));
        root.addView(body, new LinearLayout.LayoutParams(-1, 0, 1f));


        int lv = Feedback.level(this), np = Feedback.players(this);
        int[] init = {0, lv, np > 2 ? lv : -1, np > 3 ? lv : -1};
        LinearLayout seatRow = null;
        for (int i = 0; i < 4; i++) {
            final SeatView sv = new SeatView(this, i);
            sv.type = init[i];
            sv.setOnClickListener(v -> cycle(sv));
            if (i % 2 == 0) { seatRow = new LinearLayout(this); seatRow.setOrientation(LinearLayout.HORIZONTAL); left.addView(seatRow, new LinearLayout.LayoutParams(-1, -2)); }
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
            lp.topMargin = dp(8); lp.leftMargin = dp(4); lp.rightMargin = dp(4);
            seatRow.addView(sv, lp);
            seats[i] = sv;
        }

        TextView hint = new TextView(this);
        hint.setText(R.string.seat_hint); hint.setTextColor(Ui.muted(this)); hint.setTextSize(13);
        hint.setPadding(0, dp(6), 0, dp(10));
        left.addView(hint);

        HorizontalScrollView hs = new HorizontalScrollView(this);
        LinearLayout strip = new LinearLayout(this);
        strip.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = -1; i < Game.TEMPLATES.length; i++) {
            final TemplateThumb th = new TemplateThumb(this, i); th.ink = ink;
            thumbs[i + 1] = th;
            th.setOnClickListener(v -> pick(th));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
            lp.rightMargin = dp(8);
            strip.addView(th, lp);
        }
        hs.addView(strip);
        right.addView(hs);

        HorizontalScrollView ss = new HorizontalScrollView(this);
        LinearLayout sstrip = new LinearLayout(this);
        for (int i = 0; i < Look.SKINS.length; i++) {
            final SkinThumb st = new SkinThumb(this, i);
            skinThumbs[i] = st;
            st.setOnClickListener(v -> pickSkin(st));
            LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(-2, -2);
            sl.rightMargin = dp(8);
            sstrip.addView(st, sl);
        }
        ss.addView(sstrip);
        LinearLayout.LayoutParams ssl = new LinearLayout.LayoutParams(-1, -2);
        ssl.topMargin = dp(10);
        right.addView(ss, ssl);


        ImageButton go = new ImageButton(this);
        go.setImageResource(R.drawable.ic_pass);
        go.setContentDescription(getString(R.string.start));
        go.setBackground(Ui.button(this, Ui.gold(this))); go.setColorFilter(Ui.text(this));
        go.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
        go.setPadding(dp(14), dp(14), dp(14), dp(14));
        go.setOnClickListener(v -> start());
        LinearLayout goRow = new LinearLayout(this);
        goRow.addView(go, new LinearLayout.LayoutParams(0, dp(64), 1f));
        {
            ImageButton bt = new ImageButton(this);
            bt.setImageResource(R.drawable.ic_bluetooth);
            bt.setContentDescription(getString(R.string.bt_title));
            bt.setBackground(Ui.button(this, Ui.cyan(this))); bt.setColorFilter(Ui.text(this));
            bt.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
            bt.setPadding(dp(14), dp(14), dp(14), dp(14));
            bt.setOnClickListener(v -> { if (!Overlay.isShowing(this)) startActivity(new Intent(this, BluetoothActivity.class).putExtra("game", ink ? 1 : 0)); });
            LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(dp(72), dp(64));
            bl.leftMargin = dp(8);
            goRow.addView(bt, bl);
        }
        {
            android.widget.Button on = new android.widget.Button(this);
            on.setText(R.string.stage_online); on.setAllCaps(false); on.setTextColor(0xFFFFFFFF); on.setTag("setup_online");
            on.setBackground(Ui.button(this, Ui.gold(this)));
            on.setOnClickListener(v -> { if (!Overlay.isShowing(this)) startActivity(new Intent(this, StageLobbyActivity.class)); });
            LinearLayout.LayoutParams ol = new LinearLayout.LayoutParams(dp(130), dp(64)); ol.leftMargin = dp(8);
            goRow.addView(on, ol);
        }
        root.addView(goRow, new LinearLayout.LayoutParams(-1, dp(64)));
        setContentView(root); Ads.attachBanner(this);
        refresh();
    }

    @Override protected void onResume() { super.onResume(); refresh(); }

    private void cycle(SeatView sv) {
        int next = sv.type + 1;
        if (next > 3) next = sv.seat < 2 ? 0 : -1;       // seats 1 and 2 are always in the game
        if (sv.type == -1 && sv.seat < 2) next = 0;
        sv.type = next;
        sv.invalidate();
    }

    private void pickSkin(final SkinThumb st) {
        if (Overlay.isShowing(this)) return;
        if (Points.isSkinOwned(this, st.index)) { Points.selectSkin(this, st.index); refresh(); return; }
        askAd(() -> { Points.unlockSkin(this, st.index); Points.selectSkin(this, st.index); refresh(); });
    }

    /** One finished rewarded ad unlocks one item for good. Nothing is unlocked when no ad could be shown or it was not finished. */
    private void askAd(final Runnable unlock) {
        Overlay.show(this, getString(R.string.unlock_title), getString(R.string.unlock_body),
                R.string.watch_ad, () -> RewardedAds.provider.show(this, new RewardedAds.Result() {
                    @Override public void onRewarded() { runOnUiThread(unlock); }
                    @Override public void onUnavailable() { runOnUiThread(() -> Overlay.show(SetupActivity.this, getString(R.string.ad_title), getString(R.string.ad_body), R.string.close, null, 0, null)); }
                }), R.string.not_now, null);
    }

    /** Chosen INK template; "random" picks one of the unlocked templates. */
    private int inkTemplate() {
        if (template >= 0) return template;
        java.util.List<Integer> ok = new java.util.ArrayList<>();
        for (int t = 0; t < InkGame.TEMPLATE_COUNT; t++) if (Points.isUnlocked(this, t)) ok.add(t);
        return ok.get(new java.util.Random().nextInt(ok.size()));
    }

    private void refresh() {
        for (SkinThumb st : skinThumbs) { if (st == null) continue; st.locked = !Points.isSkinOwned(this, st.index); st.selected = st.index == Points.skin(this); st.invalidate(); }
        for (SeatView sv : seats) if (sv != null) sv.invalidate();
        for (TemplateThumb th : thumbs) {
            if (th == null) continue;
            th.locked = th.index >= 0 && !Points.isUnlocked(this, th.index);
            th.selected = th.index == template;
            th.invalidate();
        }
    }

    private void pick(final TemplateThumb th) {
        if (Overlay.isShowing(this)) return;
        if (th.index >= 0 && th.locked) {
            askAd(() -> { Points.unlockTemplate(this, th.index); template = th.index; refresh(); });
            return;
        }
        template = th.index;
        refresh();
    }

    int[] seatTypesForTest() { int[] a = new int[4]; for (int i = 0; i < 4; i++) a[i] = seats[i].type; return a; }

    private void start() {
        if (Overlay.isShowing(this)) return;
        int[] t = seatTypesForTest();
        if (ink) { startActivity(new Intent(this, InkActivity.class).putExtra(InkActivity.EXTRA_SEATS, t).putExtra(InkActivity.EXTRA_TEMPLATE, inkTemplate())); return; }
        startActivity(new Intent(this, GameActivity.class).putExtra(GameActivity.EXTRA_SEATS, t).putExtra(GameActivity.EXTRA_TEMPLATE, template));
    }
}
