package com.aftermove.game;

import android.content.Intent;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

/** Renders the Wall War entry, room and game screens in landscape. Simulated render (Robolectric), not a device. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "w891dp-h411dp-notnight-xxhdpi")
public class WallWarProofTest {
    private android.content.Context app() {
        android.content.Context app = RuntimeEnvironment.getApplication();
        Points.reset(app); Wallet.reset(app); Lang.set(app, "en");
        return app;
    }
    @Test public void entry() throws Exception {
        app();
        WallWarEntryActivity a = Robolectric.buildActivity(WallWarEntryActivity.class).setup().get();
        UiTest.save(a.getWindow().getDecorView(), 2340, 1080, "ww_entry.png");
    }
    @Test public void lobby() throws Exception {
        LobbyActivity a = Robolectric.buildActivity(LobbyActivity.class, new Intent(app(), LobbyActivity.class)
            .putExtra(LobbyActivity.EXTRA_SEATS, new int[]{0, 2, 2, -1}).putExtra(LobbyActivity.EXTRA_TEMPLATE, 0)).setup().get();
        UiTest.save(a.getWindow().getDecorView(), 2340, 1080, "ww_lobby.png");
    }
    @Test public void game() throws Exception {
        InkActivity a = Robolectric.buildActivity(InkActivity.class, new Intent(app(), InkActivity.class)
            .putExtra(InkActivity.EXTRA_SEATS, new int[]{0, 2, 2, -1}).putExtra(InkActivity.EXTRA_TEMPLATE, 0)).setup().get();
        UiTest.save(a.getWindow().getDecorView(), 2340, 1080, "ww_game.png");
    }

    /** Faces: every pawn looks at the star from where it stands; a pawn next to the star looks sideways at it. */
    @Test public void facing() throws Exception {
        InkActivity a = Robolectric.buildActivity(InkActivity.class, new Intent(app(), InkActivity.class)
            .putExtra(InkActivity.EXTRA_SEATS, new int[]{0, 0, 0, 0}).putExtra(InkActivity.EXTRA_TEMPLATE, 0)).setup().get();
        InkGame.State s = a.stateForTest();
        int ce = InkGame.centre(s.n);
        int[][] spots = {{ce - 1, ce}, {ce + 1, ce}, {ce, ce - 2}, {ce - 3, ce + 3}};
        for (int p = 0; p < 4 && p < s.players; p++) { s.pos[p][0] = spots[p][0]; s.pos[p][1] = spots[p][1]; }
        a.boardForTest().setState(s);
        UiTest.save(a.getWindow().getDecorView(), 2340, 1080, "ww_facing.png");
    }
    /** Far-side targets: a finger 20dp off a far legal tile still picks it; a far wall dot is hit within a finger. */
    @Test public void farTargets() throws Exception {
        InkActivity a = Robolectric.buildActivity(InkActivity.class, new Intent(app(), InkActivity.class)
            .putExtra(InkActivity.EXTRA_SEATS, new int[]{0, 0, -1, -1}).putExtra(InkActivity.EXTRA_TEMPLATE, 0)).setup().get();
        InkUi.Board b = a.boardForTest(); InkGame.State s = a.stateForTest();
        float d = a.getResources().getDisplayMetrics().density;
        java.util.List<Integer> mv = InkGame.moves(s, s.placer());
        int far = mv.get(0); for (int m : mv) if (m % s.n < far % s.n) far = m;
        float[] q = b.tileCentre(far / s.n, far % s.n);
        org.junit.Assert.assertEquals(InkGame.MOVE_BASE + far, b.actionForTouch(q[0] + 12 * d, q[1] - 8 * d));
        b.setBuild(true);
        int w = b.firstLegalWall(); float[] dot = b.wallDot(w);
        org.junit.Assert.assertEquals(w, b.actionForTouch(dot[0] + 3 * d, dot[1] + 2 * d));
    }
}
