package com.aftermove.game;

import android.app.Application;
import android.content.Intent;
import android.view.View;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;
import static org.junit.Assert.*;

/** Coin and gem text on Home fits its box when the balance changes after the first layout, at several sizes and languages (simulation only). */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
public class CounterFitTest {
    private void run(String q, String lang) { run(q, lang, HubActivity.class); }
    private <T extends android.app.Activity> void run(String q, String lang, Class<T> cls) {
        RuntimeEnvironment.setQualifiers("+" + q);
        Application a = RuntimeEnvironment.getApplication(); Wallet.reset(a); Lang.set(a, lang); Session.reset(a);
        ActivityController<T> ctl = Robolectric.buildActivity(cls, new Intent(a, cls)).setup(); ShadowLooper.idleMainLooper();
        T h = ctl.get(); View root = h.findViewById(android.R.id.content);
        for (long v : new long[]{1234, 99999, 123456, 7654321, 2147000000L, 5}) {
            Wallet.setFromServer(a, (int) v, (int) (v / 3)); ctl.pause().resume(); ShadowLooper.idleMainLooper();
            root.measure(View.MeasureSpec.makeMeasureSpec(2340, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY));
            root.layout(0, 0, 2340, 1080); ShadowLooper.idleMainLooper();
            for (String t : new String[]{"coins", "diamonds"}) {
                android.widget.TextView tv = root.findViewWithTag(t);
                android.graphics.Paint p = new android.graphics.Paint(tv.getPaint()); float w = p.measureText(tv.getText().toString());
                String m = q + " " + lang + " " + t + " '" + tv.getText() + "' size " + tv.getTextSize() + " box " + tv.getWidth() + "x" + tv.getHeight() + " text w " + w;
                assertTrue(m, w <= tv.getWidth() + 2);
                assertTrue(m, tv.getTextSize() <= tv.getHeight() + 1);
                assertTrue(m + " too small", tv.getTextSize() >= tv.getHeight() * 0.3f);
            }
        }
    }
    @Test public void rewardsWide() { run("w780dp-h360dp-xxhdpi", "en", RewardsActivity.class); }
    @Test public void rewardsSmallAr() { run("w360dp-h640dp-mdpi", "ar", RewardsActivity.class); }
    @Test public void rewardsTinyDe() { run("w320dp-h568dp-ldpi", "de", RewardsActivity.class); }
    @Test public void rewardsPhoneWorst() { run("w411dp-h891dp-xxhdpi", "zh", RewardsActivity.class); }
    @Test public void wide() { run("w780dp-h360dp-xxhdpi", "en"); }
    @Test public void wideAr() { run("w780dp-h360dp-xxhdpi", "ar"); }
    @Test public void wideDe() { run("w780dp-h360dp-xxhdpi", "de"); }
    @Test public void small() { run("w360dp-h640dp-mdpi", "en"); }
    @Test public void tablet() { run("w600dp-h960dp-hdpi", "ar"); }
    @Test public void phoneWorst() { run("w411dp-h891dp-xxhdpi", "en"); }
}
