package com.aftermove.game;

import static org.junit.Assert.*;
import android.view.View;
import java.io.FileWriter;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

/** The coin and diamond counters on Rewards sit exactly where they sit on Home (px at 2340x1080). Simulation only. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "w780dp-h360dp-xxhdpi")
public class PillMatchTest {
    private static int[] box(View root, String tag) {
        View v = root.findViewWithTag(tag); assertNotNull(tag, v); int[] p = new int[2]; v.getLocationInWindow(p);
        return new int[]{p[0], p[1], v.getWidth(), v.getHeight()};
    }
    @Test public void countersMatchHomeArabic() throws Exception { match("ar"); }
    @Test public void countersMatchHome() throws Exception { match("en"); }
    private void match(String lang) throws Exception {
        android.content.Context app = RuntimeEnvironment.getApplication();
        Points.reset(app); Lang.set(app, lang); Wallet.reset(app);
        HubActivity h = Robolectric.buildActivity(HubActivity.class).setup().get(); View hr = h.getWindow().getDecorView(); UiTest.save(hr, 2340, 1080, "pill_home" + ("en".equals(lang) ? "" : "_" + lang) + ".png");
        RewardsActivity r = Robolectric.buildActivity(RewardsActivity.class).setup().get(); View rr = r.getWindow().getDecorView(); UiTest.save(rr, 2340, 1080, "pill_rewards" + ("en".equals(lang) ? "" : "_" + lang) + ".png");
        StringBuilder sb = new StringBuilder("element\tscreen\tx\ty\tw\th\n");
        for (String t : new String[]{"coins", "diamonds"}) {
            int[] a = box(hr, t), b = box(rr, t);
            sb.append(t).append("\tHome\t").append(a[0]).append('\t').append(a[1]).append('\t').append(a[2]).append('\t').append(a[3]).append('\n');
            sb.append(t).append("\tRewards\t").append(b[0]).append('\t').append(b[1]).append('\t').append(b[2]).append('\t').append(b[3]).append('\n');
        }
        try (FileWriter w = new FileWriter("/tmp/pill_" + lang + ".tsv")) { w.write(sb.toString()); }
        for (String t : new String[]{"coins", "diamonds"}) assertArrayEquals(t + " same place and size as Home", box(hr, t), box(rr, t));
    }
}
