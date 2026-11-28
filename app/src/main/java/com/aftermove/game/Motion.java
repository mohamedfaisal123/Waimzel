package com.aftermove.game;

import android.content.Context;
import android.provider.Settings;

/** Reduced motion: when the phone's animation scale is 0 (Remove animations / Reduce motion), decorative animation is skipped and the final state shows at once. */
final class Motion {
    private Motion() {}
    static boolean reduced(Context c) {
        try { return Settings.Global.getFloat(c.getContentResolver(), Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f; } catch (RuntimeException e) { return false; }
    }
}
