package com.aftermove.game;

import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.io.InputStream;

/** Credits and open source licenses: the Godot Engine MIT license text (required when shipping Godot), a link to godotengine.org/license, the engine's third-party notices (GODOT_COPYRIGHT.txt, shown on demand) and asset credits. */
public class CreditsActivity extends BaseActivity {
    private LinearLayout box; private View backV, titleV;
    private int dp(float v) { return Ui.dp(this, v); }
    @Override protected boolean padForSystemBars() { return false; }
    @Override protected void onBarsChanged() { if (titleV != null) Wz.toolbarInsets(this, titleV, backV, bars); if (box != null) box.setPadding(dp(16) + bars[0], dp(64), dp(16) + bars[2], dp(40)); }

    private String read(String name) {
        try (InputStream in = getAssets().open("licenses/" + name)) {
            java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream(); byte[] b = new byte[8192]; int n;
            while ((n = in.read(b)) > 0) o.write(b, 0, n);
            return o.toString("UTF-8");
        } catch (Exception e) { return ""; }
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Look.apply(Points.skin(this));
        FrameLayout root = new FrameLayout(this); root.setBackgroundColor(0xFF14122A);
        box = new LinearLayout(this); box.setOrientation(LinearLayout.VERTICAL);
        ScrollView sv = new ScrollView(this); sv.addView(box, new FrameLayout.LayoutParams(-1, -2));
        root.addView(sv, new FrameLayout.LayoutParams(-1, -1));
        TextView title = Wz.text(this, getString(R.string.credits_title), 26, 0xFFFFE27A); View back = Wz.back(this); backV = back; titleV = title;
        Wz.toolbar(this, root, title, back);
        box.addView(para("Waimzel", 22, 0xFFFFE27A));
        box.addView(para("Built with the Godot Engine (https://godotengine.org/license). 3D dragon model: Quaternius, CC0 (public domain).", 14, Color.WHITE));
        box.addView(para("Godot Engine license", 16, 0xFFFFE27A));
        TextView lic = para(read("godot_license.txt"), 12, 0xFFDDDDEE); lic.setTag("credits_godot_license"); box.addView(lic);
        final TextView third = para("", 11, 0xFFBBBBCC); third.setTag("credits_third_party_text"); third.setVisibility(View.GONE);
        TextView open = Wz.text(this, getString(R.string.credits_third_party), 16, 0xFF3A2200); open.setTag("credits_third_party"); open.setGravity(Gravity.CENTER);
        open.setBackground(Wz.button(this, 0xFFFFD34D, 0xFFF2A81D, 0xFFB86A0A, 16)); open.setPadding(dp(14), dp(8), dp(14), dp(8));
        open.setOnClickListener(v -> { if (third.getVisibility() == View.GONE) { if (third.length() == 0) third.setText(read("GODOT_COPYRIGHT.txt")); third.setVisibility(View.VISIBLE); } else third.setVisibility(View.GONE); });
        LinearLayout.LayoutParams ol = new LinearLayout.LayoutParams(-2, -2); ol.topMargin = dp(12); ol.bottomMargin = dp(8); box.addView(open, ol);
        box.addView(third);
        setContentView(root);
    }
    private TextView para(String s, int sp, int color) {
        TextView t = new TextView(this); t.setText(s); t.setTextSize(sp); t.setTextColor(color); t.setPadding(0, dp(4), 0, dp(4)); return t;
    }
}
