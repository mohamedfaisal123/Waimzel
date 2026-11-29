package com.aftermove.game;

import android.app.Activity;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.google.android.gms.ads.AdListener;
import com.google.android.gms.ads.AdRequest;
import com.google.android.gms.ads.AdSize;
import com.google.android.gms.ads.AdView;
import com.google.android.gms.ads.FullScreenContentCallback;
import com.google.android.gms.ads.LoadAdError;
import com.google.android.gms.ads.MobileAds;
import com.google.android.gms.ads.interstitial.InterstitialAd;
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback;

/**
 * Banner and interstitial ads. The three real unit ids are stored here, but while TEST_MODE is true every request uses Google's test units,
 * so no real ad is requested. Switch TEST_MODE off only after consent handling (EEA/UK) and a device test are done.
 */
final class Ads {
    private Ads() {}
    static final boolean TEST_MODE = true;
    static final String REAL_BANNER = "ca-app-pub-8121197483692953/6468730957";
    static final String REAL_INTERSTITIAL = "ca-app-pub-8121197483692953/6385096782";
    static final String REAL_REWARDED = "ca-app-pub-8121197483692953/6704660985";
    private static final String TEST_BANNER = "ca-app-pub-3940256099942544/6300978111";
    private static final String TEST_INTERSTITIAL = "ca-app-pub-3940256099942544/1033173712";
    private static final String TEST_REWARDED = "ca-app-pub-3940256099942544/5224354917";

    static String bannerId() { return TEST_MODE ? TEST_BANNER : REAL_BANNER; }
    static String interstitialId() { return TEST_MODE ? TEST_INTERSTITIAL : REAL_INTERSTITIAL; }
    static String rewardedId() { return TEST_MODE ? TEST_REWARDED : REAL_REWARDED; }

    private static boolean inited;
    static void init(Activity a) { if (!inited) { MobileAds.setRequestConfiguration(new com.google.android.gms.ads.RequestConfiguration.Builder().setMaxAdContentRating(com.google.android.gms.ads.RequestConfiguration.MAX_AD_CONTENT_RATING_G).build()); MobileAds.initialize(a.getApplicationContext(), s -> { }); inited = true; } }

    /** Replaceable in tests. */
    interface InterstitialProvider { void show(Activity a, Runnable done); }
    static InterstitialProvider interstitial = (a, done) -> {
        init(a);
        InterstitialAd.load(a, interstitialId(), new AdRequest.Builder().build(), new InterstitialAdLoadCallback() {
            @Override public void onAdLoaded(InterstitialAd ad) {
                ad.setFullScreenContentCallback(new FullScreenContentCallback() {
                    @Override public void onAdDismissedFullScreenContent() { done.run(); }
                    @Override public void onAdFailedToShowFullScreenContent(com.google.android.gms.ads.AdError e) { done.run(); }
                });
                ad.show(a);
            }
            @Override public void onAdFailedToLoad(LoadAdError e) { done.run(); }
        });
    };

    /** Called when the player taps Play again or Menu on a result screen. Shows an interstitial only when the frequency rules allow, then continues. */
    static void afterMatch(Activity a, Runnable next) {
        long now = System.currentTimeMillis();
        if (!AdPolicy.interstitialDue(a, now)) { next.run(); return; }
        AdPolicy.noteInterstitialShown(a, now);
        interstitial.show(a, next);
    }

    /** Menu screens only: puts a banner in its own strip under the content (never over it). The strip stays hidden until an ad has loaded. */
    /** The user asked for no banner ads anywhere in the app. Kept switched off so the strip code stays out of every screen. */
    static final boolean BANNERS_ENABLED = false;

    /** Home only: the one banner the user approved, in its own strip under the screen, hidden until an ad loads, with a small "Ad" label. */
    static final boolean HOME_BANNER_ENABLED = false;

