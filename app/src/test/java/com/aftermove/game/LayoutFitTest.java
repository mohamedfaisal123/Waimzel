package com.aftermove.game;

import static org.junit.Assert.assertTrue;

import android.graphics.Rect;
import android.view.View;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

/** Home and Shop at many screen sizes, aspect ratios and densities: nothing may overlap and everything stays on screen. Simulated (Robolectric), not a device. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class LayoutFitTest {
    // width dp, height dp, density qualifier, density factor
    static final Object[][] SIZES = {
        {640, 360, "xxhdpi", 3f}, {800, 360, "xxhdpi", 3f}, {780, 360, "xxhdpi", 3f}, {720, 360, "xxhdpi", 3f}, {840, 360, "xxhdpi", 3f},
        {480, 360, "xxhdpi", 3f}, {576, 360, "xxhdpi", 3f}, {640, 360, "mdpi", 1f}, {592, 360, "hdpi", 1.5f}, {568, 320, "xhdpi", 2f},
        {732, 412, "xxhdpi", 3f}, {960, 600, "xhdpi", 2f}, {1024, 768, "mdpi", 1f}, {533, 300, "xxxhdpi", 4f}, {456, 360, "xhdpi", 2f},
    };

    private static Rect r(View root, String tag) {
        if (tag.equals("navbar")) { Rect n = r(root, "nav"); return n != null ? n : r(root, "nav_plain"); }
        View v = root.findViewWithTag(tag); if (v == null || !v.isShown() || v.getWidth() == 0) return null;
        int[] p = new int[2]; v.getLocationInWindow(p); return new Rect(p[0], p[1], p[0] + v.getWidth(), p[1] + v.getHeight());
    }

    private static void apart(String where, String an, Rect a, String bn, Rect b) {
        if (a == null || b == null) return;
        assertTrue(where + ": " + an + " " + a + " overlaps " + bn + " " + b, !Rect.intersects(a, b));
    }

    private static Rect union(View root, String prefix, int n) {
        Rect u = null; for (int i = 0; i < n; i++) { Rect q = r(root, prefix + i); if (q == null) continue; if (u == null) u = new Rect(q); else u.union(q); } return u;
    }

    private void check(String where, View root, int W, int H, boolean shop) {
        Rect screen = new Rect(0, 0, W, H);
        String[] must = {"levelbar", "coins", "diamonds", "mail", "settings", "navbar"};
        for (String t : must) { Rect q = r(root, t); assertTrue(where + ": " + t + " missing", q != null); assertTrue(where + ": " + t + " off screen " + q + " in " + screen, screen.contains(q)); }
        Rect prof = r(root, "levelbar"), coins = r(root, "coins"), gems = r(root, "diamonds"), mail = r(root, "mail"), gear = r(root, "settings"), nav = r(root, "navbar");
        apart(where, "profile", prof, "coins", coins); apart(where, "coins", coins, "diamonds", gems); apart(where, "diamonds", gems, "mail", mail); apart(where, "mail", mail, "settings", gear);
        apart(where, "profile", prof, "mail", mail);
        Rect boyBox = r(root, shop ? "store_boy" : "boy"), boy = boyBox == null ? null : new Rect(boyBox.left + boyBox.width() / 4, boyBox.top, boyBox.right - boyBox.width() / 4, boyBox.top + boyBox.height() * 85 / 100), cards = shop ? null : union(root, "tile", 8);
        Rect panel = shop ? r(root, "store_scroll") : null, name = shop ? r(root, "store_name") : null, tabs = shop ? r(root, "tab_outfits") : null;
        Rect wm = r(root, "wordmark"), rw = r(root, "rewards");
        for (Rect top : new Rect[]{prof, coins, gems, mail, gear}) {
            apart(where, "top bar", top, "nav", nav);
            if (boy != null) apart(where, "top bar", top, "hero", boy);
            if (wm != null) apart(where, "top bar", top, "wordmark", wm);
        }
        if (boy != null) { assertTrue(where + ": hero off screen " + boyBox, screen.contains(boyBox)); apart(where, "hero", boy, "nav", nav); }
        if (cards != null) { assertTrue(where + ": cards off screen " + cards, screen.contains(cards)); apart(where, "cards", cards, "nav", nav); if (boy != null) apart(where, "cards", cards, "hero", boy); if (wm != null) apart(where, "cards", cards, "wordmark", wm); if (rw != null) apart(where, "cards", cards, "rewards", rw); for (Rect top : new Rect[]{prof, coins, gems, mail, gear}) apart(where, "top bar", top, "cards", cards); }
        if (rw != null) { assertTrue(where + ": rewards off screen", screen.contains(rw)); apart(where, "rewards", rw, "nav", nav); }
        if (shop) {
            assertTrue(where + ": store missing", panel != null && name != null && tabs != null && boy != null);
            assertTrue(where + ": store off screen " + panel, screen.contains(panel)); apart(where, "panel", panel, "nav", nav); apart(where, "panel", panel, "hero", boy); apart(where, "panel", panel, "name pill", name); apart(where, "tabs", tabs, "name pill", name);
            for (Rect top : new Rect[]{prof, coins, gems, mail, gear}) { apart(where, "top bar", top, "panel", panel); apart(where, "top bar", top, "tabs", tabs); apart(where, "top bar", top, "name pill", name); }
            // the two rows must be whole: the scroll area is at least two card heights
            assertTrue(where + ": shop rows cut", panel.height() >= 2 * 20);
        }
    }

    @Test public void noOverlapsAtAnySize() throws Exception {
        StringBuilder done = new StringBuilder();
        int chunkN = Integer.parseInt(System.getenv().getOrDefault("LAYOUT_CHUNKS", "1")), chunkK = Integer.parseInt(System.getenv().getOrDefault("LAYOUT_CHUNK", "0")), si = -1;   // the sizes can be split over several runs to stay inside the test memory limit
        for (Object[] s : SIZES) {
            si++; if (si % chunkN != chunkK) continue;
            int wdp = (Integer) s[0], hdp = (Integer) s[1]; String dens = (String) s[2]; float d = (Float) s[3];
            RuntimeEnvironment.setQualifiers("w" + wdp + "dp-h" + hdp + "dp-notnight-" + dens);
            int W = Math.round(wdp * d), H = Math.round(hdp * d);
            android.content.Context app = RuntimeEnvironment.getApplication();
            Points.reset(app); Wallet.reset(app); Lang.set(app, "en");
            HubActivity a = Robolectric.buildActivity(HubActivity.class).setup().get();
            View root = a.getWindow().getDecorView();
            String where = wdp + "x" + hdp + "dp@" + dens;
            for (int pass = 0; pass < 2; pass++) {
                if (pass == 1) { root.findViewWithTag("nav_shop").performClick(); ShadowLooper.idleMainLooper(700, java.util.concurrent.TimeUnit.MILLISECONDS); }
                for (int k = 0; k < 2; k++) { root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY)); root.layout(0, 0, W, H); ShadowLooper.idleMainLooper(100, java.util.concurrent.TimeUnit.MILLISECONDS); }
                check(where + (pass == 1 ? " shop" : " home"), root, W, H, pass == 1);
            }
            done.append(where).append(" ").append(W).append("x").append(H).append("px; ");
            a.finish();
        }
        System.out.println("LAYOUT_SIZES_OK " + done);
    }
}
