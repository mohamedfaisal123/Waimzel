package com.aftermove.game;

import static org.junit.Assert.*;
import android.app.Activity;
import android.content.Intent;
import android.view.View;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

/** Help card and leave dialog in the six party games. Simulated (Robolectric), not a device run. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "w891dp-h411dp-notnight-xxhdpi")
public class GameChromeTest {
    private static final Class<?>[] GAMES = {BombTagActivity.class, CaseZeroActivity.class, TraceActivity.class, RooftopActivity.class, Court404Activity.class, BlindDriverActivity.class};

    private Activity open(Class<? extends Activity> c) {
        android.content.Context app = RuntimeEnvironment.getApplication();
        Points.reset(app); Wallet.reset(app); Lang.set(app, "en");
        return Robolectric.buildActivity(c, new Intent(app, c)).setup().get();
    }
    private static View tag(Activity a, String t) { return a.getWindow().getDecorView().findViewWithTag(t); }

    @SuppressWarnings("unchecked")
    @Test public void everyGameHasHelpAndAskedBack() throws Exception {
        for (Class<?> c : GAMES) {
            String n = c.getSimpleName();
            Activity a = open((Class<? extends Activity>) c);
            assertNotNull(n + " help", tag(a, "help"));
            assertNotNull(n + " back", tag(a, "back"));
            tag(a, "help").performClick();
            assertTrue(n + " help card", Overlay.isShowing(a));
            assertNotNull(n + " help rows", tag(a, "hl3"));
            if (n.equals("BombTagActivity")) UiTest.save(a.getWindow().getDecorView(), 2340, 1080, "chrome_bomb_help.png");
            if (n.equals("TraceActivity")) UiTest.save(a.getWindow().getDecorView(), 2340, 1080, "chrome_trace_help.png");
            ((android.widget.Button) a.findViewById(R.id.overlay_primary)).performClick();
            assertFalse(Overlay.isShowing(a));
            tag(a, "back").performClick();
            assertTrue(n + " leave dialog", Overlay.isShowing(a));
            assertFalse(n + " not left yet", a.isFinishing());
            ((android.widget.Button) a.findViewById(R.id.overlay_secondary)).performClick();
            assertFalse(n + " stay", a.isFinishing());
            tag(a, "back").performClick();
            ((android.widget.Button) a.findViewById(R.id.overlay_primary)).performClick();
            assertTrue(n + " leave", a.isFinishing());
        }
    }

    @SuppressWarnings("unchecked")
    @Test public void helpRendersInArabic() {
        android.content.Context app = RuntimeEnvironment.getApplication();
        for (Class<?> c : GAMES) {
            Points.reset(app); Wallet.reset(app); Lang.set(app, "ar");
            Activity a = Robolectric.buildActivity((Class<? extends Activity>) c, new Intent(app, c)).setup().get();
            tag(a, "help").performClick();
            assertTrue(Overlay.isShowing(a));
            assertNotNull(tag(a, "hl3"));
        }
        Lang.set(app, "en");
    }
}