    /** Home: the approved banner unit shown inside a game-blue card with a gold "Ad" badge. The card stays hidden until an ad has loaded. */
    static View homeCard(Activity a) {
        final float d = a.getResources().getDisplayMetrics().density;
        final FrameLayout card = new FrameLayout(a);
        card.setBackground(Wz.panel(a, 0xE60F2260, 0xFF3B85DC, 14)); card.setClipChildren(false);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        TextView tag = new TextView(a); tag.setText("Ad"); tag.setTextColor(0xFF3A2200); tag.setTextSize(10); tag.setTypeface(tag.getTypeface(), android.graphics.Typeface.BOLD); tag.setGravity(Gravity.CENTER);
        tag.setBackground(Wz.button(a, 0xFFFFD84A, 0xFFFFA81C, 0xFFB86A00, 6)); tag.setPadding((int) (6 * d), (int) (1 * d), (int) (6 * d), (int) (2 * d));
        FrameLayout.LayoutParams tp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.START); tp.setMargins((int) (6 * d), (int) (3 * d), 0, 0);
        if (testPlaceholder) {
            TextView ph = new TextView(a); ph.setText("Test ad (placeholder, 320x50)"); ph.setTextColor(0xFFFFFFFF); ph.setGravity(Gravity.CENTER); ph.setBackgroundColor(0xFF2A4C9A);
            card.addView(ph, new FrameLayout.LayoutParams((int) (320 * d), (int) (50 * d), Gravity.CENTER));
            card.addView(tag, tp); return card;
        }
        init(a);
        final AdView ad = new AdView(a); ad.setAdSize(AdSize.BANNER); ad.setAdUnitId(bannerId());
        card.setVisibility(View.GONE);
        ad.setAdListener(new AdListener() { @Override public void onAdLoaded() { card.setVisibility(View.VISIBLE); } });
        card.addView(ad, lp); card.addView(tag, tp);
        ad.loadAd(new AdRequest.Builder().build());
        return card;
    }

    static void attachBanner(Activity a) { if (BANNERS_ENABLED) attachStrip(a); }
    static void attachHomeBanner(Activity a) { if (HOME_BANNER_ENABLED) attachStrip(a); }

    /** Render tests only: shows a labelled stand-in strip instead of a live ad. */
    static boolean testPlaceholder = false;

    private static void attachStrip(Activity a) {
        init(a);
        final FrameLayout content = a.findViewById(android.R.id.content);
        if (content.getChildCount() == 0) return;
        View child = content.getChildAt(0);
        content.removeViewAt(0);
        LinearLayout col = new LinearLayout(a);
        col.setOrientation(LinearLayout.VERTICAL);
        col.addView(child, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        final AdView ad = new AdView(a);
        ad.setAdSize(AdSize.BANNER);
        ad.setAdUnitId(bannerId());
        ad.setVisibility(View.GONE);
        ad.setAdListener(new AdListener() { @Override public void onAdLoaded() { ad.setVisibility(View.VISIBLE); } });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.gravity = Gravity.CENTER_HORIZONTAL;
        final TextView tag = new TextView(a); tag.setText("Ad"); tag.setTextColor(0xFFB8B4D8); tag.setTextSize(10); tag.setGravity(Gravity.CENTER); tag.setVisibility(View.GONE);
        ad.setAdListener(new AdListener() { @Override public void onAdLoaded() { ad.setVisibility(View.VISIBLE); tag.setVisibility(View.VISIBLE); } });
        col.addView(tag, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        if (testPlaceholder) {
            tag.setVisibility(View.VISIBLE);
            TextView ph = new TextView(a); ph.setText("Test banner (placeholder, 320x50)"); ph.setTextColor(0xFFFFFFFF); ph.setGravity(Gravity.CENTER); ph.setBackgroundColor(0xFF3A3866);
            float d = a.getResources().getDisplayMetrics().density;
            LinearLayout.LayoutParams pl = new LinearLayout.LayoutParams((int) (320 * d), (int) (50 * d)); pl.gravity = Gravity.CENTER_HORIZONTAL;
            col.addView(ph, pl);
        }
        col.addView(ad, lp);
        content.addView(col, 0, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        if (a instanceof BaseActivity) ((BaseActivity) a).bannerColumn(col);
        ad.loadAd(new AdRequest.Builder().build());
    }
}
