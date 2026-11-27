package com.aftermove.game;

import static org.junit.Assert.*;
import android.app.Application;
import android.content.Intent;
import android.text.TextUtils;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
public class TickerTest {
    static void find(View v, String prefix, java.util.List<TextView> out) {
        if (v instanceof TextView && v.getTag() != null && v.getTag().toString().startsWith(prefix)) out.add((TextView) v);
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) find(((ViewGroup) v).getChildAt(i), prefix, out);
    }
    @Test public void longSeatNamesScrollAndStartOnTheLanguageSide() throws Exception {
        Application a = RuntimeEnvironment.getApplication(); Wallet.reset(a);
        String[][] long_ = {{"en", "A very long player name that cannot fit the card"}, {"ar", "اسم لاعب طويل جدا جدا لا يتسع داخل البطاقة أبدا"}};
        for (String[] c : long_) {
            Lang.set(a, c[0]);
            LobbyActivity lob = Robolectric.buildActivity(LobbyActivity.class, new Intent(a, LobbyActivity.class)).setup().get();
            java.util.List<TextView> names = new java.util.ArrayList<>(); find(lob.getWindow().getDecorView(), "seat_label", names);
            assertFalse(names.isEmpty());
            for (TextView t : names) t.setText(c[1]);
            View d = lob.getWindow().getDecorView(); UiTest.save(d, 2340, 1080, "ticker_lobby_" + c[0] + ".png");
            ShadowLooper.idleMainLooper();
            Wz.fit(d);
            for (TextView t : names) {
                assertEquals(TextUtils.TruncateAt.MARQUEE, t.getEllipsize());
                assertEquals(-1, t.getMarqueeRepeatLimit());
                assertTrue(t.isSelected());
                assertEquals(c[0].equals("ar") ? android.view.Gravity.RIGHT : android.view.Gravity.LEFT, android.view.Gravity.getAbsoluteGravity(t.getGravity(), t.getLayoutDirection()) & android.view.Gravity.HORIZONTAL_GRAVITY_MASK);
            }
            UiTest.save(d, 2340, 1080, "ticker_lobby_" + c[0] + ".png");
        }
    }
}
