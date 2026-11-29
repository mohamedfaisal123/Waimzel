package com.aftermove.game;

import android.app.Application;
import android.content.Intent;
import android.view.View;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;
import static org.junit.Assert.*;

/** Home in Arabic mirrors: profile card and pills on the right, Play on the left, nav order reversed with Home rightmost. English unchanged. Simulation only (Robolectric, not on a device). */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
public class HomeMirrorTest {
    private float cx(HubActivity h, String tag) {
        View v = h.findViewById(android.R.id.content).findViewWithTag(tag); assertNotNull(tag, v);
        int[] loc = new int[2]; v.getLocationInWindow(loc); return loc[0] + v.getWidth() / 2f;
    }
    private HubActivity open(String lang) {
        Application a = RuntimeEnvironment.getApplication(); Wallet.reset(a); Lang.set(a, lang); Session.reset(a);
        HubActivity h = Robolectric.buildActivity(HubActivity.class, new Intent(a, HubActivity.class)).setup().get(); ShadowLooper.idleMainLooper();
        View root = h.findViewById(android.R.id.content); root.measure(View.MeasureSpec.makeMeasureSpec(2340, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY)); root.layout(0, 0, 2340, 1080);
        return h;
    }
    /** Worst case on purpose: this test config makes the screen 891dp high but the picture is laid out 1080 px high, so the pixel sizes are far too big unless the text fits its own box. */
    private void textFits(String lang) {
        HubActivity h = open(lang); View root = h.findViewById(android.R.id.content);
        for (String t : new String[]{"profile_name", "level", "coins", "diamonds"}) {
            android.widget.TextView v = root.findViewWithTag(t); assertNotNull(t, v);
            android.graphics.Paint p = new android.graphics.Paint(v.getPaint()); float w = p.measureText(v.getText().toString());
            assertTrue(lang + " " + t + " size " + v.getTextSize() + " box h " + v.getHeight(), v.getTextSize() <= v.getHeight() + 1);
            assertTrue(lang + " " + t + " width " + w + " box w " + v.getWidth(), w <= v.getWidth() + 2);
        }
    }
    @Test public void barSitsBesideLevelText() {
        for (String l : new String[]{"en", "ar"}) {
            HubActivity h = open(l); View root = h.findViewById(android.R.id.content);
            View lv = root.findViewWithTag("level"), face = root.findViewWithTag("profile_face"); assertNotNull(lv);
            int[] a = new int[2], b = new int[2]; lv.getLocationInWindow(a);
            View bar = ((android.view.ViewGroup) root.findViewWithTag("chrome")).getChildAt(0); // placeholder, real bar looked up below
            View track = null; android.view.ViewGroup c = (android.view.ViewGroup) root.findViewWithTag("chrome");
            for (int i = 0; i < c.getChildCount(); i++) if (c.getChildAt(i) instanceof android.widget.FrameLayout && c.getChildAt(i).getHeight() < 40 && c.getChildAt(i).getHeight() > 0 && c.getChildAt(i).getWidth() > 100) track = c.getChildAt(i);
            assertNotNull(l + " bar", track); track.getLocationInWindow(b);
            int lvMid = a[1] + lv.getHeight() / 2, trMid = b[1] + track.getHeight() / 2;
            assertTrue(l + " bar on the level line: " + lvMid + " vs " + trMid, Math.abs(lvMid - trMid) <= lv.getHeight() / 3);
            assertTrue(l + " bar not over the text", "en".equals(l) ? b[0] >= a[0] + lv.getWidth() - 4 : b[0] + track.getWidth() <= a[0] + 4);
        }
    }
    @Test public void profileAndPillTextFitsEnglish() { textFits("en"); }
    @Test public void profileAndPillTextFitsArabic() { textFits("ar"); }
    @Test public void englishUnchanged() {
        HubActivity h = open("en");
        assertTrue(cx(h, "levelbar") < 1170); assertTrue(cx(h, "play_img") > 1170);
        assertTrue(cx(h, "nav_home") < cx(h, "nav_board")); assertTrue(cx(h, "nav_board") < cx(h, "nav_shop")); assertTrue(cx(h, "nav_shop") < cx(h, "nav_more"));
        assertTrue(cx(h, "coins") < cx(h, "diamonds")); assertTrue(cx(h, "daily_btn") < cx(h, "settings"));
    }
    @Test public void arabicMirrors() {
        HubActivity h = open("ar");
        assertTrue(cx(h, "levelbar") > 1170); assertTrue(cx(h, "play_img") < 1170);
        assertTrue(cx(h, "nav_home") > cx(h, "nav_board")); assertTrue(cx(h, "nav_board") > cx(h, "nav_shop")); assertTrue(cx(h, "nav_shop") > cx(h, "nav_more"));
        assertTrue(cx(h, "coins") > cx(h, "diamonds")); assertTrue(cx(h, "daily_btn") > cx(h, "settings"));
    }
}
