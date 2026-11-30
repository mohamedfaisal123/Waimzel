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
import android.view.ViewGroup;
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

    /** Reference frame: deep navy gradient with a light-blue rim, used for every Home panel and button. */
    private GradientDrawable navy(int radiusDp) {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{0xFF244590, 0xFF11235E});
        g.setCornerRadius(dp(radiusDp)); g.setStroke(dp(2), 0xFF4B90E0);
        return g;
    }

    /** Small square button on the Home chrome: tinted icon (and optional label) on the navy frame. */
    private LinearLayout chromeButton(int iconRes, int tint, String label, String tag, Runnable r, boolean dot) {
        FrameLayout wrap = null;
        LinearLayout b = new LinearLayout(this); b.setOrientation(LinearLayout.VERTICAL); b.setGravity(Gravity.CENTER); b.setTag(tag);
        b.setBackground(navy(12)); b.setPadding(dp(2), dp(4), dp(2), dp(3));
        ImageView ic = new ImageView(this); ic.setImageResource(iconRes); if (tint != 0) ic.setImageTintList(android.content.res.ColorStateList.valueOf(tint)); ic.setScaleType(ImageView.ScaleType.FIT_CENTER);
        b.addView(ic, new LinearLayout.LayoutParams(dp(26), dp(24)));
        if (label != null) { TextView t = Wz.text(this, label, 8.5f, Color.WHITE); t.setGravity(Gravity.CENTER); t.setShadowLayer(0, 0, 0, 0); b.addView(t, new LinearLayout.LayoutParams(-2, -2)); }
        b.setClickable(true); b.setOnClickListener(v -> r.run());
        return b;
    }

    private GradientDrawable rg(int top, int bottom, int rim, float radiusPx, float strokePx) {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{top, bottom});
        g.setCornerRadius(radiusPx); g.setStroke(Math.max(1, Math.round(strokePx)), rim); return g;
    }

    private Bitmap asset(String n) {
        try (InputStream in = getAssets().open("home/" + n)) { return BitmapFactory.decodeStream(in); } catch (Exception e) { return null; }
    }

    private TextView pill(int iconRes) {
        TextView t = new TextView(this);
        t.setTextColor(Color.WHITE); t.setTextSize(15); t.setGravity(Gravity.CENTER);
        t.setTypeface(android.graphics.Typeface.create("sans-serif-rounded", android.graphics.Typeface.BOLD));
        android.graphics.drawable.Drawable ic = getDrawable(iconRes); ic.setBounds(0, 0, dp(36), dp(36));
        t.setCompoundDrawables(ic, null, null, null); t.setCompoundDrawablePadding(dp(1));
        t.setBackground(new HomeShapes.Slant(0xFF1E3C80, 0xFF0F2260, 0xFF3B85DC, 0, 0, 0, dp(9), 1.2f * getResources().getDisplayMetrics().density)); t.setPadding(dp(2), dp(3), dp(14), dp(3));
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

    private FrameLayout pages; private View[] page = new View[4]; private TextView[] navTab = new TextView[4]; private int cur = 0;
    private static final int PAGE_HOME = 0, PAGE_BOARD = 1, PAGE_SHOP = 2, PAGE_MORE = 3;

    /** Bottom tab: slides the whole page sideways to its neighbour. */
    int pageForTest() { return cur; }
    void swipeForTest(float x0, float y0, float x1, float y1) { ((SwipePages) pages).swipeForTest(x0, y0, x1, y1); }
    private void goTo(int to) {
        if (to == cur || Overlay.isShowing(this)) return;
        if (cur == PAGE_SHOP && page[PAGE_SHOP] instanceof StorePanel) { StorePanel sp = (StorePanel) page[PAGE_SHOP]; sp.endPreview(); sp.rebuild(); }
        final View out = page[cur], in = page[to];
        final int w = pages.getWidth() > 0 ? pages.getWidth() : dp(800);
        final int dir = to > cur ? 1 : -1;
        // PUBG-style change: the new page sweeps in from the side while it fades up and settles from a slightly smaller size; the old one slides away, fades and shrinks a little.
        Sfx.tab(this);
        in.setVisibility(View.VISIBLE); in.setTranslationX(dir * w * 0.6f); in.setAlpha(0f); in.setScaleX(0.94f); in.setScaleY(0.94f);
        in.animate().translationX(0).alpha(1f).scaleX(1f).scaleY(1f).setDuration(320).setInterpolator(new android.view.animation.DecelerateInterpolator(1.6f)).start();
        out.animate().translationX(-dir * w * 0.35f).alpha(0f).scaleX(0.94f).scaleY(0.94f).setDuration(260).setInterpolator(new android.view.animation.AccelerateInterpolator(1.2f))
            .withEndAction(() -> { out.setTranslationX(0); out.setAlpha(1f); out.setScaleX(1f); out.setScaleY(1f); if (page[cur] != out) out.setVisibility(View.INVISIBLE); }).start();
        cur = to;
        for (int i = 0; i < 4; i++) navTab[i].setSelected(i == cur);
        styleNav(); updateArrows();
    }

    /** The tab bar picture shows Home selected. For any other page a gold frame is drawn over the chosen tab and Home's gold is covered. */
    private boolean navRtl; private ImageView navR; private final android.graphics.Bitmap[] navRBmp = new android.graphics.Bitmap[4]; private ImageView navBg; private View navPlain; private ImageView navIcons; private final android.graphics.Bitmap[] navIconBmp = new android.graphics.Bitmap[4]; private final View[] navGlow = new View[3];
    @Override protected boolean padForSystemBars() { return false; }
    @Override protected void onBarsChanged() { View d = getWindow().getDecorView(); if (d != null) applyInsets(d); }
    private void applyInsets(View v) {
        if (v instanceof HomeShapes.RefLayout) ((HomeShapes.RefLayout) v).setInsets(bars[0], bars[1], bars[2], bars[3]);
        if (v instanceof ViewGroup) { ViewGroup g = (ViewGroup) v; for (int i = 0; i < g.getChildCount(); i++) applyInsets(g.getChildAt(i)); }
    }

    private float lastNf = 1f;
    /** Restored from the approved 11-26 version (commit 6d82681, picture cut from the owner's reference): on Home the bar is the picture, on every other page the bar is the plain picture, a gold glow piece over the chosen tab and live labels and icons. */
    private void styleNav() {
        float nf = navPlain != null && navPlain.getWidth() > 0 ? Math.min(1f, navPlain.getWidth() / (546f * (getResources().getDisplayMetrics().heightPixels / 720f) * 1.25f)) : 1f; lastNf = nf;
        float S = getResources().getDisplayMetrics().heightPixels / 720f * nf;
        int[] lbl = {R.string.nav_home, R.string.nav_board, R.string.nav_shop, R.string.nav_more};
        int[] icn = {R.drawable.ic_home, R.drawable.ic_trophy, R.drawable.ic_cart, R.drawable.ic_grid};
        boolean live = cur != PAGE_HOME;
        if (navRtl && navR != null) { navBg.setVisibility(View.INVISIBLE); navPlain.setVisibility(View.INVISIBLE); for (int k = 0; k < 3; k++) navGlow[k].setVisibility(View.INVISIBLE); navIcons.setVisibility(View.INVISIBLE); navR.setVisibility(View.VISIBLE); if (navRBmp[cur] != null) navR.setImageBitmap(navRBmp[cur]); live = false; }
        else navBg.setVisibility(live ? View.INVISIBLE : View.VISIBLE); navPlain.setVisibility(live ? View.VISIBLE : View.INVISIBLE);
        for (int k = 0; k < 3; k++) navGlow[k].setVisibility(live && cur == k + 1 ? View.VISIBLE : View.INVISIBLE);
        if (navIcons != null) { navIcons.setVisibility(live ? View.VISIBLE : View.INVISIBLE); if (live && navIconBmp[cur] != null) navIcons.setImageBitmap(navIconBmp[cur]); }
        for (int i = 0; i < 4; i++) {
            boolean on = i == cur;
            TextView h = navTab[i];
            h.setBackground(new android.graphics.drawable.ColorDrawable(0));
            if (!live) {   // Home: the picture has the icons, the words are live text in the app language
                h.setText(lbl[i]); h.setTextColor(0xFFFFFFFF); h.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, 15.5f * S); h.setGravity(Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
                h.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)); h.setShadowLayer(0, 0, 0, 0);
                h.setCompoundDrawables(null, null, null, null); h.setCompoundDrawablePadding(0); h.setPadding(0, 0, 0, Math.round(8 * S)); continue;
            }
            h.setText(lbl[i]); h.setTextColor(0xFFFFFFFF); h.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, 15.5f * S); h.setGravity(Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);   // same words style as Home
            h.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)); h.setShadowLayer(0, 0, 0, 0);
            h.setCompoundDrawables(null, null, null, null); h.setCompoundDrawablePadding(0); h.setPadding(0, 0, 0, Math.round(8 * S));
        }
    }

    /** The Rewards shortcut: the picture has the English word baked in, so its label strip is repainted with the app-language word. */
    private Bitmap rewardsBitmap() {
        Bitmap src = asset("refrewards.webp"); if (src == null) return null;
        Bitmap b = src.copy(Bitmap.Config.ARGB_8888, true); float k = b.getWidth() / 96f;
        android.graphics.Canvas cv = new android.graphics.Canvas(b); android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        p.setColor(0xFF3E3A66); cv.drawRoundRect(new android.graphics.RectF(11 * k, 61 * k, 85 * k, 81 * k), 6 * k, 6 * k, p);
        p.setColor(Color.WHITE); p.setTypeface(android.graphics.Typeface.DEFAULT_BOLD); p.setTextAlign(android.graphics.Paint.Align.CENTER);
        String t = getString(R.string.rewards); float ts = 15 * k; p.setTextSize(ts); while (p.measureText(t) > 68 * k && ts > 6 * k) { ts -= .5f * k; p.setTextSize(ts); }
        cv.drawText(t, 48 * k, 76 * k, p); return b;
    }

    private TextView navTab(int label, int iconRes, int idx, String tag, float S) {
        TextView t = new TextView(this);
        t.setContentDescription(getString(label)); t.setTag(tag);
        t.setOnClickListener(v -> goTo(idx));
        navTab[idx] = t;
        return t;
    }

    static boolean testBadges = false;
    /** Test hook for the Mail count picture; real value comes from mailUnread. */
    static int testMailCount = -1;
    static int mailUnread(android.content.Context c) { return testMailCount >= 0 ? testMailCount : 0; }
    private View flipIf(View v, boolean f) { if (f) v.setScaleX(-1f); return v; }
    private ImageView refImg(String n) {
        ImageView v = new ImageView(this); v.setImageBitmap(asset(n)); v.setScaleType(ImageView.ScaleType.FIT_XY);
        return v;
    }

    /** Baked card (art, chamfered corners, slab, lean) with its name band drawn on the same leaning plane: same shear as the bake (x' = x + OX - K*y + K*H/2). */
    private Bitmap cardBitmap(int slot, String name) {
        Bitmap src = asset("cardt" + slot + ".webp");
        if (src == null) return null;
        Bitmap b = src.copy(Bitmap.Config.ARGB_8888, true);
        final float W = 360f, H = 400f, K = .05f, OX = 34f, OY = 22f;
        android.graphics.Canvas cv = new android.graphics.Canvas(b);
        android.graphics.Matrix m = new android.graphics.Matrix();
        m.setValues(new float[]{1, -K, OX + K * H / 2f, 0, 1, OY, 0, 0, 1});
        cv.concat(m);
        android.graphics.Paint pt = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        float bx0 = 30, bx1 = W - 30, by1 = H - 30, by0 = by1 - 56;
        pt.setColor(0xDD1C1747); cv.drawRoundRect(new android.graphics.RectF(bx0, by0, bx1, by1), 22, 22, pt);
        pt.setColor(0x33FFFFFF); pt.setStyle(android.graphics.Paint.Style.STROKE); pt.setStrokeWidth(2); cv.drawRoundRect(new android.graphics.RectF(bx0, by0, bx1, by1), 22, 22, pt);
        pt.setStyle(android.graphics.Paint.Style.FILL); pt.setColor(Color.WHITE); pt.setTextAlign(android.graphics.Paint.Align.CENTER);
        pt.setTypeface(android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD));
        float size = 36; pt.setTextSize(size);
        while (pt.measureText(name) > (bx1 - bx0) - 28 && size > 14) { size -= 1; pt.setTextSize(size); }
        cv.drawText(name, (bx0 + bx1) / 2f, (by0 + by1) / 2f + size * .35f, pt);
        return b;
    }

    private Bitmap faceOf(Bitmap src) {
        if (src == null) return null;
        int h = src.getHeight(), w = src.getWidth(), sq = Math.min(w, (int) (h * .40f));
        return Bitmap.createBitmap(src, Math.max(0, (w - sq) / 2), (int) (h * .02f), sq, Math.min(sq, h - (int) (h * .02f)));
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Look.apply(Points.skin(this));
        FrameLayout root = new FrameLayout(this);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        root.setBackgroundColor(0xFF1C1747);

        View art = new HomeShapes.WideBg(this, Wz.asset(this, "home/plate.webp", 1920)); art.setTag("wide_bg");
        art.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        root.addView(art, new FrameLayout.LayoutParams(-1, -1));

        // pages sit between the top bar and the bottom tabs
        pages = new SwipePages(this, step -> goTo(Math.max(0, Math.min(3, cur + step)))); pages.setTag("pages");
        FrameLayout.LayoutParams pagesLp = new FrameLayout.LayoutParams(-1, -1); pagesLp.topMargin = 0; pagesLp.bottomMargin = 0;
        root.addView(pages, pagesLp);

        // ---- page 0: home. Hero on the left (turns with the finger, standing on a pedestal), wordmark, Rewards under him, game cards on the right
        final float S = getResources().getDisplayMetrics().heightPixels / 720f;
        HomeShapes.RefLayout home = new HomeShapes.RefLayout(this);
        // the pedestal is its own layer on the picture (not painted into it); the hero stands on top of it
        ImageView pad = new ImageView(this); pad.setImageBitmap(Wz.asset(this, "home/pad.webp", 1024)); pad.setScaleType(ImageView.ScaleType.FIT_XY); pad.setTag("pedestal");
        pad.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        home.addRef(pad, 478f, 452f, 324f, 103.3f, HomeShapes.RefLayout.CENTER);
        boy = new BoyView(this); boy.setTag("boy");
        home.addRef(boy, 535f, 222f, 210f, 289f, HomeShapes.RefLayout.CENTER);
        boy.setOutfit(Outfits.current(this));
        // Left column (spec on the 1920x881 canvas): Wall War, Reward and Special Event share one centre line, no tiles behind the art, labels sit on the art
        home.mirrorInRtl();   // Arabic: the Wall War, Reward and Special Event column moves to the right edge (art itself is not flipped)
        String[] names = {"", getString(R.string.game_inkwar)};
        FrameLayout card = new FrameLayout(this);
        ImageView iv = new ImageView(this); iv.setImageBitmap(asset("rc_wallwar.webp")); iv.setScaleType(ImageView.ScaleType.FIT_XY); iv.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        card.addView(iv, new FrameLayout.LayoutParams(-1, -1));
        card.setTag("tile1"); card.setContentDescription(names[1]); card.setOnClickListener(v -> open(1));
        home.addRef(card, 40f * CK, 270f * CK, 122f * CK, 132f * CK, HomeShapes.RefLayout.LEFT);
        FrameLayout rw = new FrameLayout(this); rw.setTag("rewards"); rw.setContentDescription(getString(R.string.rewards));
        rwGift = new ImageView(this); rwGift.setImageBitmap(asset("rc_chest.webp")); rwGift.setScaleType(ImageView.ScaleType.FIT_CENTER); rwGift.setTag("rewards_gift"); rwGift.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        rw.addView(rwGift, new FrameLayout.LayoutParams(-1, -1));
        rw.setClickable(true); rw.setOnClickListener(v -> Sfx.open(this, new Intent(this, RewardsActivity.class), false));
        home.addRef(rw, 40f * CK, 430f * CK, 122f * CK, 112f * CK, HomeShapes.RefLayout.LEFT);
        // Special Event: orb only, no badge; no event exists yet so it only says so
        FrameLayout sp = new FrameLayout(this); sp.setTag("special"); sp.setContentDescription(getString(R.string.hub_special));
        ImageView spi = new ImageView(this); spi.setImageBitmap(asset("rc_special2.webp")); spi.setScaleType(ImageView.ScaleType.FIT_START); spi.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        sp.addView(spi, new FrameLayout.LayoutParams(-1, -1));
        sp.addView(new OrbFx(this), new FrameLayout.LayoutParams(-1, -1));
        TextView spt = new OutlineText(this); spt.setText(getString(R.string.hub_special)); spt.setTextColor(Color.WHITE); spt.setSingleLine(true); spt.setTag("special_label");
        spt.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, HomeShapes.TB * 11f * S); spt.setTypeface(android.graphics.Typeface.create("sans-serif-black", android.graphics.Typeface.NORMAL)); fitText(spt, HomeShapes.TB * 11f * S);
        sp.addView(labelRow(spt, 68f, 19f), new FrameLayout.LayoutParams(-1, -1));
        sp.setOnClickListener(v -> { if (!Overlay.isShowing(this)) Overlay.show(this, getString(R.string.hub_special), getString(R.string.soon_body), R.string.close, null, 0, null); });
        home.addRef(sp, 34f * CK, 570f * CK, 134f * CK, 126f * CK, HomeShapes.RefLayout.LEFT);
        page[PAGE_HOME] = home;

        // ---- page 1: Store (outfit preview, dances; nothing can be bought until the owner sets prices)
        page[PAGE_SHOP] = new StorePanel(this);

        // ---- page 2: Leaderboard (needs online; nothing is faked)
        LinearLayout board = new LinearLayout(this); board.setOrientation(LinearLayout.VERTICAL); board.setGravity(Gravity.CENTER); board.setTag("board_page");
        TextView bt = Wz.text(this, getString(R.string.board_title), 22, 0xFFFFE27A); bt.setGravity(Gravity.CENTER);
        TextView bm = Wz.text(this, getString(R.string.board_soon), 14, Color.WHITE); bm.setGravity(Gravity.CENTER); bm.setTag("board_soon");
        board.setBackground(Wz.panel(this, 0xE61C1747, 0xAAFFC93C, 22)); board.setPadding(dp(24), dp(16), dp(24), dp(16));
        FrameLayout.LayoutParams boardLp = null;
        board.setMinimumWidth((getResources().getDisplayMetrics().widthPixels + dp(408)) / 2);   // side distance halved (was a 408 dp wide card)
        board.addView(bt, new LinearLayout.LayoutParams(-2, -2)); board.addView(bm, new LinearLayout.LayoutParams(dp(360), -2));
        TextView wk = Wz.text(this, getString(R.string.wk_board_title), 16, 0xFF3A2200); wk.setTag("board_weekly"); wk.setGravity(Gravity.CENTER);
        wk.setBackground(Wz.button(this, 0xFFFFD34D, 0xFFF2A81D, 0xFFB86A0A, 16)); wk.setPadding(dp(14), dp(8), dp(14), dp(8));
        wk.setOnClickListener(v -> Session.requireAccount(this, R.string.wk_board_title, () -> startActivity(new Intent(this, BoardActivity.class))));
        LinearLayout.LayoutParams wkp = new LinearLayout.LayoutParams(-2, -2); wkp.topMargin = dp(12); board.addView(wk, wkp);
        FrameLayout boardWrap = new FrameLayout(this); boardWrap.setTag("board_wrap");
        boardWrap.addView(board, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
        page[PAGE_BOARD] = boardWrap;

        // ---- page 3: More
        LinearLayout more = new LinearLayout(this); more.setOrientation(LinearLayout.VERTICAL); more.setGravity(Gravity.CENTER); more.setTag("more_page");
        {   // the More page: one row of six clear shortcuts (profile, tasks, invite, friends, stats, settings)
            Object[][] mi = {{R.drawable.ic_smile, R.string.profile_title, 0xFF4DA3FF, 0xFF2A63C8, "more_profile", ProfileActivity.class}, {R.drawable.ic_check, R.string.tasks_title, 0xFF5BD68C, 0xFF1C8A4C, "more_tasks", TasksActivity.class},
                {R.drawable.ic_gift, R.string.invite_title, 0xFFFFB347, 0xFFE0701A, "more_invite", InviteActivity.class}, {R.drawable.ic_crown, R.string.friends_title, 0xFFE58AC8, 0xFFB03A8A, "more_friends", FriendsActivity.class},
                {R.drawable.ic_trophy, R.string.stats_title, 0xFFFFD34D, 0xFFE0A21D, "more_stats", StatsActivity.class}, {R.drawable.ic_gear, R.string.settings_title, 0xFF8A63F0, 0xFF6B3FD4, "more_settings", SettingsActivity.class}};
            LinearLayout row = new LinearLayout(this); row.setOrientation(LinearLayout.HORIZONTAL); row.setGravity(Gravity.CENTER); row.setLayoutDirection(View.LAYOUT_DIRECTION_LOCALE);
            for (Object[] m : mi) { final Class<?> cl = (Class<?>) m[5];
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(108), -2); lp.leftMargin = dp(4); lp.rightMargin = dp(4);
                LinearLayout ib = Wz.iconButton(this, (Integer) m[0], (Integer) m[1], (Integer) m[2], (Integer) m[3], (String) m[4], () -> startActivity(new Intent(this, cl)), 60); ib.setTooltipText(getString((Integer) m[1])); row.addView(ib, lp); }
            more.addView(row, new LinearLayout.LayoutParams(-2, -2));
        }
        TextView who = Wz.text(this, getString(R.string.guest_name), 16, 0xFFFFE27A); who.setGravity(Gravity.CENTER); who.setTag("more_who");
        TextView cloud = Wz.text(this, getString(R.string.cloud_status_off), 13, Color.WHITE); cloud.setGravity(Gravity.CENTER); cloud.setTag("more_cloud");
        who.setText(Session.hasAccount(this) ? getString(R.string.acct_signed_in) : getString(R.string.guest_name));
        cloud.setText(getString(CloudSync.status(this) == CloudSync.Status.NOT_CONNECTED ? R.string.cloud_status_off : Session.hasAccount(this) ? R.string.cloud_status_in : R.string.cloud_status_guest));
        { LinearLayout.LayoutParams wl = new LinearLayout.LayoutParams(dp(300), -2); wl.topMargin = dp(14); more.addView(who, wl); more.addView(cloud, new LinearLayout.LayoutParams(dp(300), -2)); }
        page[PAGE_MORE] = more;

        for (int i = 0; i < 4; i++) { pages.addView(page[i], new FrameLayout.LayoutParams(-1, -1)); page[i].setVisibility(i == 0 ? View.VISIBLE : View.INVISIBLE); }

        // ---- chrome in the 1280x720 reference space: pieces cut from the reference image (text and icons removed where they are live) plus live content
        HomeShapes.RefLayout chrome = new HomeShapes.RefLayout(this); chrome.setTag("chrome"); chrome.mirrorInRtl(); final boolean rtlH = chrome.mirrored();
        View cardBg = flipIf(refImg("rc_profile.webp"), rtlH); cardBg.setTag("levelbar"); ar(chrome, cardBg, 107.4f, 16.3f, 199.3f, 76, HomeShapes.RefLayout.LEFT, 1.15f);
        ImageView face = new ImageView(this); face.setTag("profile_face"); face.setScaleType(ImageView.ScaleType.CENTER_CROP);
        int oid = Outfits.current(this); Bitmap fb = faceOf(asset0("boy/" + (oid > 0 ? "o" + oid + "/" : "") + "front.webp")); if (fb != null) face.setImageBitmap(fb);
        { android.graphics.drawable.GradientDrawable fo = new android.graphics.drawable.GradientDrawable(); fo.setShape(android.graphics.drawable.GradientDrawable.OVAL); fo.setColor(0xFF2A78E0); face.setBackground(fo); } face.setClipToOutline(true);
        face.setOutlineProvider(new ViewOutlineProvider() { @Override public void getOutline(View v, Outline o) { o.setOval(0, 0, v.getWidth(), v.getHeight()); } });
        ar(chrome, face, 38.4f, 13.3f, 78, 78, HomeShapes.RefLayout.LEFT, 1.15f);
        ar(chrome, refImg("rc_ring.webp"), 25.4f, 2.3f, 104, 102, HomeShapes.RefLayout.LEFT, 1.15f);
        TextView nameTv = Wz.text(this, "Player".equals(Points.playerName(this)) ? getString(R.string.player_default) : Points.playerName(this), 13, Color.WHITE); nameTv.setTag("profile_name"); nameTv.setSingleLine(true);
        nameTv.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, HomeShapes.TB * 28 * 0.92f * S); nameTv.setGravity(Gravity.CENTER_VERTICAL); nameTv.setShadowLayer(0, 0, 0, 0);
        fitText(nameTv, HomeShapes.TB * 28 * 0.92f * S);
        nameTv.setLayoutDirection(rtlH ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR); nameTv.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START); nameTv.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        ar(chrome, nameTv, 142.4f, 30.3f, 155, 32, HomeShapes.RefLayout.LEFT, 1.15f);
        levelTv = Wz.text(this, "", 11, Color.WHITE); levelTv.setTag("level"); levelTv.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, HomeShapes.TB * 20 * 0.92f * S); levelTv.setGravity(Gravity.CENTER_VERTICAL); levelTv.setShadowLayer(0, 0, 0, 0);
        levelTv.setSingleLine(true); fitText(levelTv, HomeShapes.TB * 20 * 0.92f * S);
        levelTv.setLayoutDirection(rtlH ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR); levelTv.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START); levelTv.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        ar(chrome, levelTv, 142.4f, 58.3f, rtlH ? 62 : 54, 24, HomeShapes.RefLayout.LEFT, 1.15f);
        View profileTap = new View(this); profileTap.setTag("profile_tap"); profileTap.setContentDescription(getString(R.string.profile_title)); profileTap.setClickable(true);
        profileTap.setOnClickListener(v -> Sfx.open(this, new Intent(this, ProfileActivity.class), true));
        ar(chrome, profileTap, 25.4f, 2.3f, 280, 102, HomeShapes.RefLayout.LEFT, 1.15f);
        xpTv = Wz.text(this, "", 10, 0xFFD6CCFF); xpTv.setTag("xp"); xpTv.setVisibility(View.GONE);
        chrome.addRef(xpTv, 0, 0, 1, 1);
        FrameLayout track = new FrameLayout(this); track.setBackground(rg(0xFF0C1446, 0xFF0C1446, 0xFF0C1446, 7 * S, 1)); xpTrack = track;
        xpFill = new View(this); xpFill.setBackground(rg(0xFFFFC93C, 0xFFE8861A, 0xFFFFC93C, 7 * S, 1));
        track.addView(xpFill, new FrameLayout.LayoutParams(0, -1, rtlH ? Gravity.RIGHT : Gravity.LEFT));
        ar(chrome, track, rtlH ? 207.4f : 198.4f, 64.8f, rtlH ? 82 : 90, 11, HomeShapes.RefLayout.LEFT, 1.15f);
        coinsTv = new TextView(this); diamondsTv = new TextView(this);
        for (TextView t : new TextView[]{coinsTv, diamondsTv}) { t.setTextColor(Color.WHITE); t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, HomeShapes.TB * 24 * 0.92f * S); t.setGravity(Gravity.CENTER); t.setTypeface(android.graphics.Typeface.create("sans-serif-rounded", android.graphics.Typeface.BOLD)); }
        for (TextView t : new TextView[]{coinsTv, diamondsTv}) { t.setSingleLine(true); fitText(t, HomeShapes.TB * 24 * 0.92f * S); }
        coinsTv.setTag("coins"); diamondsTv.setTag("diamonds"); coinsTv.setContentDescription(getString(R.string.a11y_coins)); diamondsTv.setContentDescription(getString(R.string.a11y_diamonds));
        ar(chrome, flipIf(refImg("rc_coinpill.webp"), rtlH), 370.6f, 18.1f, 152, 44, HomeShapes.RefLayout.LEFT, 1.104f);
        ar(chrome, refImg("refcoin.webp"), 355.6f, 16.1f, 46, 46, HomeShapes.RefLayout.LEFT, 1.104f);
        ar(chrome, coinsTv, 398.6f, 22.1f, 76, 36, HomeShapes.RefLayout.LEFT, 1.104f);
        ar(chrome, flipIf(refImg("rc_gempill.webp"), rtlH), 570.6f, 18.1f, 152, 44, HomeShapes.RefLayout.LEFT, 1.104f);
        ar(chrome, refImg("refgem.webp"), 553.6f, 14.1f, 52, 50, HomeShapes.RefLayout.LEFT, 1.104f);
        ar(chrome, diamondsTv, 598.6f, 22.1f, 76, 36, HomeShapes.RefLayout.LEFT, 1.104f);
        for (int k = 0; k < 2; k++) {
            View plus = new View(this); plus.setContentDescription(getString(R.string.rewards)); plus.setTag(k == 0 ? "coins_plus" : "diamonds_plus");
            plus.setOnClickListener(v -> startActivity(new Intent(this, RewardsActivity.class)));
            ar(chrome, plus, k == 0 ? 482.6f : 682.6f, 20.1f, 36, 38, HomeShapes.RefLayout.LEFT, 1.104f);
        }
        // Four top buttons, one family: same frame, 96x88 on the 1920x881 canvas, gap 18, same top edge as the profile band and the coin bars
        final String[] btag = {"daily_btn", "tasks_btn", "mail", "settings"}; final int[] bx = {1448, 1562, 1676, 1790};
        final int[] bdesc = {R.string.daily_title, R.string.tasks_title, R.string.mail_title, R.string.settings_title};
        final Runnable[] bgo = {() -> startActivity(new Intent(this, DailyActivity.class)), () -> startActivity(new Intent(this, TasksActivity.class)),
            () -> new WzDialog(this).title(getString(R.string.mail_title)).message(getString(R.string.mail_soon)).yes(getString(android.R.string.ok), null).show(), () -> startActivity(new Intent(this, SettingsActivity.class))};
        for (int q = 0; q < 4; q++) {
            ImageView fr = refImg("rc_chart.webp"); fr.setTag(btag[q]); fr.setContentDescription(getString(bdesc[q])); final Runnable go = bgo[q]; fr.setOnClickListener(v -> go.run());
            ar(chrome, fr, cr(bx[q] - 9f), 23.8f * CK, 111f * CK, 98.8f * CK, HomeShapes.RefLayout.RIGHT, 1f);   // frame art has a transparent margin: this box makes the VISIBLE frame exactly 96x88 at Y30
            ImageView ic;
            if (q < 2) { ic = refImg(q == 0 ? "rc_daily_ic.webp" : "rc_tasks_ic.webp"); ic.setTag(q == 0 ? "daily_ic" : "tasks_ic"); }
            else { ic = new ImageView(this); ic.setImageResource(q == 2 ? R.drawable.ic_mail : R.drawable.ic_gear); ic.setImageTintList(android.content.res.ColorStateList.valueOf(0xFFF2F6FF)); ic.setTag(q == 2 ? "mail_ic" : "settings_ic"); }
            ic.setScaleType(ImageView.ScaleType.FIT_CENTER); ic.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            ar(chrome, ic, cr(bx[q] + 25f), (30f + 21f) * CK, 46f * CK, 46f * CK, HomeShapes.RefLayout.RIGHT, 1f);
        }
        // Mail count: unread mails from real data. There is no mail store yet, so the count is 0 and the badge stays hidden.
        int unread = mailUnread(this);
        TextView mailBadge = Wz.text(this, unread > 99 ? "99+" : String.valueOf(unread), 11, Color.WHITE); mailBadge.setTag("mail_badge"); mailBadge.setGravity(Gravity.CENTER);
        mailBadge.setSingleLine(true); mailBadge.setIncludeFontPadding(false); mailBadge.setTypeface(android.graphics.Typeface.create("sans-serif-black", android.graphics.Typeface.NORMAL));
        mailBadge.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, HomeShapes.TB * 15f * S);
        mailBadge.setBackground(Wz.panel(this, 0xFFE0192D, 0xFFFFFFFF, 30)); mailBadge.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        mailBadge.setVisibility(unread > 0 ? View.VISIBLE : View.GONE);
        ar(chrome, mailBadge, cr(1676f + 96f - 10f - 14f), (30f + 4f - 14f) * CK, 28f * CK, 28f * CK, HomeShapes.RefLayout.RIGHT, 1f);
        // In-screen ad card (Native style, game blue, "Ad" badge), away from the buttons; empty until an ad has loaded
        View adCard = Ads.homeCard(this); adCard.setTag("ad_card");
        chrome.addRef(adCard, (271f - 172.5f) * CK, (797f - 36f - 34 - 7.2f) * CK, 345f * CK, 86.4f * CK, HomeShapes.RefLayout.LEFT, 1f, HomeShapes.RefLayout.NONE);
        ImageView playImg = (ImageView) flipIf(refImg("rc_play.webp"), rtlH); playImg.setTag("play_img"); playImg.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        final float PS = 0.92f, PW = 342f * PS, PH = 143f * PS, PX0 = cr(1669f) - PW / 2f, PY0 = (797f - 41) * CK - PH / 2f;
        ar(chrome, playImg, PX0, PY0, PW, PH, HomeShapes.RefLayout.RIGHT, 1.0f);
        TextView playTv = Wz.text(this, getString(R.string.hub_play), 30, Color.WHITE); playTv.setTag("play_btn"); playTv.setGravity(Gravity.CENTER); playTv.setSingleLine(true);
        playTv.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, HomeShapes.TB * 36f * 0.92f * S); playTv.setTypeface(android.graphics.Typeface.create("sans-serif-black", android.graphics.Typeface.NORMAL)); playTv.setShadowLayer(4 * S, 0, 3 * S, 0xCC7A3A00);
        fitText(playTv, HomeShapes.TB * 36f * 0.92f * S); playTv.setContentDescription(getString(R.string.hub_play)); playTv.setOnClickListener(v -> open(1));
        ar(chrome, playTv, PX0 + 125f * PS, PY0 + 20f * PS, 150f * PS, 103f * PS, HomeShapes.RefLayout.RIGHT, 1.0f);
        navBg = refImg("rc_nav.webp"); navBg.setTag("nav"); ar(chrome, navBg, 372, 612 - 26 * CK, 546, 102, 0, 1.25f);
        navPlain = refImg("nav_plain.webp"); navPlain.setTag("nav_plain");
        ar(chrome, navPlain, 372, 612 - 26 * CK, 546, 102, 0, 1.25f);
        navPlain.addOnLayoutChangeListener((nv, n1, n2, n3, n4, n5, n6, n7, n8) -> { if (n3 - n1 != n7 - n5) { float f = Math.min(1f, (n3 - n1) / (546f * (getResources().getDisplayMetrics().heightPixels / 720f) * 1.25f)); if (Math.abs(f - lastNf) > 0.01f) styleNav(); } });
        String[] gl = {"nav_glow_board.webp", "nav_glow_shop.webp", "nav_glow_more.webp"}; int[][] gp = {{147, 150}, {297, 122}, {419, 127}};
        for (int k = 0; k < 3; k++) { ImageView gv = refImg(gl[k]); gv.setTag("nav_glow" + (k + 1)); navGlow[k] = gv; ar(chrome, gv, 372 + gp[k][0], 612 - 26 * CK, gp[k][1], 102, 0, 1.25f); }
        navIcons = new ImageView(this); navIcons.setScaleType(ImageView.ScaleType.FIT_XY); navIcons.setTag("nav_icons");   // same icon pictures as the Home bar, gold on the chosen tab
        for (int k = 1; k < 4; k++) navIconBmp[k] = asset("nav_icons_s" + k + ".webp");
        ar(chrome, navIcons, 372, 612 - 26 * CK, 546, 102, 0, 1.25f);
        navRtl = rtlH;
        if (navRtl) { navR = new ImageView(this); navR.setScaleType(ImageView.ScaleType.FIT_XY); navR.setTag("nav_r"); for (int k = 0; k < 4; k++) navRBmp[k] = asset("nav_r_s" + k + ".webp"); ar(chrome, navR, 372, 612 - 26 * CK, 546, 102, 0, 1.25f); }   // right-to-left: one picture per chosen tab, order reversed, Home at the right
        float[][] tabs = {{380, 138}, {520, 148}, {668, 122}, {790, 118}};
        int[] ids = {R.string.nav_home, R.string.nav_board, R.string.nav_shop, R.string.nav_more};
        int[] idx = {PAGE_HOME, PAGE_BOARD, PAGE_SHOP, PAGE_MORE}; String[] tg = {"nav_home", "nav_board", "nav_shop", "nav_more"};
        for (int i = 0; i < 4; i++) { TextView t = navTab(ids[i], 0, idx[i], tg[i], S); ar(chrome, t, tabs[i][0], 627 - 26 * CK, tabs[i][1], 73, 0, 1.25f); }
        root.addView(chrome, new FrameLayout.LayoutParams(-1, -1));
        styleNav(); updateArrows();
        setContentView(root);
    }

    /** Adds a reference-space item scaled by k about its edge anchor (left edge, right edge, or bottom centre). */
    /** Shrinks the text to fit its box (it never grows past maxPx), so names and numbers are never cut on narrow or short screens. */
    private void fitText(final TextView t, final float maxPx) {
        t.setEllipsize(null);
        t.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
            private boolean busy;
            public void onLayoutChange(View v, int l, int tp, int r, int b, int ol, int ot, int or, int ob) {
                if (busy) return; int w = r - l - t.getPaddingLeft() - t.getPaddingRight(); CharSequence c = t.getText();
                if (w <= 0 || c == null || c.length() == 0) return;
                busy = true; int hh = b - tp - t.getPaddingTop() - t.getPaddingBottom(); float px = hh > 0 ? Math.min(maxPx, hh * 0.85f) : maxPx;   // also never taller than its own box
                android.graphics.Paint p = new android.graphics.Paint(t.getPaint());
                p.setTextSize(px); float need = p.measureText(c.toString());
                if (need > w) px = Math.max(Math.min(maxPx, px) * .3f, px * w / need * .98f);
                if (Math.abs(t.getTextSize() - px) > 0.5f) t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, px);
                busy = false;
            }
        });
    }

    private void ar(HomeShapes.RefLayout c, View v, float x, float y, float w, float h, int mode, float k) {
        c.addRef(v, x, y, w, h, mode, k, HomeShapes.RefLayout.CHROME);
    }
    private void updateArrows() { }

    private FrameLayout.LayoutParams cornerLp() { FrameLayout.LayoutParams l = new FrameLayout.LayoutParams(dp(190), dp(66), Gravity.BOTTOM | Gravity.START); l.bottomMargin = dp(30); l.leftMargin = dp(-6); return l; }

    private Bitmap asset0(String p) {
        try (InputStream in = getAssets().open(p)) { return BitmapFactory.decodeStream(in); } catch (Exception e) { return null; }
    }

    /** Wallet pill with a plus that opens Rewards (where Coins and Diamonds can be earned with test ads). */
    private View plusPill(TextView pill) {
        LinearLayout row = new LinearLayout(this); row.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(pill, new LinearLayout.LayoutParams(dp(96), dp(30)));
        ImageView plus = new ImageView(this); plus.setImageResource(R.drawable.ic_plus); plus.setPadding(dp(4), dp(4), dp(4), dp(5));
        plus.setBackground(Wz.button(this, 0xFF67E05F, 0xFF1F9A30, 0xFF126B1E, 8)); plus.setContentDescription(getString(R.string.rewards));
        plus.setOnClickListener(v -> startActivity(new Intent(this, RewardsActivity.class)));
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(dp(26), dp(26)); plp.leftMargin = dp(-14);
        row.addView(plus, plp);
        return row;
    }

    /** First install only: offer sign-in once when Home opens. Declining (or any later launch) leaves the player a guest and never asks again. */
    private void offerSignInOnce() {
        if (Session.welcomed(this) || Session.hasAccount(this)) return;
        Session.setWelcomed(this);
        new WzDialog(this).modal().title(getString(R.string.offer_title)).message(getString(R.string.offer_msg))
            .yes(getString(R.string.offer_sign_in), () -> Sfx.open(this, new Intent(this, ProfileActivity.class), true))
            .no(getString(R.string.offer_guest), null).show();
    }

    /** Home layout is specified on a 1920x881 canvas; one canvas pixel = CK reference units (height based). cr() converts an x for right-pinned items. */
    private static final float CK = 720f / 881f;
    private static float cr(float xc) { return 1280f - (1920f - xc) * CK; }
    /** Full-size column that puts a label at top% of the height with the given height%. */
    private LinearLayout labelRow(View label, float topPct, float hPct) {
        LinearLayout c = new LinearLayout(this); c.setOrientation(LinearLayout.VERTICAL); c.setWeightSum(100f);
        c.addView(new View(this), new LinearLayout.LayoutParams(-1, 0, topPct)); c.addView(label, new LinearLayout.LayoutParams(-1, 0, hPct));
        return c;
    }
    private ImageView rwGift;
    private final Runnable giftLoop = new Runnable() { @Override public void run() {
        if (rwGift == null || !rwGift.isAttachedToWindow()) return;
        rwGift.setPivotX(rwGift.getWidth() / 2f); rwGift.setPivotY(rwGift.getHeight() * 0.85f); wiggle(rwGift);
        rwGift.postDelayed(this, 3800); } };
    /** "come take me": the gift hops and shakes inside its tile, then rests */
    static void wiggle(View g) {
        g.animate().cancel();
        android.animation.ObjectAnimator rot = android.animation.ObjectAnimator.ofFloat(g, "rotation", 0, -10, 10, -7, 7, -3, 0); rot.setDuration(760);
        android.animation.ObjectAnimator sx = android.animation.ObjectAnimator.ofFloat(g, "scaleX", 1f, 1.14f, 1f), sy = android.animation.ObjectAnimator.ofFloat(g, "scaleY", 1f, 1.14f, 1f); sx.setDuration(520); sy.setDuration(520);
        android.animation.ObjectAnimator ty = android.animation.ObjectAnimator.ofFloat(g, "translationY", 0, -g.getHeight() * 0.06f, 0); ty.setDuration(520);
        android.animation.AnimatorSet as = new android.animation.AnimatorSet(); as.playTogether(rot, sx, sy, ty); as.start();
    }
    @Override protected void onResume() {
        super.onResume(); ResumeMatch.check(this);
        if (rwGift != null && !Motion.reduced(this) && !"robolectric".equals(android.os.Build.FINGERPRINT)) { rwGift.removeCallbacks(giftLoop); rwGift.postDelayed(giftLoop, 1500); }
        offerSignInOnce();
        CloudAuth.drainAsync(this);
        AccountSync.boxesAsync(this, () -> { if (!isFinishing() && !isDestroyed() && (GiftBox.pending(this) > 0 || GiftBox.showing(this)) && !Overlay.isShowing(this)) startActivity(new Intent(this, BoxActivity.class)); });
        CloudAuth.pullAsync(this, () -> { coinsTv.setText(Wz.count(Wallet.coins(this))); diamondsTv.setText(Wz.count(Wallet.diamonds(this))); });
        boy.setOutfit(Outfits.current(this));
        { int oid = Outfits.current(this); Bitmap fb = faceOf(asset0("boy/" + (oid > 0 ? "o" + oid + "/" : "") + "front.webp")); ImageView fv = findViewById(android.R.id.content).findViewWithTag("profile_face"); if (fb != null && fv != null) fv.setImageBitmap(fb); }
        coinsTv.setText(Wz.count(Wallet.coins(this)));
        diamondsTv.setText(Wz.count(Wallet.diamonds(this)));
        int lv = Level.level(this); float fr = Level.fraction(this);
        levelTv.setText(getString(R.string.hub_level, lv)); xpTv.setText("");
        xpTrack.post(() -> { android.widget.FrameLayout.LayoutParams lp = (android.widget.FrameLayout.LayoutParams) xpFill.getLayoutParams(); lp.width = Math.round(xpTrack.getWidth() * fr); xpFill.setLayoutParams(lp); });
        if ((GiftBox.pending(this) > 0 || GiftBox.showing(this)) && !Overlay.isShowing(this)) startActivity(new Intent(this, BoxActivity.class));
    }

    @Override protected void onPause() { super.onPause(); if (rwGift != null) { rwGift.removeCallbacks(giftLoop); rwGift.animate().cancel(); } if (boy != null) boy.stopAll(); if (page[PAGE_SHOP] instanceof StorePanel) ((StorePanel) page[PAGE_SHOP]).endPreview(); }

    private void open(int slot) {
        if (Overlay.isShowing(this)) return;
        if (slot == 1) startActivity(new Intent(this, GodotPlay.ENABLED ? DragonGameActivity.class : WallWarEntryActivity.class));
        else Overlay.show(this, getString(R.string.coming_soon), getString(R.string.soon_body), R.string.close, null, 0, null);
    }

    /** Glow and twinkling sparkles around the Special Event orb. Still frame in tests or with reduced motion. */
    static class OrbFx extends View {
        private final android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG); private final boolean live;
        OrbFx(android.content.Context c) { super(c); live = !Motion.reduced(c) && !"robolectric".equals(android.os.Build.FINGERPRINT); setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO); setTag("orb_fx"); }
        private void star(android.graphics.Canvas c, float x, float y, float r, int a) {
            p.setColor(Color.argb(a, 255, 245, 255)); android.graphics.Path q = new android.graphics.Path();
            q.moveTo(x, y - r); q.quadTo(x, y, x + r * .35f, y); q.quadTo(x, y, x, y + r); q.quadTo(x, y, x - r * .35f, y); q.quadTo(x, y, x, y - r);
            q.moveTo(x - r, y); q.quadTo(x, y, x, y - r * .35f); q.quadTo(x, y, x + r, y); q.quadTo(x, y, x, y + r * .35f); q.quadTo(x, y, x - r, y); c.drawPath(q, p);
        }
        @Override protected void onDraw(android.graphics.Canvas c) {
            float w = getWidth(); if (w <= 0) return;
            double t = live ? System.nanoTime() / 1e9 : 0.7; float cx = w * .5f, cy = getHeight() * .35f, R = w * .34f;
            float pulse = (float) (0.5 + 0.5 * Math.sin(t * 2 * Math.PI / 2.4));
            p.setShader(new android.graphics.RadialGradient(cx, cy, R * 1.5f, new int[]{Color.argb((int) (60 + 80 * pulse), 200, 120, 255), Color.argb((int) (25 * pulse), 150, 80, 255), 0}, new float[]{0.5f, 0.8f, 1f}, android.graphics.Shader.TileMode.CLAMP));
            c.drawCircle(cx, cy, R * 1.5f, p); p.setShader(null);
            p.setShader(new android.graphics.RadialGradient(cx, cy, R * .55f, new int[]{Color.argb((int) (50 + 90 * (1 - pulse)), 255, 255, 255), 0}, null, android.graphics.Shader.TileMode.CLAMP));
            c.drawCircle(cx, cy, R * .55f, p); p.setShader(null);
            for (int i = 0; i < 4; i++) {
                double ang = t * 0.8 + i * Math.PI / 2 + 0.5; float tw = (float) ((Math.sin(t * 3.1 + i * 1.9) + 1) / 2);
                star(c, cx + (float) Math.cos(ang) * R * 1.05f, cy + (float) Math.sin(ang) * R * 1.05f, w * (0.02f + 0.05f * tw), (int) (90 + 165 * tw));
            }
            if (live) postInvalidateOnAnimation();
        }
    }

    /** Label drawn straight onto artwork: bold text with a dark outline (no separate bar). */
    static class OutlineText extends TextView {
        OutlineText(android.content.Context c) { super(c); setShadowLayer(3f, 0, 0, 0xFF101C55); setGravity(Gravity.CENTER); setIncludeFontPadding(false); }
        @Override protected void onDraw(android.graphics.Canvas cv) { super.onDraw(cv); super.onDraw(cv); super.onDraw(cv); }
    }
}
