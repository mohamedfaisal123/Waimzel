package com.aftermove.game;

import android.graphics.Bitmap;
import android.graphics.Color;
import android.media.AudioAttributes;
import android.media.SoundPool;
import android.os.Bundle;
import android.widget.ImageView;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;
import java.util.List;

/** Opens the next queued reward box: shake, burst, then the gift cards flip over one by one. Simulation: the animation is drawn code, sounds are generated files. */
public class BoxActivity extends BaseActivity implements WzDialog.OverPage {
    private GiftBoxView scene; private TextView title, hint; private View collect;
    private List<GiftBox.Gift> gifts; private SoundPool pool; private final java.util.Map<String, Integer> snd = new java.util.HashMap<>(); private boolean soundsReady;

    /** The reveal draws edge to edge, under the camera cutout; its centred texts and cards stay clear of the cutout on their own. */
    @Override protected boolean padForSystemBars() { return false; }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        FrameLayout root = new FrameLayout(this); root.setBackgroundColor(0xFF1B0F4A);
        ImageView bgv = new ImageView(this); bgv.setImageBitmap(Wz.asset(this, "home/bg_blur.webp", 1280)); bgv.setScaleType(ImageView.ScaleType.CENTER_CROP); root.addView(bgv, new FrameLayout.LayoutParams(-1, -1));
        scene = new GiftBoxView(this); root.addView(scene, new FrameLayout.LayoutParams(-1, -1));
        title = Wz.text(this, "", 24, 0xFFFFE27A); title.setTag("box_title"); title.setGravity(Gravity.CENTER); title.setTypeface(Wz.heavy()); title.setShadowLayer(Wz.dp(this, 3), 0, Wz.dp(this, 1), 0xCC000000);
        FrameLayout.LayoutParams tl = new FrameLayout.LayoutParams(-1, -2, Gravity.TOP); tl.topMargin = Wz.dp(this, 16); root.addView(title, tl);
        hint = Wz.text(this, getString(R.string.box_tap), 18, Color.WHITE); hint.setTag("box_hint"); hint.setGravity(Gravity.CENTER); hint.setTypeface(Wz.heavy());
        FrameLayout.LayoutParams hl = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM); hl.bottomMargin = Wz.dp(this, 22); root.addView(hint, hl);
        CollectButton cb = new CollectButton(this, getString(R.string.box_collect), "box_collect"); cb.setOnClickListener(v -> { GiftBox.done(this); finish(); }); collect = cb;
        collect.setVisibility(View.GONE);
        FrameLayout.LayoutParams cl = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL); cl.bottomMargin = Wz.dp(this, 10); root.addView(collect, cl);
        setContentView(root);
        String[] k = GiftBox.showing(this) ? GiftBox.lastKind(this) : GiftBox.peek(this);
        if (k == null) { finish(); return; }
        int lv = Integer.parseInt(k[1]);
        title.setText("L".equals(k[0]) ? getString(R.string.box_title_level, lv, getString(Level.titleRes(lv))) : getString(R.string.box_title_ach));
        scene.setListener(new GiftBoxView.Listener() {
            @Override public void onTap() {
                hint.setVisibility(View.INVISIBLE);
                final android.content.Context app = getApplicationContext();
                new Thread(() -> {
                    List<GiftBox.Gift> r; try { r = GiftBox.open(app); } catch (Throwable e) { CrashLog.note(app, e); r = new java.util.ArrayList<>(); }
                    final List<GiftBox.Gift> res = r;
                    runOnUiThread(() -> {
                        if (isFinishing() || isDestroyed()) return;
                        if (res == null || res.isEmpty()) { hint.setText(R.string.box_offline); hint.setVisibility(View.VISIBLE); scene.reset(); return; }
                        gifts = res;
                        try { prepare(); scene.play(); }
                        catch (Throwable e) { CrashLog.note(BoxActivity.this, e); try { scene.setGifts(gifts, new Bitmap[gifts.size()], fallbackLabels(), fallbackCaps(), new boolean[gifts.size()]); scene.play(); } catch (Throwable ignored) { } }
                    });
                }).start(); }
            @Override public void onSound(String n) { play(n); }
            @Override public void onFinished() { tierBanner(); try { collect.setVisibility(View.VISIBLE); collect.setAlpha(0f); collect.animate().alpha(1f).setDuration(260).start(); } catch (RuntimeException e) { CrashLog.note(BoxActivity.this, e); collect.setAlpha(1f); } }
        });
        if (GiftBox.showing(this)) { gifts = GiftBox.lastOpened(this); prepare(); hint.setVisibility(View.INVISIBLE); scene.play(); }
        else { gifts = null; scene.setGifts(java.util.Collections.emptyList(), new Bitmap[0], new String[0], new String[0], new boolean[0]); }
        initSound();
    }

    /** Tiered celebration: the banner grows with what was won (coins plus 100 per gem, outfits and dances count as big). Claimed happens on Collect. */
    private boolean celebrated;
    void tierBanner() {
        if (gifts == null || celebrated) return; celebrated = true;
        int worth = 0; boolean rare = false; for (GiftBox.Gift g : gifts) { if (g.type == GiftBox.COIN) worth += g.amount; else if (g.type == GiftBox.DIAMOND) worth += g.amount * 100; else rare = true; }
        String[] k = GiftBox.lastKind(this); boolean master = k != null && "X".equals(k[0]);
        // tier follows rarity first: Master box or 20000+ worth = 3; a new outfit or dance, or 5000+ = 2; 500+ = 1
        int t = master || worth >= 20000 ? 3 : rare || worth >= 5000 ? 2 : worth >= 500 ? 1 : 0;
        int st = GiftBox.lastTier(this); if (st >= 0 && st <= 3) t = st;   // the server decides the tier; the local rule is only the offline fallback
        tier = t;
        int[] res = {R.string.tier_0, R.string.tier_1, R.string.tier_2, R.string.tier_3}; int[] col = {0xFFFFFFFF, 0xFFFFE27A, 0xFFFFC234, 0xFFFF8A3D};
        title.setText(res[t]); title.setTextColor(col[t]); title.setTextSize(24 + 6 * t); title.setTag("box_tier_" + t);
        if (!Motion.reduced(this)) { title.setScaleX(.6f); title.setScaleY(.6f); title.animate().scaleX(1f).scaleY(1f).setDuration(380).setInterpolator(new android.view.animation.OvershootInterpolator(2f + t)).start(); }
    }
    int tier = -1; int tierForTest() { return tier; }

    private String[] fallbackLabels() { String[] l = new String[gifts.size()]; for (int i = 0; i < l.length; i++) l[i] = gifts.get(i).amount > 0 ? "+" + gifts.get(i).amount : "?"; return l; }
    private String[] fallbackCaps() { String[] l = new String[gifts.size()]; for (int i = 0; i < l.length; i++) l[i] = ""; return l; }
    /** Builds the card pictures and texts from the rolled gifts. */
    void prepare() {
        int n = gifts.size(); Bitmap[] ic = new Bitmap[n]; String[] lab = new String[n], cap = new String[n]; boolean[] rare = new boolean[n];
        int cur = Outfits.current(this);
        for (int i = 0; i < n; i++) {
            GiftBox.Gift g = gifts.get(i);
            if (g.type == GiftBox.COIN) { ic[i] = CurrencyArt.coin(512); lab[i] = "+" + g.amount; cap[i] = getString(R.string.box_coins); }
            else if (g.type == GiftBox.DIAMOND) { ic[i] = CurrencyArt.gem(512); lab[i] = "+" + g.amount; cap[i] = getString(R.string.box_gems); }
            else if (g.type == GiftBox.DANCE) { ic[i] = Wz.asset(this, "boy/" + (cur > 0 ? "o" + cur + "/" : "") + "dance" + (6 * g.id + 3) + ".webp", 500); lab[i] = danceName(g.id); cap[i] = getString(R.string.box_new_dance); rare[i] = true; }
            else { ic[i] = Wz.asset(this, "garment/g" + g.id + ".webp", 400); lab[i] = outfitName(g.id); cap[i] = getString(R.string.box_new_outfit); rare[i] = true; }
        }
        scene.setGifts(gifts, ic, lab, cap, rare);
    }
    String danceName(int i) { int[] r = {R.string.dance_1, R.string.dance_2, R.string.dance_3, R.string.dance_4, R.string.dance_5}; return getString(r[i]); }
    String outfitName(int id) {
        switch (id) { case 0: return getString(R.string.outfit_hoodie); case 1: return getString(R.string.outfit_blue); case 2: return getString(R.string.outfit_yellow); case 3: return getString(R.string.outfit_track);
            case 4: return getString(R.string.outfit_jersey); case 5: return getString(R.string.outfit_cap); case 6: return getString(R.string.outfit_white); default: return getString(R.string.outfit_n, id + 1); }
    }
    /** For screenshots: freeze the scene at t seconds after the tap. */
    GiftBoxView scene() { return scene; }
    View collectButton() { return collect; }

    private void initSound() {
        if (!Feedback.sound(this)) return;
        try {
            pool = new SoundPool.Builder().setMaxStreams(4).setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()).build();
            for (String n : new String[]{"shake", "open", "card", "collect"}) snd.put(n, pool.load(getAssets().openFd("sfx/box_" + n + ".ogg"), 1));
            soundsReady = true;
        } catch (Exception | Error e) { soundsReady = false; }
    }
    private void play(String n) {
        if (!soundsReady || pool == null) return; Integer id = snd.get(n); if (id == null) return;
        float v = Math.min(1f, 0.7f * Feedback.volumeScale(this)); try { pool.play(id, v, v, 1, 0, 1f); } catch (RuntimeException ignored) { }
    }
    @Override protected void onDestroy() { super.onDestroy(); if (pool != null) { pool.release(); pool = null; } }
    @Override public void onBackPressed() { if (scene.isFinished() || !scene.isOpened()) { if (scene.isFinished()) GiftBox.done(this); super.onBackPressed(); } }
}
