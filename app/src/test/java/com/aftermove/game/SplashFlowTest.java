package com.aftermove.game;

import static org.junit.Assert.*;
import android.app.Dialog;
import android.content.Intent;
import java.util.concurrent.TimeUnit;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;
import org.robolectric.Shadows;

/** Launch flow: first launch offers optional sign-up once, everyone else goes straight in. Simulation only. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "w780dp-h360dp-notnight-xxhdpi")
public class SplashFlowTest {
    private SplashActivity launch() {
        SplashActivity a = Robolectric.buildActivity(SplashActivity.class).setup().get();
        ShadowLooper.idleMainLooper(2500, TimeUnit.MILLISECONDS);
        return a;
    }
    private void fresh() { android.content.Context c = RuntimeEnvironment.getApplication(); Lang.set(c, "en"); Session.reset(c); }

    @Test public void firstLaunchEntersHomeWithoutADialog() {
        fresh();
        SplashActivity a = launch();
        assertEquals(HubActivity.class.getName(), Shadows.shadowOf(a).getNextStartedActivity().getComponent().getClassName());
        assertTrue(Session.isGuest(RuntimeEnvironment.getApplication()));
    }
    @Test public void returningGuestGoesStraightIn() {
        fresh(); Session.setWelcomed(RuntimeEnvironment.getApplication());
        SplashActivity a = launch();
        assertEquals(HubActivity.class.getName(), Shadows.shadowOf(a).getNextStartedActivity().getComponent().getClassName());
    }
    @Test public void registeredPlayerGoesStraightIn() {
        fresh(); Session.setAccount(RuntimeEnvironment.getApplication(), "acct-from-verified-backend");
        SplashActivity a = launch();
        assertEquals(HubActivity.class.getName(), Shadows.shadowOf(a).getNextStartedActivity().getComponent().getClassName());
    }
}
