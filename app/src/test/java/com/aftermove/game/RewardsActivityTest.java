package com.aftermove.game;

import static org.junit.Assert.*;
import android.app.Activity;
import android.content.Intent;
import android.view.View;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

/** Rewards screen with a fake ad provider, simulated (Robolectric, not a device run). */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "w891dp-h411dp-notnight-xxhdpi")
public class RewardsActivityTest {
    private RewardsActivity open() {
        android.content.Context app = RuntimeEnvironment.getApplication();
        Points.reset(app); Wallet.reset(app); Lang.set(app, "en");
        return Robolectric.buildActivity(RewardsActivity.class).setup().get();
    }
    private View tag(Activity a, String t) { return a.getWindow().getDecorView().findViewWithTag(t); }

    @Test public void hubButtonOpensRewards() {
        android.content.Context app = RuntimeEnvironment.getApplication();
        Points.reset(app); Wallet.reset(app); Lang.set(app, "en");
        HubActivity h = Robolectric.buildActivity(HubActivity.class).setup().get();
        tag(h, "rewards").performClick();
        assertEquals(RewardsActivity.class.getName(), Shadows.shadowOf(h).getNextStartedActivity().getComponent().getClassName());
    }
    @Test public void dailyLoginNeedsAMatchThenPaysOncePerDay() {
        RewardsActivity a = open();
        assertEquals(0, Wallet.claimDailyLogin(a));
        Wallet.awardMatch(a, "m1", "bombtag", new java.util.HashMap<String, Integer>() {{ put("complete", 1); }}, 0);
        int before = Wallet.coins(a);
        assertEquals(25, Wallet.claimDailyLogin(a));
        assertEquals(0, Wallet.claimDailyLogin(a));
        assertEquals(before + 25, Wallet.coins(a));
    }
    @Test public void testAdsPayAndStopAtTheDailyLimit() throws Exception {
        RewardedAds.Provider old = RewardedAds.provider;
        try {
            RewardedAds.provider = (act, r) -> r.onRewarded();
            RewardsActivity a = open();
            for (int i = 0; i < 6; i++) { View v = tag(a, "ad_coins"); if (v.hasOnClickListeners()) v.performClick(); }
            assertEquals(4 * 200, Wallet.coins(a));
            assertFalse("coin ad locks silently after the 4th", tag(a, "ad_coins").hasOnClickListeners());
            for (int i = 0; i < 4; i++) { View v = tag(a, "ad_diamond"); if (v.hasOnClickListeners()) v.performClick(); }
            assertEquals(2 * 10, Wallet.diamonds(a));
            assertFalse(tag(a, "ad_diamond").hasOnClickListeners());
            assertFalse("no limit text anywhere", ((android.widget.TextView) tag(a, "status")).getText().toString().toLowerCase().contains("limit"));
            for (String tg : new String[]{"ad_coins", "ad_diamond"}) assertFalse(((android.widget.TextView) tag(a, tg)).getText().toString().matches(".*\\d+ of \\d+.*"));
            UiTest.save(a.getWindow().getDecorView(), 2340, 1080, "rewards_screen.png");
        } finally { RewardedAds.provider = old; }
    }
}
