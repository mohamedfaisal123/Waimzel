package com.aftermove.game;

import static org.junit.Assert.*;
import android.content.Context;
import android.provider.Settings;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

/** Simulation only (Robolectric, not on a device). */
@RunWith(RobolectricTestRunner.class)
public class MotionTest {
    @Test public void animationScaleZeroMeansReduced() {
        Context c = RuntimeEnvironment.getApplication();
        Settings.Global.putFloat(c.getContentResolver(), Settings.Global.ANIMATOR_DURATION_SCALE, 1f); assertFalse(Motion.reduced(c));
        Settings.Global.putFloat(c.getContentResolver(), Settings.Global.ANIMATOR_DURATION_SCALE, 0f); assertTrue(Motion.reduced(c));
        Settings.Global.putFloat(c.getContentResolver(), Settings.Global.ANIMATOR_DURATION_SCALE, 1f);
    }
}
