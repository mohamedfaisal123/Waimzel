package com.aftermove.game;

import static org.junit.Assert.*;
import android.view.View;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.shadows.ShadowLooper;

/** Friends page, simulation only (Robolectric, not on a device): friends, a request with Accept, and Accept calls the server. */
@RunWith(RobolectricTestRunner.class)
public class FriendsTest {
    @Test public void listsFriendsAndRequestsAndAccepts() throws Exception {
        android.content.Context c = RuntimeEnvironment.getApplication(); Lang.set(c, "en"); Wallet.reset(c);
        final String[] posted = new String[1];
        FriendsActivity.testApi = new AccountSync.Api() {
            public String get(String p) { return "{\"mine\":\"MINE234\",\"friends\":[{\"code\":\"FRND234\"}],\"incoming\":[{\"code\":\"REQ2345\"}],\"outgoing\":[]}"; }
            public String post(String p, String b) { posted[0] = p + b; return "{\"ok\":true}"; } };
        try {
            FriendsActivity a = Robolectric.buildActivity(FriendsActivity.class).setup().get();
            View root = a.findViewById(android.R.id.content);
            for (int k = 0; k < 40 && root.findViewWithTag("fr_FRND234") == null; k++) { Thread.sleep(50); ShadowLooper.idleMainLooper(); }
            assertNotNull(root.findViewWithTag("fr_FRND234")); assertNotNull(root.findViewWithTag("req_REQ2345")); assertNotNull(root.findViewWithTag("friends_add"));
            root.findViewWithTag("req_btn0").performClick();
            for (int k = 0; k < 40 && posted[0] == null; k++) { Thread.sleep(50); ShadowLooper.idleMainLooper(); }
            assertTrue(posted[0], posted[0].startsWith("/acct/friends/accept") && posted[0].contains("REQ2345"));
        } finally { FriendsActivity.testApi = null; }
    }
}
