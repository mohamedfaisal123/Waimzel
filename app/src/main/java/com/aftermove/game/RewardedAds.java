package com.aftermove.game;

import android.app.Activity;
import com.google.android.gms.ads.AdRequest;
import com.google.android.gms.ads.FullScreenContentCallback;
import com.google.android.gms.ads.LoadAdError;
import com.google.android.gms.ads.MobileAds;
import com.google.android.gms.ads.rewarded.RewardedAd;
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback;

/**
 * Rewarded ads through the Google Mobile Ads SDK, using Google's OFFICIAL TEST ids only (no AdMob account is connected).
 * Before release: replace TEST_UNIT_ID and the APPLICATION_ID in the manifest with the real ids, and add consent (UMP) handling for regions that need it.
 * Points are added only when the SDK reports that the user earned the reward.
 */
final class RewardedAds {
    private RewardedAds() {}
    static final String TEST_UNIT_ID = "ca-app-pub-3940256099942544/5224354917";   // Google's rewarded test unit

    interface Result { void onRewarded(); void onUnavailable(); }
    interface Provider { void show(Activity a, Result r); }

    /** Replaceable in tests. */
    static Provider provider = new Provider() {
        private boolean inited;
        @Override public void show(final Activity a, final Result r) {
            if (!inited) { MobileAds.initialize(a.getApplicationContext(), s -> { }); inited = true; }
            RewardedAd.load(a, TEST_UNIT_ID, new AdRequest.Builder().build(), new RewardedAdLoadCallback() {
                @Override public void onAdLoaded(final RewardedAd ad) {
                    final boolean[] earned = {false};
                    ad.setFullScreenContentCallback(new FullScreenContentCallback() {
                        @Override public void onAdDismissedFullScreenContent() { if (earned[0]) r.onRewarded(); else r.onUnavailable(); }
                        @Override public void onAdFailedToShowFullScreenContent(com.google.android.gms.ads.AdError e) { r.onUnavailable(); }
                    });
                    ad.show(a, item -> earned[0] = true);
                }
                @Override public void onAdFailedToLoad(LoadAdError e) { r.onUnavailable(); }
            });
        }
    };
}
