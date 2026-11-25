package com.aftermove.game;

import static org.junit.Assert.*;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/** Interstitial frequency: 3 matches, 60 s gap, 60 s after a rewarded ad, saved on the phone. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class AdPolicyTest {
    static android.content.Context app() { return RuntimeEnvironment.getApplication(); }
    static void clear() { app().getSharedPreferences("aftermove_adpolicy", 0).edit().clear().commit(); }
    static void matches(int n) { for (int i = 0; i < n; i++) AdPolicy.noteMatchFinished(app()); }
    static final long T = 1_000_000_000L;

    @Test public void needsThreeMatches() {
        clear(); matches(2); assertFalse(AdPolicy.interstitialDue(app(), T)); matches(1); assertTrue(AdPolicy.interstitialDue(app(), T));
    }
    @Test public void afterOneAdCounterRestartsAndGapHolds() {
        clear(); matches(3); AdPolicy.noteInterstitialShown(app(), T);
        assertFalse(AdPolicy.interstitialDue(app(), T + 1));
        matches(3);
        assertFalse("3 matches but under 60 s", AdPolicy.interstitialDue(app(), T + 59_999));
        assertTrue(AdPolicy.interstitialDue(app(), T + 60_000));
    }
    @Test public void notRightAfterRewarded() {
        clear(); matches(3); AdPolicy.noteRewardedShown(app(), T);
        assertFalse(AdPolicy.interstitialDue(app(), T + 30_000));
        assertTrue(AdPolicy.interstitialDue(app(), T + 60_000));
    }
    @Test public void clockMovedBackIsNotEnoughTime() {
        clear(); matches(3); AdPolicy.noteInterstitialShown(app(), T); matches(3);
        assertFalse(AdPolicy.interstitialDue(app(), T - 500_000));
    }
    @Test public void reopeningCannotBurst() {
        clear(); matches(3); AdPolicy.noteInterstitialShown(app(), T);
        // the saved state is what a reopened app reads: still no ad inside the gap, and the match count restarts
        matches(10);
        assertFalse(AdPolicy.interstitialDue(app(), T + 10_000));
        AdPolicy.noteInterstitialShown(app(), T + 60_000);
        assertFalse(AdPolicy.interstitialDue(app(), T + 60_001));
    }
    @Test public void gateShowsAtMostOnceAndAlwaysContinues() {
        clear(); matches(3);
        final int[] shown = {0}, next = {0};
        Ads.InterstitialProvider old = Ads.interstitial;
        try {
            Ads.interstitial = (a, done) -> { shown[0]++; done.run(); };
            android.app.Activity a = org.robolectric.Robolectric.buildActivity(android.app.Activity.class).get();
            Ads.afterMatch(a, () -> next[0]++);
            Ads.afterMatch(a, () -> next[0]++);
            assertEquals(1, shown[0]); assertEquals(2, next[0]);
        } finally { Ads.interstitial = old; clear(); }
    }
    @Test public void testModeIsOnAndIdsAreTheGivenOnes() {
        assertTrue(Ads.TEST_MODE);
        assertTrue(Ads.bannerId().startsWith("ca-app-pub-3940256099942544/"));
        assertTrue(Ads.interstitialId().startsWith("ca-app-pub-3940256099942544/"));
        assertTrue(Ads.rewardedId().startsWith("ca-app-pub-3940256099942544/"));
        assertEquals("ca-app-pub-8121197483692953/6468730957", Ads.REAL_BANNER);
        assertEquals("ca-app-pub-8121197483692953/6385096782", Ads.REAL_INTERSTITIAL);
        assertEquals("ca-app-pub-8121197483692953/6704660985", Ads.REAL_REWARDED);
    }
}
