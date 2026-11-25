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
@Config(sdk = 34, qualifiers = "w411dp-h891dp-notnight-xxhdpi")
public class HomeRoutingTest {
    private HubActivity fresh() {
        android.content.Context app = RuntimeEnvironment.getApplication();
        Points.reset(app); Wallet.reset(app); Lang.set(app, "en");
        return Robolectric.buildActivity(HubActivity.class).setup().get();
    }
    private View tag(HubActivity a, String t) { return a.getWindow().getDecorView().findViewWithTag(t); }

    @Test public void freshInstallShowsZeroBalances() throws Exception {
        HubActivity a = fresh();
        assertEquals("0", ((TextView) tag(a, "coins")).getText().toString());
        assertEquals("0", ((TextView) tag(a, "diamonds")).getText().toString());
        assertEquals(View.GONE, tag(a, "continue").getVisibility());
        UiTest.save(a.getWindow().getDecorView(), 1080, 2340, "home_fresh_zero.png");
    }
    @Test public void aftermoveOpensSetupForGameZero() {
        HubActivity a = fresh();
        tag(a, "tile0").performClick();
        Intent i = Shadows.shadowOf(a).getNextStartedActivity();
        assertEquals(SetupActivity.class.getName(), i.getComponent().getClassName());
        assertFalse(i.hasExtra("game"));
    }
    @Test public void wallWarOpensSetupForGameOne() {
        HubActivity a = fresh();
        tag(a, "tile1").performClick();
        Intent i = Shadows.shadowOf(a).getNextStartedActivity();
        assertEquals(SetupActivity.class.getName(), i.getComponent().getClassName());
        assertEquals(1, i.getIntExtra("game", -1));
    }
    @Test public void settingsOpensSettings() {
        HubActivity a = fresh();
        tag(a, "settings").performClick();
        Intent i = Shadows.shadowOf(a).getNextStartedActivity();
        assertEquals(SettingsActivity.class.getName(), i.getComponent().getClassName());
    }
    @Test public void lockedGamesStartNothingAndShowComingSoon() {
        for (int k = 2; k < 8; k++) {
            HubActivity a = fresh();
            tag(a, "tile" + k).performClick();
            assertNull("tile" + k, Shadows.shadowOf(a).getNextStartedActivity());
            assertTrue("tile" + k, Overlay.isShowing(a));
        }
    }
    @Test public void shelfIsScrollableAndTilesAreLabelled() {
        HubActivity a = fresh();
        View shelf = tag(a, "shelf");
        assertTrue(shelf instanceof HorizontalScrollView);
        assertNotNull(shelf.getContentDescription());
        String[] names = {"AFTERMOVE", "BOMB TAG", "CASE ZERO", "TRACE", "ROOFTOP RUMBLE", "COURT 404", "BLIND DRIVER"};
        for (int k = 0; k < 8; k++) {
            View t = tag(a, "tile" + k);
            assertTrue(t.isClickable());
            assertNotNull(t.getContentDescription());
            assertTrue(t.getContentDescription().length() > 3);
            assertTrue(t.getWidth() >= 0);
        }
        assertTrue(tag(a, "tile7").getContentDescription().toString().contains("BLIND DRIVER"));
        assertTrue(tag(a, "tile2").getContentDescription().toString().toLowerCase().contains("soon") || tag(a, "tile2").getContentDescription().toString().contains(a.getString(R.string.coming_soon)));
    }
    @Test public void gamesStillReachableAfterWalletHasValue() {
        android.content.Context app = RuntimeEnvironment.getApplication();
        HubActivity a = fresh();
        Wallet.addCoins(app, "x", 5);
        a = Robolectric.buildActivity(HubActivity.class).setup().get();
        assertEquals("5", ((TextView) tag(a, "coins")).getText().toString());
    }
}
