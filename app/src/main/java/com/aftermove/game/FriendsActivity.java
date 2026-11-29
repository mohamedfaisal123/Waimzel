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

/** Friends: add by invite code, accept or decline requests, remove. The server only ever shows other players by code. */
public class FriendsActivity extends BaseActivity {
    static AccountSync.Api testApi;   // test seam, null in the app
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
        ScrollView sv = new ScrollView(this); sv.setTag("friends_scroll");
        box = new LinearLayout(this); box.setOrientation(LinearLayout.VERTICAL); box.setGravity(Gravity.CENTER_HORIZONTAL);
        sv.addView(box, new FrameLayout.LayoutParams(-1, -2)); root.addView(sv, new FrameLayout.LayoutParams(-1, -1));
        TextView title = Wz.text(this, getString(R.string.friends_title), 26, 0xFFFFE27A); View back = Wz.back(this); backV = back; titleV = title;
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
            try { AccountSync.Api a = api(app); String r = Session.hasAccount(app) && a != null ? a.get("/acct/friends") : null; if (r != null) { j = new JSONObject(r); if (j.has("error")) j = null; } } catch (Exception e) { }
            final JSONObject d = j;
            runOnUiThread(() -> { if (!isFinishing() && !isDestroyed()) render(d); });
        }).start();
    }
    private void act(final String path, final String code, final int okMsg) {
        final android.content.Context app = getApplicationContext();
        new Thread(() -> {
            String m;
            try { AccountSync.Api a = api(app); String r = a == null ? null : a.post(path, new JSONObject().put("code", code.trim()).toString());
                JSONObject j = r == null ? null : new JSONObject(r);
                m = j == null ? getString(R.string.invite_offline) : j.optBoolean("ok") ? getString(okMsg) : getString(R.string.friends_err);
            } catch (Exception e) { m = getString(R.string.invite_offline); }
            final String mm = m; runOnUiThread(() -> { if (isFinishing() || isDestroyed()) return; refresh(); if (status != null) status.setText(mm); });
        }).start();
    }
    private TextView btn(String label, String tag, boolean gold) {
        TextView v = Wz.text(this, label, 14, gold ? 0xFF3A2200 : Color.WHITE); v.setTag(tag); v.setGravity(Gravity.CENTER);
        v.setBackground(gold ? Wz.button(this, 0xFFFFD34D, 0xFFF2A81D, 0xFFB86A0A, 14) : Wz.button(this, 0xFF6B4FD8, 0xFF4B33A8, 0xFFFFD34D, 14));
        v.setPadding(dp(12), dp(5), dp(12), dp(5)); return v;
    }
    private void row(String code, String tag, String[] labels, String[] paths, int[] oks) {
        LinearLayout r = new LinearLayout(this); r.setOrientation(LinearLayout.HORIZONTAL); r.setGravity(Gravity.CENTER_VERTICAL); r.setTag(tag + "_" + code);
        r.setBackground(Wz.button(this, 0xFF4A3A8A, 0xFF2E2260, 0xFF2E2260, 14)); r.setPadding(dp(14), dp(8), dp(14), dp(8));
        TextView t = Wz.text(this, code, 18, Color.WHITE); r.addView(t, new LinearLayout.LayoutParams(0, -2, 1f));
        for (int i = 0; i < labels.length; i++) { final int k = i; TextView b = btn(labels[i], tag + "_btn" + i, i == 0); b.setOnClickListener(v -> act(paths[k], code, oks[k])); LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-2, -2); l.leftMargin = dp(8); r.addView(b, l); }
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(360), -2); lp.topMargin = dp(6); box.addView(r, lp);
    }
    private void head(String s) { TextView h = Wz.text(this, s, 15, 0xFFFFE27A); LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(dp(360), -2); l.topMargin = dp(12); box.addView(h, l); }

    private void render(JSONObject d) {
        box.removeAllViews();
        if (d == null) { TextView t = Wz.text(this, getString(R.string.invite_offline), 16, Color.WHITE); t.setTag("friends_offline"); box.addView(t); box.addView(Wz.retry(this), new LinearLayout.LayoutParams(-2, -2)); return; }
        try {
            TextView add = btn(getString(R.string.friends_add), "friends_add", true);
            add.setOnClickListener(v -> new WzDialog(this).title(getString(R.string.friends_add)).message(getString(R.string.friends_add_msg)).input("ABC1234", c -> { if (c != null && !c.trim().isEmpty()) act("/acct/friends/add", c, R.string.friends_asked); }).yes(getString(android.R.string.ok), null).show());
            LinearLayout.LayoutParams al = new LinearLayout.LayoutParams(dp(360), -2); box.addView(add, al);
            status = Wz.text(this, getString(R.string.friends_mine, d.optString("mine")), 13, Color.WHITE); status.setTag("friends_status"); status.setGravity(Gravity.CENTER); box.addView(status);
            JSONArray in = d.optJSONArray("incoming"), fr = d.optJSONArray("friends"), out = d.optJSONArray("outgoing");
            if (in != null && in.length() > 0) { head(getString(R.string.friends_requests)); for (int i = 0; i < in.length(); i++) row(in.getJSONObject(i).getString("code"), "req", new String[]{getString(R.string.friends_accept), getString(R.string.friends_decline)}, new String[]{"/acct/friends/accept", "/acct/friends/remove"}, new int[]{R.string.friends_now, R.string.friends_removed}); }
            head(getString(R.string.friends_list));
            if (fr == null || fr.length() == 0) { TextView e = Wz.text(this, getString(R.string.friends_none), 14, Color.WHITE); e.setTag("friends_none"); box.addView(e); }
            else for (int i = 0; i < fr.length(); i++) row(fr.getJSONObject(i).getString("code"), "fr", new String[]{getString(R.string.friends_remove)}, new String[]{"/acct/friends/remove"}, new int[]{R.string.friends_removed});
            if (out != null && out.length() > 0) { head(getString(R.string.friends_waiting)); for (int i = 0; i < out.length(); i++) row(out.getJSONObject(i).getString("code"), "out", new String[]{getString(R.string.friends_cancel)}, new String[]{"/acct/friends/remove"}, new int[]{R.string.friends_removed}); }
        } catch (Exception e) { }
    }
}
