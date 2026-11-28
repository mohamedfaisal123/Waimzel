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

    @Test public void showsPrizesAndClaimsOnce() throws Exception {
        android.content.Context c = RuntimeEnvironment.getApplication(); Lang.set(c, "en"); Wallet.reset(c);
        final int[] posts = {0};
        BoardActivity.testApi = new AccountSync.Api() {
            public String get(String p) { if (p.equals("/acct/state")) return "{\"state\":{\"coins\":4200,\"diamonds\":31}}";
                return "{\"top\":[],\"me\":{\"code\":\"BBB2222\",\"rank\":0,\"points\":0},\"minMatches\":10,\"minOpponents\":5,\"prizes\":[{\"to\":1,\"coins\":3000,\"gems\":30},{\"to\":3,\"coins\":1200,\"gems\":12}],\"prize\":{\"rank\":1,\"coins\":3000,\"gems\":30,\"claimed\":false}}"; }
            public String post(String p, String b) { posts[0]++; return "{\"ok\":true,\"rank\":1,\"coins\":3000,\"gems\":30}"; } };
        try {
            BoardActivity a = Robolectric.buildActivity(BoardActivity.class).setup().get();
            View root = a.findViewById(android.R.id.content);
            for (int k = 0; k < 40 && root.findViewWithTag("board_claim") == null; k++) { Thread.sleep(50); ShadowLooper.idleMainLooper(); }
            assertTrue(((TextView) root.findViewWithTag("board_prizes")).getText().toString().contains("3000 coins + 30 diamonds"));
            TextView cl = root.findViewWithTag("board_claim"); assertTrue(cl.getText().toString().contains("#1"));
            cl.performClick(); cl.performClick();
            for (int k = 0; k < 40 && !cl.getText().toString().contains("You got"); k++) { Thread.sleep(50); ShadowLooper.idleMainLooper(); }
            assertTrue(cl.getText().toString().contains("3000 coins")); assertEquals(1, posts[0]);
            assertEquals(4200, Wallet.coins(c));
        } finally { BoardActivity.testApi = null; }
    }
}
