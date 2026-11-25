package com.aftermove.game;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Home screen: full-bleed key art of the whole collection, a wallet bar on top, and a bottom shelf
 * with every game. AFTERMOVE and WALL WAR are playable; the six new games show as coming soon.
 * Text always sits on its own dark backing so it stays readable on any part of the art.
 */
public class HubActivity extends BaseActivity implements Ui.Themed {
    private View continueBtn;
    private TextView coinsTv, diamondsTv;

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density + .5f); }

    private GradientDrawable backing(int color, int rim, int radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color); g.setCornerRadius(dp(radiusDp)); if (rim != 0) g.setStroke(dp(2), rim);
        return g;
    }

    private TextView pill(int iconRes, TextView[] out) {
        TextView t = new TextView(this);
        t.setTextColor(Color.WHITE); t.setTextSize(18); t.setGravity(Gravity.CENTER_VERTICAL);
        t.setTypeface(android.graphics.Typeface.create("sans-serif-rounded", android.graphics.Typeface.BOLD));
        android.graphics.drawable.Drawable ic = getDrawable(iconRes); ic.setBounds(0, 0, dp(26), dp(26));
        t.setCompoundDrawables(ic, null, null, null); t.setCompoundDrawablePadding(dp(8));
        t.setBackground(backing(0xCC12131A, 0x66FFFFFF, 20)); t.setPadding(dp(14), dp(8), dp(16), dp(8));
        return t;
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Look.apply(Points.skin(this));
        FrameLayout root = new FrameLayout(this);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        root.setBackgroundColor(0xFF0B0B10);

        ImageView art = new ImageView(this);
        art.setImageResource(R.drawable.hub_art); art.setScaleType(ImageView.ScaleType.CENTER_CROP);
        art.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        root.addView(art, new FrameLayout.LayoutParams(-1, -1));

        // top: wallet on one side, settings on the other
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL); top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(dp(14), dp(34), dp(14), 0);
        coinsTv = pill(R.drawable.ic_coin, null); diamondsTv = pill(R.drawable.ic_diamond, null);
        coinsTv.setTag("coins"); diamondsTv.setTag("diamonds");
        coinsTv.setContentDescription("Coins"); diamondsTv.setContentDescription("Diamonds");
        top.addView(coinsTv);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(-2, -2); dlp.leftMargin = dp(8);
        top.addView(diamondsTv, dlp);
        View spacer = new View(this); top.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1f));
        TextView gear = new TextView(this);
        gear.setText("\u2699"); gear.setTextColor(Color.WHITE); gear.setTextSize(24); gear.setGravity(Gravity.CENTER);
        gear.setTag("settings"); gear.setContentDescription(getString(R.string.settings_title));
        gear.setBackground(backing(0xCC12131A, 0x66FFFFFF, 22));
        gear.setOnClickListener(v -> startActivity(new Intent(this, SettingsActivity.class)));
        top.addView(gear, new LinearLayout.LayoutParams(dp(46), dp(46)));
        root.addView(top, new FrameLayout.LayoutParams(-1, -2, Gravity.TOP));

        // bottom shelf: continue + all games, on a dark backing so it never covers the hero or portals
        LinearLayout shelf = new LinearLayout(this);
        shelf.setOrientation(LinearLayout.VERTICAL);
        shelf.setBackground(backing(0xE60C0D13, 0x55FFFFFF, 26));
        shelf.setPadding(dp(10), dp(12), dp(10), dp(12));

        TextView cont = new TextView(this);
        cont.setText(R.string.continue_match); cont.setTextColor(Color.WHITE); cont.setTextSize(16); cont.setGravity(Gravity.CENTER);
        cont.setBackground(backing(0xFF0A7FA0, 0, 16)); cont.setPadding(dp(12), dp(10), dp(12), dp(10));
        cont.setOnClickListener(v -> startActivity(new Intent(this, GameActivity.class).putExtra(GameActivity.EXTRA_RESUME, true)));
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-1, -2); clp.bottomMargin = dp(10);
        shelf.addView(cont, clp);
        continueBtn = cont; cont.setTag("continue");

        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false); hs.setTag("shelf"); hs.setContentDescription(getString(R.string.hub_name));
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        String[] names = {getString(R.string.game_aftermove), getString(R.string.game_inkwar), "BOMB TAG", "CASE ZERO", "TRACE", "ROOFTOP RUMBLE", "COURT 404", "BLIND DRIVER"};
        int[] icons = {R.drawable.ic_aftermove, R.drawable.ic_ink};
        int[] rims = {0xFF3CE1FF, 0xFFFF6B6B};
        for (int i = 0; i < names.length; i++) {
            final int slot = i;
            boolean playable = i < 2;
            TextView t = new TextView(this);
            t.setText(names[i]); t.setTextColor(playable ? Color.WHITE : 0xFFB9BCC8); t.setTextSize(13); t.setGravity(Gravity.CENTER);
            t.setTypeface(android.graphics.Typeface.create("sans-serif-rounded", android.graphics.Typeface.BOLD));
            t.setMaxLines(2);
            if (playable) {
                android.graphics.drawable.Drawable ic = getDrawable(icons[i]).mutate(); ic.setBounds(0, 0, dp(54), dp(54)); t.setCompoundDrawables(null, ic, null, null);
            } else {
                android.graphics.drawable.Drawable ic = getDrawable(R.drawable.ic_lock).mutate(); ic.setBounds(0, 0, dp(40), dp(40));
                ic.setTint(0xFF8A8DA0); t.setCompoundDrawables(null, ic, null, null);
            }
            t.setCompoundDrawablePadding(dp(6));
            t.setBackground(backing(0xFF1A1B24, playable ? rims[i] : 0xFF3A3C4A, 18));
            t.setPadding(dp(8), dp(12), dp(8), dp(10));
            t.setTag("tile" + i);
            t.setContentDescription(playable ? names[i] : names[i] + ", " + getString(R.string.coming_soon));
            t.setOnClickListener(v -> open(slot));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(104), dp(116)); lp.rightMargin = dp(8);
            row.addView(t, lp);
        }
        hs.addView(row);
        shelf.addView(hs, new LinearLayout.LayoutParams(-1, -2));
        FrameLayout.LayoutParams slp = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
        slp.setMargins(dp(8), 0, dp(8), dp(8));
        root.addView(shelf, slp);
        setContentView(root); Ads.attachBanner(this);
    }

    @Override protected void onResume() {
        super.onResume();
        continueBtn.setVisibility(GameActivity.hasSaved(this) ? View.VISIBLE : View.GONE);
        coinsTv.setText(String.valueOf(Wallet.coins(this)));
        diamondsTv.setText(String.valueOf(Wallet.diamonds(this)));
    }

    private void open(int slot) {
        if (Overlay.isShowing(this)) return;
        if (slot == 0) startActivity(new Intent(this, SetupActivity.class));
        else if (slot == 1) startActivity(new Intent(this, SetupActivity.class).putExtra("game", 1));
        else Overlay.show(this, getString(R.string.coming_soon), getString(R.string.soon_body), R.string.close, null, 0, null);
    }
}
