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
