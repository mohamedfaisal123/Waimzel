package com.aftermove.game;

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
import org.robolectric.shadows.ShadowLooper;
import static org.junit.Assert.*;

/** Wall War, Reward and Special Event buttons sit on the left in English and on the right in Arabic (simulation only). */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "w780dp-h360dp-xxhdpi")
public class ColumnMirrorTest {
    private void check(String lang, boolean right) {
        Application a = RuntimeEnvironment.getApplication(); Wallet.reset(a); Lang.set(a, lang); Session.reset(a);
        HubActivity h = Robolectric.buildActivity(HubActivity.class, new Intent(a, HubActivity.class)).setup().get(); ShadowLooper.idleMainLooper();
        View root = h.findViewById(android.R.id.content);
        root.measure(View.MeasureSpec.makeMeasureSpec(2340, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY)); root.layout(0, 0, 2340, 1080);
        for (String t : new String[]{"tile1", "rewards", "special"}) {
            View v = root.findViewWithTag(t); assertNotNull(t, v);
            int[] loc = new int[2]; v.getLocationInWindow(loc); float cx = loc[0] + v.getWidth() / 2f;
            assertTrue(lang + " " + t + " cx " + cx, right ? cx > 1170 : cx < 1170);
        }
    }
    @Test public void english() { check("en", false); }
    @Test public void arabic() { check("ar", true); }
}
