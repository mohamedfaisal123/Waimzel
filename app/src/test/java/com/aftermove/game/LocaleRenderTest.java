package com.aftermove.game;

import android.app.Activity;
import android.app.Application;
import android.content.Intent;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

/** Renders main screens in German and Chinese to look for long words. Simulation only (Robolectric, not on a device). */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
public class LocaleRenderTest {
    private <T extends Activity> T open(Class<T> k) { Application a = RuntimeEnvironment.getApplication(); return Robolectric.buildActivity(k, new Intent(a, k)).setup().get(); }
    @Test public void renderDeAndZh() throws Exception {
        Application a = RuntimeEnvironment.getApplication();
        for (String l : (System.getenv("LOC") == null ? "de,zh" : System.getenv("LOC")).split(",")) {
            Wallet.reset(a); Lang.set(a, l);
            Class<?>[] ks = {HubActivity.class, RewardsActivity.class, SettingsActivity.class, ProfileActivity.class, LobbyActivity.class, StatsActivity.class};
            for (Class<?> k : ks) { Activity act = open((Class<? extends Activity>) k); UiTest.save(act.getWindow().getDecorView(), 2340, 1080, "loc_" + l + "_" + k.getSimpleName() + ".png"); }
        }
    }
}
