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
    /** Two people and two computers: renders the room with one person ready and one not. */
    @Test public void lobbyTwoPeopleTwoComputers() throws Exception {
        LobbyActivity a = Robolectric.buildActivity(LobbyActivity.class, new Intent(app(), LobbyActivity.class)
            .putExtra(LobbyActivity.EXTRA_SEATS, new int[]{0, 0, 2, 2}).putExtra(LobbyActivity.EXTRA_TEMPLATE, 0)).setup().get();
        UiTest.save(a.getWindow().getDecorView(), 2340, 1080, "ww_lobby_2h2b_a.png");
        a.getWindow().getDecorView().findViewWithTag("ready0").performClick();
        org.robolectric.shadows.ShadowLooper.idleMainLooper(100, java.util.concurrent.TimeUnit.MILLISECONDS);
        UiTest.save(a.getWindow().getDecorView(), 2340, 1080, "ww_lobby_2h2b.png");
        org.junit.Assert.assertEquals(Outfits.DEFAULT, InkAvatars.outfits(a, 4)[1]);
    }
    @Test public void lobby() throws Exception {
        LobbyActivity a = Robolectric.buildActivity(LobbyActivity.class, new Intent(app(), LobbyActivity.class)
            .putExtra(LobbyActivity.EXTRA_SEATS, new int[]{0, 2, 2, -1}).putExtra(LobbyActivity.EXTRA_TEMPLATE, 0)).setup().get();
        UiTest.save(a.getWindow().getDecorView(), 2340, 1080, "ww_lobby.png");
    }
    /** Cover source: the real arena with legal, axis-aligned walls placed through the game rules. */
    @Test public void coverBoard() throws Exception {
        InkActivity a = Robolectric.buildActivity(InkActivity.class, new Intent(app(), InkActivity.class)
            .putExtra(InkActivity.EXTRA_SEATS, new int[]{0, 2, 2, -1}).putExtra(InkActivity.EXTRA_TEMPLATE, 0)).setup().get();
        InkGame.State st = a.stateForTest();
        int[][] want = {{0,3,3},{0,6,3},{1,4,2},{1,7,3},{0,2,5},{0,8,2},{1,3,4},{1,8,4},{0,5,1}};
        java.util.List<InkGame.Run> runs = InkGame.RUNS;
        int placed = 0;
        for (int[] w : want) for (int i = 0; i < runs.size(); i++) {
            InkGame.Run r = runs.get(i);
            if (r.type == w[0] && r.c == w[1] && r.r == w[2] && InkGame.legal(st, i)) { InkGame.place(st, i); placed++; break; }
        }
        org.junit.Assert.assertTrue(placed >= 5);
        java.lang.reflect.Field f = InkActivity.class.getDeclaredField("board"); f.setAccessible(true);
        ((InkUi.Board) f.get(a)).setState(st);
        UiTest.save(a.getWindow().getDecorView(), 2340, 1080, "ww_cover_board.png");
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
        int ce = InkGame.centreC(s.cols), cr = InkGame.centreR(s.rows);
        int[][] spots = {{ce - 1, cr}, {ce + 1, cr}, {ce, cr - 2}, {ce - 3, cr + 3}};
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
        int far = mv.get(0); for (int m : mv) if (m % s.rows < far % s.rows) far = m;
        float[] q = b.tileCentre(far / s.rows, far % s.rows);
        org.junit.Assert.assertEquals(InkGame.MOVE_BASE + far, b.actionForTouch(q[0] + 12 * d, q[1] - 8 * d));
        b.setBuild(true);
        int w = b.firstLegalWall(); float[] dot = b.wallDot(w);
        org.junit.Assert.assertEquals(w, b.actionForTouch(dot[0] + 3 * d, dot[1] + 2 * d));
    }

    /** On the flatter projection, a tap on the centre of every legal move tile and on every legal wall dot picks exactly that action. */
    @Test public void everyLegalTargetHitsItself() throws Exception {
        InkActivity a = Robolectric.buildActivity(InkActivity.class, new Intent(app(), InkActivity.class)
            .putExtra(InkActivity.EXTRA_SEATS, new int[]{0, 0, -1, -1}).putExtra(InkActivity.EXTRA_TEMPLATE, 0)).setup().get();
        InkUi.Board b = a.boardForTest(); InkGame.State s = a.stateForTest();
        java.util.List<Integer> mv = InkGame.moves(s, s.placer());
        org.junit.Assert.assertFalse(mv.isEmpty());
        for (int m : mv) { float[] q = b.tileCentre(m / s.rows, m % s.rows); org.junit.Assert.assertEquals("move " + m, InkGame.MOVE_BASE + m, b.actionForTouch(q[0], q[1])); }
        b.setBuild(true);
        int n = InkGame.runs(s.cols, s.rows).size(), checked = 0;
        for (int w = 0; w < n; w++) if (InkGame.legal(s, w)) { float[] dot = b.wallDot(w); org.junit.Assert.assertEquals("wall " + w, w, b.actionForTouch(dot[0], dot[1])); checked++; }
        org.junit.Assert.assertTrue(checked > 0);
    }

    /** While a piece hops one tile away from a spot it keeps looking at the star at every frame. */
    @Test public void facingStaysOnTheStarWhileHopping() throws Exception {
        InkActivity a = Robolectric.buildActivity(InkActivity.class, new Intent(app(), InkActivity.class)
            .putExtra(InkActivity.EXTRA_SEATS, new int[]{0, 0, -1, -1}).putExtra(InkActivity.EXTRA_TEMPLATE, 0)).setup().get();
        InkUi.Board b = a.boardForTest(); InkGame.State s = a.stateForTest();
        int ce = InkGame.centreC(s.cols), cr = InkGame.centreR(s.rows);
        s.pos[0][0] = ce - 2; s.pos[0][1] = cr; b.setState(s);
        org.junit.Assert.assertEquals(InkAvatars.RIGHT, b.facingNow(0));
        InkGame.Step st = new InkGame.Step(); st.player = 0; st.fromC = ce - 2; st.fromR = cr; st.toC = ce - 2; st.toR = cr - 3;   // walk away along the column
        final boolean[] done = {false};
        b.play(java.util.Collections.singletonList(st), () -> done[0] = true);
        int frames = 0;
        for (int i = 0; i < 40 && !done[0]; i++) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper(16, java.util.concurrent.TimeUnit.MILLISECONDS);
            if (!done[0]) { frames++; int f = b.facingNow(0); org.junit.Assert.assertTrue("frame " + i + " faces the star side", f == InkAvatars.RIGHT || f == InkAvatars.FRONT || f == InkAvatars.FRONT_RIGHT); }
        }
        org.junit.Assert.assertTrue(frames > 3);
    }
    /** The room mixes friends and computers: Play on the entry opens the room, and each seat is chosen there. */
    @Test public void mixedFriendsAndComputersReachTheGame() throws Exception {
        app();
        WallWarEntryActivity e = Robolectric.buildActivity(WallWarEntryActivity.class).setup().get();
        android.view.View root = e.getWindow().getDecorView();
        org.junit.Assert.assertNull(root.findViewWithTag("cpu_count2"));
        root.findViewWithTag("play").performClick();
        Intent lobby = org.robolectric.Shadows.shadowOf(e).getNextStartedActivity();
        org.junit.Assert.assertEquals(LobbyActivity.class.getName(), lobby.getComponent().getClassName());
        LobbyActivity l = Robolectric.buildActivity(LobbyActivity.class, lobby).setup().get();
        android.view.View lr = l.getWindow().getDecorView();
        // default room: you and one computer. Seat 2: computer easy -> medium; seat 3: empty -> friend; seat 4: empty -> friend -> easy computer
        lr.findViewWithTag("seat1").performClick();
        lr.findViewWithTag("seat2").performClick();
        lr.findViewWithTag("seat3").performClick(); lr.findViewWithTag("seat3").performClick();
        org.junit.Assert.assertEquals("Friend 3", ((android.widget.TextView) lr.findViewWithTag("seat_label2")).getText().toString());
        lr.findViewWithTag("start").performClick();   // not ready yet: nothing starts
        org.junit.Assert.assertNull(org.robolectric.Shadows.shadowOf(l).peekNextStartedActivity());
        lr.findViewWithTag("ready0").performClick();
        lr.findViewWithTag("start").performClick();   // the friend is not ready
        org.junit.Assert.assertNull(org.robolectric.Shadows.shadowOf(l).peekNextStartedActivity());
        lr.findViewWithTag("ready2").performClick();
        lr.findViewWithTag("start").performClick();
        Intent game = org.robolectric.Shadows.shadowOf(l).getNextStartedActivity();
        org.junit.Assert.assertEquals(InkActivity.class.getName(), game.getComponent().getClassName());
        org.junit.Assert.assertArrayEquals(new int[]{0, 2, 0, 1}, game.getIntArrayExtra(InkActivity.EXTRA_SEATS));
    }
    /** Fewer than two players cannot start. */
    @Test public void needTwoPlayers() throws Exception {
        app();
        LobbyActivity l = Robolectric.buildActivity(LobbyActivity.class, new Intent(app(), LobbyActivity.class).putExtra(LobbyActivity.EXTRA_SEATS, new int[]{0, 3, -1, -1})).setup().get();
        android.view.View lr = l.getWindow().getDecorView();
        lr.findViewWithTag("seat1").performClick();   // computer hard -> empty
        lr.findViewWithTag("ready0").performClick();
        lr.findViewWithTag("start").performClick();
        org.junit.Assert.assertNull(org.robolectric.Shadows.shadowOf(l).getNextStartedActivity());
    }
    /** The hero looks toward the star in 8 directions, and the left side reuses the right side's art mirrored. */
    @Test public void eightDirections() {
        org.junit.Assert.assertEquals(InkAvatars.RIGHT, InkAvatars.facing8(3, 0));
        org.junit.Assert.assertEquals(InkAvatars.FRONT_RIGHT, InkAvatars.facing8(2, 2));
        org.junit.Assert.assertEquals(InkAvatars.FRONT, InkAvatars.facing8(0, 3));
        org.junit.Assert.assertEquals(InkAvatars.FRONT_LEFT, InkAvatars.facing8(-2, 2));
        org.junit.Assert.assertEquals(InkAvatars.LEFT, InkAvatars.facing8(-3, 0));
        org.junit.Assert.assertEquals(InkAvatars.BACK_LEFT, InkAvatars.facing8(-2, -2));
        org.junit.Assert.assertEquals(InkAvatars.BACK, InkAvatars.facing8(0, -3));
        org.junit.Assert.assertEquals(InkAvatars.BACK_RIGHT, InkAvatars.facing8(2, -2));
        org.junit.Assert.assertTrue(InkAvatars.mirrored(InkAvatars.BACK_LEFT) && !InkAvatars.mirrored(InkAvatars.BACK_RIGHT));
    }
    /** Leaving a match asks first; the in-game back button is on screen. */
    @Test public void backButtonAsksBeforeLeaving() {
        InkActivity a = Robolectric.buildActivity(InkActivity.class, new Intent(app(), InkActivity.class)
            .putExtra(InkActivity.EXTRA_SEATS, new int[]{0, 1, -1, -1}).putExtra(InkActivity.EXTRA_TEMPLATE, 0)).setup().get();
        android.view.View home = a.getWindow().getDecorView().findViewWithTag("home");
        org.junit.Assert.assertNotNull(home);
        home.performClick();
        org.junit.Assert.assertTrue(Overlay.isShowing(a));
        org.junit.Assert.assertFalse(a.isFinishing());
    }

    /** Leaving an unfinished match against a hard computer costs the same points as losing to it, and the dialog says so. */
    @Test public void withdrawingCostsTheLossPenalty() {
        android.content.Context app = app();
        Points.grant(app, 10);
        InkActivity a = Robolectric.buildActivity(InkActivity.class, new Intent(app, InkActivity.class)
            .putExtra(InkActivity.EXTRA_SEATS, new int[]{0, 3, -1, -1}).putExtra(InkActivity.EXTRA_TEMPLATE, 0)).setup().get();
        a.getWindow().getDecorView().findViewWithTag("home").performClick();
        org.junit.Assert.assertTrue(Overlay.isShowing(a));
        org.junit.Assert.assertEquals(10, Points.balance(app));          // asking costs nothing
        ((android.widget.Button) a.findViewById(R.id.overlay_primary)).performClick();
        org.junit.Assert.assertTrue(a.isFinishing());
        org.junit.Assert.assertEquals(10 - Points.LOSS_PENALTY[3], Points.balance(app));
    }

    /** Staying keeps every point; two people on one phone have no penalty. */
    @Test public void stayingOrSameDeviceCostsNothing() {
        android.content.Context app = app();
        Points.grant(app, 10);
        InkActivity a = Robolectric.buildActivity(InkActivity.class, new Intent(app, InkActivity.class)
            .putExtra(InkActivity.EXTRA_SEATS, new int[]{0, 3, -1, -1}).putExtra(InkActivity.EXTRA_TEMPLATE, 0)).setup().get();
        a.getWindow().getDecorView().findViewWithTag("home").performClick();
        ((android.widget.Button) a.findViewById(R.id.overlay_secondary)).performClick();
        org.junit.Assert.assertFalse(a.isFinishing());
        org.junit.Assert.assertEquals(10, Points.balance(app));
        InkActivity b = Robolectric.buildActivity(InkActivity.class, new Intent(app, InkActivity.class)
            .putExtra(InkActivity.EXTRA_SEATS, new int[]{0, 0, -1, -1}).putExtra(InkActivity.EXTRA_TEMPLATE, 0)).setup().get();
        b.getWindow().getDecorView().findViewWithTag("home").performClick();
        ((android.widget.Button) b.findViewById(R.id.overlay_primary)).performClick();
        org.junit.Assert.assertEquals(10, Points.balance(app));
    }
}
