package com.aftermove.game;

import android.app.Activity;
import android.app.Application;
import android.content.Intent;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

/** Arabic render of the screens named in env CLS (comma list), files rtl_ar_Name.png. Simulation only (Robolectric, not on a device). */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "w780dp-h360dp-xxhdpi")
public class RtlSweepTest {
    @Test public void render() throws Exception {
        Application a = RuntimeEnvironment.getApplication();
        String cls = System.getenv("CLS") == null ? "HubActivity" : System.getenv("CLS");
        String lang = System.getenv("LOC") == null ? "ar" : System.getenv("LOC");
        for (String n : cls.split(",")) {
            Wallet.reset(a); Lang.set(a, lang); Session.reset(a); if (System.getenv("COINS") != null) Wallet.setFromServer(a, Integer.parseInt(System.getenv("COINS")), Integer.parseInt(System.getenv("COINS")) / 3);
            try {
                boolean acc = n.endsWith(":account"); n = n.replace(":account", "");
                Class<?> k = Class.forName("com.aftermove.game." + n);
                Intent it = new Intent(a, k); if (acc) it.putExtra("account", true);
                Activity act = Robolectric.buildActivity((Class<? extends Activity>) k, it).setup().get(); if (acc) n = n + "Acct";
                org.robolectric.shadows.ShadowLooper.idleMainLooper(); Thread.sleep(300); org.robolectric.shadows.ShadowLooper.idleMainLooper();
                UiTest.save(act.getWindow().getDecorView(), 2340, 1080, "rtl_" + lang + "_" + n + ".png");
            } catch (Throwable t) { System.out.println("RTLSKIP " + n + " " + t); }
        }
    }
}
