package com.aftermove.game;

import static org.junit.Assert.*;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

/** Guest and cloud state in a build with no backend: everything says so, nothing claims to be saved online. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "w891dp-h411dp-notnight-xxhdpi")
public class CloudStateTest {
    private android.content.Context app() { android.content.Context a = RuntimeEnvironment.getApplication(); Wallet.reset(a); Points.reset(a); Lang.set(a, "en"); return a; }

    @Test public void guestByDefaultAndNoCloud() {
        android.content.Context a = app();
        assertTrue(Session.isGuest(a));
        assertFalse(Session.signInAvailable());
        assertEquals(CloudSync.Status.NOT_CONNECTED, CloudSync.status(a));
        assertFalse(CloudSync.savedToCloud(a));
    }
    @Test public void walletChangesGoToOutboxOncePerId() {
        android.content.Context a = app();
        assertEquals(0, CloudSync.pending(a));
        assertTrue(Wallet.addCoins(a, "t1", 50));
        assertFalse(Wallet.addCoins(a, "t1", 50));
        assertTrue(Wallet.spendCoins(a, "t2", 20));
        assertFalse(Wallet.spendCoins(a, "t3", 999));
        assertEquals(2, CloudSync.pending(a));
        assertEquals(30, Wallet.coins(a));
        assertFalse(CloudSync.savedToCloud(a));
    }
    @Test public void accountOnlyFeatureIsBlockedForGuestWithTruthfulMessage() throws Exception {
        HubActivity h = Robolectric.buildActivity(HubActivity.class).setup().get();
        final boolean[] ran = {false};
        Session.requireAccount(h, R.string.board_title, () -> ran[0] = true);
        assertFalse(ran[0]);
        android.app.AlertDialog d = (android.app.AlertDialog) org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog();
        assertNotNull(d);
        UiTest.save(d.getWindow().getDecorView(), 2340, 1080, "cloud_guest_dialog.png");
        Session.setAccount(h, "acct-from-verified-backend");
        Session.requireAccount(h, R.string.board_title, () -> ran[0] = true);
        assertTrue(ran[0]);
    }
    @Test public void morePageAndSplashRender() throws Exception {
        android.content.Context a = app();
        HubActivity h = Robolectric.buildActivity(HubActivity.class).setup().get();
        h.getWindow().getDecorView().findViewWithTag("nav_more").performClick();
        org.robolectric.shadows.ShadowLooper.idleMainLooper(100, java.util.concurrent.TimeUnit.MILLISECONDS);
        UiTest.save(h.getWindow().getDecorView(), 2340, 1080, "cloud_more.png");
        SplashView v = new SplashView(a, "Waimzel"); v.setTime(1300);
        UiTest.save(v, 2340, 1080, "cloud_splash.png");
    }
}
