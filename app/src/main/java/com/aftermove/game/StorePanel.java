package com.aftermove.game;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Store page: the hero on the left (drag to turn him, tap an outfit to preview it), items on the right in two tabs (outfits, dances).
 * Only the basic outfit is open at the start. There is NO way to buy anything here: the price and payment method wait for the owner,
 * so a locked item says so and stays locked. Emotes shown are only the ones that exist as art.
 */
final class StorePanel extends FrameLayout {
    static final int[] ORDER = {1, 2, 6, 0, 3, 4, 5, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17, 18, 19};
    private final Activity act;
    private BoyView boy;
    private int tab, preview;
    private LinearLayout items;
    private TextView nameTv, stateTv, tabO, tabD;
    private int dp(float v) { return Wz.dp(act, v); }

    StorePanel(Activity a) {
        super(a); act = a; setTag("store_panel"); preview = Outfits.current(a);
        setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        ImageView bg = new ImageView(a); bg.setImageBitmap(Wz.asset(a, "home/bg_blur.webp", 1280)); bg.setScaleType(ImageView.ScaleType.CENTER_CROP);
        bg.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        addView(bg, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout row = new LinearLayout(a); row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(dp(16), dp(8), dp(16), dp(8));
        addView(row, new FrameLayout.LayoutParams(-1, -1));
        // left: hero on a panel
        LinearLayout left = new LinearLayout(a); left.setOrientation(LinearLayout.VERTICAL); left.setGravity(Gravity.CENTER_HORIZONTAL);
        left.setBackground(Wz.panel(a, 0xCC1C1747, 0xAAFFC93C, 22)); left.setPadding(dp(8), dp(8), dp(8), dp(10));
        boy = new BoyView(a); boy.setTag("store_boy"); boy.setOutfit(preview);
        left.addView(boy, new LinearLayout.LayoutParams(-1, 0, 1f));
        nameTv = Wz.text(a, "", 16, Color.WHITE); nameTv.setGravity(Gravity.CENTER); nameTv.setTag("store_name");
        left.addView(nameTv, new LinearLayout.LayoutParams(-1, -2));
        stateTv = Wz.text(a, "", 13, 0xFFFFD84A); stateTv.setGravity(Gravity.CENTER); stateTv.setTag("store_state"); stateTv.setPadding(dp(8), dp(4), dp(8), dp(6));
        left.addView(stateTv, new LinearLayout.LayoutParams(-1, -2));
        row.addView(left, new LinearLayout.LayoutParams(0, -1, 36f));
        // right: tabs and items
        LinearLayout right = new LinearLayout(a); right.setOrientation(LinearLayout.VERTICAL);
        LinearLayout tabs = new LinearLayout(a); tabs.setOrientation(LinearLayout.HORIZONTAL);
        tabO = tabView(a.getString(R.string.store_outfits), "tab_outfits", 0); tabD = tabView(a.getString(R.string.store_dances), "tab_dances", 1);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(0, -2, 1f); tp.setMargins(0, 0, dp(8), dp(6));
        tabs.addView(tabO, tp); tabs.addView(tabD, new LinearLayout.LayoutParams(0, -2, 1f));
        right.addView(tabs, new LinearLayout.LayoutParams(-1, -2));
        HorizontalScrollView sv = new HorizontalScrollView(a); sv.setHorizontalScrollBarEnabled(false);
        items = new LinearLayout(a); items.setOrientation(LinearLayout.HORIZONTAL); items.setGravity(Gravity.CENTER_VERTICAL);
        sv.addView(items, new FrameLayout.LayoutParams(-2, -1));
        right.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1f));
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(0, -1, 64f); rp.leftMargin = dp(14);
        row.addView(right, rp);
        rebuild();
    }

    private TextView tabView(String s, String tag, int t) {
        TextView v = Wz.text(act, s, 15, Color.WHITE); v.setGravity(Gravity.CENTER); v.setTag(tag); v.setClickable(true);
        v.setPadding(dp(8), dp(8), dp(8), dp(9)); v.setOnClickListener(x -> { tab = t; rebuild(); });
        return v;
    }

    private String outfitName(int id) {
        switch (id) {
            case 0: return act.getString(R.string.outfit_hoodie);
            case 1: return act.getString(R.string.outfit_blue);
            case 2: return act.getString(R.string.outfit_yellow);
            case 3: return act.getString(R.string.outfit_track);
            case 4: return act.getString(R.string.outfit_jersey);
            case 5: return act.getString(R.string.outfit_cap);
            case 7: return act.getString(R.string.outfit_astro);
            case 8: return act.getString(R.string.outfit_ninja);
            case 9: return act.getString(R.string.outfit_pirate);
            case 10: return act.getString(R.string.outfit_soccer);
            case 11: return act.getString(R.string.outfit_camo);
            case 12: return act.getString(R.string.outfit_neon);
            case 13: return act.getString(R.string.outfit_royal);
            case 14: return act.getString(R.string.outfit_chef);
            case 15: return act.getString(R.string.outfit_racer);
            case 16: return act.getString(R.string.outfit_beach);
            case 17: return act.getString(R.string.outfit_winter);
            case 18: return act.getString(R.string.outfit_hero);
            case 19: return act.getString(R.string.outfit_skater);
            default: return act.getString(R.string.outfit_white);
        }
    }

    private Bitmap front(int id) { return Wz.asset(act, "boy/" + (id > 0 ? "o" + id + "/" : "") + "front.webp", 360); }

    void rebuild() {
        tabO.setBackground(Wz.panel(act, tab == 0 ? 0xFF3F1E96 : 0x99100C30, tab == 0 ? 0xFFFFC93C : 0x55FFFFFF, 14));
        tabD.setBackground(Wz.panel(act, tab == 1 ? 0xFF3F1E96 : 0x99100C30, tab == 1 ? 0xFFFFC93C : 0x55FFFFFF, 14));
        items.removeAllViews();
        int cur = Outfits.current(act);
        if (tab == 0) {
            for (int id : ORDER) items.addView(card(front(id), outfitName(id), Outfits.owned(act, id) ? (id == cur ? act.getString(R.string.wearing) : act.getString(R.string.wear)) : act.getString(R.string.store_locked), id == preview, Outfits.owned(act, id), "outfit" + id, () -> { preview = id; boy.setOutfit(id); if (Outfits.owned(act, id)) Outfits.wear(act, id); rebuild(); }), cardLp());
            describe();
        } else {
            preview = cur; boy.setOutfit(cur);
            String[] n = {act.getString(R.string.dance_1), act.getString(R.string.dance_2), act.getString(R.string.dance_3), act.getString(R.string.dance_4), act.getString(R.string.dance_5), act.getString(R.string.boy_wave), act.getString(R.string.boy_spin)};
            Runnable[] go = new Runnable[7];
            for (int d = 0; d < 5; d++) { final int dd = d; go[d] = () -> boy.play(BoyView.DANCES[dd], 2, 140); }
            go[5] = () -> boy.play(BoyView.WAVE, 2, 120); go[6] = () -> boy.spin();
            for (int i = 0; i < 7; i++) { final int k = i; items.addView(card(front(Outfits.current(act)), n[i], act.getString(R.string.store_open), false, false, "dance" + i, () -> go[k].run()), cardLp()); }
            nameTv.setText(R.string.store_dances); stateTv.setText(R.string.store_dance_hint);
        }
    }

    private LinearLayout.LayoutParams cardLp() { LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(120), dp(236)); lp.setMargins(dp(5), dp(2), dp(5), dp(2)); return lp; }

    private void describe() {
        nameTv.setText(outfitName(preview));
        boolean own = Outfits.owned(act, preview);
        stateTv.setText(own ? (preview == Outfits.current(act) ? R.string.wearing : R.string.wear) : R.string.store_locked_long);
    }

    private View card(Bitmap pic, String name, String state, boolean selected, boolean open, String tag, Runnable r) {
        LinearLayout c = new LinearLayout(act); c.setOrientation(LinearLayout.VERTICAL); c.setGravity(Gravity.CENTER_HORIZONTAL); c.setTag(tag);
        c.setBackground(Wz.panel(act, open ? 0xE62A1F6B : 0xAA1A1440, selected ? 0xFFFFC93C : 0x66FFFFFF, 18)); c.setPadding(dp(6), dp(8), dp(6), dp(8));
        ImageView iv = new ImageView(act); iv.setImageBitmap(pic); iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        if (!open) iv.setColorFilter(0x88000000, android.graphics.PorterDuff.Mode.SRC_ATOP);
        c.addView(iv, new LinearLayout.LayoutParams(-1, 0, 1f));
        TextView n = Wz.text(act, name, 12, Color.WHITE); n.setShadowLayer(0, 0, 0, 0); n.setGravity(Gravity.CENTER); n.setBackground(Wz.panel(act, 0xDD0E0B2B, 0, 10)); n.setPadding(dp(4), dp(3), dp(4), dp(4));
        c.addView(n, new LinearLayout.LayoutParams(-1, -2));
        TextView s = Wz.text(act, state, 11, open ? 0xFF7CE0A0 : 0xFFB8B0D8); s.setShadowLayer(0, 0, 0, 0); s.setGravity(Gravity.CENTER); s.setTag(tag + "_state"); s.setBackground(Wz.panel(act, 0xDD0E0B2B, 0, 10)); s.setPadding(dp(4), dp(3), dp(4), dp(4));
        c.addView(s, new LinearLayout.LayoutParams(-1, -2));
        c.setClickable(true); c.setOnClickListener(v -> r.run());
        return c;
    }

    void showTab(int t) { tab = t; rebuild(); }
    void stop() { if (boy != null) boy.stopAll(); }
    void refreshOutfit() { preview = Outfits.current(act); boy.setOutfit(preview); rebuild(); }
}
