package com.aftermove.game;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.aftermove.game.net.StageClient;

/** Entry to online rooms: quick match (a room with players near your level), create a room and share the invite, or join with a code or invite link. */
public class StageLobbyActivity extends BaseActivity implements Ui.Themed {
    private EditText codeBox; private TextView note;
    private int dp(int v) { return Ui.dp(this, v); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL); { android.graphics.Bitmap bgb = Wz.asset(this, "home/bg_blur.webp", 1400); if (bgb != null) root.setBackground(new android.graphics.drawable.BitmapDrawable(getResources(), bgb)); else root.setBackgroundColor(0xFF2B1459); }
        root.setPadding(dp(24), dp(16), dp(24), dp(16)); root.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView title = new TextView(this); title.setText(R.string.stage_online); title.setTextColor(0xFFFFE27A); title.setTextSize(28); title.setTypeface(Wz.heavy()); title.setShadowLayer(8, 0, 3, 0xFF1C1747); title.setGravity(Gravity.CENTER); root.addView(title);
        TextView hint = new TextView(this); hint.setText(R.string.stage_hint); hint.setTextColor(0xFFFFFFFF); hint.setShadowLayer(6, 0, 2, 0xFF1C1747); hint.setTextSize(14); hint.setGravity(Gravity.CENTER); hint.setPadding(0, dp(6), 0, dp(12)); root.addView(hint);
        LinearLayout row = new LinearLayout(this);
        Button q = big(R.string.stage_quick, v -> open("match", null)); q.setTag("stage_quick");
        Button c = big(R.string.stage_create, v -> startActivity(new Intent(this, StageCreateActivity.class))); c.setTag("stage_create");
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(72), 1f); lp.setMarginEnd(dp(6));   // outer edges flush with the code row below
        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(0, dp(72), 1f); lp2.setMarginStart(dp(6));
        row.addView(q, lp); row.addView(c, lp2);
        root.addView(row, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout join = new LinearLayout(this); join.setGravity(Gravity.CENTER_VERTICAL);
        codeBox = new EditText(this); codeBox.setHint(R.string.stage_code_hint); codeBox.setTextColor(0xFFFFFFFF); codeBox.setHintTextColor(0xCCFFFFFF); codeBox.setBackground(Wz.panel(this, 0xCC1C1747, 0xFFFFE27A, 14)); codeBox.setPadding(dp(14), 0, dp(14), 0); codeBox.setMaxLines(1);
        codeBox.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(8), new android.text.InputFilter.AllCaps()}); codeBox.setTag("stage_code_box");
        join.addView(codeBox, new LinearLayout.LayoutParams(0, dp(56), 1f));
        Button j = big(R.string.stage_join, v -> joinCode()); j.setTag("stage_join");
        LinearLayout.LayoutParams jp = new LinearLayout.LayoutParams(dp(130), dp(56)); jp.setMarginStart(dp(8)); join.addView(j, jp);
        LinearLayout.LayoutParams jl = new LinearLayout.LayoutParams(-1, -2); jl.topMargin = dp(14); root.addView(join, jl);
        note = new TextView(this); note.setTextColor(0xFFFF8A8A); note.setTextSize(14); note.setTag("stage_note"); note.setGravity(Gravity.CENTER); root.addView(note);
        FrameLayout shell = new FrameLayout(this); shell.addView(root, new FrameLayout.LayoutParams(-1, -1));
        FrameLayout.LayoutParams bp = new FrameLayout.LayoutParams(dp(42), dp(42), Gravity.TOP | Gravity.START); bp.setMargins(dp(10), dp(8), 0, 0); shell.addView(Wz.back(this), bp);
        setContentView(shell);
        handle(getIntent());
    }

    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); setIntent(i); handle(i); }

    /** An invite link waimzel://room/CODE fills the code box and joins; the code is checked before anything is used. */
    private void handle(Intent i) {
        Uri u = i == null ? null : i.getData();
        if (u == null || !"waimzel".equals(u.getScheme()) || !"room".equals(u.getHost())) return;
        String c = u.getLastPathSegment();
        if (c != null) { c = c.toUpperCase(java.util.Locale.ROOT); codeBox.setText(c); joinCode(); }
    }

    private Button big(int label, View.OnClickListener l) {
        Button x = new Button(this); x.setText(label); x.setAllCaps(false); x.setTextColor(0xFFFFFFFF); x.setTextSize(17); x.setTypeface(Wz.heavy()); x.setBackground(Wz.button(this, 0xFF8A63F0, Wz.PURPLE, Wz.GOLD, 16)); x.setOnClickListener(l); return x;
    }

    private void joinCode() {
        String c = codeBox.getText().toString().trim().toUpperCase(java.util.Locale.ROOT);
        if (!StageClient.validCode(c)) { note.setText(R.string.stage_bad_code); return; }
        open("code", c);
    }

    private void open(String mode, String code) {
        note.setText("");
        startActivity(new Intent(this, StageActivity.class).putExtra(StageActivity.EXTRA_MODE, mode).putExtra(StageActivity.EXTRA_CODE, code));
    }
}
