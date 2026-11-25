package com.aftermove.game;

import android.content.Intent;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

/** Extra renders: Arabic menus and panel, lobbies, launcher icon. Light mode. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-notnight-xxhdpi")
public class ProofTest {
    static void shots(String tag) throws Exception {
        android.content.Context app = RuntimeEnvironment.getApplication();
        Points.reset(app); Lang.set(app, "ar");
        HubActivity h = Robolectric.buildActivity(HubActivity.class).setup().get();
        UiTest.save(h.getWindow().getDecorView(), 1080, 2340, "proof_ar_hub_" + tag + ".png");
        SetupActivity su = Robolectric.buildActivity(SetupActivity.class, new Intent(app, SetupActivity.class).putExtra("game", 1)).setup().get();
        UiTest.save(su.getWindow().getDecorView(), 1080, 2340, "proof_ar_setup_" + tag + ".png");
        Overlay.show(su, su.getString(R.string.unlock_title), su.getString(R.string.unlock_body), R.string.watch_ad, null, R.string.not_now, null);
        UiTest.save(su.getWindow().getDecorView(), 1080, 2340, "proof_ar_panel_" + tag + ".png");
        Lang.set(app, "en");
        BluetoothActivity b = Robolectric.buildActivity(BluetoothActivity.class).setup().get();
        UiTest.save(b.getWindow().getDecorView(), 1080, 2340, "proof_bt_" + tag + ".png");
        RoomActivity r = Robolectric.buildActivity(RoomActivity.class).setup().get();
        UiTest.save(r.getWindow().getDecorView(), 1080, 2340, "proof_room_" + tag + ".png");
        if (tag.equals("light")) {
            for (String n : new String[]{"bg", "fg"}) {
                android.graphics.drawable.Drawable d = app.getDrawable(n.equals("bg") ? R.drawable.ic_launcher_bg : R.drawable.ic_launcher_fg);
                android.graphics.Bitmap bm = android.graphics.Bitmap.createBitmap(432, 432, android.graphics.Bitmap.Config.ARGB_8888);
                d.setBounds(0, 0, 432, 432); d.draw(new android.graphics.Canvas(bm));
                try (java.io.FileOutputStream o = new java.io.FileOutputStream("build/renders/proof_icon_" + n + ".png")) { bm.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, o); }
            }
        }
    }
    @Test public void light() throws Exception { shots("light"); }
}
