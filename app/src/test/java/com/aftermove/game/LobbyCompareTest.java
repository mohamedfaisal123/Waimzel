package com.aftermove.game;

import android.app.Application;
import android.content.Intent;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
public class LobbyCompareTest {
    @Test public void renderLobbyAndHome() throws Exception {
        Application a = RuntimeEnvironment.getApplication(); Wallet.reset(a);
        for (String l : new String[]{"en", "ar"}) {
            Lang.set(a, l);
            LobbyActivity lob = Robolectric.buildActivity(LobbyActivity.class, new Intent(a, LobbyActivity.class)).setup().get();
            UiTest.save(lob.getWindow().getDecorView(), 2340, 1080, "cmp_lobby_" + l + ".png");
            HubActivity hub = Robolectric.buildActivity(HubActivity.class, new Intent(a, HubActivity.class)).setup().get();
            UiTest.save(hub.getWindow().getDecorView(), 2340, 1080, "cmp_home_" + l + ".png");
        }
    }
}
