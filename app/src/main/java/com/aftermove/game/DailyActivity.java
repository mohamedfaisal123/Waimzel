package com.aftermove.game;

import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import org.json.JSONArray;
import org.json.JSONObject;

/** Daily rewards (v0.41): 7-day ladder with a streak, three daily tasks and the monthly season. The server decides every amount and day; this page shows them and asks to claim. */
public class DailyActivity extends BaseActivity {
    /** Test seam: a fake server. Null in the app. */
    static AccountSync.Api testApi;
    private LinearLayout box; private TextView status;
    private View backV, titleV;
    private int dp(float v) { return Ui.dp(this, v); }
    @Override protected boolean padForSystemBars() { return false; }
    @Override protected void onBarsChanged() { if (titleV != null) Wz.toolbarInsets(this, titleV, backV, bars); if (box != null) box.setPadding(dp(16) + bars[0], dp(64), dp(16) + bars[2], dp(40)); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Look.apply(Points.skin(this));
        FrameLayout root = new FrameLayout(this); root.setBackgroundColor(0xFF14122A);
        android.graphics.Bitmap bg = Wz.asset(this, "home/bg_blur.webp", 1400);
        if (bg != null) { android.widget.ImageView iv = new android.widget.ImageView(this); iv.setImageBitmap(bg); iv.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP); root.addView(iv, new FrameLayout.LayoutParams(-1, -1)); }
        ScrollView sv = new ScrollView(this); sv.setTag("daily_scroll");
        box = new LinearLayout(this); box.setOrientation(LinearLayout.VERTICAL); box.setGravity(Gravity.CENTER_HORIZONTAL);
        sv.addView(box, new FrameLayout.LayoutParams(-1, -2)); root.addView(sv, new FrameLayout.LayoutParams(-1, -1));
        TextView title = Wz.text(this, getString(R.string.daily_title), 26, 0xFFFFE27A); View back = Wz.back(this); backV = back; titleV = title;
        Wz.toolbar(this, root, title, back);
        setContentView(root); onBarsChanged();
        refresh();
    }
    @Override protected void onResume() { super.onResume(); if (box != null) refresh(); }

    private void refresh() {
        final android.content.Context app = getApplicationContext();
        new Thread(() -> {
            AccountSync.Api api = testApi != null ? testApi : AccountSync.http(app);
            final JSONObject d = AccountSync.daily(app, api);
            runOnUiThread(() -> { if (!isFinishing() && !isDestroyed()) render(d); });
        }).start();
    }

    private TextView glossy(String label, boolean on, String tag) {
        TextView v = Wz.text(this, label, 16, on ? 0xFF3A2200 : 0xFF5A4A2A); v.setTag(tag); v.setGravity(Gravity.CENTER);
        v.setBackground(on ? Wz.button(this, 0xFFFFD34D, 0xFFF2A81D, 0xFFB86A0A, 16) : Wz.button(this, 0xFFB7A66E, 0xFF8C7A48, 0xFF5E5030, 16));
        v.setAlpha(on ? 1f : 0.75f); v.setPadding(dp(14), dp(6), dp(14), dp(6)); return v;
    }
    private void claim(final String kind, final String id) {
        final android.content.Context app = getApplicationContext();
        new Thread(() -> {
            AccountSync.Api api = testApi != null ? testApi : AccountSync.http(app);
            final int g = AccountSync.claim(app, api, kind, id);
            runOnUiThread(() -> { if (isFinishing() || isDestroyed()) return; if (g > 0) refresh(); else if (status != null) status.setText(R.string.daily_offline); });
        }).start();
    }
    private int taskName(String id) { return "play1".equals(id) ? R.string.task_play1 : "play3".equals(id) ? R.string.task_play3 : R.string.task_win1; }

    private void render(JSONObject d) {
        box.removeAllViews();
        if (d == null) { TextView t = Wz.text(this, getString(R.string.daily_offline), 16, Color.WHITE); t.setTag("daily_offline"); box.addView(t); return; }
        try {
            JSONArray ladder = d.getJSONArray("ladder"); int streak = d.optInt("streak"); boolean claimed = d.optBoolean("claimed");
            TextView st = Wz.text(this, getString(R.string.daily_streak, streak), 18, 0xFFFFE27A); st.setTag("daily_streak"); box.addView(st);
            LinearLayout r = new LinearLayout(this); r.setOrientation(LinearLayout.HORIZONTAL); r.setTag("ladder"); r.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
            int next = claimed ? -1 : streak % 7;
            for (int i = 0; i < ladder.length(); i++) {
                LinearLayout c = new LinearLayout(this); c.setOrientation(LinearLayout.VERTICAL); c.setGravity(Gravity.CENTER); c.setTag("ladder_" + i);
                boolean done = claimed ? i < (streak - 1) % 7 + 1 : i < streak % 7;
                c.setBackground(Wz.button(this, done ? 0xFF3C8F55 : i == next ? 0xFFFFD34D : 0xFF4A3A8A, done ? 0xFF2A6B3E : i == next ? 0xFFF2A81D : 0xFF2E2260, done ? 0xFF1E4D2C : i == next ? 0xFFB86A0A : 0xFF1E1640, 12));
                TextView a = Wz.text(this, getString(R.string.daily_day, i + 1), 11, i == next ? 0xFF3A2200 : Color.WHITE), b = Wz.text(this, String.valueOf(ladder.getInt(i)), 16, i == next ? 0xFF3A2200 : 0xFFFFD34D);
                c.addView(a); c.addView(b);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(74), dp(52)); lp.setMargins(dp(3), dp(8), dp(3), dp(8)); r.addView(c, lp);
            }
            box.addView(r);
            TextView go = claimed ? glossy(getString(R.string.daily_claimed), false, "daily_claim") : glossy(getString(R.string.daily_claim, d.optInt("nextCoins")), true, "daily_claim");
            if (!claimed) go.setOnClickListener(v -> claim("daily", null));
            box.addView(go);
            TextView th = Wz.text(this, getString(R.string.daily_tasks), 18, 0xFFFFE27A); th.setPadding(0, dp(16), 0, dp(4)); box.addView(th);
            JSONArray tasks = d.getJSONArray("tasks");
            for (int i = 0; i < tasks.length(); i++) {
                final JSONObject t = tasks.getJSONObject(i); final String id = t.getString("id");
                LinearLayout row = new LinearLayout(this); row.setOrientation(LinearLayout.HORIZONTAL); row.setGravity(Gravity.CENTER_VERTICAL); row.setTag("task_" + id);
                TextView nm = Wz.text(this, getString(taskName(id)) + "   " + getString(R.string.task_progress, t.optInt("have"), t.optInt("need")), 15, Color.WHITE);
                row.addView(nm, new LinearLayout.LayoutParams(0, -2, 1f));
                boolean ready = t.optInt("have") >= t.optInt("need"), got = t.optBoolean("claimed");
                TextView b = got ? glossy(getString(R.string.task_claimed), false, "task_btn_" + id) : ready ? glossy(getString(R.string.task_claim, t.optInt("coins")), true, "task_btn_" + id) : glossy(getString(R.string.task_inprogress), false, "task_btn_" + id);
                b.setContentDescription(got ? "claimed" : ready ? "claim" : "progress");
                if (ready && !got) b.setOnClickListener(v -> claim("task", id));
                row.addView(b); LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(-1, -2); rp.setMargins(0, dp(4), 0, dp(4)); box.addView(row, rp);
            }
            JSONObject se = d.getJSONObject("season");
            TextView sh = Wz.text(this, getString(R.string.season_title, se.optInt("points"), se.optInt("endsInDays")), 16, 0xFFFFE27A); sh.setTag("season_title"); sh.setPadding(0, dp(16), 0, dp(4)); box.addView(sh);
            JSONArray tiers = se.optJSONArray("tiers"); StringBuilder sb = new StringBuilder();
            for (int i = tiers.length() - 1; i >= 0; i--) sb.append(tiers.getJSONObject(i).getInt("pts")).append(" = ").append(tiers.getJSONObject(i).getInt("coins")).append(i > 0 ? "   |   " : "");
            TextView tt = Wz.text(this, sb.toString(), 13, 0xFFBFD7FF); tt.setLayoutDirection(View.LAYOUT_DIRECTION_LTR); box.addView(tt);
            int pr = se.optInt("prevReward");
            if (pr > 0) { TextView sc = glossy(getString(R.string.season_claim, pr), true, "season_claim"); sc.setOnClickListener(v -> claim("season", null)); box.addView(sc); }
            TextView nt = Wz.text(this, getString(R.string.season_note), 11, 0xFFBFD7FF); nt.setPadding(0, dp(10), 0, 0); box.addView(nt);
            status = Wz.text(this, "", 14, 0xFF7CE0A0); status.setTag("status"); box.addView(status);
        } catch (Exception e) { CrashLog.note(getApplicationContext(), e); }
    }
    @Override public void finish() { super.finish(); overridePendingTransition(R.anim.page_back_in, R.anim.page_out); }
}
