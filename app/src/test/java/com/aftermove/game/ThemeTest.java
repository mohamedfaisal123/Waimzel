package com.aftermove.game;

import static org.junit.Assert.*;

import android.content.Intent;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

/** Menu theme in light mode, and the one-ad-one-unlock flow. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-notnight-xxhdpi")
public class ThemeTest {
    static android.content.Context app() { return RuntimeEnvironment.getApplication(); }

    static void renders(String tag, boolean dark) throws Exception {
        Points.reset(app()); Lang.set(app(), "en");
        assertEquals(dark, Ui.dark(app()));
        HubActivity h = Robolectric.buildActivity(HubActivity.class).setup().get();
        UiTest.save(h.getWindow().getDecorView(), 1080, 2340, "theme_hub_" + tag + ".png");
        SettingsActivity s = Robolectric.buildActivity(SettingsActivity.class).setup().get();
        UiTest.save(s.getWindow().getDecorView(), 1080, 2340, "theme_settings_" + tag + ".png");
        SetupActivity su = Robolectric.buildActivity(SetupActivity.class, new Intent(app(), SetupActivity.class).putExtra("game", 1)).setup().get();
        UiTest.save(su.getWindow().getDecorView(), 1080, 2340, "theme_setup_" + tag + ".png");
        for (int ms : new int[]{150, 450, 800, 1200, 2000}) {
            SplashView v = new SplashView(su, "Waimzel"); v.setTime(ms);
            UiTest.save(v, 1080, 2340, "theme_splash_" + tag + "_" + ms + ".png");
        }
        // locked board: panel in the menu theme
        TemplateThumb locked = null;
        android.view.View strip = su.findViewById(android.R.id.content);
        Overlay.show(su, "Unlock", su.getString(R.string.unlock_body), R.string.watch_ad, null, R.string.not_now, null);
        UiTest.save(su.getWindow().getDecorView(), 1080, 2340, "theme_panel_" + tag + ".png");
    }

    @Test public void lightRenders() throws Exception { renders("light", false); }

    @Test public void oneFinishedAdUnlocksExactlyOneBoardAndNoAdUnlocksNothing() throws Exception {
        Points.reset(app()); Lang.set(app(), "en");
        RewardedAds.Provider old = RewardedAds.provider;
        try {
            final boolean[] reward = {false};
            final int[] shown = {0};
            RewardedAds.provider = (a, r) -> { shown[0]++; if (reward[0]) r.onRewarded(); else r.onUnavailable(); };
            SetupActivity su = Robolectric.buildActivity(SetupActivity.class, new Intent(app(), SetupActivity.class).putExtra("game", 1)).setup().get();
            assertFalse(Points.isUnlocked(app(), 3)); assertFalse(Points.isUnlocked(app(), 4));
            java.util.List<TemplateThumb> th = new java.util.ArrayList<>();
            collect(su.getWindow().getDecorView(), th);
            TemplateThumb t3 = null; for (TemplateThumb t : th) if (t.index == 3) t3 = t;
            assertNotNull(t3); assertTrue(t3.locked);
            // Not now: closes the panel, no ad, no unlock
            t3.performClick(); assertTrue(Overlay.isShowing(su));
            assertEquals(su.getString(R.string.not_now), ((android.widget.Button) su.findViewById(R.id.overlay_secondary)).getText().toString());
            su.findViewById(R.id.overlay_secondary).performClick();
            assertFalse(Overlay.isShowing(su)); assertEquals(0, shown[0]); assertFalse(Points.isUnlocked(app(), 3));
            // ad not available: nothing unlocks
            t3.performClick();
            assertTrue(Overlay.isShowing(su));
            su.findViewById(R.id.overlay_primary).performClick();
            org.robolectric.shadows.ShadowLooper.idleMainLooper();
            assertEquals(1, shown[0]); assertFalse(Points.isUnlocked(app(), 3));
            assertTrue("failure panel", Overlay.isShowing(su));
            su.findViewById(R.id.overlay_primary).performClick();
            // finished ad: this board only
            reward[0] = true;
            t3.performClick();
            su.findViewById(R.id.overlay_primary).performClick();
            org.robolectric.shadows.ShadowLooper.idleMainLooper();
            assertTrue(Points.isUnlocked(app(), 3)); assertFalse(Points.isUnlocked(app(), 4));
            assertEquals("points untouched", 0, Points.balance(app()));
            // the colour skin works the same way
            assertFalse(Points.isSkinOwned(app(), 2));
            java.util.List<SkinThumb> sk = new java.util.ArrayList<>(); collectSkins(su.getWindow().getDecorView(), sk);
            for (SkinThumb s : sk) if (s.index == 2) { s.performClick(); }
            su.findViewById(R.id.overlay_primary).performClick();
            org.robolectric.shadows.ShadowLooper.idleMainLooper();
            assertTrue(Points.isSkinOwned(app(), 2)); assertEquals(2, Points.skin(app()));
        } finally { RewardedAds.provider = old; Points.reset(app()); }
    }

    static void collect(android.view.View v, java.util.List<TemplateThumb> out) {
        if (v instanceof TemplateThumb) out.add((TemplateThumb) v);
        if (v instanceof android.view.ViewGroup) { android.view.ViewGroup g = (android.view.ViewGroup) v; for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), out); }
    }
    static void collectSkins(android.view.View v, java.util.List<SkinThumb> out) {
        if (v instanceof SkinThumb) out.add((SkinThumb) v);
        if (v instanceof android.view.ViewGroup) { android.view.ViewGroup g = (android.view.ViewGroup) v; for (int i = 0; i < g.getChildCount(); i++) collectSkins(g.getChildAt(i), out); }
    }
}
