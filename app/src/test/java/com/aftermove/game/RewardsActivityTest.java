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
        Wallet.awardMatch(a, "m1", "bombtag", new java.util.HashMap<String, Integer>() {{ put("complete", 1); put("online", 1); }}, 0);
        int before = Wallet.coins(a);
        assertEquals(25, Wallet.claimDailyLogin(a));
        assertEquals(0, Wallet.claimDailyLogin(a));
        assertEquals(before + 25, Wallet.coins(a));
    }
    @Test public void offersAreCardsBuyIsUnavailableAndAdPaysCoinsAndGemOnFourPerDay() throws Exception {
        RewardedAds.Provider old = RewardedAds.provider;
        try {
            RewardedAds.provider = (act, r) -> r.onRewarded();
            RewardsActivity a = open();
            for (int i = 0; i < 4; i++) assertNotNull("coin pack " + i, tag(a, "coin_pack_" + i));
            for (int i = 0; i < 2; i++) assertNotNull("gem pack " + i, tag(a, "gem_pack_" + i));
            String[] prices = {"49 EGP", "99 EGP", "199 EGP", "499 EGP"};
            for (int i = 0; i < 4; i++) assertEquals(prices[i], ((android.widget.TextView) tag(a, "coin_pack_" + i + "_price")).getText().toString());
            assertEquals("299 EGP", ((android.widget.TextView) tag(a, "gem_pack_0_price")).getText().toString());
            assertEquals("999 EGP", ((android.widget.TextView) tag(a, "gem_pack_1_price")).getText().toString());
            assertNull("base pack has no bonus", tag(a, "coin_pack_0_bonus"));
            String[] bonus = {"+24% BONUS", "+146% BONUS", "+391% BONUS"};
            for (int i = 1; i < 4; i++) assertNotNull(tag(a, "coin_pack_" + i + "_bonus"));
            assertNull(tag(a, "gem_pack_0_bonus")); assertNotNull(tag(a, "gem_pack_1_bonus"));
            assertFalse("billing not connected", Billing.provider.available());
            tag(a, "coin_pack_3_buy").performClick();
            assertEquals(0, Wallet.coins(a)); assertEquals(0, Wallet.diamonds(a));
            assertTrue(((android.widget.TextView) tag(a, "status")).getText().toString().contains("Nothing was charged"));
            assertTrue("buy buttons drawn unavailable", tag(a, "coin_pack_0_buy").getAlpha() < 1f);
            UiTest.save(a.getWindow().getDecorView(), 2340, 1080, "rewards_screen.png");
            ((android.widget.HorizontalScrollView) tag(a, "offers")).scrollTo(100000, 0);
            UiTest.save(a.getWindow().getDecorView(), 2340, 1080, "rewards_scrolled.png");
            ((android.widget.HorizontalScrollView) tag(a, "offers")).scrollTo(0, 0);
            for (int i = 0; i < 6; i++) { View v = tag(a, "ad_watch"); if (v.hasOnClickListeners()) v.performClick(); }
            assertEquals(400, Wallet.coins(a)); assertEquals(4, Wallet.diamonds(a));
            assertFalse("ad locks after the 4th", tag(a, "ad_watch").hasOnClickListeners());
            assertFalse("no limit text", ((android.widget.TextView) tag(a, "status")).getText().toString().toLowerCase().contains("limit"));
            assertFalse(((android.widget.TextView) tag(a, "ad_watch")).getText().toString().matches(".*\\d+ of \\d+.*"));
            assertEquals("balance pill follows", "400", ((android.widget.TextView) tag(a, "coins")).getText().toString());
            assertEquals("4", ((android.widget.TextView) tag(a, "diamonds")).getText().toString());
            UiTest.save(a.getWindow().getDecorView(), 2340, 1080, "rewards_after_ads.png");
        } finally { RewardedAds.provider = old; }
    }
}
