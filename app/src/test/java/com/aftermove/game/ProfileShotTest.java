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
import org.robolectric.shadows.ShadowLooper;

/** Simulation only (Robolectric, not on a device): pictures of the Profile page and the Lobby in Arabic and English. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "w360dp-h780dp-xxhdpi")
public class ProfileShotTest {
    @Test public void renderProfileAndLobby() throws Exception {
        Application a = RuntimeEnvironment.getApplication(); Wallet.reset(a);
        for (String l : new String[]{"ar", "en"}) {
            Lang.set(a, l);
            Session.reset(a);
            ProfileActivity p = Robolectric.buildActivity(ProfileActivity.class).setup().get();
            ShadowLooper.idleMainLooper();
            UiTest.save(p.getWindow().getDecorView(), 2340, 1080, "profile_guest_" + l + ".png");
            Wallet.reset(a);
            ProfileActivity q = Robolectric.buildActivity(ProfileActivity.class, new Intent().putExtra("account", true)).setup().get();
            ShadowLooper.idleMainLooper();
            UiTest.save(q.getWindow().getDecorView(), 2340, 1080, "profile_account_" + l + ".png");
            RewardsActivity rw = Robolectric.buildActivity(RewardsActivity.class, new Intent(a, RewardsActivity.class)).setup().get();
            ShadowLooper.idleMainLooper();
            UiTest.save(rw.getWindow().getDecorView(), 2340, 1080, "rewards_" + l + ".png");
            StatsActivity st = Robolectric.buildActivity(StatsActivity.class, new Intent(a, StatsActivity.class)).setup().get();
            ShadowLooper.idleMainLooper();
            UiTest.save(st.getWindow().getDecorView(), 2340, 1080, "player_profile_" + l + ".png");
            LobbyActivity lob = Robolectric.buildActivity(LobbyActivity.class, new Intent(a, LobbyActivity.class)).setup().get();
            ShadowLooper.idleMainLooper();
            UiTest.save(lob.getWindow().getDecorView(), 2340, 1080, "lobby_chip_" + l + ".png");
        }
    }
}
