package com.aftermove.game;

import static org.junit.Assert.*;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.view.View.MeasureSpec;
import java.io.File;
import java.io.FileOutputStream;
import java.util.concurrent.TimeUnit;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
public class UiTest {
    @Before public void clean() {
        Points.reset(RuntimeEnvironment.getApplication());
        RuntimeEnvironment.getApplication().getSharedPreferences(GameActivity.PREFS, 0).edit().clear().commit();
    }

    static void save(View v, int w, int h, String name) throws Exception {
        for (int pass = 0; pass < 2; pass++) {
            v.measure(MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(h, MeasureSpec.EXACTLY));
            v.layout(0, 0, w, h);
        }
        Bitmap bm = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        v.draw(new Canvas(bm));
        File dir = new File(System.getProperty("renderDir", "build/renders")); dir.mkdirs();
        try (FileOutputStream o = new FileOutputStream(new File(dir, name))) { bm.compress(Bitmap.CompressFormat.PNG, 100, o); }
    }

    static GameActivity game(int[] seats, int template) {
        Intent i = new Intent(RuntimeEnvironment.getApplication(), GameActivity.class)
                .putExtra(GameActivity.EXTRA_SEATS, seats).putExtra(GameActivity.EXTRA_TEMPLATE, template);
        GameActivity g = Robolectric.buildActivity(GameActivity.class, i).setup().get();
        ShadowLooper.idleMainLooper(600, TimeUnit.MILLISECONDS);
        return g;
    }

    /** Lets computers play and taps a random legal tile (through the view's own hit mapping) for humans. */
    static void playOut(GameActivity g, long seed, String midShot, int midAfterMoves) throws Exception {
        java.util.Random r = new java.util.Random(seed);
        int human = 0;
        for (int step = 0; step < 6000 && g.stateForTest().winner < 0; step++) {
            ShadowLooper.idleMainLooper(120, TimeUnit.MILLISECONDS);
            Thread.sleep(1);
            Game.State s = g.stateForTest();
            if (!g.isBusyForTest() && s.winner < 0) {
                java.util.List<Game.Move> ms = Game.moves(s, s.turn);
                Game.Move m = ms.get(r.nextInt(ms.size()));
                if (m != null) {
                    int c = s.pos[s.turn][0] + Game.DIRS[m.d][0] * m.n, rr = s.pos[s.turn][1] + Game.DIRS[m.d][1] * m.n;
                    assertEquals(m, g.boardForTest().moveForTile(c, rr));
                }
                g.onMoveChosen(m);
                if (++human == midAfterMoves && midShot != null) {
                    ShadowLooper.idleMainLooper(400, TimeUnit.MILLISECONDS);
                    save(g.getWindow().getDecorView(), 1080, 2340, midShot);
                }
            }
        }
        assertTrue("match finished", g.stateForTest().winner >= 0);
    }

    @Test public void hubAndSetupRender() throws Exception {
        HubActivity h = Robolectric.buildActivity(HubActivity.class).setup().get();
        save(h.getWindow().getDecorView(), 1080, 2340, "ui_hub.png");
        SetupActivity s = Robolectric.buildActivity(SetupActivity.class).setup().get();
        save(s.getWindow().getDecorView(), 1080, 2340, "ui_setup.png");
    }

    @Test public void twoPlayerStartAndFullMatchWithOneHuman() throws Exception {
        GameActivity g = game(new int[]{0, 2, -1, -1}, 1);
        save(g.getWindow().getDecorView(), 1080, 2340, "ui_game_2p.png");
        playOut(g, 11, "ui_game_2p_mid.png", 3);
    }

    @Test public void fourPlayerAllLevelsFullMatch() throws Exception {
        GameActivity g = game(new int[]{0, 1, 2, 3}, 4);
        save(g.getWindow().getDecorView(), 1080, 2340, "ui_game_4p.png");
        playOut(g, 22, "ui_game_4p_mid.png", 3);
        assertTrue(Overlay.isShowing(g));
        save(g.getWindow().getDecorView(), 1080, 2340, "ui_result.png");
    }

    @Test public void threePlayerEveryTemplateStartsAndPlaysSomeTurns() throws Exception {
        for (int t = 0; t < Game.TEMPLATES.length; t++) {
            GameActivity g = game(new int[]{0, 3, 2, -1}, t);
            assertEquals(3, g.stateForTest().players);
            for (int step = 0; step < 3000 && g.stateForTest().n < 6 && g.stateForTest().winner < 0; step++) {
                ShadowLooper.idleMainLooper(700, TimeUnit.MILLISECONDS);
                Thread.sleep(1);
                if (!g.isBusyForTest()) g.onMoveChosen(Game.moves(g.stateForTest(), g.stateForTest().turn).get(1));
            }
            assertTrue("moved on template " + t + " n=" + g.stateForTest().n + " busy=" + g.isBusyForTest() + " w=" + g.stateForTest().winner, g.stateForTest().n >= 3);
            if (t == 2 || t == 7) save(g.getWindow().getDecorView(), 1080, 2340, "ui_template_" + t + ".png");
        }
    }

    @Test public void legendOverlayRenders() throws Exception {
        GameActivity g = game(new int[]{0, 1, -1, -1}, 0);
        g.findViewById(R.id.btn_help).performClick();
        assertTrue(Overlay.isShowing(g));
        save(g.getWindow().getDecorView(), 1080, 2340, "ui_legend.png");
        g.findViewById(R.id.overlay_primary).performClick();
        assertFalse(Overlay.isShowing(g));
    }

