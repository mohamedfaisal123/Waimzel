package com.aftermove.game;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Shop page in the 1280x720 reference space, same scene and hero spot as Home. Left: the hero on the Home pedestal (drag to turn him, he animates
 * like Home). Right: three tabs, Outfits, Emotes, Featured; only one list shows at a time. Previewing is free. The Buy button (with the price) shows
 * only while an outfit you do not own is on the pedestal; it asks for confirmation, then buys with in-game Coins (Diamonds for Featured). Not enough
 * currency opens a dialog that points to Rewards. Virtual currency only: there is no real-money path.
 */
final class StorePanel extends FrameLayout {
    static final int[] ORDER = {1, 2, 6, 0, 3, 4, 5, 9, 11, 12, 15, 18, 16, 8, 10, 13, 14, 17, 7, 19};
    static final int[] FEATURED = {20, 21};
    private final Activity act;
    private final float S;
    private BoyView boy;
    private int tab, preview;
    private LinearLayout rowTop, rowBottom;
    private ImageView hdrIcon; private TextView hdrTitle, hdrCount;
    private TextView nameTv, tabO, tabD, tabF, buyTv, buyPrice;
    private ImageView buyIcon;
    private View buyBtn;
    private boolean rtl, toEnd;   // right-to-left language: tabs and cards run from the right, the list starts at its right end
    private HorizontalScrollView sv;
    private float cardK() { return cardH > 0 ? cardH / 176f : S; }
    private int cpx(float ref) { return Math.round(ref * cardK()); }
    private int px(float ref) { return Math.round(ref * S); }

