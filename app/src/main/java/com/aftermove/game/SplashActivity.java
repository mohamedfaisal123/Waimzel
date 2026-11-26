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
    /** Registered players and anyone who already chose go straight in. First launch offers sign-up once; guest entry is always one tap. */
    private void next() {
        if (left || offered) return;
        if (Session.hasAccount(this) || Session.welcomed(this)) { go(); return; }
        offered = true;
        new WzDialog(this).modal().title(getString(R.string.welcome_title)).message(getString(Session.signInAvailable() ? R.string.welcome_msg : R.string.welcome_msg_nobackend))
            .yes(getString(R.string.welcome_guest), () -> { Session.setWelcomed(this); go(); })
            .unavailable(getString(R.string.welcome_signup)).show();
    }
    private boolean offered;
    private void go() {
        if (left) return; left = true;
        startActivity(new Intent(this, HubActivity.class));
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
        finish();
    }
}
