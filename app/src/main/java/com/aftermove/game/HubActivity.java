package com.aftermove.game;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.io.InputStream;

/**
 * Landscape home screen: night rooftop art, wallet bar, the hero (drag to turn, Wave, Dance, Spin) on the left
 * and a 4 x 2 grid of game cards on the right. AFTERMOVE and WALL WAR are playable; the six new games show as coming soon.
 * Tile tags keep their slot numbers: 0 AFTERMOVE, 1 WALL WAR, 2 BOMB TAG, 3 CASE ZERO, 4 TRACE, 5 ROOFTOP RUMBLE, 6 COURT 404, 7 BLIND DRIVER.
 */
public class HubActivity extends BaseActivity implements Ui.Themed {
    private View continueBtn;
    private TextView coinsTv, diamondsTv;
    private BoyView boy;

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density + .5f); }

    private GradientDrawable backing(int color, int rim, int radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color); g.setCornerRadius(dp(radiusDp)); if (rim != 0) g.setStroke(dp(2), rim);
        return g;
    }

    private Bitmap asset(String n) {
        try (InputStream in = getAssets().open("home/" + n)) { return BitmapFactory.decodeStream(in); } catch (Exception e) { return null; }
    }

    private TextView pill(int iconRes) {
        TextView t = new TextView(this);
        t.setTextColor(Color.WHITE); t.setTextSize(17); t.setGravity(Gravity.CENTER_VERTICAL);
        t.setTypeface(android.graphics.Typeface.create("sans-serif-rounded", android.graphics.Typeface.BOLD));
        android.graphics.drawable.Drawable ic = getDrawable(iconRes); ic.setBounds(0, 0, dp(24), dp(24));
        t.setCompoundDrawables(ic, null, null, null); t.setCompoundDrawablePadding(dp(8));
        t.setBackground(backing(0xCC12131A, 0x66FFFFFF, 20)); t.setPadding(dp(12), dp(6), dp(14), dp(6));
        return t;
    }

    private TextView action(String text, int fill, Runnable r, String tag) {
        TextView t = new TextView(this);
        t.setText(text); t.setTextColor(Color.WHITE); t.setTextSize(13); t.setGravity(Gravity.CENTER); t.setSingleLine(true);
        t.setTypeface(android.graphics.Typeface.create("sans-serif-rounded", android.graphics.Typeface.BOLD));
        t.setBackground(backing(fill, 0x88FFFFFF, 18)); t.setPadding(dp(6), dp(8), dp(6), dp(8));
        t.setOnClickListener(v -> r.run()); t.setTag(tag);
        return t;
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Look.apply(Points.skin(this));
        FrameLayout root = new FrameLayout(this);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        root.setBackgroundColor(0xFF0B0B10);

        ImageView art = new ImageView(this);
        art.setImageBitmap(asset("bg.webp")); art.setScaleType(ImageView.ScaleType.CENTER_CROP);
        art.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        root.addView(art, new FrameLayout.LayoutParams(-1, -1));

        // hero on the left: fills the left 36% from the top bar down to the button row
        LinearLayout left = new LinearLayout(this);
        left.setOrientation(LinearLayout.VERTICAL);
        boy = new BoyView(this); boy.setTag("boy");
        left.addView(boy, new LinearLayout.LayoutParams(-1, 0, 1f));
        // one small Emotes button opens a short menu (Wave, Dance, Spin); Wardrobe sits beside it
        LinearLayout menu = new LinearLayout(this);
        menu.setOrientation(LinearLayout.VERTICAL); menu.setTag("emote_menu"); menu.setVisibility(View.GONE);
        TextView wave = action(getString(R.string.boy_wave), 0xFF2A9D5C, () -> { menu.setVisibility(View.GONE); boy.play(BoyView.WAVE, 2, 120); }, "wave");
        TextView dance = action(getString(R.string.boy_dance), 0xFFB5338A, () -> { menu.setVisibility(View.GONE); boy.play(BoyView.DANCE, 2, 140); }, "dance");
        TextView spin = action(getString(R.string.boy_spin), 0xFF2F6FD6, () -> { menu.setVisibility(View.GONE); boy.spin(); }, "spin");
        LinearLayout.LayoutParams ml = new LinearLayout.LayoutParams(-1, -2); ml.setMargins(0, dp(3), 0, dp(3));
        menu.addView(wave, ml); menu.addView(dance, ml); menu.addView(spin, ml);
        TextView emotes = action(getString(R.string.boy_emotes), 0xFF3A3F55, () -> menu.setVisibility(menu.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE), "emotes");
        TextView wardrobe = action(getString(R.string.wardrobe), 0xFFC27A1A, () -> startActivity(new Intent(this, WardrobeActivity.class)), "wardrobe");
        TextView rewardsBtn = action(getString(R.string.rewards), 0xFF2A9D5C, () -> startActivity(new Intent(this, RewardsActivity.class)), "rewards");
        LinearLayout btns = new LinearLayout(this);
        btns.setOrientation(LinearLayout.HORIZONTAL); btns.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(0, -2, 1f); bl.setMargins(dp(2), 0, dp(2), dp(4));
        btns.addView(emotes, bl); btns.addView(wardrobe, bl); btns.addView(rewardsBtn, bl);
        left.addView(btns, new LinearLayout.LayoutParams(-1, -2));
        boy.setOutfit(Outfits.current(this));
        FrameLayout.LayoutParams mlp = new FrameLayout.LayoutParams(dp(120), -2, Gravity.BOTTOM | Gravity.START); mlp.setMargins(dp(10), 0, 0, dp(52));
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.HORIZONTAL);
        FrameLayout.LayoutParams bodyLp = new FrameLayout.LayoutParams(-1, -1); bodyLp.topMargin = dp(60); bodyLp.bottomMargin = dp(4);
        root.addView(body, bodyLp);
        body.addView(left, new LinearLayout.LayoutParams(0, -1, 34f));

        // right: 4 x 2 grid of cards
        LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        String[] names = {getString(R.string.game_aftermove), getString(R.string.game_inkwar), "BOMB TAG", "CASE ZERO", "TRACE", "ROOFTOP RUMBLE", "COURT 404", "BLIND DRIVER"};
        int[] art8 = {7, 8, 1, 2, 3, 4, 5, 6};          // card image per slot
        int[][] order = {{2, 3, 4, 5}, {6, 7, 0, 1}};
        int[] rims = {0xFF3CE1FF, 0xFFFF6B6B};
        for (int[] rowSlots : order) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            for (int slot : rowSlots) {
                final int s = slot; boolean playable = slot < 2;
                FrameLayout card = new FrameLayout(this);
                card.setBackground(backing(0xFF1A1B24, playable ? rims[slot] : 0xFF5A4B82, 16));
                card.setPadding(dp(2), dp(2), dp(2), dp(2));
                ImageView iv = new ImageView(this);
                iv.setImageBitmap(asset("card" + art8[slot] + ".webp")); iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
                iv.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                iv.setClipToOutline(true);
                iv.setOutlineProvider(new ViewOutlineProvider() { @Override public void getOutline(View v, Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), dp(14)); } });
                if (!playable) iv.setColorFilter(0x66000000, android.graphics.PorterDuff.Mode.SRC_ATOP);
                card.addView(iv, new FrameLayout.LayoutParams(-1, -1));
                TextView label = new TextView(this);
                label.setText(names[slot]); label.setTextColor(Color.WHITE); label.setTextSize(10.5f); label.setGravity(Gravity.CENTER); label.setMaxLines(1);
                label.setTypeface(android.graphics.Typeface.create("sans-serif-rounded", android.graphics.Typeface.BOLD));
                label.setBackground(backing(0xCC0C0D13, 0, 10)); label.setPadding(dp(6), dp(3), dp(6), dp(3));
                FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM); lp.setMargins(dp(6), 0, dp(6), dp(6));
                card.addView(label, lp);
                if (!playable) {
                    ImageView lock = new ImageView(this); lock.setImageResource(R.drawable.ic_lock); lock.setColorFilter(0xFFE8E3FF);
                    lock.setBackground(backing(0xAA12131A, 0, 12)); lock.setPadding(dp(4), dp(4), dp(4), dp(4));
                    lock.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                    card.addView(lock, new FrameLayout.LayoutParams(dp(26), dp(26), Gravity.TOP | Gravity.END));
                }
                card.setTag("tile" + slot);
                card.setContentDescription(playable ? names[slot] : names[slot] + ", " + getString(R.string.coming_soon));
                card.setOnClickListener(v -> open(s));
                LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, -1, 1f); clp.setMargins(dp(4), dp(4), dp(4), dp(4));
                row.addView(card, clp);
            }
            grid.addView(row, new LinearLayout.LayoutParams(-1, 0, 1f));
        }
        grid.setTag("shelf"); grid.setContentDescription(getString(R.string.hub_name));
        body.addView(grid, new LinearLayout.LayoutParams(0, -1, 64f));

        // top bar: wallet and settings
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL); top.setGravity(Gravity.CENTER_VERTICAL);
        coinsTv = pill(R.drawable.ic_coin); diamondsTv = pill(R.drawable.ic_diamond);
        coinsTv.setTag("coins"); diamondsTv.setTag("diamonds");
        coinsTv.setContentDescription("Coins"); diamondsTv.setContentDescription("Diamonds");
        top.addView(coinsTv);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(-2, -2); dlp.leftMargin = dp(8);
        top.addView(diamondsTv, dlp);
        TextView cont = action(getString(R.string.continue_match), 0xFF0A7FA0, () -> startActivity(new Intent(this, GameActivity.class).putExtra(GameActivity.EXTRA_RESUME, true)), "continue");
        LinearLayout.LayoutParams ctp = new LinearLayout.LayoutParams(-2, -2); ctp.leftMargin = dp(12);
        top.addView(cont, ctp); continueBtn = cont;
        View spacer = new View(this); top.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1f));
        TextView gear = new TextView(this);
        gear.setText("\u2699"); gear.setTextColor(Color.WHITE); gear.setTextSize(22); gear.setGravity(Gravity.CENTER);
        gear.setTag("settings"); gear.setContentDescription(getString(R.string.settings_title));
        gear.setBackground(backing(0xCC12131A, 0x66FFFFFF, 22));
        gear.setOnClickListener(v -> startActivity(new Intent(this, SettingsActivity.class)));
        top.addView(gear, new LinearLayout.LayoutParams(dp(44), dp(44)));
        FrameLayout.LayoutParams tlp = new FrameLayout.LayoutParams(-1, -2, Gravity.TOP);
        tlp.setMargins(dp(12), dp(8), dp(12), 0);
        root.addView(top, tlp);

        root.addView(menu, mlp);
        setContentView(root); Ads.attachBanner(this);
    }

    @Override protected void onResume() {
        super.onResume();
        boy.setOutfit(Outfits.current(this));
        continueBtn.setVisibility(GameActivity.hasSaved(this) ? View.VISIBLE : View.GONE);
        coinsTv.setText(String.valueOf(Wallet.coins(this)));
        diamondsTv.setText(String.valueOf(Wallet.diamonds(this)));
    }

    @Override protected void onPause() { super.onPause(); if (boy != null) boy.stopAll(); }

    private void open(int slot) {
        if (Overlay.isShowing(this)) return;
        if (slot == 0) startActivity(new Intent(this, SetupActivity.class));
        else if (slot == 1) startActivity(new Intent(this, SetupActivity.class).putExtra("game", 1));
        else if (slot == 2) startActivity(new Intent(this, BombTagActivity.class));
        else if (slot == 4) startActivity(new Intent(this, TraceActivity.class));
        else if (slot == 3) startActivity(new Intent(this, CaseZeroActivity.class));
        else if (slot == 7) startActivity(new Intent(this, BlindDriverActivity.class));
        else if (slot == 6) startActivity(new Intent(this, Court404Activity.class));
        else if (slot == 5) startActivity(new Intent(this, RooftopActivity.class));
        else Overlay.show(this, getString(R.string.coming_soon), getString(R.string.soon_body), R.string.close, null, 0, null);
    }
}
