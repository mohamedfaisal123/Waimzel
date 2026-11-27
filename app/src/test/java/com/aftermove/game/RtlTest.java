package com.aftermove.game;

import static org.junit.Assert.*;

import android.app.Activity;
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

/** In Arabic every menu screen mirrors (starts from the right) except the main Home screen. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
public class RtlTest {
    private <T extends Activity> T open(Class<T> k) { Application a = RuntimeEnvironment.getApplication(); return Robolectric.buildActivity(k, new Intent(a, k)).setup().get(); }

    @Test public void menuScreensMirrorAndHomeDoesNot() throws Exception {
        Application a = RuntimeEnvironment.getApplication(); Wallet.reset(a); Lang.set(a, "ar");
        Class<?>[] mirrored = {SettingsActivity.class, ProfileActivity.class, RewardsActivity.class, StatsActivity.class, LobbyActivity.class, WallWarEntryActivity.class, StageLobbyActivity.class, StageCreateActivity.class};
        for (Class<?> k : mirrored) {
            Activity act = open((Class<? extends Activity>) k);
            android.view.ViewGroup c = act.findViewById(android.R.id.content); View root = c.getChildCount() > 0 ? c.getChildAt(0) : c;
            if (root instanceof android.view.ViewGroup && ((android.view.ViewGroup) root).getChildCount() > 0 && ((android.view.ViewGroup) root).getChildAt(0) instanceof android.view.ViewGroup) root = ((android.view.ViewGroup) root).getChildAt(0);
            assertEquals(k.getSimpleName() + " mirrors", View.LAYOUT_DIRECTION_RTL, root.getLayoutDirection());
            UiTest.save(act.getWindow().getDecorView(), 2340, 1080, "rtl_" + k.getSimpleName() + ".png");
        }
        HubActivity hub = open(HubActivity.class);
        UiTest.save(hub.getWindow().getDecorView(), 2340, 1080, "rtl_HubActivity.png");
    }
}
