package com.aftermove.game;

import static org.junit.Assert.*;

import android.view.View;
import java.util.concurrent.TimeUnit;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

/** Simulation only (Robolectric), not a device: tab change motion frames and the quiet page sounds. Real smoothness and loudness are not measured. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "w780dp-h360dp-notnight-xxhdpi")
public class TransitionTest {
    @Test public void tabChangeMovesAndSounds() throws Exception {
        android.content.Context app = RuntimeEnvironment.getApplication();
        Points.reset(app); Wallet.reset(app); Session.reset(app); Session.setWelcomed(app); Lang.set(app, "en"); Feedback.setSound(app, true);
        HubActivity a = Robolectric.buildActivity(HubActivity.class).setup().get();
        View root = a.getWindow().getDecorView();
        int before = Sfx.plays;
        root.findViewWithTag("nav_shop").performClick();
        assertEquals("a sound plays on a tab change", before + 1, Sfx.plays);
        UiTest.save(root, 2340, 1080, "trans_0.png");
        ShadowLooper.idleMainLooper(120, TimeUnit.MILLISECONDS); UiTest.save(root, 2340, 1080, "trans_1.png");
        ShadowLooper.idleMainLooper(120, TimeUnit.MILLISECONDS); UiTest.save(root, 2340, 1080, "trans_2.png");
        ShadowLooper.idleMainLooper(600, TimeUnit.MILLISECONDS); UiTest.save(root, 2340, 1080, "trans_3.png");
        View shop = root.findViewWithTag("store_panel") != null ? root.findViewWithTag("store_panel") : null;
        Feedback.setSound(app, false); before = Sfx.plays;
        root.findViewWithTag("nav_home").performClick(); ShadowLooper.idleMainLooper(700, TimeUnit.MILLISECONDS);
        assertEquals("no sound when the sound switch is off", before, Sfx.plays);
    }

    @Test public void soundsAreShortAndQuiet() {
        for (short[] s : new short[][]{Sfx.whoosh(260, 0.05f, 0.30f, false), Sfx.whoosh(480, 0.04f, 0.35f, true)}) {
            int peak = 0; for (short v : s) peak = Math.max(peak, Math.abs(v));
            assertTrue("not clipping", peak < 32767); assertTrue("not silent", peak > 800);
            double ms = s.length * 1000.0 / Sfx.RATE; assertTrue(ms >= 200 && ms <= 600);
            System.out.println("SFX ms=" + ms + " peak=" + peak + " playedAtVolume=" + Sfx.VOLUME);
        }
    }
}
