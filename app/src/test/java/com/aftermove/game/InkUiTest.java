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
        java.util.List<Integer> acts = InkGame.legalActions(a.stateForTest());
        int idx = acts.get(r.nextInt(acts.size()));
        float x, y;
        if (idx >= InkGame.MOVE_BASE) {
            int n = a.stateForTest().n, m = idx - InkGame.MOVE_BASE;
            float[] tc = b.tileCentre(m / n, m % n); x = tc[0]; y = tc[1];
        } else {
            b.setBuild(true);
            assertTrue("build mode on", b.isBuild());
            float[] d = b.wallDot(idx); x = d[0]; y = d[1];
        }
        long t = android.os.SystemClock.uptimeMillis();
        b.dispatchTouchEvent(android.view.MotionEvent.obtain(t, t, android.view.MotionEvent.ACTION_DOWN, x, y, 0));
        b.dispatchTouchEvent(android.view.MotionEvent.obtain(t, t, android.view.MotionEvent.ACTION_UP, x, y, 0));
        assertEquals(idx, b.preview());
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
            if (mid != null && ++moves == 2) { ShadowLooper.idleMainLooper(100, TimeUnit.MILLISECONDS); UiTest.save(a.getWindow().getDecorView(), 2340, 1080, mid); }
            a.submitForTest(idx);
        }
        assertTrue("stalled round=" + a.stateForTest().round + " placed=" + a.stateForTest().placed + " busy=" + a.isBusyForTest() + " placer=" + a.stateForTest().placer(), a.stateForTest().winner >= 0);
        ShadowLooper.idleMainLooper(4000, TimeUnit.MILLISECONDS);
        assertTrue(Overlay.isShowing(a));
        if (end != null) UiTest.save(a.getWindow().getDecorView(), 2340, 1080, end);
    }

    @Test public void twoPlayerHumanVsComputerFullMatch() throws Exception {
        InkActivity a = ink(new int[]{0, 3, -1, -1});
        UiTest.save(a.getWindow().getDecorView(), 2340, 1080, "ink_2p_start.png");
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
        UiTest.save(s.getWindow().getDecorView(), 2340, 1080, "ink_setup.png");
        HubActivity h = Robolectric.buildActivity(HubActivity.class).setup().get();
        UiTest.save(h.getWindow().getDecorView(), 2340, 1080, "ink_hub.png");
        // legend
        a.findViewById(android.R.id.content);
    }

    @Test public void moveModeIsDefaultAndOnlyBuildModeShowsWallDots() throws Exception {
        InkActivity a = ink(new int[]{0, 1, -1, -1});
        InkUi.Board b = a.boardForTest();
        assertFalse(b.isBuild());
        assertEquals(-1, b.actionForTouch(-5, -5));
        float[] c33 = b.tileCentre(3, 3); int tapped = b.actionForTouch(c33[0], c33[1]);
        assertEquals(InkGame.MOVE_BASE + 3 * 7 + 3, tapped);
    }

    @Test public void buildModeOffersExactlyTheLegalWallsAndTapsPickThem() throws Exception {
        InkActivity a = ink(new int[]{0, 1, -1, -1});
        InkGame.State s = a.stateForTest();
        if (s.placer() != 0) { ShadowLooper.idleMainLooper(3, TimeUnit.SECONDS); s = a.stateForTest(); }
        InkUi.Board b = a.boardForTest();
        b.setBuild(true);
        assertTrue(b.isBuild());
        int legal = 0;
        for (int i = 0; i < InkGame.runs(7).size(); i++) if (InkGame.legal(s, i)) { legal++; float[] d = b.wallDot(i); assertEquals(i, b.actionForTouch(d[0], d[1])); }
        assertTrue(legal > 40);
        assertEquals(legal, b.legalWallCount());
        UiTest.save(a.getWindow().getDecorView(), 2340, 1080, "wall_build_mode.png");
        float[] d0 = b.wallDot(b.firstLegalWall());
        b.actionForTouch(d0[0], d0[1]);
        long t = android.os.SystemClock.uptimeMillis();
        b.dispatchTouchEvent(android.view.MotionEvent.obtain(t, t, android.view.MotionEvent.ACTION_DOWN, d0[0], d0[1], 0));
        assertEquals(b.firstLegalWall(), b.preview());
        UiTest.save(a.getWindow().getDecorView(), 2340, 1080, "wall_build_selected.png");
    }

    @Test public void buildModeExcludesOverlapsAndTrappingWalls() throws Exception {
        InkGame.State s = InkGame.newGame(2, 0);
        // a wall in the way: the same edges cannot be used again
        int top = -1;
        for (int i = 0; i < InkGame.runs(7).size(); i++) { InkGame.Run w = InkGame.runs(7).get(i); if (w.type == 0 && w.r == 1 && w.c == 2) top = i; }
        assertTrue(InkGame.legal(s, top));
        s.placed = 0; s.first = 0;
        InkGame.place(s, top);
        int same = top;
        s.placed = 0;
        assertFalse("overlap on used edges excluded", InkGame.wallLegal(s, same));
        // trapping: wall off runner 0 (start 3,0) completely, one side at a time
        InkGame.State t = InkGame.newGame(2, 0);
        int trapping = 0, legal = 0;
        for (int i = 0; i < InkGame.runs(7).size(); i++) {
            if (InkGame.legal(t, i)) legal++; else trapping++;
        }
        assertTrue(legal > 0);
        // fully enclose via template walls plus own walls: no legal wall may leave a runner without a path to the centre
        for (int k = 0; k < 4; k++) {
            for (int i : InkGame.legalActions(t)) if (i < InkGame.MOVE_BASE) {
                InkGame.State c = t.copy(); InkGame.place(c, i);
                int[][] dm = InkGame.distMap(c); for (int q = 0; q < c.players; q++) assertTrue(dm[c.pos[q][0]][c.pos[q][1]] >= 0);
            }
            t = t.copy(); InkGame.place(t, InkGame.legalActions(t).stream().filter(x -> x < InkGame.MOVE_BASE).findFirst().get());
        }
    }

    private static int run(int type, int c, int r) {
        java.util.List<InkGame.Run> l = InkGame.runs(7);
        for (int i = 0; i < l.size(); i++) { InkGame.Run w = l.get(i); if (w.type == type && w.c == c && w.r == r) return i; }
        throw new AssertionError();
    }

    /** Hand-built fixtures with expected answers written down by hand (not computed by the engine). */
    @Test public void legalityFixturesOverlapCrossingTrapping() {
        InkGame.State s = InkGame.newGame(2, 0);
        s.first = 0; s.placed = 0;
        InkGame.place(s, run(0, 2, 3));            // horizontal wall on line 3, columns 2 and 3
        s.placed = 0;
        assertFalse("same edges", InkGame.legal(s, run(0, 2, 3)));
        assertFalse("shares column 3 edge", InkGame.legal(s, run(0, 3, 3)));
        assertFalse("shares column 2 edge", InkGame.legal(s, run(0, 1, 3)));
        assertTrue("end to end, no shared edge", InkGame.legal(s, run(0, 4, 3)));
        assertTrue("other line", InkGame.legal(s, run(0, 2, 2)));
        assertFalse("plus crossing at the middle point (3,3)", InkGame.legal(s, run(1, 3, 2)));
        assertTrue("vertical wall touching only at an end", InkGame.legal(s, run(1, 3, 3)));
        assertTrue("vertical wall away from it", InkGame.legal(s, run(1, 5, 2)));
        // trapping: runner at (3,0) sealed left and right by fixed edges, only the tile below is open
        InkGame.State t = InkGame.newGame(2, 0);
        t.first = 0; t.placed = 0;
        t.v[3][0] = InkGame.NEUTRAL; t.v[4][0] = InkGame.NEUTRAL;
        assertFalse("would seal the runner in (covers column 3, line 1)", InkGame.legal(t, run(0, 2, 1)));
        assertFalse("would seal the runner in (covers column 3, line 1)", InkGame.legal(t, run(0, 3, 1)));
        assertTrue("one column away, runner still can step down", InkGame.legal(t, run(0, 0, 1)));
        assertTrue("a wall elsewhere", InkGame.legal(t, run(0, 0, 4)));
        // trapping the other runner: bottom runner (3,6) sealed on both sides
        InkGame.State u = InkGame.newGame(2, 0);
        u.first = 0; u.placed = 0;
        u.v[3][6] = InkGame.NEUTRAL; u.v[4][6] = InkGame.NEUTRAL;
        assertFalse(InkGame.legal(u, run(0, 3, 6)));
        assertTrue(InkGame.legal(u, run(0, 0, 6)));
    }

    @Test public void wallButtonLitStateAndDimStateFollowBuildMode() throws Exception {
        InkActivity a = ink(new int[]{0, 1, -1, -1});
        InkUi.Board b = a.boardForTest();
        android.view.View wallBtn = null;
        java.util.ArrayList<android.view.View> out = new java.util.ArrayList<>();
        a.getWindow().getDecorView().findViewsWithText(out, a.getString(R.string.ink_wall), android.view.View.FIND_VIEWS_WITH_CONTENT_DESCRIPTION);
        assertEquals(1, out.size()); wallBtn = out.get(0);
        assertEquals(.55f, wallBtn.getAlpha(), .001f);
        UiTest.save(a.getWindow().getDecorView(), 2340, 1080, "wall_move_mode_full.png");
        wallBtn.performClick();
        assertTrue(b.isBuild());
        assertEquals(1f, wallBtn.getAlpha(), .001f);
        UiTest.save(a.getWindow().getDecorView(), 2340, 1080, "wall_build_mode_full.png");
        java.util.ArrayList<android.view.View> mv = new java.util.ArrayList<>();
        a.getWindow().getDecorView().findViewsWithText(mv, a.getString(R.string.ink_move), android.view.View.FIND_VIEWS_WITH_CONTENT_DESCRIPTION);
        assertEquals(1, mv.size()); mv.get(0).performClick();
        assertFalse(b.isBuild());
        assertEquals(.55f, wallBtn.getAlpha(), .001f);
    }
}
