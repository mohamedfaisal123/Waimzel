package com.aftermove.game;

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

/** Review pictures. Simulation only (Robolectric, not a device). */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "w780dp-h360dp-notnight-xxhdpi")
public class MeetingShotsTest {
    private void idle() { for (int i = 0; i < 20; i++) { try { Thread.sleep(25); } catch (Exception e) { } ShadowLooper.idleMainLooper(100, TimeUnit.MILLISECONDS); } }
    @Test public void shots() throws Exception {
        android.content.Context app = RuntimeEnvironment.getApplication();
        Points.reset(app); Lang.set(app, "en"); Wallet.reset(app); Wallet.addCoins(app, "test-fund", 5000);
        HubActivity a = Robolectric.buildActivity(HubActivity.class).setup().get(); idle();
        View root = a.getWindow().getDecorView(); UiTest.save(root, 2340, 1080, "rv_home.png");
        root.findViewWithTag("nav_shop").performClick(); idle(); UiTest.save(root, 2340, 1080, "rv_shop.png");
        DailyActivity.testApi = new AccountSync.Api() {
            public String get(String p) { return "{\"day\":1,\"streak\":3,\"claimed\":false,\"nextCoins\":100,\"ladder\":[50,60,80,100,120,150,250],\"tasks\":[{\"id\":\"play1\",\"need\":1,\"have\":1,\"coins\":30,\"claimed\":true},{\"id\":\"play3\",\"need\":3,\"have\":1,\"coins\":60,\"claimed\":false},{\"id\":\"win1\",\"need\":1,\"have\":0,\"coins\":50,\"claimed\":false}],\"season\":{\"month\":1,\"points\":240,\"tiers\":[{\"pts\":1500,\"coins\":4000},{\"pts\":600,\"coins\":1500},{\"pts\":200,\"coins\":500}],\"endsInDays\":9,\"prevReward\":0}}"; }
            public String post(String p, String b) { return null; } };
        DailyActivity d = Robolectric.buildActivity(DailyActivity.class).setup().get(); idle();
        UiTest.save(d.getWindow().getDecorView(), 2340, 1080, "rv_daily.png");
        InkActivity g = Robolectric.buildActivity(InkActivity.class, new android.content.Intent(app, InkActivity.class).putExtra(InkActivity.EXTRA_SEATS, new int[]{0, 2, -1, -1}).putExtra(InkActivity.EXTRA_TEMPLATE, 1)).setup().get(); idle();
        UiTest.save(g.getWindow().getDecorView(), 2340, 1080, "rv_wallwar.png");
    }
}
