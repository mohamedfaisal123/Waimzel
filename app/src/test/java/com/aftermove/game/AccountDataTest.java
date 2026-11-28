package com.aftermove.game;

import static org.junit.Assert.*;

import android.app.Application;
import android.content.Intent;
import android.view.View;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

/** Per-account data, guests earn nothing, ad reward safety, back arrow direction and page sounds. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
public class AccountDataTest {
    private Application app() { Application a = RuntimeEnvironment.getApplication(); Wallet.reset(a); Session.reset(a); Store.wipeGuest(a); return a; }

    @Test public void signedOutPhoneIsAtZeroAndEarnsNothing() {
        Application a = app();
        assertFalse(Wallet.seedCoins(a, "t1", 500)); assertFalse(Wallet.seedDiamonds(a, "t2", 5));
        assertEquals(0, Account.addXp(a, "x", 50) + 1);   // -1 = refused
        GiftBox.queue(a, "L", 2, 0f); assertEquals(0, GiftBox.pending(a));
        assertEquals(0, Wallet.grantAd(a, "ad:1")); assertEquals(0, Wallet.coins(a));
        assertEquals(0, Wallet.applyServer(a, "coins", "s1", 10) ? 1 : 0);
        assertEquals(Outfits.DEFAULT, Outfits.current(a));
    }

    @Test public void eachAccountKeepsItsOwnCoinsOutfitsAndDances() {
        Application a = app();
        Session.setAccount(a, "acct-A");
        assertTrue(Wallet.seedCoins(a, "a1", 5000)); assertTrue(Wallet.seedDiamonds(a, "a2", 7));
        Dances.unlock(a, 1); Outfits.grant(a, 4); Outfits.wear(a, 4);
        assertEquals(5000, Wallet.coins(a)); assertEquals(4, Outfits.current(a)); assertTrue(Dances.owned(a, 1));
        Session.logout(a);
        assertEquals("signed out: zero coins", 0, Wallet.coins(a)); assertEquals(0, Wallet.diamonds(a));
        assertEquals("signed out: base outfit only", Outfits.DEFAULT, Outfits.current(a)); assertFalse(Outfits.owned(a, 4)); assertFalse(Dances.owned(a, 1));
        assertFalse("and nothing is earned while signed out", Wallet.seedCoins(a, "g1", 100)); assertEquals(0, Wallet.coins(a));
        Session.setAccount(a, "acct-B");
        assertEquals("another account starts empty", 0, Wallet.coins(a)); assertFalse(Outfits.owned(a, 4)); assertFalse(Dances.owned(a, 1));
        assertTrue(Wallet.seedCoins(a, "b1", 30)); assertEquals(30, Wallet.coins(a));
        Session.logout(a);
        Session.setAccount(a, "acct-A");
        assertEquals("signing back in restores that account", 5000, Wallet.coins(a)); assertEquals(7, Wallet.diamonds(a));
        assertEquals(4, Outfits.current(a)); assertTrue(Outfits.owned(a, 4)); assertTrue(Dances.owned(a, 1));
    }

    @Test public void oldUnseparatedDataMovesIntoTheFirstAccountOnce() {
        Application a = RuntimeEnvironment.getApplication(); Session.reset(a);
        a.getSharedPreferences("waimzel_wallet", 0).edit().putInt("coins", 1234).commit();
        a.getSharedPreferences("waimzel_store_migrated", 0).edit().clear().commit();
        Session.setAccount(a, "old-owner"); assertEquals(1234, Wallet.coins(a));
        Session.logout(a); Session.setAccount(a, "someone-else"); assertEquals("not copied to a second account", 0, Wallet.coins(a));
    }

    @Test public void adRewardAfterThePageClosedDoesNotCrashAndStillPays() {
        Application a = app(); Session.setAccount(a, "acct-A");
        final RewardedAds.Provider old = RewardedAds.provider;
        try {
            final RewardedAds.Result[] cb = new RewardedAds.Result[1];
            RewardedAds.provider = (act, r) -> cb[0] = r;
            RewardsActivity act = Robolectric.buildActivity(RewardsActivity.class, new Intent(a, RewardsActivity.class)).setup().get();
            act.findViewById(android.R.id.content).findViewWithTag("ad_watch").performClick();
            assertNotNull(cb[0]);
            act.finish(); ShadowLooper.idleMainLooper();
            int before = Wallet.coins(a);
            AccountSync.override = new FakeServer(0, 0);
            cb[0].onRewarded(); for (int w = 0; w < 60 && Wallet.coins(a) <= before; w++) { try { Thread.sleep(25); } catch (InterruptedException ie) { } ShadowLooper.idleMainLooper(); }
            assertTrue("the coins were still paid", Wallet.coins(a) > before);
        } finally { RewardedAds.provider = old; AccountSync.override = null; }
    }

    @Test public void guestCannotWatchRewardedAd() {
        Application a = app();
        final boolean[] shown = {false}; final RewardedAds.Provider old = RewardedAds.provider;
        try {
            RewardedAds.provider = (act, r) -> shown[0] = true;
            RewardsActivity act = Robolectric.buildActivity(RewardsActivity.class, new Intent(a, RewardsActivity.class)).setup().get();
            act.findViewById(android.R.id.content).findViewWithTag("ad_watch").performClick();
            assertFalse(shown[0]);
        } finally { RewardedAds.provider = old; }
    }

    @Test public void backArrowPointsTowardItsCornerAndMakesTheSound() throws Exception {
        Application a = app();
        Feedback.setSound(a, true);
        SettingsActivity act = Robolectric.buildActivity(SettingsActivity.class, new Intent(a, SettingsActivity.class)).setup().get();
        View back = act.findViewById(android.R.id.content).findViewWithTag("back");
        UiTest.save(act.getWindow().getDecorView(), 2340, 1080, "back_check.png");
        float cx = back.getX() + back.getWidth() / 2f; boolean leftHalf = cx < ((View) back.getParent()).getWidth() / 2f;
        assertEquals(leftHalf ? 1f : -1f, back.getScaleX(), 0f);
        int before = Sfx.plays; back.performClick(); assertTrue("back plays the page sound", Sfx.plays > before);
    }

    @Test public void openingAPagePlaysTheSoundOnce() {
        Application a = app(); Feedback.setSound(a, true);
        SettingsActivity act = Robolectric.buildActivity(SettingsActivity.class, new Intent(a, SettingsActivity.class)).setup().get();
        int before = Sfx.plays; act.startActivity(new Intent(a, StatsActivity.class)); assertEquals(before + 1, Sfx.plays);
        before = Sfx.plays; Sfx.open(act, new Intent(a, ProfileActivity.class), true); assertEquals("Sfx.open does not double", before + 1, Sfx.plays);
    }
}
