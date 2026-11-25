package com.aftermove.game;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.io.InputStream;

/** Wardrobe: wear the outfits you own. Locked outfits show "price not set yet"; nothing can be bought here yet. */
public class WardrobeActivity extends BaseActivity {
    static final int[] ORDER = {1, 2, 6, 0, 3, 4, 5};
    private LinearLayout row;
    private int pending = -1;

    private int dp(float v) { return Ui.dp(this, v); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Look.apply(Points.skin(this));
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0xFF14122A);
        TextView title = new TextView(this);
        title.setText(R.string.wardrobe); title.setTextColor(Color.WHITE); title.setTextSize(22); title.setTypeface(Typeface.create("sans-serif-rounded", Typeface.BOLD));
        FrameLayout.LayoutParams tl = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.CENTER_HORIZONTAL); tl.topMargin = dp(12);
        root.addView(title, tl);
        TextView back = new TextView(this);
        back.setText("<"); back.setTextColor(Color.WHITE); back.setTextSize(18); back.setGravity(Gravity.CENTER); back.setTag("back");
        back.setBackground(Ui.shape(this, 0xFF3A3F55, 0x88FFFFFF, 1.5f, 18)); back.setOnClickListener(v -> finish());
        FrameLayout.LayoutParams bl = new FrameLayout.LayoutParams(dp(48), dp(40), Gravity.TOP | Gravity.START); bl.setMargins(dp(10), dp(8), 0, 0);
        root.addView(back, bl);
        android.widget.HorizontalScrollView sv = new android.widget.HorizontalScrollView(this);
        sv.setHorizontalScrollBarEnabled(false);
        row = new LinearLayout(this); row.setOrientation(LinearLayout.HORIZONTAL); row.setGravity(Gravity.CENTER_VERTICAL);
        sv.addView(row, new FrameLayout.LayoutParams(-2, -1));
        FrameLayout.LayoutParams sl = new FrameLayout.LayoutParams(-1, -1); sl.topMargin = dp(58); sl.bottomMargin = dp(8);
        root.addView(sv, sl);
        setContentView(root);
        build();
    }

    private Bitmap front(int id) {
        try (InputStream in = getAssets().open("boy/" + (id > 0 ? "o" + id + "/" : "") + "front.webp")) { return BitmapFactory.decodeStream(in); }
        catch (Exception e) { return null; }
    }
    private String name(int id) {
        switch (id) {
            case 0: return getString(R.string.outfit_hoodie);
            case 1: return getString(R.string.outfit_blue);
            case 2: return getString(R.string.outfit_yellow);
            case 3: return getString(R.string.outfit_track);
            case 4: return getString(R.string.outfit_jersey);
            case 5: return getString(R.string.outfit_cap);
            default: return getString(R.string.outfit_white);
        }
    }

    private void build() {
        row.removeAllViews();
        int cur = Outfits.current(this);
        for (int id : ORDER) {
            boolean owned = Outfits.owned(this, id);
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL); card.setGravity(Gravity.CENTER_HORIZONTAL);
            card.setBackground(Ui.shape(this, 0xFF221F40, id == cur ? 0xFFFFC84A : 0x55FFFFFF, id == cur ? 3f : 1.5f, 20));
            card.setPadding(dp(8), dp(8), dp(8), dp(10)); card.setTag("outfit" + id);
            ImageView iv = new ImageView(this); iv.setImageBitmap(front(id)); iv.setAdjustViewBounds(true);
            if (!owned) iv.setColorFilter(0x99000000, android.graphics.PorterDuff.Mode.SRC_ATOP);
            card.addView(iv, new LinearLayout.LayoutParams(dp(118), 0, 1f));
            TextView n = new TextView(this); n.setText(name(id)); n.setTextColor(Color.WHITE); n.setTextSize(13); n.setGravity(Gravity.CENTER); n.setSingleLine(true);
            card.addView(n, new LinearLayout.LayoutParams(-1, -2));
            TextView st = new TextView(this); st.setTextSize(12); st.setGravity(Gravity.CENTER); st.setTag("state" + id);
            st.setTextColor(id == cur ? 0xFFFFC84A : owned ? 0xFF7CE0A0 : 0xFFB0B0C0);
            if (id == cur) st.setText(R.string.wearing); else if (owned) st.setText(R.string.wear);
            else if (id == pending) st.setText(getString(R.string.buy_confirm, Outfits.price(id)));
            else st.setText(getString(R.string.price_coins, Outfits.price(id)));
            card.addView(st, new LinearLayout.LayoutParams(-1, -2));
            final int fid = id;
            card.setOnClickListener(v -> {
                if (Outfits.owned(this, fid)) { pending = -1; if (Outfits.wear(this, fid)) build(); return; }
                if (pending != fid) { pending = fid; build(); return; }
                pending = -1;
                if (Outfits.buy(this, fid)) { Outfits.wear(this, fid); build(); }
                else { build(); android.widget.Toast.makeText(this, R.string.not_enough_coins, android.widget.Toast.LENGTH_SHORT).show(); }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(138), -1); lp.setMargins(dp(8), dp(4), dp(8), dp(4));
            row.addView(card, lp);
        }
    }
}
