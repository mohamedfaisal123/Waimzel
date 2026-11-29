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

/** Tasks page, simulation only (Robolectric, not on a device): tabs, rewards beside each task, Claim calls the server. */
@RunWith(RobolectricTestRunner.class)
public class TasksTest {
    private static String tasks(String p, int n, int coins, int gems) {
        StringBuilder s = new StringBuilder("[");
        for (int i = 0; i < n; i++) s.append(i == 0 ? "" : ",").append("{\"slot\":" + i + ",\"type\":\"play\",\"need\":2,\"have\":" + (i == 0 ? 2 : 1) + ",\"coins\":" + coins + ",\"gems\":" + gems + ",\"state\":\"" + (i == 0 ? "claim" : i == 1 ? "claimed" : "progress") + "\"}");
        return "\"" + p + "\":{\"key\":\"k\",\"endsInDays\":1,\"tasks\":" + s + "]}";
    }
    @Test public void threeTabsShowRewardsAndClaim() throws Exception {
        android.content.Context c = RuntimeEnvironment.getApplication(); Lang.set(c, "en"); Wallet.reset(c);
        final String[] posted = new String[1];
        TasksActivity.testApi = new AccountSync.Api() {
            public String get(String p) { return p.startsWith("/acct/state") ? "{\"state\":{\"coins\":1234,\"diamonds\":7}}" : "{\"rerollsLeft\":1,\"periods\":{" + tasks("daily", 5, 120, 1) + "," + tasks("weekly", 5, 900, 8) + "," + tasks("monthly", 4, 4000, 20) + "}}"; }
            public String post(String p, String b) { posted[0] = p + b; return "{\"ok\":true,\"coins\":120,\"gems\":1}"; } };
        try {
            TasksActivity a = Robolectric.buildActivity(TasksActivity.class).setup().get();
            View root = a.findViewById(android.R.id.content);
            for (int k = 0; k < 40 && root.findViewWithTag("task_daily_4") == null; k++) { Thread.sleep(50); ShadowLooper.idleMainLooper(); }
            assertNotNull(root.findViewWithTag("task_daily_4")); assertNull(root.findViewWithTag("task_daily_5"));   // 5 daily tasks
            assertTrue(((TextView) root.findViewWithTag("task_reward_daily_0")).getText().toString().contains("120 coins") && ((TextView) root.findViewWithTag("task_reward_daily_0")).getText().toString().contains("1 gems"));
            assertEquals("Claim", root.findViewWithTag("task_btn_daily_0").getContentDescription());
            assertEquals("Claimed", root.findViewWithTag("task_btn_daily_1").getContentDescription());
            assertEquals("In progress", root.findViewWithTag("task_btn_daily_2").getContentDescription());
            root.findViewWithTag("tab_weekly").performClick(); ShadowLooper.idleMainLooper();
            assertNotNull(root.findViewWithTag("task_weekly_4")); assertTrue(((TextView) root.findViewWithTag("task_reward_weekly_0")).getText().toString().contains("900 coins"));
            root.findViewWithTag("tab_monthly").performClick(); ShadowLooper.idleMainLooper();
            assertNotNull(root.findViewWithTag("task_monthly_3")); assertNull(root.findViewWithTag("task_monthly_4"));   // 4 monthly tasks
            root.findViewWithTag("tab_daily").performClick(); ShadowLooper.idleMainLooper();
            root.findViewWithTag("task_btn_daily_0").performClick();
            for (int k = 0; k < 40 && posted[0] == null; k++) { Thread.sleep(50); ShadowLooper.idleMainLooper(); }
            assertTrue(posted[0], posted[0].startsWith("/acct/tasks/claim") && posted[0].contains("daily"));
            for (int k = 0; k < 40 && Wallet.coins(c) != 1234; k++) { Thread.sleep(50); ShadowLooper.idleMainLooper(); }
            assertEquals("balance comes from the server", 1234, Wallet.coins(c)); assertEquals(7, Wallet.diamonds(c));
        } finally { TasksActivity.testApi = null; }
    }
    @Test public void repeatedTapsOnClaimPostOnce() throws Exception {
        android.content.Context c = RuntimeEnvironment.getApplication(); Lang.set(c, "en"); Wallet.reset(c);
        final java.util.concurrent.atomic.AtomicInteger claims = new java.util.concurrent.atomic.AtomicInteger();
        TasksActivity.testApi = new AccountSync.Api() {
            public String get(String p) { return p.startsWith("/acct/state") ? "{\"state\":{\"coins\":1234,\"diamonds\":7}}" : "{\"rerollsLeft\":1,\"periods\":{" + tasks("daily", 5, 120, 1) + "," + tasks("weekly", 5, 900, 8) + "," + tasks("monthly", 4, 4000, 20) + "}}"; }
            public String post(String p, String b) { if (p.endsWith("claim")) { claims.incrementAndGet(); try { Thread.sleep(300); } catch (Exception e) { } } return "{\"ok\":true,\"coins\":120,\"gems\":1}"; } };
        try {
            TasksActivity a = Robolectric.buildActivity(TasksActivity.class).setup().get();
            View root = a.findViewById(android.R.id.content);
            for (int k = 0; k < 40 && root.findViewWithTag("task_daily_4") == null; k++) { Thread.sleep(50); ShadowLooper.idleMainLooper(); }
            View btn = root.findViewWithTag("task_btn_daily_0");
            btn.performClick(); btn.performClick(); btn.performClick();
            for (int k = 0; k < 40; k++) { Thread.sleep(50); ShadowLooper.idleMainLooper(); }
            assertEquals("three taps, one claim", 1, claims.get());
            assertTrue(((TextView) root.findViewWithTag("task_btn_daily_1")).getText().toString().startsWith("\u2713"));
        } finally { TasksActivity.testApi = null; }
    }
}
