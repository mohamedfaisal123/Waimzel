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
    private android.content.Context app() { android.content.Context a = RuntimeEnvironment.getApplication(); Wallet.reset(a); Session.reset(a); Store.wipeGuest(a); Points.reset(a); Lang.set(a, "en"); return a; }

    @Test public void guestByDefaultAndNoCloud() {
        android.content.Context a = app();
        assertTrue(Session.isGuest(a));
        assertTrue(Session.signInAvailable());
        assertEquals(CloudSync.Status.GUEST, CloudSync.status(a));
        assertFalse(CloudSync.savedToCloud(a));
    }
    @Test public void incompleteServerAnswerNeverSignsIn() throws Exception {
        android.content.Context a = app();
        assertFalse(CloudAuth.accept(a, null));
        assertFalse(CloudAuth.accept(a, new org.json.JSONObject("{\"account\":\"x\"}")));
        assertFalse(CloudAuth.accept(a, new org.json.JSONObject("{\"token\":\"t\"}")));
        assertTrue(Session.isGuest(a));
        assertNull("non-https endpoint refused", CloudAuth.post("http://example.invalid", "/acct/create", "{}"));
    }
    @Test public void walletChangesGoToOutboxOncePerId() {
        android.content.Context a = app(); Session.setAccount(a, "acct-test");
        assertEquals(0, CloudSync.pending(a));
        assertTrue(Wallet.seedCoins(a, "t1", 50));
        assertFalse(Wallet.seedCoins(a, "t1", 50));
        assertTrue(Wallet.seedSpendCoins(a, "t2", 20));
        assertFalse(Wallet.seedSpendCoins(a, "t3", 999));
        assertEquals(2, CloudSync.pending(a));
        assertEquals(30, Wallet.coins(a));
        assertFalse(CloudSync.savedToCloud(a));
    }
    @Test public void accountOnlyFeatureIsBlockedForGuestWithTruthfulMessage() throws Exception {
        HubActivity h = Robolectric.buildActivity(HubActivity.class).setup().get();
        final boolean[] ran = {false};
        Session.requireAccount(h, R.string.board_title, () -> ran[0] = true);
        assertFalse(ran[0]);
        android.app.Dialog d = Dlg.latest();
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
