package com.aftermove.game;

import static org.junit.Assert.*;
import android.content.Context;
import android.view.View;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.shadows.ShadowLooper;

/** Simulation only (Robolectric, not on a device): the daily page against a fake server. */
@RunWith(RobolectricTestRunner.class)
public class DailyActivityTest {
    private Context c; private boolean claimed = false; private int posts = 0;
    private static final String STATE = "{\"state\":{\"coins\":900,\"diamonds\":3}}";
    private String daily() {
        return "{\"day\":1,\"streak\":" + (claimed ? 3 : 2) + ",\"claimed\":" + claimed + ",\"nextCoins\":80,\"ladder\":[50,60,80,100,120,150,250],"
            + "\"tasks\":[{\"id\":\"play1\",\"need\":1,\"have\":1,\"coins\":30,\"claimed\":false},{\"id\":\"play3\",\"need\":3,\"have\":1,\"coins\":60,\"claimed\":false},{\"id\":\"win1\",\"need\":1,\"have\":0,\"coins\":50,\"claimed\":false}],"
            + "\"season\":{\"month\":1,\"points\":120,\"tiers\":[{\"pts\":1500,\"coins\":4000},{\"pts\":600,\"coins\":1500},{\"pts\":200,\"coins\":500}],\"endsInDays\":3,\"prevReward\":500}}";
    }
    @Before public void setUp() {
        c = RuntimeEnvironment.getApplication(); Wallet.reset(c);
        DailyActivity.testApi = new AccountSync.Api() {
            public String get(String p) { return p.equals("/acct/state") ? STATE : daily(); }
            public String post(String p, String b) { posts++; if (p.equals("/acct/daily/claim")) claimed = true; return "{\"ok\":true,\"coins\":80}"; }
        };
    }
    @After public void tearDown() { DailyActivity.testApi = null; }
    private void settle() { for (int i = 0; i < 40; i++) { try { Thread.sleep(25); } catch (Exception e) { } ShadowLooper.idleMainLooper(); } }

    @Test public void showsLadderTasksSeasonAndClaimUpdatesBalance() {
        DailyActivity a = Robolectric.buildActivity(DailyActivity.class).setup().get(); settle();
        View root = a.getWindow().getDecorView();
        assertNotNull(root.findViewWithTag("ladder")); assertNotNull(root.findViewWithTag("ladder_6"));
        assertNotNull(root.findViewWithTag("task_win1")); assertNotNull(root.findViewWithTag("season_title"));
        assertNotNull("last season reward offered", root.findViewWithTag("season_claim"));
        View go = root.findViewWithTag("daily_claim"); assertTrue(go.hasOnClickListeners());
        go.performClick(); settle();
        assertEquals(1, posts); assertEquals(900, Wallet.coins(c));
        assertFalse(a.getWindow().getDecorView().findViewWithTag("daily_claim").hasOnClickListeners());
        assertFalse("not done task has no click", a.getWindow().getDecorView().findViewWithTag("task_btn_play3").hasOnClickListeners());
        assertEquals("progress", a.getWindow().getDecorView().findViewWithTag("task_btn_play3").getContentDescription().toString());
        assertEquals("claim", a.getWindow().getDecorView().findViewWithTag("task_btn_play1").getContentDescription().toString());
        assertTrue(a.getWindow().getDecorView().findViewWithTag("task_btn_play1").hasOnClickListeners());
    }
    @Test public void offlineShowsMessage() {
        DailyActivity.testApi = new AccountSync.Api() { public String get(String p) { return null; } public String post(String p, String b) { return null; } };
        DailyActivity a = Robolectric.buildActivity(DailyActivity.class).setup().get(); settle();
        assertNotNull(a.getWindow().getDecorView().findViewWithTag("daily_offline"));
    }
}
