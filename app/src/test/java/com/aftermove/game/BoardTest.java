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

/** Weekly leaderboard page, simulation only (Robolectric, not on a device). */
@RunWith(RobolectricTestRunner.class)
public class BoardTest {
    @Test public void showsRowsAndMyRank() throws Exception {
        android.content.Context c = RuntimeEnvironment.getApplication(); Lang.set(c, "en"); Wallet.reset(c);
        BoardActivity.testApi = new AccountSync.Api() {
            public String get(String p) { return "{\"top\":[{\"rank\":1,\"code\":\"AAA1111\",\"points\":90,\"me\":false},{\"rank\":2,\"code\":\"BBB2222\",\"points\":40,\"me\":true}],\"me\":{\"code\":\"BBB2222\",\"rank\":2,\"points\":40}}"; }
            public String post(String p, String b) { return null; } };
        try {
            BoardActivity a = Robolectric.buildActivity(BoardActivity.class).setup().get();
            View root = a.findViewById(android.R.id.content);
            for (int k = 0; k < 40 && root.findViewWithTag("board_row_2") == null; k++) { Thread.sleep(50); ShadowLooper.idleMainLooper(); }
            assertNotNull(root.findViewWithTag("board_row_1")); assertNotNull(root.findViewWithTag("board_row_2"));
            assertTrue(((TextView) root.findViewWithTag("board_me")).getText().toString().contains("rank 2"));
        } finally { BoardActivity.testApi = null; }
    }
}
