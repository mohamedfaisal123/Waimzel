package com.aftermove.game;

import static org.junit.Assert.*;
import android.view.View;
import android.widget.TextView;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.shadows.ShadowLooper;

/** Invite page, simulation only (Robolectric, not on a device): shows the server's code, says rewards are off while they are 0. */
@RunWith(RobolectricTestRunner.class)
public class InviteTest {
    private int haveVis(boolean can) throws Exception {
        android.content.Context c = RuntimeEnvironment.getApplication(); Lang.set(c, "en"); Wallet.reset(c);
        InviteActivity.testApi = new AccountSync.Api() {
            public String get(String p) { return "{\"code\":\"ABC2345\",\"canRedeem\":" + can + ",\"joined\":0}"; }
            public String post(String p, String b) { return "{\"ok\":true}"; } };
        try {
            InviteActivity a = Robolectric.buildActivity(InviteActivity.class).setup().get();
            View root = a.findViewById(android.R.id.content);
            for (int k = 0; k < 40 && !"ABC2345".contentEquals(((TextView) root.findViewWithTag("invite_code")).getText()); k++) { Thread.sleep(50); ShadowLooper.idleMainLooper(); }
            return root.findViewWithTag("invite_have").getVisibility();
        } finally { InviteActivity.testApi = null; }
    }
    /** The server says if the code window (48 h from account creation) is open; the button follows it. */
    @Test public void haveCodeButtonFollowsServer() throws Exception {
        assertEquals(View.VISIBLE, haveVis(true)); assertEquals(View.GONE, haveVis(false));
    }
    @Test public void showsCodeAndNoRewardNotice() throws Exception {
        android.content.Context c = RuntimeEnvironment.getApplication(); Lang.set(c, "en"); Wallet.reset(c);
        InviteActivity.testApi = new AccountSync.Api() {
            public String get(String p) { return "{\"code\":\"ABC2345\",\"canRedeem\":true,\"joined\":2,\"reward\":{\"inviter\":0,\"invitee\":0}}"; }
            public String post(String p, String b) { return "{\"ok\":true,\"paid\":0}"; } };
        try {
            InviteActivity a = Robolectric.buildActivity(InviteActivity.class).setup().get();
            View root = a.findViewById(android.R.id.content);
            for (int k = 0; k < 40 && !"ABC2345".contentEquals(((TextView) root.findViewWithTag("invite_code")).getText()); k++) { Thread.sleep(50); ShadowLooper.idleMainLooper(); }
            assertEquals("ABC2345", ((TextView) root.findViewWithTag("invite_code")).getText().toString());
            String info = ((TextView) root.findViewWithTag("invite_info")).getText().toString();
            assertTrue(info, info.contains("2") && info.contains("not active"));
            assertNotNull(root.findViewWithTag("invite_share")); assertNotNull(root.findViewWithTag("invite_have"));
        } finally { InviteActivity.testApi = null; }
    }
}
