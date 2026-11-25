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
}
