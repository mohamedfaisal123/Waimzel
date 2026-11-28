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

/** Weekly leaderboard: the top players by XP from server-run matches this week (Monday to Sunday, UTC). Players show as codes. */
public class BoardActivity extends BaseActivity {
    static AccountSync.Api testApi;   // test seam, null in the app
    private LinearLayout box;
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
        ScrollView sv = new ScrollView(this); sv.setTag("board_scroll");
        box = new LinearLayout(this); box.setOrientation(LinearLayout.VERTICAL); box.setGravity(Gravity.CENTER_HORIZONTAL);
        sv.addView(box, new FrameLayout.LayoutParams(-1, -2)); root.addView(sv, new FrameLayout.LayoutParams(-1, -1));
        TextView title = Wz.text(this, getString(R.string.wk_board_title), 26, 0xFFFFE27A); View back = Wz.back(this); backV = back; titleV = title;
        Wz.toolbar(this, root, title, back);
        setContentView(root); onBarsChanged();
        final android.content.Context app = getApplicationContext();
        new Thread(() -> {
            JSONObject j = null;
            try { AccountSync.Api a = testApi != null ? testApi : AccountSync.http(app); String r = Session.hasAccount(app) && a != null ? a.get("/acct/leaderboard") : null; if (r != null) { j = new JSONObject(r); if (j.has("error")) j = null; } } catch (Exception e) { }
            final JSONObject d = j;
            runOnUiThread(() -> { if (!isFinishing() && !isDestroyed()) render(d); });
        }).start();
    }

    private void render(JSONObject d) {
        box.removeAllViews();
        if (d == null) { TextView t = Wz.text(this, getString(R.string.invite_offline), 16, Color.WHITE); t.setTag("board_offline"); box.addView(t); return; }
        try {
            JSONObject me = d.getJSONObject("me");
            TextView h = Wz.text(this, me.optInt("rank") > 0 ? getString(R.string.board_me, me.optInt("rank"), me.optInt("points")) : getString(R.string.board_me_none), 16, 0xFFFFE27A); h.setTag("board_me"); box.addView(h);
            TextView note = Wz.text(this, getString(R.string.board_note), 12, Color.WHITE); box.addView(note);
            JSONArray top = d.getJSONArray("top");
            if (top.length() == 0) { TextView e = Wz.text(this, getString(R.string.board_empty), 14, Color.WHITE); e.setTag("board_empty"); box.addView(e); }
            for (int i = 0; i < top.length(); i++) {
                JSONObject p = top.getJSONObject(i); boolean mine = p.optBoolean("me");
                LinearLayout r = new LinearLayout(this); r.setOrientation(LinearLayout.HORIZONTAL); r.setGravity(Gravity.CENTER_VERTICAL); r.setTag("board_row_" + p.getInt("rank")); r.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
                r.setBackground(mine ? Wz.button(this, 0xFFFFD34D, 0xFFF2A81D, 0xFFB86A0A, 14) : Wz.button(this, 0xFF4A3A8A, 0xFF2E2260, 0xFF2E2260, 14)); r.setPadding(dp(14), dp(7), dp(14), dp(7));
                int fg = mine ? 0xFF3A2200 : Color.WHITE;
                TextView rk = Wz.text(this, "#" + p.getInt("rank"), 16, fg), cd = Wz.text(this, p.getString("code"), 16, fg), pt = Wz.text(this, String.valueOf(p.getInt("points")), 16, fg);
                r.addView(rk, new LinearLayout.LayoutParams(dp(52), -2)); r.addView(cd, new LinearLayout.LayoutParams(0, -2, 1f)); r.addView(pt);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(360), -2); lp.topMargin = dp(5); box.addView(r, lp);
            }
        } catch (Exception e) { }
    }
}
