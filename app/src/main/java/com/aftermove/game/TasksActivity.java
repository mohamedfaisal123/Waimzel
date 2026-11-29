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

/** Tasks: three tabs (daily, weekly, monthly). The server picks the tasks, counts progress from server-run matches only and pays coins and gems once per claim. */
public class TasksActivity extends BaseActivity {
    static AccountSync.Api testApi;   // test seam, null in the app
    private LinearLayout box, tabs; private TextView status;
    private View backV, titleV;
    private String tab = "daily"; private JSONObject data;
    private int dp(float v) { return Ui.dp(this, v); }
    @Override protected boolean padForSystemBars() { return false; }
    @Override protected void onBarsChanged() { if (titleV != null) Wz.toolbarInsets(this, titleV, backV, bars); if (box != null) box.setPadding(dp(16) + bars[0], dp(64), dp(16) + bars[2], dp(40)); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Look.apply(Points.skin(this));
        FrameLayout root = new FrameLayout(this); root.setBackgroundColor(0xFF14122A);
        android.graphics.Bitmap bg = Wz.asset(this, "home/bg_blur.webp", 1400);
        if (bg != null) { android.widget.ImageView iv = new android.widget.ImageView(this); iv.setImageBitmap(bg); iv.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP); root.addView(iv, new FrameLayout.LayoutParams(-1, -1)); }
        ScrollView sv = new ScrollView(this); sv.setTag("tasks_scroll");
        box = new LinearLayout(this); box.setOrientation(LinearLayout.VERTICAL); box.setGravity(Gravity.CENTER_HORIZONTAL);
        sv.addView(box, new FrameLayout.LayoutParams(-1, -2)); root.addView(sv, new FrameLayout.LayoutParams(-1, -1));
        TextView title = Wz.text(this, getString(R.string.tasks_title), 26, 0xFFFFE27A); View back = Wz.back(this); backV = back; titleV = title;
        Wz.toolbar(this, root, title, back);
        setContentView(root); onBarsChanged();
        refresh();
    }
    @Override protected void onResume() { super.onResume(); if (box != null) refresh(); }

    private AccountSync.Api api(android.content.Context app) { return testApi != null ? testApi : AccountSync.http(app); }
    private void refresh() {
        final android.content.Context app = getApplicationContext();
        new Thread(() -> {
            JSONObject j = null;
            try { AccountSync.Api a = api(app); String r = Session.hasAccount(app) && a != null ? a.get("/acct/tasks") : null; if (r != null) { j = new JSONObject(r); if (j.has("error")) j = null; } } catch (Exception e) { }
            final JSONObject d = j;
            runOnUiThread(() -> { if (!isFinishing() && !isDestroyed()) { data = d; render(); } });
        }).start();
    }
    private final java.util.Set<String> inFlight = new java.util.HashSet<>();
    private void act(final String path, final String period, final int slot) {
        final String key = path + period + slot; if (!inFlight.add(key)) return;   // repeated taps while a claim is in flight do nothing
        final android.content.Context app = getApplicationContext();
        new Thread(() -> {
            String m = null;
            try { AccountSync.Api a = api(app); String r = a == null ? null : a.post(path, new JSONObject().put("period", period).put("slot", slot).toString());
                JSONObject j = r == null ? null : new JSONObject(r);
                if (j == null) m = getString(R.string.invite_offline);
                else if (!j.optBoolean("ok")) m = getString(R.string.tasks_err);
                else { if (path.endsWith("claim")) { m = getString(R.string.tasks_got, j.optInt("coins"), j.optInt("gems")); AccountSync.pull(app, a); String st = a.get("/acct/state"); if (st != null) { JSONObject s = new JSONObject(st).optJSONObject("state"); if (s != null) Wallet.setFromServer(app, s.optInt("coins"), s.optInt("diamonds")); } } else m = getString(R.string.tasks_rerolled); }
            } catch (Exception e) { m = getString(R.string.invite_offline); }
            final String mm = m; runOnUiThread(() -> { if (isFinishing() || isDestroyed()) return; inFlight.remove(key); refresh(); if (status != null) status.setText(mm); });
        }).start();
    }
    private int typeRes(String t) { return "play".equals(t) ? R.string.tt_play : "win".equals(t) ? R.string.tt_win : "opponents".equals(t) ? R.string.tt_opp : "streak".equals(t) ? R.string.tt_streak : R.string.tt_login; }
    private TextView btn(String label, String tag, int style) {
        TextView v = Wz.text(this, label, 14, style == 0 ? 0xFF3A2200 : Color.WHITE); v.setTag(tag); v.setGravity(Gravity.CENTER);
        v.setBackground(style == 0 ? Wz.button(this, 0xFFFFD34D, 0xFFF2A81D, 0xFFB86A0A, 14) : style == 1 ? Wz.button(this, 0xFF6B4FD8, 0xFF4B33A8, 0xFFFFD34D, 14) : Wz.button(this, 0xFFB7A66E, 0xFF8C7A48, 0xFF5E5030, 14));
        v.setAlpha(style == 2 ? 0.75f : 1f); v.setPadding(dp(12), dp(5), dp(12), dp(5)); return v;
    }
    private void render() {
        box.removeAllViews();
        if (data == null) { TextView t = Wz.text(this, getString(R.string.invite_offline), 16, Color.WHITE); t.setTag("tasks_offline"); box.addView(t); box.addView(Wz.retry(this), new LinearLayout.LayoutParams(-2, -2)); return; }
        try {
            LinearLayout bar = new LinearLayout(this); bar.setOrientation(LinearLayout.HORIZONTAL); bar.setTag("tasks_tabs"); tabs = bar;
            String[] ids = {"daily", "weekly", "monthly"}; int[] names = {R.string.tasks_daily, R.string.tasks_weekly, R.string.tasks_monthly};
            for (int i = 0; i < 3; i++) { final String id = ids[i]; TextView t = btn(getString(names[i]), "tab_" + id, id.equals(tab) ? 0 : 1); t.setOnClickListener(v -> { tab = id; render(); }); LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(dp(112), -2); l.setMargins(dp(4), 0, dp(4), 0); bar.addView(t, l); }
            box.addView(bar);
            JSONObject p = data.getJSONObject("periods").getJSONObject(tab);
            TextView ends = Wz.text(this, getString(R.string.tasks_ends, p.optInt("endsInDays")) + "   " + getString(R.string.tasks_rerolls, data.optInt("rerollsLeft")), 12, Color.WHITE); ends.setTag("tasks_info");
            LinearLayout.LayoutParams el = new LinearLayout.LayoutParams(-2, -2); el.topMargin = dp(8); box.addView(ends, el);
            JSONArray ts = p.getJSONArray("tasks");
            for (int i = 0; i < ts.length(); i++) {
                final JSONObject t = ts.getJSONObject(i); final int slot = t.getInt("slot"); String state = t.getString("state");
                LinearLayout r = new LinearLayout(this); r.setOrientation(LinearLayout.HORIZONTAL); r.setGravity(Gravity.CENTER_VERTICAL); r.setTag("task_" + tab + "_" + slot);
                r.setBackground(Wz.button(this, 0xFF4A3A8A, 0xFF2E2260, 0xFF2E2260, 14)); r.setPadding(dp(14), dp(8), dp(14), dp(8));
                LinearLayout txt = new LinearLayout(this); txt.setOrientation(LinearLayout.VERTICAL);
                TextView a = Wz.text(this, getString(typeRes(t.getString("type")), t.getInt("need")), 15, Color.WHITE);
                TextView pr = Wz.text(this, t.getInt("have") + "/" + t.getInt("need") + "   +" + t.getInt("coins") + " " + getString(R.string.tasks_coins) + (t.getInt("gems") > 0 ? "  +" + t.getInt("gems") + " " + getString(R.string.tasks_gems) : ""), 13, 0xFFFFE27A); pr.setTag("task_reward_" + tab + "_" + slot);
                txt.addView(a); txt.addView(pr); r.addView(txt, new LinearLayout.LayoutParams(0, -2, 1f));
                if (!"claimed".equals(state)) { TextView rr = btn(getString(R.string.tasks_reroll), "reroll_" + tab + "_" + slot, 1); rr.setOnClickListener(v -> act("/acct/tasks/reroll", tab, slot)); LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-2, -2); l.rightMargin = dp(8); r.addView(rr, l); }
                TextView c = btn("claim".equals(state) ? getString(R.string.task_claim_btn, t.getInt("coins")) : "claimed".equals(state) ? "\u2713 " + getString(R.string.task_claimed) : getString(R.string.task_inprogress), "task_btn_" + tab + "_" + slot, "claim".equals(state) ? 0 : 2);
                c.setContentDescription(getString("claim".equals(state) ? R.string.a11y_claim : "claimed".equals(state) ? R.string.a11y_claimed : R.string.a11y_progress));
                if ("claim".equals(state)) c.setOnClickListener(v -> act("/acct/tasks/claim", tab, slot));
                r.addView(c);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(420), -2); lp.topMargin = dp(6); box.addView(r, lp);
            }
            status = Wz.text(this, "", 13, 0xFFFFE27A); status.setTag("tasks_status"); status.setGravity(Gravity.CENTER); box.addView(status);
        } catch (Exception e) { }
    }
}
