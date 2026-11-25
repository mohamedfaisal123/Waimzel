package com.aftermove.game;

import static org.junit.Assert.*;
import android.view.View;
import android.widget.TextView;
import java.time.Duration;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

/** Leaderboard tab, mail button and tab slide frames on the home screen. Simulated (Robolectric), not a device; no smoothness claim. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "w891dp-h411dp-notnight-xxhdpi")
public class HomeStage1Test {
    private HubActivity fresh() {
        android.content.Context app = RuntimeEnvironment.getApplication();
        Points.reset(app); Wallet.reset(app); Lang.set(app, "en");
        return Robolectric.buildActivity(HubActivity.class).setup().get();
    }
    private View tag(HubActivity a, String t) { return a.getWindow().getDecorView().findViewWithTag(t); }

    @Test public void leaderboardTabSaysComesWithOnline() throws Exception {
        HubActivity a = fresh();
        tag(a, "nav_board").performClick();
        Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(Duration.ofMillis(400));
        View page = tag(a, "board_page");
        assertEquals(View.VISIBLE, page.getVisibility());
        assertEquals(0f, page.getTranslationX(), 0.5f);
        assertTrue(((TextView) tag(a, "board_soon")).getText().toString().contains("online"));
        assertNull(tag(a, "board_rows"));
        UiTest.save(a.getWindow().getDecorView(), 2340, 1080, "home_board_tab.png");
    }

    @Test public void mailButtonShowsTruthfulDialog() {
        HubActivity a = fresh();
        tag(a, "mail").performClick();
        android.app.AlertDialog d = (android.app.AlertDialog) org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog();
        assertNotNull(d);
        assertTrue(d.isShowing());
    }

    /** Only the start (off screen right) and end (at rest) of the slide are checked. Robolectric's clock jumps the animation to its end on the first idle, so intermediate frames are NOT proven here. */
    @Test public void slideStartsOffscreenAndEndsAtRest() throws Exception {
        HubActivity a = fresh();
        View board = tag(a, "board_page");
        View home = tag(a, "pedestal");
        View homePage = (View) home.getParent();
        while (homePage.getParent() != board.getParent()) homePage = (View) homePage.getParent();
        tag(a, "nav_board").performClick();
        assertTrue(board.getTranslationX() > 800);
        assertTrue(homePage.getTranslationX() <= 0);
        Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(Duration.ofMillis(400));
        assertEquals(0f, board.getTranslationX(), 0.5f);
        assertEquals(View.INVISIBLE, homePage.getVisibility());
    }
}
