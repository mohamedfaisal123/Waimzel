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

    private Bitmap asset(String n) {
        try (InputStream in = getAssets().open("home/" + n)) { return BitmapFactory.decodeStream(in); } catch (Exception e) { return null; }
    }

    private TextView pill(int iconRes) {
        TextView t = new TextView(this);
        t.setTextColor(Color.WHITE); t.setTextSize(15); t.setGravity(Gravity.CENTER);
        t.setTypeface(android.graphics.Typeface.create("sans-serif-rounded", android.graphics.Typeface.BOLD));
        android.graphics.drawable.Drawable ic = getDrawable(iconRes); ic.setBounds(0, 0, dp(30), dp(30));
        t.setCompoundDrawables(ic, null, null, null); t.setCompoundDrawablePadding(dp(2));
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
    private static final int PAGE_HOME = 0, PAGE_SHOP = 1, PAGE_BOARD = 2, PAGE_MORE = 3;

    /** Bottom tab: slides the whole page sideways to its neighbour. */
    int pageForTest() { return cur; }
    void swipeForTest(float x0, float y0, float x1, float y1) { ((SwipePages) pages).swipeForTest(x0, y0, x1, y1); }
    private void goTo(int to) {
        if (to == cur || Overlay.isShowing(this)) return;
        final View out = page[cur], in = page[to];
        final int w = pages.getWidth() > 0 ? pages.getWidth() : dp(800);
        final int dir = to > cur ? 1 : -1;
        in.setVisibility(View.VISIBLE); in.setTranslationX(dir * w); in.setAlpha(1f);
        in.animate().translationX(0).setDuration(260).setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
        out.animate().translationX(-dir * w).setDuration(260).setInterpolator(new android.view.animation.DecelerateInterpolator())
            .withEndAction(() -> { if (page[cur] != out) out.setVisibility(View.INVISIBLE); }).start();
        cur = to;
        for (int i = 0; i < 4; i++) navTab[i].setSelected(i == cur);
        styleNav();
    }

    private void styleNav() {
        for (int i = 0; i < 4; i++) {
            boolean on = i == cur;
            navTab[i].setBackground(on ? new HomeShapes.Slant(0xFF6A4318, 0xFF33200F, 0xFFFFB02E, 0xFFFF9A1A, dp(12), 0, dp(6), 1.5f * getResources().getDisplayMetrics().density) : new android.graphics.drawable.ColorDrawable(0));
            navTab[i].setTextColor(on ? Color.WHITE : 0xFFD0D4F5);
            android.graphics.drawable.Drawable[] d = navTab[i].getCompoundDrawables();
            if (d[1] != null) d[1].setTint(on ? 0xFFFFD84A : 0xFFC4C9EE);
        }
    }

    private TextView navTab(int label, int iconRes, int idx, String tag) {
        TextView t = new TextView(this);
        t.setText(label); t.setTextSize(10.5f); t.setGravity(Gravity.CENTER); t.setSingleLine(true); t.setTag(tag);
        t.setTypeface(android.graphics.Typeface.create("sans-serif-rounded", android.graphics.Typeface.BOLD));
        android.graphics.drawable.Drawable ic = getDrawable(iconRes).mutate(); ic.setBounds(0, 0, dp(17), dp(17));
        t.setCompoundDrawables(null, ic, null, null); t.setCompoundDrawablePadding(dp(1));
        t.setPadding(dp(16), dp(3), dp(16), dp(3));
        t.setOnClickListener(v -> goTo(idx));
        navTab[idx] = t;
        return t;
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
        int w = src.getWidth(), h = Math.min(src.getHeight(), (int) (w * 1.0f));
        return Bitmap.createBitmap(src, 0, 0, w, h);
    }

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

        // pages sit between the top bar and the bottom tabs
        pages = new SwipePages(this, step -> goTo(Math.max(0, Math.min(3, cur + step)))); pages.setTag("pages");
        FrameLayout.LayoutParams pagesLp = new FrameLayout.LayoutParams(-1, -1); pagesLp.topMargin = dp(56); pagesLp.bottomMargin = dp(42);
        root.addView(pages, pagesLp);

        // ---- page 0: home. Hero on the left (turns with the finger, standing on a pedestal), wordmark, Rewards under him, game cards on the right
        LinearLayout body = new LinearLayout(this); body.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout left = new LinearLayout(this); left.setOrientation(LinearLayout.VERTICAL);
        ImageView wm = new ImageView(this); wm.setImageBitmap(Wz.asset(this, "home/wordmark.webp", 720)); wm.setScaleType(ImageView.ScaleType.FIT_START);
        wm.setAdjustViewBounds(true); wm.setTag("wordmark"); wm.setContentDescription("Waimzel");
        LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(-1, dp(72)); wlp.leftMargin = dp(8);
        left.addView(wm, wlp);
        FrameLayout stage = new FrameLayout(this);
        stage.addView(new HomeShapes.WallCorner(this), cornerLp());
        View ped = new HomeShapes.Pedestal(this);
        FrameLayout.LayoutParams plp = new FrameLayout.LayoutParams(dp(190), dp(64), Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL); plp.bottomMargin = dp(4);
        stage.addView(ped, plp);
        boy = new BoyView(this); boy.setTag("boy");
        FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(-1, -1); blp.bottomMargin = dp(22);
        stage.addView(boy, blp);
        left.addView(stage, new LinearLayout.LayoutParams(-1, 0, 1f));
        boy.setOutfit(Outfits.current(this));
        body.addView(left, new LinearLayout.LayoutParams(0, -1, 34f));

        String[] names = {getString(R.string.game_aftermove), getString(R.string.game_inkwar), "BOMB TAG", "CASE ZERO", "TRACE", "ROOFTOP RUMBLE", "COURT 404", "BLIND DRIVER"};
        int[] art8 = {7, 8, 1, 2, 3, 4, 5, 6};
        int[][] order = {{2, 3, 4, 5}, {6, 7, 0, 1}};
        LinearLayout grid = new LinearLayout(this); grid.setOrientation(LinearLayout.VERTICAL);
        for (int[] rowSlots : order) {
            LinearLayout row = new LinearLayout(this); row.setOrientation(LinearLayout.HORIZONTAL);

            for (int slot : rowSlots) {
                final int s = slot;
                FrameLayout card = new FrameLayout(this);
                ImageView iv = new ImageView(this);
                iv.setImageBitmap(cardBitmap(slot, names[slot])); iv.setScaleType(ImageView.ScaleType.FIT_CENTER);   // art, frame, lean and shadow are baked into cardt0..7 (cards lean toward the middle like the reference)
                iv.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                card.addView(iv, new FrameLayout.LayoutParams(-1, -1));
                card.setTag("tile" + slot); card.setContentDescription(names[slot]);
                card.setOnClickListener(v -> open(s));
                LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, -1, 1f); clp.setMargins(dp(2), dp(1), dp(2), dp(1));
                row.addView(card, clp);
            }
            grid.addView(row, new LinearLayout.LayoutParams(-1, 0, 1f));
        }
        grid.setTag("shelf"); grid.setContentDescription(getString(R.string.hub_name));
        LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(0, -1, 66f); glp.rightMargin = dp(8);
        body.addView(grid, glp);
        FrameLayout home = new FrameLayout(this); home.addView(body, new FrameLayout.LayoutParams(-1, -1));
        // Rewards is the only shortcut left on the home page; outfits and emotes live in Shop
        LinearLayout rw = chromeButton(R.drawable.ic_gift, 0xFFFF5A7A, getString(R.string.rewards), "rewards", () -> startActivity(new Intent(this, RewardsActivity.class)), true);
        FrameLayout.LayoutParams rwl = new FrameLayout.LayoutParams(dp(50), dp(52), Gravity.START | Gravity.CENTER_VERTICAL); rwl.leftMargin = dp(2);
        home.addView(rw, rwl);
        page[PAGE_HOME] = home;

        // ---- page 1: Store (outfit preview, dances; nothing can be bought until the owner sets prices)
        page[PAGE_SHOP] = new StorePanel(this);

        // ---- page 2: Leaderboard (needs online; nothing is faked)
        LinearLayout board = new LinearLayout(this); board.setOrientation(LinearLayout.VERTICAL); board.setGravity(Gravity.CENTER); board.setTag("board_page");
        TextView bt = Wz.text(this, getString(R.string.board_title), 22, 0xFFFFE27A); bt.setGravity(Gravity.CENTER);
        TextView bm = Wz.text(this, getString(R.string.board_soon), 14, Color.WHITE); bm.setGravity(Gravity.CENTER); bm.setTag("board_soon");
        board.setBackground(Wz.panel(this, 0xE61C1747, 0xAAFFC93C, 22)); board.setPadding(dp(24), dp(16), dp(24), dp(16));
        FrameLayout.LayoutParams boardLp = null;
        board.addView(bt, new LinearLayout.LayoutParams(-2, -2)); board.addView(bm, new LinearLayout.LayoutParams(dp(360), -2));
        FrameLayout boardWrap = new FrameLayout(this); boardWrap.setTag("board_wrap");
        boardWrap.addView(board, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
        page[PAGE_BOARD] = boardWrap;

        // ---- page 3: More
        LinearLayout more = new LinearLayout(this); more.setOrientation(LinearLayout.VERTICAL); more.setGravity(Gravity.CENTER); more.setTag("more_page");
        more.addView(Wz.iconButton(this, R.drawable.ic_gear, R.string.settings_title, 0xFF8A63F0, 0xFF6B3FD4, "more_settings", () -> startActivity(new Intent(this, SettingsActivity.class)), 64), new LinearLayout.LayoutParams(dp(120), -2));
        TextView who = Wz.text(this, getString(R.string.guest_name), 16, 0xFFFFE27A); who.setGravity(Gravity.CENTER); who.setTag("more_who");
        TextView cloud = Wz.text(this, getString(R.string.cloud_status_off), 13, Color.WHITE); cloud.setGravity(Gravity.CENTER); cloud.setTag("more_cloud");
        who.setText(Session.hasAccount(this) ? "" : getString(R.string.guest_name));
        if (CloudSync.status(this) == CloudSync.Status.NOT_CONNECTED) { LinearLayout.LayoutParams wl = new LinearLayout.LayoutParams(dp(300), -2); wl.topMargin = dp(14); more.addView(who, wl); more.addView(cloud, new LinearLayout.LayoutParams(dp(300), -2)); }
        page[PAGE_MORE] = more;

        for (int i = 0; i < 4; i++) { pages.addView(page[i], new FrameLayout.LayoutParams(-1, -1)); page[i].setVisibility(i == 0 ? View.VISIBLE : View.INVISIBLE); }

        // ---- top bar: profile card (face, name, level and XP), coins, diamonds, Continue, settings
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL); top.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout profile = new LinearLayout(this); profile.setOrientation(LinearLayout.HORIZONTAL); profile.setGravity(Gravity.CENTER_VERTICAL); profile.setTag("levelbar");
        profile.setBackground(new HomeShapes.Slant(0xFF27478F, 0xFF14275F, 0xFF4B90E0, 0, 0, dp(4), dp(10), 1.5f * getResources().getDisplayMetrics().density)); profile.setPadding(dp(4), dp(5), dp(16), dp(5));
        ImageView face = new ImageView(this); face.setTag("profile_face"); face.setScaleType(ImageView.ScaleType.CENTER_CROP);
        int oid = Outfits.current(this); Bitmap fb = faceOf(asset0("boy/" + (oid > 0 ? "o" + oid + "/" : "") + "front.webp")); if (fb != null) face.setImageBitmap(fb);
        face.setBackground(backing(0xFF2F6FD6, 0xFF2AA0FF, 20)); face.setPadding(dp(2), dp(2), dp(2), dp(2)); face.setClipToOutline(true);
        face.setOutlineProvider(new ViewOutlineProvider() { @Override public void getOutline(View v, Outline o) { o.setOval(0, 0, v.getWidth(), v.getHeight()); } });
        FrameLayout faceWrap = new FrameLayout(this); faceWrap.addView(face, new FrameLayout.LayoutParams(dp(42), dp(42), Gravity.BOTTOM));
        ImageView crown = new ImageView(this); crown.setImageResource(R.drawable.ic_crown); crown.setTag("crown");
        FrameLayout.LayoutParams crl = new FrameLayout.LayoutParams(dp(18), dp(14), Gravity.TOP | Gravity.END); crl.rightMargin = dp(-8); faceWrap.addView(crown, crl);
        profile.addView(faceWrap, new LinearLayout.LayoutParams(dp(46), dp(48)));
        LinearLayout pcol = new LinearLayout(this); pcol.setOrientation(LinearLayout.VERTICAL);
        TextView nameTv = Wz.text(this, Points.playerName(this), 13, Color.WHITE); nameTv.setTag("profile_name"); nameTv.setSingleLine(true);
        LinearLayout lrow = new LinearLayout(this); lrow.setOrientation(LinearLayout.HORIZONTAL);
        levelTv = Wz.text(this, "", 11, 0xFFFFE27A); levelTv.setTag("level");
        xpTv = Wz.text(this, "", 10, 0xFFD6CCFF); xpTv.setTag("xp"); xpTv.setVisibility(View.GONE);
        lrow.addView(levelTv, new LinearLayout.LayoutParams(0, -2, 1f)); lrow.addView(xpTv);
        FrameLayout track = new FrameLayout(this); track.setBackground(Wz.panel(this, 0xFF0E0B2B, 0, 6)); xpTrack = track;
        xpFill = new View(this); xpFill.setBackground(Wz.fill(this, 0xFFFFE27A, 0xFFFFA81C, 6));
        track.addView(xpFill, new FrameLayout.LayoutParams(0, -1));
        pcol.addView(nameTv, new LinearLayout.LayoutParams(-1, -2)); pcol.addView(lrow, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout.LayoutParams tlp2 = new LinearLayout.LayoutParams(-1, dp(7)); tlp2.topMargin = dp(2); pcol.addView(track, tlp2);
        LinearLayout.LayoutParams pcl = new LinearLayout.LayoutParams(dp(112), -2); pcl.leftMargin = dp(8);
        profile.addView(pcol, pcl);
        top.addView(profile);
        coinsTv = pill(R.drawable.ic_coin); diamondsTv = pill(R.drawable.ic_diamond);
        coinsTv.setTag("coins"); diamondsTv.setTag("diamonds");
        coinsTv.setContentDescription("Coins"); diamondsTv.setContentDescription("Diamonds");
        LinearLayout.LayoutParams clp0 = new LinearLayout.LayoutParams(-2, -2); clp0.leftMargin = dp(10);
        top.addView(plusPill(coinsTv), clp0);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(-2, -2); dlp.leftMargin = dp(8);
        top.addView(plusPill(diamondsTv), dlp);
        TextView cont = action(getString(R.string.continue_match), 0xFF0A7FA0, () -> startActivity(new Intent(this, GameActivity.class).putExtra(GameActivity.EXTRA_RESUME, true)), "continue");
        LinearLayout.LayoutParams ctp = new LinearLayout.LayoutParams(-2, -2); ctp.leftMargin = dp(10);
        top.addView(cont, ctp); continueBtn = cont;
        View spacer = new View(this); top.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1f));
        ImageView gear = new ImageView(this); gear.setImageResource(R.drawable.ic_gear); gear.setPadding(dp(8), dp(8), dp(8), dp(10));
        gear.setTag("settings"); gear.setContentDescription(getString(R.string.settings_title));
        gear.setBackground(navy(12)); gear.setImageTintList(android.content.res.ColorStateList.valueOf(Color.WHITE));
        gear.setOnClickListener(v -> startActivity(new Intent(this, SettingsActivity.class)));
        ImageView mail = new ImageView(this); mail.setImageResource(R.drawable.ic_mail); mail.setScaleType(ImageView.ScaleType.CENTER_INSIDE); mail.setPadding(dp(10), dp(10), dp(10), dp(10));
        mail.setTag("mail"); mail.setContentDescription(getString(R.string.mail_title));
        mail.setBackground(navy(12)); mail.setImageTintList(android.content.res.ColorStateList.valueOf(Color.WHITE));
        mail.setOnClickListener(v -> new android.app.AlertDialog.Builder(this).setTitle(R.string.mail_title).setMessage(R.string.mail_soon).setPositiveButton(android.R.string.ok, null).show());
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(dp(42), dp(42)); mlp.rightMargin = dp(8);
        top.addView(mail, mlp);
        top.addView(gear, new LinearLayout.LayoutParams(dp(42), dp(42)));
        FrameLayout.LayoutParams tlp = new FrameLayout.LayoutParams(-1, -2, Gravity.TOP);
        tlp.setMargins(dp(10), dp(8), dp(10), 0);
        root.addView(top, tlp);

        // ---- bottom tabs
        LinearLayout nav = new LinearLayout(this); nav.setOrientation(LinearLayout.HORIZONTAL); nav.setGravity(Gravity.CENTER); nav.setTag("nav");
        nav.setBackground(new HomeShapes.Slant(0xFF222C6C, 0xFF121A4C, 0xFF3A4590, 0, dp(14), dp(14), dp(7), 1.5f * getResources().getDisplayMetrics().density)); nav.setPadding(dp(12), dp(4), dp(14), dp(4));
        nav.addView(navTab(R.string.nav_home, R.drawable.ic_home, PAGE_HOME, "nav_home"));
        nav.addView(navTab(R.string.nav_shop, R.drawable.ic_cart, PAGE_SHOP, "nav_shop"));
        nav.addView(navTab(R.string.nav_board, R.drawable.ic_trophy, PAGE_BOARD, "nav_board"));
        nav.addView(navTab(R.string.nav_more, R.drawable.ic_grid, PAGE_MORE, "nav_more"));
        FrameLayout.LayoutParams nlp = new FrameLayout.LayoutParams(-2, dp(46), Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL); nlp.bottomMargin = dp(3);
        root.addView(nav, nlp);
        styleNav();
        setContentView(root);
    }

    private FrameLayout.LayoutParams cornerLp() { FrameLayout.LayoutParams l = new FrameLayout.LayoutParams(dp(190), dp(66), Gravity.BOTTOM | Gravity.START); l.bottomMargin = dp(30); l.leftMargin = dp(-6); return l; }

    private Bitmap asset0(String p) {
        try (InputStream in = getAssets().open(p)) { return BitmapFactory.decodeStream(in); } catch (Exception e) { return null; }
    }

    /** Wallet pill with a plus that opens Rewards (where Coins and Diamonds can be earned with test ads). */
    private View plusPill(TextView pill) {
        LinearLayout row = new LinearLayout(this); row.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(pill, new LinearLayout.LayoutParams(dp(92), dp(28)));
        ImageView plus = new ImageView(this); plus.setImageResource(R.drawable.ic_plus); plus.setPadding(dp(4), dp(4), dp(4), dp(5));
        plus.setBackground(Wz.button(this, 0xFF67E05F, 0xFF1F9A30, 0xFF126B1E, 8)); plus.setContentDescription(getString(R.string.rewards));
        plus.setOnClickListener(v -> startActivity(new Intent(this, RewardsActivity.class)));
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(dp(26), dp(26)); plp.leftMargin = dp(-14);
        row.addView(plus, plp);
        return row;
    }

    @Override protected void onResume() {
        super.onResume();
        boy.setOutfit(Outfits.current(this));
        { int oid = Outfits.current(this); Bitmap fb = faceOf(asset0("boy/" + (oid > 0 ? "o" + oid + "/" : "") + "front.webp")); ImageView fv = findViewById(android.R.id.content).findViewWithTag("profile_face"); if (fb != null && fv != null) fv.setImageBitmap(fb); }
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
