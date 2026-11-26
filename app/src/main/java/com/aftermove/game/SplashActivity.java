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
        if (!Session.signInAvailable()) {
            new WzDialog(this).modal().title(getString(R.string.welcome_title)).message(getString(R.string.welcome_msg_nobackend))
                .yes(getString(R.string.welcome_guest), () -> { Session.setWelcomed(this); go(); }).show();
            return;
        }
        welcome();
    }
    private void welcome() {
        new WzDialog(this).modal().title(getString(R.string.welcome_title)).message(getString(R.string.welcome_msg))
            .yes(getString(R.string.welcome_signup), this::createAccount)
            .no(getString(R.string.welcome_guest), () -> { Session.setWelcomed(this); go(); })
            .extra(getString(R.string.welcome_have_code), this::signInWithCode).show();
    }
    private void createAccount() {
        CloudAuth.create(this, (ok, code) -> {
            if (!ok) { new WzDialog(this).modal().title(getString(R.string.welcome_title)).message(getString(R.string.acct_failed)).yes(getString(android.R.string.ok), this::welcome).show(); return; }
            Session.setWelcomed(this);
            new WzDialog(this).modal().title(getString(R.string.acct_code_title)).message(getString(R.string.acct_code_msg, code)).yes(getString(R.string.acct_code_saved), this::go).show();
        });
    }
    private void signInWithCode() {
        new WzDialog(this).modal().title(getString(R.string.welcome_have_code)).message(getString(R.string.acct_enter_code)).input("XXXX-XXXX-XXXX", code -> {
            if (code.isEmpty()) { welcome(); return; }
            CloudAuth.signIn(this, code, (ok, ignored) -> {
                if (ok) { Session.setWelcomed(this); CloudAuth.drainAsync(this); go(); return; }
                new WzDialog(this).modal().title(getString(R.string.welcome_have_code)).message(getString(R.string.acct_bad_code)).yes(getString(android.R.string.ok), this::welcome).show();
            });
        }).yes(getString(R.string.acct_sign_in), null).no(getString(android.R.string.cancel), this::welcome).show();
    }
    private boolean offered;
    private void go() {
        if (left) return; left = true;
        startActivity(new Intent(this, HubActivity.class));
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
        finish();
    }
}