    StorePanel(Activity a) {
        super(a); act = a; setTag("store_panel"); preview = Outfits.current(a);
        S = a.getResources().getDisplayMetrics().heightPixels / 720f;
        rtl = a.getResources().getConfiguration().getLayoutDirection() == View.LAYOUT_DIRECTION_RTL; toEnd = rtl;
        setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        HomeShapes.RefLayout rl = new HomeShapes.RefLayout(a);
        // hero: same rectangle and class as Home
        boy = new BoyView(a); boy.setTag("store_boy"); boy.setOutfit(preview);
        rl.addRef(boy, 187, 277, 210, 289, HomeShapes.RefLayout.SCENE);
        nameTv = new TextView(a); nameTv.setTag("store_name"); nameTv.setGravity(Gravity.CENTER); nameTv.setTextColor(Color.WHITE); nameTv.setSingleLine(false);
        nameTv.setTextSize(TypedValue.COMPLEX_UNIT_PX, HomeShapes.TB * 24 * 0.9f * S); nameTv.setTypeface(Typeface.create("sans-serif-rounded", Typeface.BOLD));
        nameTv.setBackground(Wz.panel(a, 0xCC10163F, 0xAAFFC93C, 12));
        rl.addRef(nameTv, 145, 208, 290, 42, HomeShapes.RefLayout.SCENE);
        // right panel
        View panel = new View(a); panel.setBackground(uiBg("panel", 1280)); panel.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        rl.addRef(panel, 425, 164, 840, 418, HomeShapes.RefLayout.RIGHT, 0.9f, HomeShapes.RefLayout.CARDS);
        tabO = tabView(a.getString(R.string.store_outfits), "tab_outfits", 0); tabD = tabView(a.getString(R.string.store_emotes), "tab_dances", 1); tabF = tabView(a.getString(R.string.store_featured), "tab_featured", 2);
        rl.addRef(tabO, rtl ? 991 : 431, 106, 262, 50, HomeShapes.RefLayout.RIGHT, 0.9f, HomeShapes.RefLayout.CARDS); rl.addRef(tabD, 707, 106, 262, 50, HomeShapes.RefLayout.RIGHT, 0.9f, HomeShapes.RefLayout.CARDS); rl.addRef(tabF, rtl ? 431 : 983, 106, 270, 50, HomeShapes.RefLayout.RIGHT, 0.9f, HomeShapes.RefLayout.CARDS);
        sv = new HorizontalScrollView(a); sv.setHorizontalScrollBarEnabled(false); sv.setTag("store_scroll"); sv.setOnTouchListener((v, e) -> { if (e.getActionMasked() == android.view.MotionEvent.ACTION_DOWN) toEnd = false; return false; });
        LinearLayout col = new LinearLayout(a); col.setOrientation(LinearLayout.VERTICAL); if (rtl) col.setGravity(Gravity.RIGHT);
        rowTop = new LinearLayout(a); rowTop.setOrientation(LinearLayout.HORIZONTAL); rowBottom = new LinearLayout(a); rowBottom.setOrientation(LinearLayout.HORIZONTAL);
        col.addView(rowTop, new LinearLayout.LayoutParams(-2, px(184))); col.addView(rowBottom, new LinearLayout.LayoutParams(-2, px(184)));
        sv.addView(col, new FrameLayout.LayoutParams(-2, -1));
        hdrIcon = new ImageView(a); hdrIcon.setImageResource(R.drawable.ic_shirt);
        hdrTitle = new TextView(a); hdrTitle.setTag("store_header"); hdrTitle.setTextColor(Color.WHITE); hdrTitle.setShadowLayer(0, 0, 0, 0); hdrTitle.setGravity(Gravity.CENTER_VERTICAL);
        hdrTitle.setTextSize(TypedValue.COMPLEX_UNIT_PX, HomeShapes.TB * 24 * 0.9f * S); hdrTitle.setTypeface(Typeface.create("sans-serif-rounded", Typeface.BOLD)); /* top bar removed: title and count are not shown */
        hdrCount = new TextView(a); hdrCount.setTag("store_count"); hdrCount.setTextColor(Color.WHITE); hdrCount.setShadowLayer(0, 0, 0, 0); hdrCount.setGravity(Gravity.CENTER_VERTICAL | Gravity.END);
        hdrCount.setTextSize(TypedValue.COMPLEX_UNIT_PX, HomeShapes.TB * 22 * 0.9f * S); hdrCount.setTypeface(Typeface.create("sans-serif-rounded", Typeface.BOLD)); /* top bar removed */
        rl.addRef(sv, 435, 174, 820, 338, HomeShapes.RefLayout.RIGHT, 0.9f, HomeShapes.RefLayout.CARDS);   // the bottom strip of the panel holds the Buy button
        // buy button (price next to it), only for an unowned outfit on the pedestal
        FrameLayout bb = new FrameLayout(a); bb.setTag("buy_button"); bb.setClickable(true);
        bb.setBackground(Wz.button(a, 0xFFFFD34D, 0xFFF2A81D, 0xFFB86A0A, 16));
        LinearLayout in = new LinearLayout(a); in.setGravity(Gravity.CENTER); in.setOrientation(LinearLayout.HORIZONTAL);
        buyTv = new TextView(a); buyTv.setText(R.string.store_buy); buyTv.setTextColor(0xFF3A2200); buyTv.setTextSize(TypedValue.COMPLEX_UNIT_PX, HomeShapes.TB * 28 * S); buyTv.setTypeface(Typeface.create("sans-serif-rounded", Typeface.BOLD));
        buyTv.setShadowLayer(0, 0, 0, 0);
        buyIcon = new ImageView(a); buyIcon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        buyPrice = new TextView(a); buyPrice.setTag("buy_price"); buyPrice.setTextColor(0xFF3A2200); buyPrice.setTextSize(TypedValue.COMPLEX_UNIT_PX, HomeShapes.TB * 26 * S); buyPrice.setTypeface(Typeface.create("sans-serif-rounded", Typeface.BOLD)); buyPrice.setShadowLayer(0, 0, 0, 0);
        in.addView(buyTv, new LinearLayout.LayoutParams(-2, -2));
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(px(34), px(34)); ip.leftMargin = px(12); ip.rightMargin = px(6); in.addView(buyIcon, ip);
        in.addView(buyPrice, new LinearLayout.LayoutParams(-2, -2));
        bb.addView(in, new FrameLayout.LayoutParams(-1, -1)); bb.setOnClickListener(v -> confirmBuy());
        buyBtn = bb; rl.addRef(bb, 695, 522, 300, 50, HomeShapes.RefLayout.RIGHT, 0.9f, HomeShapes.RefLayout.CARDS);   // inside the clothes panel, below the cards: nothing on Home can cover it
        hdrCount.setGravity(Gravity.CENTER); hdrCount.setTextColor(0xFFD6CCFF); rl.addRef(hdrCount, 695, 522, 300, 50, HomeShapes.RefLayout.RIGHT, 0.9f, HomeShapes.RefLayout.CARDS);
        rl.setClipChildren(true);
        sv.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or2, ob) -> { if (b - t != ob - ot) fitCards(); });
        addView(rl, new FrameLayout.LayoutParams(-1, -1));
        rebuild(); sv.post(this::fitCards);
    }

    private TextView tabView(String s, String tag, int t) {
        TextView v = new TextView(act); v.setText(s); v.setTag(tag); v.setGravity(Gravity.CENTER); v.setClickable(true); v.setTextColor(Color.WHITE); v.setShadowLayer(0, 0, 0, 0);
        v.setTextSize(TypedValue.COMPLEX_UNIT_PX, HomeShapes.TB * 24 * 0.9f * S); v.setTypeface(Typeface.create("sans-serif-rounded", Typeface.BOLD));
        v.setCompoundDrawablePadding(px(6)); v.setPadding(px(12), 0, px(12), 0);
        v.setOnClickListener(x -> { endPreview(); tab = t; toEnd = rtl; sv.scrollTo(0, 0); rebuild(); });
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
            case 6: return act.getString(R.string.outfit_white);
            default: return act.getString(R.string.outfit_n, id + 1);
        }
    }

    private Bitmap front(int id) { return Wz.asset(act, "boy/" + (id > 0 ? "o" + id + "/" : "") + "front.webp", 360); }
    private Bitmap garment(int id) { return Wz.asset(act, "garment/g" + id + ".webp", 400); }
    private Bitmap coinIc() { return Wz.asset(act, "home/refcoin.webp", 96); }
    private Bitmap gemIc() { return Wz.asset(act, "home/refgem.webp", 96); }

    void rebuild() {
        final int keepX = sv.getScrollX();
        int[] ico = {R.drawable.ic_hanger, R.drawable.ic_dance, R.drawable.ic_star};
        for (int t = 0; t < 3; t++) {
            TextView v = t == 0 ? tabO : t == 1 ? tabD : tabF; boolean on = tab == t;
            v.setBackground(uiBg(on ? "tab_gold" : t == 2 ? "tab_purple" : "tab_blue", 640));
            v.setTextColor(on ? 0xFF4A2400 : Color.WHITE);
            android.graphics.drawable.Drawable d = act.getDrawable(ico[t]).mutate(); d.setTint(on ? 0xFF6A3200 : t == 2 ? 0xFFFF7ADB : Color.WHITE); d.setBounds(0, 0, px(32), px(32));
            v.setCompoundDrawables(d, null, null, null);
        }
        hdrTitle.setText(tab == 0 ? R.string.store_outfits : tab == 1 ? R.string.store_emotes : R.string.store_featured);
        hdrIcon.setImageResource(tab == 0 ? R.drawable.ic_shirt : ico[tab]);
        hdrCount.setText(act.getString(R.string.store_items, tab == 0 ? ORDER.length : tab == 1 ? 7 : FEATURED.length));
        rowTop.removeAllViews(); rowBottom.removeAllViews();
        int cur = Outfits.current(act);
        if (tab == 0 || tab == 2) {
            int[] ids = tab == 0 ? ORDER : FEATURED;
            for (int i = 0; i < ids.length; i++) {
                final int id = ids[i];
                LinearLayout row = (tab == 2 || i % 2 == 0) ? rowTop : rowBottom;
                row.addView(outfitCard(id, cur), cardLp());
            }
            describe();
        } else {
            preview = cur; boy.setOutfit(cur);
            String[] n = {act.getString(R.string.dance_1), act.getString(R.string.dance_2), act.getString(R.string.dance_3), act.getString(R.string.dance_4), act.getString(R.string.dance_5), act.getString(R.string.boy_wave), act.getString(R.string.boy_spin)};
            Runnable[] go = new Runnable[7];
            for (int d = 0; d < 5; d++) { final int dd = d; go[d] = () -> boy.play(BoyView.DANCES[dd], 2, 140); }
            go[5] = () -> boy.play(BoyView.WAVE, 2, 120); go[6] = () -> boy.spin();
            for (int i = 0; i < 7; i++) { final int k = i; boolean locked = i < 5 && !Dances.owned(act, i); (i % 2 == 0 ? rowTop : rowBottom).addView(card(front(cur), n[i], locked ? act.getString(R.string.store_locked) : null, 0, false, "dance" + i, () -> { if (!locked) go[k].run(); }), cardLp()); }
            nameTv.setText(R.string.store_emotes);
            updateBuy();
        }
        if (rtl) for (LinearLayout row : new LinearLayout[]{rowTop, rowBottom}) { java.util.ArrayList<View> k = new java.util.ArrayList<>(); for (int i = row.getChildCount() - 1; i >= 0; i--) k.add(row.getChildAt(i)); row.removeAllViews(); for (View v : k) row.addView(v); }   // first item at the right
        if (rtl && toEnd) { sv.post(() -> sv.fullScroll(View.FOCUS_RIGHT)); return; }
        sv.scrollTo(keepX, 0); sv.post(() -> sv.scrollTo(keepX, 0));
    }

    private View outfitCard(int id, int cur) {
        boolean own = Outfits.owned(act, id);
        String state; int kind;   // kind 0 none, 1 coins, 2 diamonds
        if (own) { state = id == cur ? act.getString(R.string.wearing) : act.getString(R.string.store_owned); kind = 0; }
        else if (Outfits.featured(id)) { state = String.valueOf(Outfits.diamondPrice(id)); kind = 2; }
        else { state = String.valueOf(Outfits.price(id)); kind = 1; }
        if (own && Outfits.price(id) == 0 && !Outfits.featured(id) && id != cur) state = act.getString(R.string.store_free);
        return card(garment(id), outfitName(id), state, kind, id == preview, "outfit" + id, () -> {
            preview = id; boy.setOutfit(id); if (Outfits.owned(act, id)) Outfits.wear(act, id); rebuild(); });
    }

    private int cardH = 0;
    /** Two rows share the real height of the scroll area, so both rows always show whole. */
    private void fitCards() {
        int h = sv.getHeight(); if (h <= 0) return; int rowH = h / 2; int nh = rowH - px(8); boolean redo = cardH == 0 || Math.abs(nh - cardH) > 2; cardH = nh;
        for (LinearLayout row : new LinearLayout[]{rowTop, rowBottom}) {
            ((LinearLayout.LayoutParams) row.getLayoutParams()).height = rowH;
            for (int i = 0; i < row.getChildCount(); i++) { View c = row.getChildAt(i); LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) c.getLayoutParams(); lp.height = cardH; lp.width = Math.round(cardH * 120f / 176f); c.setLayoutParams(lp); }
            row.requestLayout();
        }
        if (redo) rebuild();
    }
    private LinearLayout.LayoutParams cardLp() { LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(cardH > 0 ? Math.round(cardH * 120f / 176f) : px(120), cardH > 0 ? cardH : px(176)); lp.setMargins(px(5), px(4), px(5), px(4)); return lp; }

    private void describe() {
        nameTv.setText(outfitName(preview));
        updateBuy();
    }

    /** The Buy button exists only for an outfit that is not owned. */
    private void updateBuy() {
        boolean show = tab != 1 && !Outfits.owned(act, preview) && Outfits.price(preview) + Outfits.diamondPrice(preview) > 0;
        buyBtn.setVisibility(show ? View.VISIBLE : View.GONE); hdrCount.setVisibility(show ? View.GONE : View.VISIBLE);
        if (show) {
            boolean dia = Outfits.featured(preview);
            buyIcon.setImageBitmap(dia ? gemIc() : coinIc());
            buyPrice.setText(String.valueOf(dia ? Outfits.diamondPrice(preview) : Outfits.price(preview)));
        }
    }

    private void confirmBuy() {
        final int id = preview; if (Outfits.owned(act, id)) return;
        final boolean dia = Outfits.featured(id); final int cost = dia ? Outfits.diamondPrice(id) : Outfits.price(id);
        new WzDialog(act).title(act.getString(R.string.store_confirm_title)).boy(id)
            .message(act.getString(dia ? R.string.store_confirm_gems : R.string.store_confirm_coins, outfitName(id), cost))
            .yes(act.getString(R.string.store_buy), () -> {
                Outfits.buyAsync(act, id, r -> {
                    if (r == Outfits.BOUGHT) { Outfits.wear(act, id); preview = id; boy.setOutfit(id); rebuild(); }
                    else if (r == Outfits.NOT_ENOUGH) notEnough(dia);
                    else android.widget.Toast.makeText(act, r == Outfits.OFFLINE ? R.string.store_offline : R.string.store_refused, android.widget.Toast.LENGTH_SHORT).show();
                });
            }).no(act.getString(android.R.string.cancel)).show();
    }

    private void notEnough(boolean dia) {
        new WzDialog(act).title(act.getString(dia ? R.string.store_no_gems : R.string.store_no_coins)).message(act.getString(R.string.store_go_rewards))
            .yes(act.getString(R.string.rewards), () -> act.startActivity(new Intent(act, RewardsActivity.class)))
            .no(act.getString(android.R.string.cancel)).show();
    }

    private android.graphics.drawable.Drawable uiBg(String n, int w) {
        Bitmap b = Wz.asset(act, "ui/" + n + ".webp", w);
        android.graphics.drawable.BitmapDrawable d = new android.graphics.drawable.BitmapDrawable(act.getResources(), b); d.setFilterBitmap(true); if (n.equals("panel") || n.startsWith("card")) d.setAlpha(204); return d;
    }

    private android.graphics.drawable.GradientDrawable grad(int top, int bottom, int stroke, int strokeRef, float radiusRef) {
        android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM, new int[]{top, bottom});
        g.setCornerRadius(px(radiusRef)); g.setStroke(Math.max(1, px(strokeRef)), stroke); return g;
    }

    private View card(Bitmap pic, String name, String state, int priceKind, boolean selected, String tag, Runnable r) {
        boolean equipped = state != null && priceKind == 0 && state.equals(act.getString(R.string.wearing));
        boolean owned = state != null && priceKind == 0;
        FrameLayout c = new FrameLayout(act); c.setTag(tag);
        c.setBackground(uiBg(equipped ? "card_green" : "card_purple", 300));
        ImageView iv = new ImageView(act); iv.setImageBitmap(pic); iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        FrameLayout.LayoutParams ilp = new FrameLayout.LayoutParams(-1, -1); ilp.setMargins(cpx(12), cpx(14), cpx(12), cpx(40)); c.addView(iv, ilp);
        LinearLayout bar = new LinearLayout(act); bar.setGravity(Gravity.CENTER); bar.setOrientation(LinearLayout.HORIZONTAL);
        
        if (priceKind > 0) { ImageView ic = new ImageView(act); ic.setImageBitmap(priceKind == 1 ? coinIc() : gemIc()); ic.setScaleType(ImageView.ScaleType.FIT_CENTER); bar.addView(ic, new LinearLayout.LayoutParams(cpx(26), cpx(26))); }
        TextView s = new TextView(act); s.setText(state != null ? state : name); s.setGravity(Gravity.CENTER); s.setShadowLayer(0, 0, 0, 0); s.setMaxLines(1);
        if (state != null) s.setTag(tag + "_state");
        s.setTextColor(priceKind > 0 || equipped ? Color.WHITE : owned ? 0xFF9CF0B8 : Color.WHITE); s.setTextSize(TypedValue.COMPLEX_UNIT_PX, HomeShapes.TB * (priceKind > 0 ? 20 : 18) * cardK()); s.setTypeface(Typeface.create("sans-serif-rounded", Typeface.BOLD)); s.setPadding(cpx(5), 0, 0, 0);
        if (priceKind == 0) s.setPadding(0, 0, 0, 0);
        s.setEllipsize(android.text.TextUtils.TruncateAt.END);
        bar.addView(s, new LinearLayout.LayoutParams(-2, -2));
        FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(-1, cpx(34), Gravity.BOTTOM); blp.setMargins(cpx(8), 0, cpx(8), cpx(6)); c.addView(bar, blp);
        if (equipped) {
            int[] gx = {Gravity.TOP | Gravity.START, Gravity.TOP | Gravity.END, Gravity.BOTTOM | Gravity.END};
            for (int g : gx) {
                ImageView ck = new ImageView(act); ck.setImageResource(R.drawable.ic_check); ck.setColorFilter(Color.WHITE); ck.setBackground(grad(0xFF2FD070, 0xFF1A9A50, 0x00000000, 0, 9)); ck.setPadding(cpx(2), cpx(2), cpx(2), cpx(2));
                FrameLayout.LayoutParams k = new FrameLayout.LayoutParams(cpx(22), cpx(22), g); k.setMargins(cpx(5), cpx(5), cpx(5), g == (Gravity.BOTTOM | Gravity.END) ? cpx(40) : cpx(5)); c.addView(ck, k);
            }
        }
        if (selected && !equipped) { View hl = new View(act); hl.setBackground(grad(0x00000000, 0x00000000, 0xFFFFC93C, 3, 8)); c.addView(hl, new FrameLayout.LayoutParams(-1, -1)); }
        c.setClickable(true); c.setOnClickListener(v -> r.run());
        return c;
    }

    void showTab(int t) { endPreview(); tab = t; toEnd = rtl; sv.scrollTo(0, 0); rebuild(); }
    /** A preview of an outfit you do not own ends the moment you leave it: the hero goes back to the outfit he is wearing. */
    void endPreview() {
        int cur = Outfits.current(act);
        if (preview != cur) { preview = cur; boy.setOutfit(cur); }
        if (boy != null) boy.stopAll();
        if (buyBtn != null) updateBuy();
    }
    void stop() { endPreview(); }
    void refreshOutfit() { preview = Outfits.current(act); boy.setOutfit(preview); rebuild(); }
}
