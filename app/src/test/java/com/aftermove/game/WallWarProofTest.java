package com.aftermove.game;

import android.content.Intent;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

/** Renders the Wall War entry, room and game screens in landscape. Simulated render (Robolectric), not a device. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "w891dp-h411dp-notnight-xxhdpi")
public class WallWarProofTest {
    private android.content.Context app() {
        android.content.Context app = RuntimeEnvironment.getApplication();
        Points.reset(app); Wallet.reset(app); Lang.set(app, "en");
        return app;
    }
    @Test public void entry() throws Exception {
        app();
        WallWarEntryActivity a = Robolectric.buildActivity(WallWarEntryActivity.class).setup().get();
        UiTest.save(a.getWindow().getDecorView(), 2340, 1080, "ww_entry.png");
    }
    @Test public void lobby() throws Exception {
        LobbyActivity a = Robolectric.buildActivity(LobbyActivity.class, new Intent(app(), LobbyActivity.class)
            .putExtra(LobbyActivity.EXTRA_SEATS, new int[]{0, 2, 2, -1}).putExtra(LobbyActivity.EXTRA_TEMPLATE, 0)).setup().get();
        UiTest.save(a.getWindow().getDecorView(), 2340, 1080, "ww_lobby.png");
    }
    @Test public void game() throws Exception {
        InkActivity a = Robolectric.buildActivity(InkActivity.class, new Intent(app(), InkActivity.class)
            .putExtra(InkActivity.EXTRA_SEATS, new int[]{0, 2, 2, -1}).putExtra(InkActivity.EXTRA_TEMPLATE, 0)).setup().get();
        UiTest.save(a.getWindow().getDecorView(), 2340, 1080, "ww_game.png");
    }
}
