package com.aftermove.game;

import android.app.Application;
import android.content.Intent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;
import static org.junit.Assert.*;

/** The loading state covers the screen, takes every touch and goes away again; the profile shows a changed balance when the player comes back (simulation only). */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "w780dp-h360dp-xxhdpi")
public class BusyTest {
    @Test public void overlayCoversAndBlocks() {
        Application a = RuntimeEnvironment.getApplication(); Wallet.reset(a); Lang.set(a, "en"); Session.reset(a);
        ProfileActivity p = Robolectric.buildActivity(ProfileActivity.class, new Intent(a, ProfileActivity.class)).setup().get(); ShadowLooper.idleMainLooper();
        View root = p.findViewById(android.R.id.content);
        View btn = root.findViewWithTag("profile_signin");
        final boolean[] hit = {false}; btn.setOnClickListener(v -> hit[0] = true);
        Busy.show(p, R.string.busy_signin);
        root.measure(View.MeasureSpec.makeMeasureSpec(2340, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY)); root.layout(0, 0, 2340, 1080);
        View scrim = root.findViewWithTag(Busy.TAG); assertNotNull(scrim);
        assertEquals(2340, scrim.getWidth()); assertEquals(1080, scrim.getHeight());
        assertTrue(scrim.isClickable());
        assertNotNull(scrim.findViewWithTag("busy_spinner"));
        assertEquals("Signing in…", ((TextView) scrim.findViewWithTag("busy_label")).getText().toString());
        Busy.show(p, R.string.busy_load);   // showing twice keeps one overlay and changes the words
        assertEquals(1, countTag((ViewGroup) root, Busy.TAG));
        Busy.hide(p); assertNull(root.findViewWithTag(Busy.TAG));
    }
    private int countTag(ViewGroup g, String tag) { int n = 0; for (int i = 0; i < g.getChildCount(); i++) { View c = g.getChildAt(i); if (tag.equals(c.getTag())) n++; if (c instanceof ViewGroup) n += countTag((ViewGroup) c, tag); } return n; }

    @Test public void profileShowsNewBalanceOnReturn() {
        Application a = RuntimeEnvironment.getApplication(); Wallet.reset(a); Lang.set(a, "en"); Session.reset(a); Session.setAccount(a, "acct1");
        org.robolectric.android.controller.ActivityController<StatsActivity> c = Robolectric.buildActivity(StatsActivity.class, new Intent(a, StatsActivity.class)).setup();
        StatsActivity s = c.get(); ShadowLooper.idleMainLooper();
        TextView coins = s.findViewById(android.R.id.content).findViewWithTag("coins"); String before = String.valueOf(coins.getText());
        Wallet.setFromServer(a, 1000000, 200000);
        c.pause().resume(); ShadowLooper.idleMainLooper();
        TextView after = s.findViewById(android.R.id.content).findViewWithTag("coins");
        assertNotEquals(before, String.valueOf(after.getText()));
    }

    @Test public void shot() throws Exception {
        Application a = RuntimeEnvironment.getApplication(); Wallet.reset(a); Lang.set(a, "en"); Session.reset(a);
        ProfileActivity p = Robolectric.buildActivity(ProfileActivity.class, new Intent(a, ProfileActivity.class)).setup().get(); ShadowLooper.idleMainLooper();
        Busy.show(p, R.string.busy_signin); ShadowLooper.idleMainLooper();
        UiTest.save(p.getWindow().getDecorView(), 2340, 1080, "busy_signin_en.png");
    }
}