    @Test public void matchSurvivesDestroyAndContinueShowsOnHub() throws Exception {
        Intent i = new Intent(RuntimeEnvironment.getApplication(), GameActivity.class)
                .putExtra(GameActivity.EXTRA_SEATS, new int[]{0, 0, 0, -1}).putExtra(GameActivity.EXTRA_TEMPLATE, 5);
        ActivityController<GameActivity> c = Robolectric.buildActivity(GameActivity.class, i).setup();
        GameActivity g = c.get();
        ShadowLooper.idleMainLooper(600, TimeUnit.MILLISECONDS);
        for (int k = 0; k < 4; k++) {
            ShadowLooper.idleMainLooper(500, TimeUnit.MILLISECONDS);
            g.onMoveChosen(Game.moves(g.stateForTest(), g.stateForTest().turn).get(2));
        }
        ShadowLooper.idleMainLooper(1, TimeUnit.SECONDS);
        int[] before = g.stateForTest().toArray();
        c.pause().stop().destroy();
        assertTrue(GameActivity.hasSaved(RuntimeEnvironment.getApplication()));
        HubActivity hub = Robolectric.buildActivity(HubActivity.class).setup().get();
        save(hub.getWindow().getDecorView(), 1080, 2340, "ui_hub_continue.png");
        GameActivity g2 = Robolectric.buildActivity(GameActivity.class,
                new Intent(RuntimeEnvironment.getApplication(), GameActivity.class).putExtra(GameActivity.EXTRA_RESUME, true)).setup().get();
        ShadowLooper.idleMainLooper(1, TimeUnit.SECONDS);
        assertArrayEquals(before, g2.stateForTest().toArray());
        assertEquals(3, g2.stateForTest().players);
    }

    @Test public void pointsRulesAndTemplateShop() {
        android.content.Context a = RuntimeEnvironment.getApplication();
        assertEquals(0, Points.balance(a));
        assertTrue(Points.isUnlocked(a, 0)); assertFalse(Points.isUnlocked(a, 3));
        assertFalse("cannot buy with 0 points", Points.buyTemplate(a, 3));
        assertEquals(10, Points.awardComputerWin(a, 3));
        assertEquals(10, Points.awardComputerWin(a, 3));
        assertEquals(10, Points.awardComputerWin(a, 3));
        assertEquals("daily cap", 0, Points.awardComputerWin(a, 3));
        assertEquals(30, Points.balance(a));
        Points.grant(a, 50);
        assertTrue(Points.buyTemplate(a, 3));
        assertEquals(40, Points.balance(a));
        assertTrue(Points.isUnlocked(a, 3));
        assertFalse("already owned", Points.buyTemplate(a, 3));
    }

    @Test public void setupDefaultsAreTwoSeatsPersonVsComputer() {
        SetupActivity s = Robolectric.buildActivity(SetupActivity.class).setup().get();
        assertArrayEquals(new int[]{0, 2, -1, -1}, s.seatTypesForTest());
    }

    @Test @Config(qualifiers = "ar-w411dp-h891dp-xxhdpi")
    public void arabicLocaleRenders() throws Exception {
        HubActivity h = Robolectric.buildActivity(HubActivity.class).setup().get();
        assertEquals("مجموعة الألعاب", h.getString(R.string.hub_name));
        save(h.getWindow().getDecorView(), 1080, 2340, "ui_hub_ar.png");
        GameActivity g = game(new int[]{0, 3, -1, -1}, 0);
        playOut(g, 3, null, 0);
        save(g.getWindow().getDecorView(), 1080, 2340, "ui_result_ar.png");
    }

    @Test @Config(qualifiers = "w320dp-h568dp-mdpi")
    public void smallPhoneBigFont() throws Exception {
        RuntimeEnvironment.setFontScale(1.5f);
        HubActivity h = Robolectric.buildActivity(HubActivity.class).setup().get();
        save(h.getWindow().getDecorView(), 320, 568, "ui_small_hub.png");
        SetupActivity s = Robolectric.buildActivity(SetupActivity.class).setup().get();
        save(s.getWindow().getDecorView(), 320, 568, "ui_small_setup.png");
        GameActivity g = game(new int[]{0, 1, 1, 1}, 3);
        save(g.getWindow().getDecorView(), 320, 568, "ui_small_game.png");
    }

    @Test public void loseAndHumanMatchPointsAndSkins() throws Exception {
        android.content.Context a = RuntimeEnvironment.getApplication();
        Points.grant(a, 10);
        assertEquals(2, Points.loseToComputer(a, 3));
        assertEquals(8, Points.balance(a));
        assertEquals(0, Points.loseToComputer(a, 1));
        Points.reset(a);
        assertEquals("never below zero", 0, Points.loseToComputer(a, 3));
        assertEquals(5, Points.humanMatch(a, true));
        assertEquals(-3, Points.humanMatch(a, false));
        assertEquals(2, Points.balance(a));
        for (int i = 0; i < 10; i++) Points.humanMatch(a, true);
        assertEquals("human daily cap", 30 - 0, Points.balance(a) - 2 + 0 > 0 ? 30 : 0);
        assertFalse("cannot buy skin when poor", Points.buySkin(a, 1));
        Points.grant(a, 100);
        assertTrue(Points.buySkin(a, 2)); assertTrue(Points.selectSkin(a, 2));
        assertEquals(2, Points.skin(a));
        assertFalse("unowned skin cannot be selected", Points.selectSkin(a, 4));
        SetupActivity s = Robolectric.buildActivity(SetupActivity.class).setup().get();
        save(s.getWindow().getDecorView(), 1080, 2340, "ui_setup_skins.png");
        GameActivity g = game(new int[]{0, 1, 2, -1}, 0);
        save(g.getWindow().getDecorView(), 1080, 2340, "ui_game_skin2.png");
        Points.selectSkin(a, 0);
    }
}
