package com.aftermove.game;

import static org.junit.Assert.*;
import android.app.Application;
import android.content.Intent;
import android.view.View;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

/** Simulation only (Robolectric, not on a device): the Delete account button on the signed-in Profile page and its confirm dialog. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "w360dp-h780dp-xxhdpi")
public class ProfileDeleteTest {
    @Test public void deleteButtonAndConfirm() throws Exception {
        Application a = RuntimeEnvironment.getApplication(); Wallet.reset(a);
        for (String l : new String[]{"en", "ar"}) {
            Lang.set(a, l); Session.reset(a); Session.setAccount(a, "acct-test-1234");
            ProfileActivity p = Robolectric.buildActivity(ProfileActivity.class, new Intent().putExtra("account", true)).setup().get();
            ShadowLooper.idleMainLooper();
            View root = p.getWindow().getDecorView();
            View del = root.findViewWithTag("profile_delete");
            assertNotNull("delete button missing (" + l + ")", del);
            UiTest.save(root, 2340, 1080, "profile_delete_" + l + ".png");
            del.performClick(); ShadowLooper.idleMainLooper();
            assertTrue("confirm dialog not shown", Overlay.isShowing(p));
            UiTest.save(root, 2340, 1080, "profile_delete_confirm_" + l + ".png");
        }
    }
}
