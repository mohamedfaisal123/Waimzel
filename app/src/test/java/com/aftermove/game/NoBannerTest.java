package com.aftermove.game;

import static org.junit.Assert.*;
import android.app.Activity;
import android.content.Intent;
import android.view.View;
import android.view.ViewGroup;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

/** No banner ad view on any screen. Simulated (Robolectric), not a device run. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "w891dp-h411dp-notnight-xxhdpi")
public class NoBannerTest {
    private static boolean hasAd(View v) {
        if (v.getClass().getName().contains("AdView")) return true;
        if (v instanceof ViewGroup) { ViewGroup g = (ViewGroup) v; for (int i = 0; i < g.getChildCount(); i++) if (hasAd(g.getChildAt(i))) return true; }
        return false;
    }
    @Test public void noScreenShowsABanner() {
        android.content.Context app = RuntimeEnvironment.getApplication();
        Class<?>[] screens = {HubActivity.class, SettingsActivity.class, LobbyActivity.class, WallWarEntryActivity.class, SetupActivity.class,
            BombTagActivity.class, CaseZeroActivity.class, TraceActivity.class, RooftopActivity.class, Court404Activity.class, BlindDriverActivity.class};
        assertFalse(Ads.BANNERS_ENABLED);
        for (Class<?> c : screens) {
            Points.reset(app); Wallet.reset(app); Lang.set(app, "en");
            @SuppressWarnings("unchecked") Activity a = Robolectric.buildActivity((Class<? extends Activity>) c, new Intent(app, c)).setup().get();
            assertFalse(c.getSimpleName() + " has a banner", hasAd(a.getWindow().getDecorView()));
        }
    }

    /** Renders for review: home and the Wall War leave dialog with a nonzero cost. */
    @Test public void rendersHomeAndLeaveCost() throws Exception {
        android.content.Context app = RuntimeEnvironment.getApplication();
        Points.reset(app); Wallet.reset(app); Lang.set(app, "en"); Points.grant(app, 10);
        Activity h = Robolectric.buildActivity(HubActivity.class).setup().get();
        UiTest.save(h.getWindow().getDecorView(), 2340, 1080, "nobanner_home.png");
        Activity a = Robolectric.buildActivity(InkActivity.class, new Intent(app, InkActivity.class)
            .putExtra(InkActivity.EXTRA_SEATS, new int[]{0, 3, -1, -1}).putExtra(InkActivity.EXTRA_TEMPLATE, 0)).setup().get();
        a.getWindow().getDecorView().findViewWithTag("home").performClick();
        UiTest.save(a.getWindow().getDecorView(), 2340, 1080, "withdraw_cost_dialog.png");
    }
}
