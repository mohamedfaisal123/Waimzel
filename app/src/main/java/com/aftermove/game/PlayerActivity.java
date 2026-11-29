package com.aftermove.game;

import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.text.DateFormat;
import java.util.Date;

/** Another player's public profile: picture, username, level, friends and join date. Read only; only the add-friend button acts. */
public class PlayerActivity extends BaseActivity {
    private LinearLayout card;
    private String name;
    private int dp(float v) { return Ui.dp(this, v); }
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        name = getIntent().getStringExtra("name"); if (name == null) name = "";
        android.widget.FrameLayout root = new android.widget.FrameLayout(this);
        root.setBackgroundColor(0xFF14122A);
        card = new LinearLayout(this); card.setOrientation(LinearLayout.VERTICAL); card.setGravity(Gravity.CENTER_HORIZONTAL); card.setTag("player_card");
        card.setBackground(Wz.panel(this, 0xDD140C3C, 0xFF6A5BD8, 18)); card.setPadding(dp(20), dp(16), dp(20), dp(16));
        android.widget.FrameLayout.LayoutParams lp = new android.widget.FrameLayout.LayoutParams(dp(340), -2, Gravity.CENTER);
        root.addView(card, lp);
        setContentView(root);
        show(null);
        String preset = getIntent().getStringExtra("json");   // tests only: a ready answer instead of the network call
        if (preset != null) { try { show(new org.json.JSONObject(preset)); } catch (org.json.JSONException ignored) { } return; }
        CloudAuth.call(this, "GET", "/acct/player?name=" + android.net.Uri.encode(name), null, true, false, (ok, err, r) -> {
            if (isFinishing()) return;
            if (ok) show(r); else { Toast.makeText(this, R.string.prof_player_none, Toast.LENGTH_LONG).show(); finish(); }
        });
    }
    private TextView t(String s, float sp, int color, String tag) { TextView v = Wz.text(this, s, sp, color); v.setGravity(Gravity.CENTER); v.setTag(tag); return v; }
    private void show(org.json.JSONObject r) {
        card.removeAllViews();
        int avatar = r == null ? 0 : r.optInt("avatar");
        card.addView(Avatar.view(this, avatar, 84), new LinearLayout.LayoutParams(dp(84), dp(84)));
        card.addView(t(name, 22, 0xFFFFE27A, "player_name"), new LinearLayout.LayoutParams(-2, -2));
        if (r == null) { card.addView(t(getString(R.string.prof_loading), 14, 0xFFD6CCFF, "player_loading")); return; }
        int xp = r.optInt("xp"); int lv = Level.levelFor(xp);
        card.addView(t(getString(R.string.prof_level, lv, getString(Level.titleRes(lv))), 14, 0xFFD6CCFF, "player_level"));
        card.addView(t(getString(R.string.prof_friends_n, r.optInt("friends")), 14, Color.WHITE, "player_friends"));
        long since = r.optLong("since");
        if (since > 0) card.addView(t(getString(R.string.prof_since, DateFormat.getDateInstance(DateFormat.MEDIUM, getResources().getConfiguration().locale).format(new Date(since))), 12, 0xFFD6CCFF, "player_since"));
        String rel = r.optString("relation");
        if (!r.optBoolean("self") && "none".equals(rel)) {
            TextView add = Wz.text(this, getString(R.string.prof_friend_add), 14, 0xFF3A2200); add.setTag("player_add"); add.setGravity(Gravity.CENTER); add.setSingleLine(true); add.setShadowLayer(0, 0, 0, 0);
            add.setBackground(Wz.button(this, 0xFFFFD34D, 0xFFE59A12, 0xFF7A4A00, 14)); add.setPadding(dp(18), dp(5), dp(18), dp(8));
            add.setOnClickListener(x -> {
                Busy.show(this, R.string.busy_server);
                try { org.json.JSONObject o = new org.json.JSONObject(); o.put("name", name);
                    CloudAuth.call(this, "POST", "/acct/friends/add", o, true, false, (ok, err, rr) -> { Busy.hide(this); Toast.makeText(this, ok ? R.string.prof_asked : R.string.profile_err_net, Toast.LENGTH_SHORT).show(); if (ok) { add.setVisibility(View.GONE); } });
                } catch (org.json.JSONException e) { Busy.hide(this); }
            });
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, dp(42)); p.topMargin = dp(10); card.addView(add, p);
        } else if ("friends".equals(rel)) card.addView(t(getString(R.string.prof_now_friends), 14, 0xFF7CE6A0, "player_rel"));
        else if ("pending".equals(rel)) card.addView(t(getString(R.string.prof_asked), 14, 0xFFD6CCFF, "player_rel"));
    }
}
