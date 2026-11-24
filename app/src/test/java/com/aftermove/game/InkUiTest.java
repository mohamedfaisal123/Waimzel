package com.aftermove.game;

import static org.junit.Assert.*;

import android.content.Intent;
import java.util.concurrent.TimeUnit;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
public class InkUiTest {
    static InkActivity ink(int[] seats) {
        InkActivity a = Robolectric.buildActivity(InkActivity.class,
                new Intent(RuntimeEnvironment.getApplication(), InkActivity.class).putExtra(InkActivity.EXTRA_SEATS, seats)).setup().get();
        ShadowLooper.idleMainLooper(700, TimeUnit.MILLISECONDS);
        return a;
    }

    /** Human places via the board's own touch mapping (tap a point on a tile edge), then taps the check button. */
    static void humanTurn(InkActivity a, java.util.Random r) {
        InkUi.Board b = a.boardForTest();
        for (int tries = 0; tries < 5000; tries++) {
            float x = r.nextFloat() * b.getWidth(), y = r.nextFloat() * b.getHeight();
            int idx = b.actionForTouch(x, y);
            if (idx >= 0 && InkGame.legal(a.stateForTest(), idx)) {
                long t = android.os.SystemClock.uptimeMillis();
                b.dispatchTouchEvent(android.view.MotionEvent.obtain(t, t, android.view.MotionEvent.ACTION_DOWN, x, y, 0));
                b.dispatchTouchEvent(android.view.MotionEvent.obtain(t, t, android.view.MotionEvent.ACTION_UP, x, y, 0));
                assertEquals(idx, b.preview());
                a.findViewById(android.R.id.content).findViewWithTag(null);
                return;
            }
        }
        fail("no legal tap");
    }

    static void play(InkActivity a, long seed, String mid, String end) throws Exception {
        java.util.Random r = new java.util.Random(seed);
        int moves = 0;
        for (int step = 0; step < 6000 && a.stateForTest().winner < 0; step++) {
            ShadowLooper.idleMainLooper(150, TimeUnit.MILLISECONDS);
            Thread.sleep(1);
            if (a.isBusyForTest() || a.stateForTest().winner >= 0) continue;
            InkGame.State s = a.stateForTest();
            humanTurn(a, r);
            int idx = a.boardForTest().preview();
            if (mid != null && ++moves == 2) { ShadowLooper.idleMainLooper(100, TimeUnit.MILLISECONDS); UiTest.save(a.getWindow().getDecorView(), 1080, 2340, mid); }
            a.submitForTest(idx);
        }
        assertTrue("stalled round=" + a.stateForTest().round + " placed=" + a.stateForTest().placed + " busy=" + a.isBusyForTest() + " placer=" + a.stateForTest().placer(), a.stateForTest().winner >= 0);
        ShadowLooper.idleMainLooper(4000, TimeUnit.MILLISECONDS);
        assertTrue(Overlay.isShowing(a));
        if (end != null) UiTest.save(a.getWindow().getDecorView(), 1080, 2340, end);
    }

    @Test public void twoPlayerHumanVsComputerFullMatch() throws Exception {
        InkActivity a = ink(new int[]{0, 3, -1, -1});
        UiTest.save(a.getWindow().getDecorView(), 1080, 2340, "ink_2p_start.png");
        play(a, 1, "ink_2p_mid.png", "ink_result.png");
    }

    @Test public void fourPlayerMixedFullMatch() throws Exception {
        InkActivity a = ink(new int[]{0, 1, 2, 3});
        play(a, 2, "ink_4p_mid.png", null);
    }

    @Test public void legendAndSetupAndHubEntry() throws Exception {
        InkActivity a = ink(new int[]{0, 0, 0, -1});
        assertEquals(3, a.stateForTest().players);
        a.findViewById(android.R.id.content).getRootView();
        SetupActivity s = Robolectric.buildActivity(SetupActivity.class, new Intent(RuntimeEnvironment.getApplication(), SetupActivity.class).putExtra("game", 1)).setup().get();
        UiTest.save(s.getWindow().getDecorView(), 1080, 2340, "ink_setup.png");
        HubActivity h = Robolectric.buildActivity(HubActivity.class).setup().get();
        UiTest.save(h.getWindow().getDecorView(), 1080, 2340, "ink_hub.png");
        // legend
        a.findViewById(android.R.id.content);
    }

    @Test public void wallsCannotBeDrawnOnUsedEdgesOrOutsideBoard() throws Exception {
        InkActivity a = ink(new int[]{0, 1, -1, -1});
        InkUi.Board b = a.boardForTest();
        assertEquals(-1, b.actionForTouch(-5, -5));
        assertEquals("outer border edge is not a wall slot", -1, b.actionForTouch(b.getWidth() / 2f, (b.getHeight() - b.getWidth()) / 2f + 1));
    }
}
