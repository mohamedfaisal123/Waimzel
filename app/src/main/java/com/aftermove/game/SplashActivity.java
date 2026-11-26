package com.aftermove.game;

import android.animation.ValueAnimator;
import android.content.Intent;
import android.os.Bundle;
import android.view.animation.LinearInterpolator;

/** Short intro shown at launch, then the hub. A tap skips it. */
public class SplashActivity extends BaseActivity implements Ui.Themed {
    private boolean left;
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        final SplashView v = new SplashView(this, getString(R.string.app_name));
        setContentView(v);
        v.setOnClickListener(x -> next());
        ValueAnimator an = ValueAnimator.ofInt(0, SplashView.DURATION_MS);
        an.setDuration(SplashView.DURATION_MS); an.setInterpolator(new LinearInterpolator());
        an.addUpdateListener(a -> v.setTime((int) a.getAnimatedValue()));
        an.addListener(new android.animation.AnimatorListenerAdapter() { @Override public void onAnimationEnd(android.animation.Animator a) { next(); } });
        an.start();
    }
    /** No dialog at launch. Everyone goes straight in; a first-time player is offered sign-in once, on the Home screen. */
    private void next() {
        if (left) return;
        go();
    }
    private void go() {
        if (left) return; left = true;
        startActivity(new Intent(this, HubActivity.class));
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
        finish();
    }
}
