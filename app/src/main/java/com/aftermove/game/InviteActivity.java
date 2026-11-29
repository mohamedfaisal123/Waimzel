package com.aftermove.game;

import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import org.json.JSONObject;

/** Invite a friend: shows the account's invite code on a card, shares it as text, and takes a friend's code. Reward amounts come from the server config; while they are 0 nothing is paid and the page says so. */
public class InviteActivity extends BaseActivity {
    static AccountSync.Api testApi;   // test seam, null in the app
    private LinearLayout box; private TextView codeTv, info, status; private String code = "";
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
        box = new LinearLayout(this); box.setOrientation(LinearLayout.VERTICAL); box.setGravity(Gravity.CENTER_HORIZONTAL);
        root.addView(box, new FrameLayout.LayoutParams(-1, -1));
        TextView title = Wz.text(this, getString(R.string.invite_title), 26, 0xFFFFE27A); View back = Wz.back(this); backV = back; titleV = title;
        Wz.toolbar(this, root, title, back);
        LinearLayout card = new LinearLayout(this); card.setOrientation(LinearLayout.VERTICAL); card.setGravity(Gravity.CENTER); card.setTag("invite_card");
        card.setBackground(Wz.button(this, 0xFF4A3A8A, 0xFF2E2260, 0xFFFFD34D, 18)); card.setPadding(dp(18), dp(12), dp(18), dp(12));
        TextView lab = Wz.text(this, getString(R.string.invite_your_code), 14, Color.WHITE);
        codeTv = Wz.text(this, "-------", 34, 0xFFFFE27A); codeTv.setTag("invite_code"); codeTv.setLetterSpacing(0.15f);
        info = Wz.text(this, getString(R.string.invite_loading), 13, Color.WHITE); info.setTag("invite_info");
        card.addView(lab); card.addView(codeTv); card.addView(info);
        box.addView(card, new LinearLayout.LayoutParams(dp(360), -2));
        TextView share = Wz.text(this, getString(R.string.invite_share), 16, 0xFF3A2200); share.setTag("invite_share"); share.setGravity(Gravity.CENTER);
        share.setBackground(Wz.button(this, 0xFFFFD34D, 0xFFF2A81D, 0xFFB86A0A, 16)); share.setPadding(dp(14), dp(8), dp(14), dp(8));
        share.setOnClickListener(v -> { if (code.isEmpty()) return;
            android.content.Intent s = new android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain").putExtra(android.content.Intent.EXTRA_TEXT, getString(R.string.invite_share_text, code));
            startActivity(android.content.Intent.createChooser(s, getString(R.string.invite_share))); });
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(dp(360), -2); sp.topMargin = dp(10); box.addView(share, sp);
        have = Wz.text(this, getString(R.string.invite_have), 14, Color.WHITE); have.setTag("invite_have"); have.setVisibility(View.INVISIBLE); have.setGravity(Gravity.CENTER);
        have.setBackground(Wz.button(this, 0xFF6B4FD8, 0xFF4B33A8, 0xFFFFD34D, 16)); have.setPadding(dp(14), dp(8), dp(14), dp(8));
        have.setOnClickListener(v -> new WzDialog(this).title(getString(R.string.invite_have)).message(getString(R.string.invite_have_msg)).input("ABC1234", c -> redeem(c)).yes(getString(android.R.string.ok), null).show());
        LinearLayout row2 = new LinearLayout(this); row2.setOrientation(LinearLayout.HORIZONTAL); row2.setLayoutDirection(View.LAYOUT_DIRECTION_LOCALE);
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(0, -2, 1f); hp.setMarginEnd(dp(6)); row2.addView(have, hp);
        TextView fb = Wz.text(this, getString(R.string.friends_title), 14, Color.WHITE); fb.setTag("invite_friends"); fb.setGravity(Gravity.CENTER);
        fb.setBackground(Wz.button(this, 0xFF6B4FD8, 0xFF4B33A8, 0xFFFFD34D, 16)); fb.setPadding(dp(14), dp(8), dp(14), dp(8));
        fb.setOnClickListener(v -> startActivity(new android.content.Intent(this, FriendsActivity.class)));
        LinearLayout.LayoutParams fp = new LinearLayout.LayoutParams(0, -2, 1f); fp.setMarginStart(dp(6)); row2.addView(fb, fp);
        LinearLayout.LayoutParams r2p = new LinearLayout.LayoutParams(dp(360), -2); r2p.topMargin = dp(8); box.addView(row2, r2p);
        status = Wz.text(this, "", 13, 0xFFFFE27A); status.setTag("invite_status"); status.setGravity(Gravity.CENTER); box.addView(status);
        setContentView(root); onBarsChanged();
        load();
    }

    private TextView have;
    private AccountSync.Api api(android.content.Context app) { return testApi != null ? testApi : AccountSync.http(app); }
    private void load() {
        final android.content.Context app = getApplicationContext();
        new Thread(() -> {
            JSONObject j = null;
            try { AccountSync.Api a = api(app); String r = Session.hasAccount(app) && a != null ? a.get("/acct/invite") : null; if (r != null) j = new JSONObject(r); } catch (Exception e) { }
            final JSONObject d = j;
            runOnUiThread(() -> { if (isFinishing() || isDestroyed()) return;
                if (d == null || d.has("error") || d.optString("code").isEmpty()) { info.setText(R.string.invite_offline); return; }
                have.setVisibility(d.optBoolean("canRedeem") ? View.VISIBLE : View.GONE);   // the server decides: 48 h from account creation
                code = d.optString("code"); codeTv.setText(code);
                JSONObject rw = d.optJSONObject("reward"); int a = rw == null ? 0 : rw.optInt("inviter"), c = rw == null ? 0 : rw.optInt("invitee"), ag = rw == null ? 0 : rw.optInt("inviterGems"), cg = rw == null ? 0 : rw.optInt("inviteeGems");
                info.setText(getString(R.string.invite_joined, d.optInt("joined")) + "\n" + (a > 0 || c > 0 ? getString(R.string.invite_reward, a, ag, c, cg) : getString(R.string.invite_no_reward)));
            });
        }).start();
    }
    private void redeem(final String raw) {
        if (raw == null || raw.trim().isEmpty()) return;
        final android.content.Context app = getApplicationContext();
        new Thread(() -> {
            String msg;
            try { AccountSync.Api a = api(app); String r = a == null ? null : a.post("/acct/invite/redeem", new JSONObject().put("code", raw.trim()).toString());
                JSONObject j = r == null ? null : new JSONObject(r);
                msg = j == null ? getString(R.string.invite_offline) : j.optBoolean("ok") ? getString(R.string.invite_redeemed) : getString(R.string.invite_err);
                if (j != null && j.optBoolean("ok") && j.optInt("paid") > 0) AccountSync.pull(app, a);
            } catch (Exception e) { msg = getString(R.string.invite_offline); }
            final String m = msg; runOnUiThread(() -> { if (!isFinishing() && !isDestroyed()) status.setText(m); });
        }).start();
    }
}
