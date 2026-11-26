package com.aftermove.game;

import android.graphics.Rect;
import android.view.View;
import java.io.FileWriter;
import java.util.concurrent.TimeUnit;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

/** Prints each element's distance to the left and right screen edge (px at 2340x1080) so the margin change can be shown as numbers. Simulation only. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "w780dp-h360dp-xxhdpi")
public class MarginProofTest {
    static final String[][] ITEMS = {
        {"home", "profile_face"}, {"home", "levelbar"}, {"home", "mail"}, {"home", "settings"}, {"home", "rewards"}, {"home", "tile2"}, {"home", "tile3"}, {"home", "tile4"}, {"home", "tile5"}, {"home", "nav_plain"},
        {"shop", "tab_outfits"}, {"shop", "tab_featured"}, {"shop", "store_scroll"}, {"shop", "store_boy"},
        {"board", "board_page"}, {"more", "more_page"}, {"more", "more_settings"}};
    @Test public void measure() throws Exception {
        android.content.Context app = RuntimeEnvironment.getApplication();
        Points.reset(app); Lang.set(app, "en"); Wallet.reset(app);
        HubActivity a = Robolectric.buildActivity(HubActivity.class).setup().get();
        View root = a.getWindow().getDecorView();
        StringBuilder sb = new StringBuilder("insets L" + a.bars[0] + " T" + a.bars[1] + " R" + a.bars[2] + " B" + a.bars[3] + "\nscreen\telement\tleft_px\tright_px\n");
        String page = "home";
        for (String[] it : ITEMS) {
            if (!it[0].equals(page)) { page = it[0]; root.findViewWithTag("nav_" + page).performClick(); ShadowLooper.idleMainLooper(700, TimeUnit.MILLISECONDS); }
            UiTest.save(root, 2340, 1080, "margin_tmp.png");
            View v = root.findViewWithTag(it[1]);
            if (v == null || v.getWidth() == 0) { sb.append(it[0]).append('\t').append(it[1]).append("\t-\t-\n"); continue; }
            int[] p = new int[2]; v.getLocationInWindow(p);
            sb.append(it[0]).append('\t').append(it[1]).append('\t').append(p[0]).append('\t').append(2340 - (p[0] + v.getWidth())).append('\n');
        }
        try (FileWriter w = new FileWriter(System.getProperty("marginOut", "/tmp/margins.tsv"))) { w.write(sb.toString()); }
    }
}
