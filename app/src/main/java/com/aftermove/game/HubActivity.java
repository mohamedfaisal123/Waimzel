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
        t.setBackground(Wz.panel(this, 0xE61C1747, 0xAAFFC93C, 20)); t.setPadding(dp(10), dp(5), dp(20), dp(5));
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

    private TextView levelTv, xpTv; private View xpFill, xpTrack;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Look.apply(Points.skin(this));
        FrameLayout root = new FrameLayout(this);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        root.setBackgroundColor(0xFF1C1747);

        ImageView art = new ImageView(this);
        art.setImageBitmap(Wz.asset(this, "home/bg2.webp", 1280)); art.setScaleType(ImageView.ScaleType.CENTER_CROP);
        art.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        root.addView(art, new FrameLayout.LayoutParams(-1, -1));

        // left column: wordmark, then the hero (standing, drag to turn), level bar at the bottom
        LinearLayout left = new LinearLayout(this);
        left.setOrientation(LinearLayout.VERTICAL);
        ImageView wm = new ImageView(this); wm.setImageBitmap(Wz.asset(this, "home/wordmark.webp", 720)); wm.setScaleType(ImageView.ScaleType.FIT_START);
        wm.setAdjustViewBounds(true); wm.setTag("wordmark"); wm.setContentDescription("Waimzel");
        LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(-1, dp(84)); wlp.leftMargin = dp(6);
        left.addView(wm, wlp);
        boy = new BoyView(this); boy.setTag("boy");
        left.addView(boy, new LinearLayout.LayoutParams(-1, 0, 1f));
        // level badge + XP bar
        LinearLayout lvl = new LinearLayout(this); lvl.setOrientation(LinearLayout.HORIZONTAL); lvl.setGravity(Gravity.CENTER_VERTICAL);
        lvl.setBackground(Wz.panel(this, 0xCC1C1747, 0x88FFC93C, 22)); lvl.setPadding(dp(8), dp(4), dp(12), dp(4)); lvl.setTag("levelbar");
        ImageView star = new ImageView(this); star.setImageResource(R.drawable.ic_star);
        lvl.addView(star, new LinearLayout.LayoutParams(dp(30), dp(30)));
        LinearLayout lcol = new LinearLayout(this); lcol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout lrow = new LinearLayout(this); lrow.setOrientation(LinearLayout.HORIZONTAL);
        levelTv = Wz.text(this, "", 13, Color.WHITE); levelTv.setTag("level");
        xpTv = Wz.text(this, "", 10, 0xFFD6CCFF); xpTv.setTag("xp");
        lrow.addView(levelTv, new LinearLayout.LayoutParams(0, -2, 1f)); lrow.addView(xpTv);
        lcol.addView(lrow, new LinearLayout.LayoutParams(-1, -2));
        FrameLayout track = new FrameLayout(this); track.setBackground(Wz.panel(this, 0xFF0E0B2B, 0, 6)); xpTrack = track;
        xpFill = new View(this); xpFill.setBackground(Wz.fill(this, 0xFFFFE27A, 0xFFFFA81C, 6));
        track.addView(xpFill, new FrameLayout.LayoutParams(0, -1));
        LinearLayout.LayoutParams tlp2 = new LinearLayout.LayoutParams(-1, dp(9)); tlp2.topMargin = dp(3);
        lcol.addView(track, tlp2);
        LinearLayout.LayoutParams lcl = new LinearLayout.LayoutParams(0, -2, 1f); lcl.leftMargin = dp(8);
        lvl.addView(lcol, lcl);
        LinearLayout.LayoutParams lvp = new LinearLayout.LayoutParams(-1, -2); lvp.setMargins(dp(6), dp(2), dp(12), dp(6));
        left.addView(lvl, lvp);
        boy.setOutfit(Outfits.current(this));

        // icon column on the left edge: Wardrobe, Rewards, Emotes
        LinearLayout menu = new LinearLayout(this);
        menu.setOrientation(LinearLayout.VERTICAL); menu.setTag("emote_menu"); menu.setVisibility(View.GONE);
        menu.setBackground(Wz.panel(this, 0xE61C1747, 0x88FFFFFF, 14)); menu.setPadding(dp(6), dp(4), dp(6), dp(4));
        TextView wave = action(getString(R.string.boy_wave), 0xFF2A9D5C, () -> { menu.setVisibility(View.GONE); boy.play(BoyView.WAVE, 2, 120); }, "wave");
        TextView dance = action(getString(R.string.boy_dance), 0xFFB5338A, () -> { menu.setVisibility(View.GONE); boy.play(BoyView.DANCE, 2, 140); }, "dance");
        TextView spin = action(getString(R.string.boy_spin), 0xFF2F6FD6, () -> { menu.setVisibility(View.GONE); boy.spin(); }, "spin");
        LinearLayout.LayoutParams ml = new LinearLayout.LayoutParams(-1, -2); ml.setMargins(0, dp(3), 0, dp(3));
        menu.addView(wave, ml); menu.addView(dance, ml); menu.addView(spin, ml);
        LinearLayout icons = new LinearLayout(this); icons.setOrientation(LinearLayout.VERTICAL);
        icons.addView(Wz.iconButton(this, R.drawable.ic_shirt, R.string.wardrobe, 0xFFFFB347, 0xFFE0701A, "wardrobe", () -> startActivity(new Intent(this, WardrobeActivity.class))), new LinearLayout.LayoutParams(dp(60), -2));
        View gap1 = new View(this); icons.addView(gap1, new LinearLayout.LayoutParams(1, dp(8)));
        icons.addView(Wz.iconButton(this, R.drawable.ic_gift, R.string.rewards, 0xFF5BD68C, 0xFF1C8A4C, "rewards", () -> startActivity(new Intent(this, RewardsActivity.class))), new LinearLayout.LayoutParams(dp(60), -2));
        View gap2 = new View(this); icons.addView(gap2, new LinearLayout.LayoutParams(1, dp(8)));
        icons.addView(Wz.iconButton(this, R.drawable.ic_smile, R.string.boy_emotes, 0xFFB57BFF, 0xFF6B3FD4, "emotes", () -> menu.setVisibility(menu.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE)), new LinearLayout.LayoutParams(dp(60), -2));

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.HORIZONTAL);
        FrameLayout.LayoutParams bodyLp = new FrameLayout.LayoutParams(-1, -1); bodyLp.topMargin = dp(52); bodyLp.bottomMargin = dp(4);
        root.addView(body, bodyLp);
        body.addView(left, new LinearLayout.LayoutParams(0, -1, 34f));
        FrameLayout.LayoutParams ilp = new FrameLayout.LayoutParams(-2, -2, Gravity.START | Gravity.CENTER_VERTICAL); ilp.leftMargin = dp(8); ilp.topMargin = 0;
        root.addView(icons, ilp);
        FrameLayout.LayoutParams mlp = new FrameLayout.LayoutParams(dp(120), -2, Gravity.START | Gravity.CENTER_VERTICAL); mlp.leftMargin = dp(64); mlp.topMargin = 0;

        // right: 4 x 2 grid of game tiles, all open
        LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        String[] names = {getString(R.string.game_aftermove), getString(R.string.game_inkwar), "BOMB TAG", "CASE ZERO", "TRACE", "ROOFTOP RUMBLE", "COURT 404", "BLIND DRIVER"};
        int[] art8 = {7, 8, 1, 2, 3, 4, 5, 6};
        int[][] order = {{2, 3, 4, 5}, {6, 7, 0, 1}};
        int[] rims = {0xFFFFC93C, 0xFFFF8A3C, 0xFFFFC93C, 0xFFFFC93C, 0xFFFFC93C, 0xFFFFC93C, 0xFFFFC93C, 0xFFFFC93C};
        for (int[] rowSlots : order) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            for (int slot : rowSlots) {
                final int s = slot;
                FrameLayout card = new FrameLayout(this);
                card.setBackground(Wz.panel(this, 0xFF2A1F6B, 0xFFFFE08A, 18));
                card.setPadding(dp(3), dp(3), dp(3), dp(3));
                ImageView iv = new ImageView(this);
                iv.setImageBitmap(asset("card" + art8[slot] + ".webp")); iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
                iv.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                iv.setClipToOutline(true);
                iv.setOutlineProvider(new ViewOutlineProvider() { @Override public void getOutline(View v, Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), dp(15)); } });
                card.addView(iv, new FrameLayout.LayoutParams(-1, -1));
                TextView label = Wz.text(this, names[slot], 11, Color.WHITE); label.setGravity(Gravity.CENTER); label.setMaxLines(1);
                label.setBackground(Wz.panel(this, 0xDD1C1747, 0, 10)); label.setPadding(dp(6), dp(4), dp(6), dp(5));
                FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM); lp.setMargins(dp(7), 0, dp(7), dp(7));
                card.addView(label, lp);
                card.setTag("tile" + slot);
                card.setContentDescription(names[slot]);
                card.setOnClickListener(v -> open(s));
                LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, -1, 1f); clp.setMargins(dp(4), dp(4), dp(4), dp(4));
                row.addView(card, clp);
            }
            grid.addView(row, new LinearLayout.LayoutParams(-1, 0, 1f));
        }
        grid.setTag("shelf"); grid.setContentDescription(getString(R.string.hub_name));
        LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(0, -1, 66f); glp.rightMargin = dp(8);
        body.addView(grid, glp);

        // top bar: wallet pills with plus, continue, settings
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL); top.setGravity(Gravity.CENTER_VERTICAL);
        coinsTv = pill(R.drawable.ic_coin); diamondsTv = pill(R.drawable.ic_diamond);
        coinsTv.setTag("coins"); diamondsTv.setTag("diamonds");
        coinsTv.setContentDescription("Coins"); diamondsTv.setContentDescription("Diamonds");
        top.addView(plusPill(coinsTv));
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(-2, -2); dlp.leftMargin = dp(10);
        top.addView(plusPill(diamondsTv), dlp);
        TextView cont = action(getString(R.string.continue_match), 0xFF0A7FA0, () -> startActivity(new Intent(this, GameActivity.class).putExtra(GameActivity.EXTRA_RESUME, true)), "continue");
        LinearLayout.LayoutParams ctp = new LinearLayout.LayoutParams(-2, -2); ctp.leftMargin = dp(12);
        top.addView(cont, ctp); continueBtn = cont;
        View spacer = new View(this); top.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1f));
        ImageView gear = new ImageView(this); gear.setImageResource(R.drawable.ic_gear); gear.setPadding(dp(8), dp(8), dp(8), dp(10));
        gear.setTag("settings"); gear.setContentDescription(getString(R.string.settings_title));
        gear.setBackground(Wz.button(this, 0xFF6B3FD4, 0xFF3F1E96, 0xFF241060, 20));
        gear.setOnClickListener(v -> startActivity(new Intent(this, SettingsActivity.class)));
        top.addView(gear, new LinearLayout.LayoutParams(dp(42), dp(42)));
        FrameLayout.LayoutParams tlp = new FrameLayout.LayoutParams(-1, -2, Gravity.TOP);
        tlp.setMargins(dp(12), dp(8), dp(12), 0);
        root.addView(top, tlp);

        root.addView(menu, mlp);
        setContentView(root); Ads.attachBanner(this);
    }

    /** Wallet pill with a plus that opens Rewards (where Coins and Diamonds can be earned with test ads). */
    private View plusPill(TextView pill) {
        LinearLayout row = new LinearLayout(this); row.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(pill, new LinearLayout.LayoutParams(dp(112), -2));
        ImageView plus = new ImageView(this); plus.setImageResource(R.drawable.ic_plus); plus.setPadding(dp(5), dp(5), dp(5), dp(7));
        plus.setBackground(Wz.button(this, 0xFF5BD68C, 0xFF1C8A4C, 0xFF0E5A30, 14)); plus.setContentDescription(getString(R.string.rewards));
        plus.setOnClickListener(v -> startActivity(new Intent(this, RewardsActivity.class)));
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(dp(28), dp(28)); plp.leftMargin = dp(-14);
        row.addView(plus, plp);
        return row;
    }

    @Override protected void onResume() {
        super.onResume();
        boy.setOutfit(Outfits.current(this));
        continueBtn.setVisibility(GameActivity.hasSaved(this) ? View.VISIBLE : View.GONE);
        coinsTv.setText(String.valueOf(Wallet.coins(this)));
        diamondsTv.setText(String.valueOf(Wallet.diamonds(this)));
        int lv = Account.level(this), in = Account.xpInLevel(this), need = Account.need(lv);
        levelTv.setText(getString(R.string.hub_level, lv)); xpTv.setText(getString(R.string.hub_xp, in, need));
        final int frac = in, nd = need;
        xpTrack.post(() -> { android.widget.FrameLayout.LayoutParams lp = (android.widget.FrameLayout.LayoutParams) xpFill.getLayoutParams(); lp.width = xpTrack.getWidth() * frac / nd; xpFill.setLayoutParams(lp); });
    }

    @Override protected void onPause() { super.onPause(); if (boy != null) boy.stopAll(); }

    private void open(int slot) {
        if (Overlay.isShowing(this)) return;
        if (slot == 0) startActivity(new Intent(this, SetupActivity.class));
        else if (slot == 1) startActivity(new Intent(this, WallWarEntryActivity.class));
        else if (slot == 2) startActivity(new Intent(this, BombTagActivity.class));
        else if (slot == 4) startActivity(new Intent(this, TraceActivity.class));
        else if (slot == 3) startActivity(new Intent(this, CaseZeroActivity.class));
        else if (slot == 7) startActivity(new Intent(this, BlindDriverActivity.class));
        else if (slot == 6) startActivity(new Intent(this, Court404Activity.class));
        else if (slot == 5) startActivity(new Intent(this, RooftopActivity.class));
        else Overlay.show(this, getString(R.string.coming_soon), getString(R.string.soon_body), R.string.close, null, 0, null);
    }
}
