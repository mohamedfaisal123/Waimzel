package com.aftermove.game;

import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/** The creator decides: an open room (anyone, up to the game's 10) or a fixed size (2 to 10) that can never be exceeded. */
public class StageCreateActivity extends BaseActivity implements Ui.Themed {
    private boolean open = true; private int max = 4;
    private LinearLayout openCard, fixedCard; private TextView num; private LinearLayout stepper;
    private int dp(int v) { return Ui.dp(this, v); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        FrameLayout root = new FrameLayout(this); root.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        android.graphics.Bitmap bgb = Wz.asset(this, "home/bg_blur.webp", 1400);
        if (bgb != null) root.setBackground(new android.graphics.drawable.BitmapDrawable(getResources(), bgb)); else root.setBackgroundColor(0xFF2B1459);
        LinearLayout col = new LinearLayout(this); col.setOrientation(LinearLayout.VERTICAL); col.setGravity(Gravity.CENTER_HORIZONTAL); col.setPadding(dp(24), dp(12), dp(24), dp(12));
        TextView title = new TextView(this); title.setText(R.string.stage_create_title); title.setTextColor(0xFFFFE27A); title.setTextSize(28); title.setTypeface(Wz.heavy()); title.setShadowLayer(8, 0, 3, 0xFF1C1747); title.setGravity(Gravity.CENTER);
        col.addView(title);
        LinearLayout row = new LinearLayout(this);
        openCard = card(R.string.stage_open_room, R.string.stage_open_sub, "stage_open", () -> { open = true; refresh(); });
        fixedCard = card(R.string.stage_fixed_room, R.string.stage_fixed_sub, "stage_fixed", () -> { open = false; refresh(); });
        LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(0, dp(110), 1f); cl.setMargins(dp(8), dp(14), dp(8), dp(8));
        row.addView(openCard, cl); row.addView(fixedCard, new LinearLayout.LayoutParams(cl));
        col.addView(row, new LinearLayout.LayoutParams(-1, -2));
        stepper = new LinearLayout(this); stepper.setGravity(Gravity.CENTER_VERTICAL);
        TextView minus = stepBtn("-", () -> { if (max > 2) { max--; refresh(); } }); minus.setTag("stage_minus");
        num = new TextView(this); num.setTextColor(0xFFFFFFFF); num.setTextSize(26); num.setTypeface(Wz.heavy()); num.setGravity(Gravity.CENTER); num.setTag("stage_max"); num.setShadowLayer(6, 0, 2, 0xFF1C1747);
        TextView plus = stepBtn("+", () -> { if (max < 10) { max++; refresh(); } }); plus.setTag("stage_plus");
        stepper.addView(minus, new LinearLayout.LayoutParams(dp(52), dp(52))); stepper.addView(num, new LinearLayout.LayoutParams(dp(170), -2)); stepper.addView(plus, new LinearLayout.LayoutParams(dp(52), dp(52)));
        col.addView(stepper, new LinearLayout.LayoutParams(-2, dp(56)));
        TextView go = Wz.cta(this, R.string.stage_make, "stage_make", this::make);
        LinearLayout.LayoutParams gl = new LinearLayout.LayoutParams(dp(260), dp(60)); gl.topMargin = dp(10); col.addView(go, gl);
        root.addView(col, new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER_VERTICAL));
        FrameLayout.LayoutParams bl = new FrameLayout.LayoutParams(dp(48), dp(48), Gravity.TOP | Gravity.START); bl.setMargins(dp(12), dp(8), 0, 0); root.addView(Wz.back(this), bl);
        setContentView(root); refresh();
    }

    private LinearLayout card(int title, int sub, String tag, Runnable r) {
        LinearLayout c = new LinearLayout(this); c.setOrientation(LinearLayout.VERTICAL); c.setGravity(Gravity.CENTER); c.setPadding(dp(14), dp(8), dp(14), dp(8)); c.setTag(tag);
        TextView t = new TextView(this); t.setText(title); t.setTextColor(0xFFFFFFFF); t.setTextSize(20); t.setTypeface(Wz.heavy()); t.setGravity(Gravity.CENTER);
        TextView s = new TextView(this); s.setText(sub); s.setTextColor(0xE6FFFFFF); s.setTextSize(13); s.setGravity(Gravity.CENTER);
        c.addView(t); c.addView(s); c.setOnClickListener(v -> r.run()); return c;
    }
    private TextView stepBtn(String s, Runnable r) {
        TextView t = new TextView(this); t.setText(s); t.setTextColor(0xFFFFFFFF); t.setTextSize(28); t.setTypeface(Wz.heavy()); t.setGravity(Gravity.CENTER);
        t.setBackground(Wz.button(this, 0xFF8A63F0, Wz.PURPLE, Wz.GOLD, 26)); t.setOnClickListener(v -> r.run()); return t;
    }
    private void refresh() {
        openCard.setBackground(open ? Wz.button(this, 0xFF8A63F0, Wz.PURPLE, Wz.GOLD, 18) : Wz.panel(this, 0xB31C1747, 0x66FFFFFF, 18));
        fixedCard.setBackground(!open ? Wz.button(this, 0xFF8A63F0, Wz.PURPLE, Wz.GOLD, 18) : Wz.panel(this, 0xB31C1747, 0x66FFFFFF, 18));
        stepper.setVisibility(open ? View.INVISIBLE : View.VISIBLE);
        num.setText(getString(R.string.stage_players_n, max));
    }
    private void make() {
        startActivity(new Intent(this, StageActivity.class).putExtra(StageActivity.EXTRA_MODE, "create").putExtra(StageActivity.EXTRA_MAX, open ? 0 : max));
        finish();
    }
    int maxForTest() { return open ? 0 : max; }
}
