package com.aftermove.game;

import static org.junit.Assert.*;
import android.app.Activity;
import android.view.View;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class NetBarTest {
    @Test public void buttonsShowAndUnavailableOnesAreDim() {
        Activity a = Robolectric.buildActivity(Activity.class).setup().get();
        a.setContentView(new android.widget.FrameLayout(a));
        android.widget.LinearLayout bar = NetBar.attach(a);
        assertNotNull(bar.findViewWithTag("net_mic"));
        assertNotNull(bar.findViewWithTag("net_sound"));
        View dance = bar.findViewWithTag("net_dance");
        assertTrue(dance.getAlpha() < .5f);
        assertTrue(bar.findViewWithTag("net_mic").getAlpha() < .5f);   // no room voice live in this test
        dance.performClick();
        assertEquals("Not available here yet", org.robolectric.shadows.ShadowToast.getTextOfLatestToast());
    }
}
