package com.aftermove.game;

import android.app.Activity;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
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

    /** Native ad unit for the Home card. The owner's Native Advanced unit, used only when TEST_MODE is false; the banner unit cannot serve native ads. */
    static final String REAL_NATIVE = "ca-app-pub-8121197483692953/8912231359";
    private static final String TEST_NATIVE = "ca-app-pub-3940256099942544/2247696110";
    static String nativeId() { return TEST_MODE ? TEST_NATIVE : REAL_NATIVE; }

    /** Card in the app's button look: icon, headline, one line of text and a gold button, with a gold "Ad" badge. Sizes follow the card height so it scales with the Home layout. */
    static final class AdCard extends FrameLayout {
        final TextView head, body, cta, tag; final ImageView icon;
        AdCard(Activity a) {
            super(a); setClipChildren(false);
            setBackground(Wz.panel(a, 0xD90A1438, 0xFF5A73BE, 10));
            icon = new ImageView(a); icon.setScaleType(ImageView.ScaleType.CENTER_CROP); icon.setBackgroundColor(0xFF28468C);
            head = new TextView(a); head.setTextColor(0xFFFFFFFF); head.setSingleLine(true); head.setEllipsize(android.text.TextUtils.TruncateAt.END); head.setTypeface(head.getTypeface(), android.graphics.Typeface.BOLD);
            body = new TextView(a); body.setTextColor(0xFFBFD7FF); body.setSingleLine(true); body.setEllipsize(android.text.TextUtils.TruncateAt.END);
            cta = new TextView(a); cta.setTextColor(0xFF3A2200); cta.setGravity(Gravity.CENTER); cta.setSingleLine(true); cta.setTypeface(cta.getTypeface(), android.graphics.Typeface.BOLD);
            cta.setBackground(Wz.button(a, 0xFFFFB32A, 0xFFFFA81C, 0xFFB86A00, 9));
            tag = new TextView(a); tag.setText("AD"); tag.setTextColor(0xFFDCE4FF); tag.setGravity(Gravity.CENTER); tag.setTypeface(tag.getTypeface(), android.graphics.Typeface.BOLD);
            tag.setBackground(Wz.panel(a, 0xFF141E46, 0xFF5A73BE, 5));
            addView(icon); addView(head); addView(body); addView(cta); addView(tag);
        }
        @Override protected void onLayout(boolean c, int l, int t, int r, int b) {
            int w = r - l, h = b - t, m = h / 6, is = (int) (h * 0.667f);
            icon.layout(m, (h - is) / 2, m + is, (h - is) / 2 + is);
            int cw = (int) (w * 0.203f), ch = (int) (h * 0.444f);
            cta.layout(w - m - cw, (h - ch) / 2, w - m, (h - ch) / 2 + ch);
            int tx = m + is + m, tr = w - m - cw - m;
            head.layout(tx, (int) (h * 0.14f), tr, (int) (h * 0.52f)); body.layout(tx, (int) (h * 0.52f), tr, (int) (h * 0.86f));
            int tw = (int) (h * 0.52f), th = (int) (h * 0.27f);
            tag.layout(0, 0, tw, th);
        }
        @Override protected void onMeasure(int ws, int hs) {
            int w = MeasureSpec.getSize(ws), h = MeasureSpec.getSize(hs); setMeasuredDimension(w, h);
            head.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, h * 0.236f); body.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, h * 0.17f);
            cta.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, h * 0.21f); tag.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, h * 0.17f);
            int tw = (int) (h * 0.52f), th = (int) (h * 0.27f), cw = (int) (w * 0.203f), ch = (int) (h * 0.444f), m = h / 6, is = (int) (h * 0.667f), tr = w - 3 * m - cw - is - m;
            icon.measure(MeasureSpec.makeMeasureSpec(is, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(is, MeasureSpec.EXACTLY));
            cta.measure(MeasureSpec.makeMeasureSpec(cw, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(ch, MeasureSpec.EXACTLY));
            head.measure(MeasureSpec.makeMeasureSpec(Math.max(1, tr), MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec((int) (h * .38f), MeasureSpec.EXACTLY));
            body.measure(MeasureSpec.makeMeasureSpec(Math.max(1, tr), MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec((int) (h * .34f), MeasureSpec.EXACTLY));
            tag.measure(MeasureSpec.makeMeasureSpec(tw, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(th, MeasureSpec.EXACTLY));
        }
    }

    /** Home: a native ad card inside the screen. It stays hidden until an ad has loaded, so there is never an empty box. */
    static View homeCard(final Activity a) {
        final AdCard card = new AdCard(a);
        final com.google.android.gms.ads.nativead.NativeAdView nv = new com.google.android.gms.ads.nativead.NativeAdView(a);
        nv.addView(card, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)); nv.setClipChildren(false);
        if (testPlaceholder) { card.head.setText("Featured offer"); card.body.setText("Discover something new"); card.cta.setText("View"); return nv; }
        nv.setVisibility(View.GONE);
        if (nativeId().isEmpty()) return nv;
        init(a);
        new com.google.android.gms.ads.AdLoader.Builder(a, nativeId()).forNativeAd(na -> {
            card.head.setText(na.getHeadline()); card.body.setText(na.getBody() != null ? na.getBody() : ""); card.cta.setText(na.getCallToAction() != null ? na.getCallToAction() : "");
            if (na.getIcon() != null) card.icon.setImageDrawable(na.getIcon().getDrawable());
            nv.setHeadlineView(card.head); nv.setBodyView(card.body); nv.setCallToActionView(card.cta); nv.setIconView(card.icon);
            nv.setNativeAd(na);
            nv.setVisibility(View.VISIBLE);
        }).build().loadAd(new AdRequest.Builder().build());
        return nv;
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
