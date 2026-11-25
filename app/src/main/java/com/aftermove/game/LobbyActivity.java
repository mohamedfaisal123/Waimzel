package com.aftermove.game;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Room screen for a match on this phone: four seats, each with the hero in an outfit (seat 1 is you, wearing your equipped outfit),
 * the computer level or the local player label, then Start. Bluetooth rooms use RoomActivity instead; there is no online room yet.
 */
public class LobbyActivity extends BaseActivity implements Ui.Themed {
    static final String EXTRA_SEATS = "seats", EXTRA_TEMPLATE = "template", EXTRA_MODE = "mode";
    private int[] seats = {0, 1, -1, -1};
    private LinearLayout slots;
    private TextView status, startBtn;
    private final boolean[] ready = new boolean[4];
    private int template, mode;

    private int dp(float v) { return Wz.dp(this, v); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Look.apply(Points.skin(this));
        int[] ex = getIntent().getIntArrayExtra(EXTRA_SEATS); if (ex != null && ex.length == 4) seats = ex;
        template = getIntent().getIntExtra(EXTRA_TEMPLATE, 0); mode = getIntent().getIntExtra(EXTRA_MODE, WallWarEntryActivity.LOCAL);
        FrameLayout root = new FrameLayout(this); root.setLayoutDirection(View.LAYOUT_DIRECTION_LTR); root.setBackgroundColor(0xFF1C1747);
        ImageView bg = new ImageView(this); bg.setImageBitmap(Wz.asset(this, "home/bg_blur.webp", 1280)); bg.setScaleType(ImageView.ScaleType.CENTER_CROP);
        bg.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        root.addView(bg, new FrameLayout.LayoutParams(-1, -1));
        FrameLayout.LayoutParams bp = new FrameLayout.LayoutParams(dp(42), dp(42), Gravity.TOP | Gravity.START); bp.setMargins(dp(10), dp(8), 0, 0);
        root.addView(Wz.back(this), bp);
        TextView plate = Wz.text(this, getString(R.string.game_inkwar), 20, Color.WHITE); plate.setGravity(Gravity.CENTER);
        plate.setBackground(Wz.panel(this, 0xF03F1E96, 0xFFFFC93C, 18)); plate.setPadding(dp(26), dp(6), dp(26), dp(8));
        FrameLayout.LayoutParams pl = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.CENTER_HORIZONTAL); pl.topMargin = dp(8);
        root.addView(plate, pl);
        TextView badge = Wz.text(this, getString(R.string.ww_mode_local), 12, Color.WHITE); badge.setGravity(Gravity.CENTER);
        badge.setBackground(Wz.panel(this, 0xF01C1747, 0xFF5BD68C, 16)); badge.setPadding(dp(12), dp(6), dp(12), dp(7)); badge.setTag("mode_badge");
        FrameLayout.LayoutParams ba = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.END); ba.setMargins(0, dp(12), dp(12), 0);
        root.addView(badge, ba);

        slots = new LinearLayout(this); slots.setOrientation(LinearLayout.HORIZONTAL); slots.setGravity(Gravity.CENTER); slots.setTag("seats");
        FrameLayout.LayoutParams sp = new FrameLayout.LayoutParams(-1, -1); sp.setMargins(dp(24), dp(62), dp(24), dp(70));
        root.addView(slots, sp);
        status = Wz.text(this, "", 13, Color.WHITE); status.setGravity(Gravity.CENTER); status.setTag("status");
        status.setBackground(Wz.panel(this, 0xDD0E0B2B, 0x55FFFFFF, 16)); status.setPadding(dp(18), dp(8), dp(18), dp(9));
        FrameLayout.LayoutParams st = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.START); st.setMargins(dp(24), 0, 0, dp(14));
        root.addView(status, st);
        TextView hint = Wz.text(this, getString(R.string.ww_lobby_hint), 11, 0xFFFFD84A); hint.setGravity(Gravity.CENTER); hint.setSingleLine(false); hint.setTag("lobby_hint");
        FrameLayout.LayoutParams hl = new FrameLayout.LayoutParams(dp(300), -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL); hl.setMargins(0, 0, 0, dp(14));
        root.addView(hint, hl);
        TextView start = Wz.cta(this, R.string.start, "start", this::go); startBtn = start;
        FrameLayout.LayoutParams sg = new FrameLayout.LayoutParams(dp(180), -2, Gravity.BOTTOM | Gravity.END); sg.setMargins(0, 0, dp(24), dp(10));
        root.addView(start, sg);
        setContentView(root); Ads.attachBanner(this);
        refresh();
    }

    private boolean allReady() { if (activeCount() < 2) return false; for (int i = 0; i < 4; i++) if (seats[i] == 0 && !ready[i]) return false; return true; }
    private int activeCount() { int n = 0; for (int x : seats) if (x >= 0) n++; return n; }

    /** Tap on seats 2 to 4: empty, friend (another person on this device), then a computer at each level, then empty again. Seat 1 is always you. */
    private void cycle(int i) {
        if (i == 0 || Overlay.isShowing(this)) return;
        seats[i] = seats[i] >= 3 ? -1 : seats[i] + 1; ready[i] = false;
        refresh();
    }

    private void refresh() {
        slots.removeAllViews();
        int[] outfits = InkAvatars.outfits(this, 4);
        String[] lv = {"", getString(R.string.ww_easy), getString(R.string.ww_medium), getString(R.string.ww_hard)};
        for (int i = 0; i < 4; i++) {
            final int k = i;
            LinearLayout slot = new LinearLayout(this); slot.setOrientation(LinearLayout.VERTICAL); slot.setGravity(Gravity.CENTER_HORIZONTAL); slot.setTag("seat" + i);
            boolean on = seats[i] >= 0;
            slot.setBackground(Wz.panel(this, on ? 0xE62A1F6B : 0x992A1F6B, i == 0 ? 0xFFFFC93C : (on ? Look.COLORS[i] : 0x55FFFFFF), 18)); slot.setPadding(dp(6), dp(8), dp(6), dp(8));
            ImageView pic = new ImageView(this); pic.setScaleType(ImageView.ScaleType.FIT_CENTER);
            if (on) { Bitmap bm = InkAvatars.sprite(this, outfits[i], InkAvatars.FRONT); pic.setImageBitmap(bm); }
            else { pic.setImageResource(R.drawable.ic_help); pic.setAlpha(.35f); pic.setPadding(dp(30), dp(30), dp(30), dp(30)); }
            slot.addView(pic, new LinearLayout.LayoutParams(-1, 0, 1f));
            String name = !on ? getString(R.string.ww_seat_empty) : i == 0 ? getString(R.string.ww_you) : seats[i] > 0 ? getString(R.string.ww_computer_n, lv[Math.min(3, seats[i])]) : getString(R.string.ww_seat_person, i + 1);
            TextView nm = Wz.text(this, name, 11, Color.WHITE); nm.setGravity(Gravity.CENTER); nm.setSingleLine(true); nm.setTag("seat_label" + i);
            nm.setBackground(Wz.panel(this, 0xDD0E0B2B, 0, 10)); nm.setPadding(dp(6), dp(3), dp(6), dp(4));
            LinearLayout.LayoutParams nl = new LinearLayout.LayoutParams(-1, -2); nl.topMargin = dp(4); slot.addView(nm, nl);
            if (on) {
                boolean human = seats[i] == 0, isReady = !human || ready[i];
                TextView rc = Wz.text(this, getString(isReady ? R.string.ww_is_ready : R.string.ww_tap_ready), 11, isReady ? 0xFF0B3A1E : Color.WHITE); rc.setGravity(Gravity.CENTER); rc.setSingleLine(true); rc.setTag("ready" + i);
                rc.setShadowLayer(0, 0, 0, 0);
                rc.setBackground(isReady ? Wz.button(this, 0xFF7BE3A0, 0xFF3FB86F, 0xFF1C6B3C, 12) : Wz.button(this, 0xFF5A47B8, 0xFF3B2B8A, 0xFF1E1450, 12));
                rc.setPadding(dp(6), dp(5), dp(6), dp(7));
                if (human) { rc.setClickable(true); rc.setOnClickListener(v -> { if (!Overlay.isShowing(this)) { ready[k] = !ready[k]; refresh(); } }); }
                LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(-1, -2); rl.topMargin = dp(4); slot.addView(rc, rl);
            }
            slot.setClickable(true); slot.setOnClickListener(v -> cycle(k));
            LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(0, -1, 1f); sl.setMargins(dp(5), 0, dp(5), 0); slots.addView(slot, sl);
        }
        int n = activeCount();
        StringBuilder wait = new StringBuilder();
        for (int i = 0; i < 4; i++) if (seats[i] == 0 && !ready[i]) wait.append(wait.length() == 0 ? "" : ", ").append(i == 0 ? getString(R.string.ww_you) : getString(R.string.ww_seat_person, i + 1));
        status.setText(n < 2 ? getString(R.string.ww_need_two) : wait.length() > 0 ? getString(R.string.ww_waiting, wait) : getString(R.string.ww_ready));
        startBtn.setAlpha(allReady() ? 1f : .5f);
    }

    private void go() {
        if (Overlay.isShowing(this)) return;
        if (!allReady()) { refresh(); return; }
        startActivity(new Intent(this, InkActivity.class).putExtra(InkActivity.EXTRA_SEATS, seats).putExtra(InkActivity.EXTRA_TEMPLATE, template));
        finish();
    }
}
