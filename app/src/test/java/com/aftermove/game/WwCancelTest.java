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

/** Wall War: Cancel drops the preview, and the help shows the win rule. Simulation only (Robolectric, not on a device). */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "w780dp-h360dp-notnight-xxhdpi")
public class WwCancelTest {
    private static InkUi.Board find(View v) {
        if (v instanceof InkUi.Board) return (InkUi.Board) v;
        if (v instanceof android.view.ViewGroup) { android.view.ViewGroup g = (android.view.ViewGroup) v; for (int i = 0; i < g.getChildCount(); i++) { InkUi.Board b = find(g.getChildAt(i)); if (b != null) return b; } }
        return null;
    }
    @Test public void cancelClearsThePreviewAndHelpHasWinRule() {
        android.content.Context app = RuntimeEnvironment.getApplication(); Lang.set(app, "en"); Wallet.reset(app);
        InkActivity g = Robolectric.buildActivity(InkActivity.class, new android.content.Intent(app, InkActivity.class).putExtra(InkActivity.EXTRA_SEATS, new int[]{0, 2, -1, -1}).putExtra(InkActivity.EXTRA_TEMPLATE, 1)).setup().get();
        ShadowLooper.idleMainLooper(300, TimeUnit.MILLISECONDS);
        View root = g.getWindow().getDecorView();
        View cancel = root.findViewWithTag("cancel"); assertNotNull("cancel button exists", cancel); assertNotNull(root.findViewWithTag("confirm"));
        InkUi.Board b = find(root);
        cancel.performClick(); assertNotNull(b); assertEquals(-1, b.preview());          // nothing previewed: cancel is harmless
        root.findViewWithTag("help").performClick(); ShadowLooper.idleMainLooper();
        android.app.Dialog d = Dlg.latest(); View top = d != null ? d.getWindow().getDecorView() : root;
        assertNotNull("win rule shown in help", top.findViewWithTag("lg3"));
    }
}
