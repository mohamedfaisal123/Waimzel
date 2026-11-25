package com.aftermove.game;

import android.app.Activity;
import com.google.android.gms.ads.AdRequest;
import com.google.android.gms.ads.FullScreenContentCallback;
import com.google.android.gms.ads.LoadAdError;
import com.google.android.gms.ads.MobileAds;
import com.google.android.gms.ads.rewarded.RewardedAd;
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback;

/**
 * Rewarded ads through the Google Mobile Ads SDK, using the unit id from Ads (Google test units while Ads.TEST_MODE is on).
 * Before real ads: add consent (UMP) handling for regions that need it, then switch Ads.TEST_MODE off.
 * Points are added only when the SDK reports that the user earned the reward.
 */
final class RewardedAds {
    private RewardedAds() {}

    interface Result { void onRewarded(); void onUnavailable(); }
    interface Provider { void show(Activity a, Result r); }

    /** Replaceable in tests. */
    static Provider provider = new Provider() {
                @Override public void show(final Activity a, final Result r) {
            Ads.init(a);
            RewardedAd.load(a, Ads.rewardedId(), new AdRequest.Builder().build(), new RewardedAdLoadCallback() {
                @Override public void onAdLoaded(final RewardedAd ad) {
                    final boolean[] earned = {false};
                    ad.setFullScreenContentCallback(new FullScreenContentCallback() {
                        @Override public void onAdDismissedFullScreenContent() { AdPolicy.noteRewardedShown(a, System.currentTimeMillis()); if (earned[0]) r.onRewarded(); else r.onUnavailable(); }
                        @Override public void onAdFailedToShowFullScreenContent(com.google.android.gms.ads.AdError e) { r.onUnavailable(); }
                    });
                    ad.show(a, item -> earned[0] = true);
                }
                @Override public void onAdFailedToLoad(LoadAdError e) { r.onUnavailable(); }
            });
        }
    };
}
