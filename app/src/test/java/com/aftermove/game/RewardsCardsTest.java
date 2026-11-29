package com.aftermove.game;

import android.view.View;
import android.view.ViewGroup;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

/** Rewards shows packs, then the Invite card last before the ad card; Daily, Tasks and Weekly board cards are gone, their screens still open from Home. Simulation only (Robolectric, not on a device). */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w780dp-h360dp-xxhdpi")
public class RewardsCardsTest {
    private void check(String lang) {
        Lang.set(RuntimeEnvironment.getApplication(), lang);
        RewardsActivity r = Robolectric.buildActivity(RewardsActivity.class).setup().get();
        View root = r.findViewById(android.R.id.content);
        assertNull(root.findViewWithTag("daily_card")); assertNull(root.findViewWithTag("tasks_card_entry")); assertNull(root.findViewWithTag("board_card_entry"));
        ViewGroup row = (ViewGroup) ((ViewGroup) root.findViewWithTag("offers")).getChildAt(0);
        int n = row.getChildCount(); assertTrue(n >= 3);
        assertEquals("invite is second to last", "invite_card_entry", String.valueOf(row.getChildAt(n - 2).getTag()));
    }
    @Test public void english() { check("en"); }
    @Test public void arabic() { check("ar"); }
    @Test public void homeStillOpensDailyTasksBoard() {
        Lang.set(RuntimeEnvironment.getApplication(), "en");
        HubActivity h = Robolectric.buildActivity(HubActivity.class).setup().get();
        View root = h.findViewById(android.R.id.content);
        assertNotNull(root.findViewWithTag("daily_btn")); assertNotNull(root.findViewWithTag("tasks_btn")); assertNotNull(root.findViewWithTag("nav_board"));
    }
}
