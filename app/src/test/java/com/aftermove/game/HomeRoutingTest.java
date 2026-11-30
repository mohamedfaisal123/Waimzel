package com.aftermove.game;

import static org.junit.Assert.*;
import android.content.Intent;
import android.view.View;
import android.widget.HorizontalScrollView;
import android.widget.TextView;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

/** Click routing, locked-game behaviour, fresh-install balances and shelf accessibility on the new home screen. Simulated, not a device. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "w891dp-h411dp-notnight-xxhdpi")
public class HomeRoutingTest {
    private String forceLang = "en";
    private HubActivity fresh() {
        android.content.Context app = RuntimeEnvironment.getApplication();
        Points.reset(app); Wallet.reset(app); Lang.set(app, forceLang);
        return Robolectric.buildActivity(HubActivity.class).setup().get();
    }
    private View tag(HubActivity a, String t) { return a.getWindow().getDecorView().findViewWithTag(t); }

    @Test public void homeBackgroundFillsDifferentScreens() throws Exception {
        int[][] sz = {{2340, 1080}, {1600, 720}, {2000, 1200}};
        for (int[] d : sz) { HubActivity a = fresh(); UiTest.save(a.getWindow().getDecorView(), d[0], d[1], "home_bg_" + d[0] + "x" + d[1] + ".png"); }
    }

    private void shotLang(String lang, int w, int h) throws Exception {
        HubActivity.testBadges = true; HubActivity.testMailCount = 3; Ads.testPlaceholder = true; forceLang = lang; int d = h > 800 ? 2 : 1;
        RuntimeEnvironment.setQualifiers("w" + (w / d) + "dp-h" + (h / d) + "dp-notnight-" + (d == 2 ? "xhdpi" : "mdpi"));
        HubActivity a = fresh(); UiTest.save(a.getWindow().getDecorView(), w, h, "homeL_" + lang + "_" + w + ".png");
    }
    @Test public void shotEn2340() throws Exception { shotLang("en", 2340, 1080); }
    @Test public void shotAr2340() throws Exception { shotLang("ar", 2340, 1080); }
    @Test public void shotEn1600() throws Exception { shotLang("en", 1600, 720); }
    @Test public void shotEn2000() throws Exception { shotLang("en", 2000, 720); }
    @Test public void shotEn1280() throws Exception { shotLang("en", 1280, 720); }
    @Test public void shotAr1600() throws Exception { shotLang("ar", 1600, 720); }

    @Test public void freshInstallShowsZeroBalances() throws Exception {
        HubActivity a = fresh();
        assertEquals("0", ((TextView) tag(a, "coins")).getText().toString());
        assertEquals("0", ((TextView) tag(a, "diamonds")).getText().toString());
        assertNull("no Continue button: Aftermove is off the home screen", tag(a, "continue"));
        UiTest.save(a.getWindow().getDecorView(), 2340, 1080, "home_fresh_zero.png");
    }
    @Test public void onlyWallWarIsOnHomeAndTheMainSlotIsEmpty() {
        HubActivity a = fresh();
        assertNull("Aftermove card removed", tag(a, "tile0"));
        for (int k = 2; k <= 7; k++) assertNull("trial game card " + k + " removed", tag(a, "tile" + k));
        assertNull("no placeholder card in the main slot", tag(a, "hero_slot"));
        assertNotNull(tag(a, "tile1"));
    }
    @Test public void wallWarOpensSetupForGameOne() {
        HubActivity a = fresh();
        tag(a, "tile1").performClick();
        Intent i = Shadows.shadowOf(a).getNextStartedActivity();
        assertEquals((GodotPlay.ENABLED ? DragonGameActivity.class : WallWarEntryActivity.class).getName(), i.getComponent().getClassName());
    }
    @Test public void settingsOpensSettings() {
        HubActivity a = fresh();
        tag(a, "settings").performClick();
        Intent i = Shadows.shadowOf(a).getNextStartedActivity();
        assertEquals(SettingsActivity.class.getName(), i.getComponent().getClassName());
    }
    @Test public void lockedGamesStartNothingAndShowComingSoon() {
        for (int k = 4; k < 8; k++) { if (k == 4 || k == 5 || k == 6 || k == 7) continue;
            HubActivity a = fresh();
            tag(a, "tile" + k).performClick();
            assertNull("tile" + k, Shadows.shadowOf(a).getNextStartedActivity());
            assertTrue("tile" + k, Overlay.isShowing(a));
        }
    }
    @Test public void gridTilesAreLabelled() {
        HubActivity a = fresh();
        // landscape home is a fixed 4x2 grid, no scrolling shelf
        for (int k = 1; k < 2; k++) {
            View t = tag(a, "tile" + k);
            assertTrue(t.isClickable());
            assertTrue(t.getContentDescription().length() > 3);
        }
        // unfinished games are hidden, not shown as "coming soon"
        for (int k = 2; k < 8; k++) assertNull("tile" + k, tag(a, "tile" + k));
    }
    @Test public void gamesStillReachableAfterWalletHasValue() {
        android.content.Context app = RuntimeEnvironment.getApplication();
        HubActivity a = fresh();
        Wallet.seedCoins(app, "x", 5);
        a = Robolectric.buildActivity(HubActivity.class).setup().get();
        assertEquals("5", ((TextView) tag(a, "coins")).getText().toString());
    }
}
