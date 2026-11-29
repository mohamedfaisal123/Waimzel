package com.aftermove.game;

import static org.junit.Assert.*;

import android.content.Intent;
import android.view.View;
import java.util.concurrent.TimeUnit;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowDialog;
import org.robolectric.shadows.ShadowLooper;

/** Simulation only (Robolectric), not a device: launch has no dialog, one sign-in offer on Home, profile card opens the Profile page. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "w780dp-h360dp-notnight-xxhdpi")
public class ProfileFlowTest {
    private void fresh() { android.content.Context app = RuntimeEnvironment.getApplication(); Points.reset(app); Wallet.reset(app); Session.reset(app); Lang.set(app, "en"); }

    @Test public void launchHasNoDialogAndGoesHome() {
        fresh();
        SplashActivity s = Robolectric.buildActivity(SplashActivity.class).setup().get();
        ShadowLooper.idleMainLooper(6, TimeUnit.SECONDS);
        assertNull("no dialog at launch", ShadowDialog.getLatestDialog());
        Intent next = Shadows.shadowOf(s).getNextStartedActivity();
        assertNotNull(next); assertEquals(HubActivity.class.getName(), next.getComponent().getClassName());
    }

    @Test public void homeOffersSignInOnceThenStaysGuest() {
        fresh();
        HubActivity h = Robolectric.buildActivity(HubActivity.class).setup().get();
        assertNotNull("offer shown on first Home", ShadowDialog.getLatestDialog());
        assertTrue(Session.welcomed(h)); assertTrue(Session.isGuest(h));
        ShadowDialog.reset();
        Robolectric.buildActivity(HubActivity.class).setup().get();
        assertNull("no second offer", ShadowDialog.getLatestDialog());
    }

    @Test public void profileCardOpensProfileAndShowsStates() throws Exception {
        fresh(); Session.setWelcomed(RuntimeEnvironment.getApplication());
        HubActivity h = Robolectric.buildActivity(HubActivity.class).setup().get();
        h.getWindow().getDecorView().findViewWithTag("profile_tap").performClick();
        Intent i = Shadows.shadowOf(h).getNextStartedActivity();
        assertEquals(ProfileActivity.class.getName(), i.getComponent().getClassName());
        ProfileActivity p = Robolectric.buildActivity(ProfileActivity.class).setup().get();
        View root = p.getWindow().getDecorView();
        assertNotNull(root.findViewWithTag("profile_signin")); assertNotNull(root.findViewWithTag("profile_create"));
        assertNotNull("Google button is shown now that the Android client is registered", root.findViewWithTag("profile_google")); assertTrue(CloudConfig.googleConfigured());
        UiTest.save(root, 2340, 1080, "profile_guest.png");
        root.findViewWithTag("profile_signin").performClick(); ShadowLooper.idleMainLooper();
        assertNotNull(root.findViewWithTag("profile_email")); assertNotNull(root.findViewWithTag("profile_password"));
        assertNull(root.findViewWithTag("profile_unverified"));
        UiTest.save(root, 2340, 1080, "profile_signin.png");
        root.findViewWithTag("profile_back_menu").performClick(); ShadowLooper.idleMainLooper();
        root.findViewWithTag("profile_create").performClick(); ShadowLooper.idleMainLooper();
        assertNotNull("create form says email is not verified", root.findViewWithTag("profile_unverified"));
        ((android.widget.EditText) root.findViewWithTag("profile_email")).setText("bad");
        root.findViewWithTag("profile_submit").performClick();
        assertEquals("⚠ " + p.getString(R.string.profile_err_email), ((android.widget.TextView) root.findViewWithTag("profile_error")).getText().toString());
        assertNotNull("bad email field is marked", root.findViewWithTag("profile_email").getTag(R.id.profile_bad));
        assertTrue("error is tied to the field for screen readers", root.findViewWithTag("profile_email").getContentDescription().toString().contains(p.getString(R.string.profile_err_email)));
        assertEquals(android.view.View.ACCESSIBILITY_LIVE_REGION_ASSERTIVE, root.findViewWithTag("profile_error").getAccessibilityLiveRegion());
        ((android.widget.EditText) root.findViewWithTag("profile_email")).setText("bad2"); assertNull("typing clears the mark", root.findViewWithTag("profile_email").getTag(R.id.profile_bad)); ((android.widget.EditText) root.findViewWithTag("profile_email")).setText("bad");
        ((android.widget.EditText) root.findViewWithTag("profile_email")).setText("a@b.co");
        ((android.widget.EditText) root.findViewWithTag("profile_password")).setText("short");
        root.findViewWithTag("profile_submit").performClick();
        assertEquals("⚠ " + p.getString(R.string.profile_err_pw), ((android.widget.TextView) root.findViewWithTag("profile_error")).getText().toString());
        UiTest.save(root, 2340, 1080, "profile_create.png");
        Session.setAccount(p, "acct123abc");
        ProfileActivity redir = Robolectric.buildActivity(ProfileActivity.class).setup().get();
        assertTrue("signed in: Profile opens the player profile, not the account box", redir.isFinishing());
        ProfileActivity q = Robolectric.buildActivity(ProfileActivity.class, new android.content.Intent().putExtra("account", true)).setup().get();
        View r2 = q.getWindow().getDecorView();
        assertTrue(((android.widget.TextView) r2.findViewWithTag("profile_id")).getText().toString().contains("acct123abc"));
        assertNull("signed in: no sign-in buttons", r2.findViewWithTag("profile_signin"));
        UiTest.save(r2, 2340, 1080, "profile_signed.png");
        assertNull("sign out lives in Settings", r2.findViewWithTag("profile_sign_out"));
        Session.logout(p); assertFalse("signed out", Session.hasAccount(p)); assertTrue("welcome flag kept", Session.welcomed(p));
    }

    @Test public void forgotPasswordIsVisiblyUnavailableUntilMailWorks() throws Exception {
        android.content.Context p = RuntimeEnvironment.getApplication();
        Session.setWelcomed(p);
        ProfileActivity a = Robolectric.buildActivity(ProfileActivity.class).setup().get();
        View root = a.getWindow().getDecorView();
        root.findViewWithTag("profile_signin").performClick();
        assertNotNull("forgot link is drawn", root.findViewWithTag("profile_forgot"));
        assertNotNull("and says it is not available", root.findViewWithTag("profile_forgot_na"));
        root.findViewWithTag("profile_forgot").performClick();
        assertNull("click does not open the reset form while mail is unavailable", root.findViewWithTag("profile_send_code"));
        UiTest.save(root, 2340, 1080, "profile_forgot_na.png");
    }
}
