package com.aftermove.game;

import static org.junit.Assert.*;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.view.View.MeasureSpec;
import android.widget.Button;
import java.io.File;
import java.io.FileOutputStream;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

/** Neon overlays (rules, result), continue-match persistence, small phone + big system font. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
public class OverlaySaveTest {
    static void save(View v, int w, int h, String name) throws Exception {
        v.measure(MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(h, MeasureSpec.EXACTLY));
        v.layout(0, 0, w, h);
        Bitmap bm = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        v.draw(new Canvas(bm));
        File dir = new File(System.getProperty("renderDir", "build/renders")); dir.mkdirs();
        try (FileOutputStream o = new FileOutputStream(new File(dir, name))) { bm.compress(Bitmap.CompressFormat.PNG, 100, o); }
    }

    @Test public void rulesOverlayInMenuAndGame() throws Exception {
        Activity menu = Robolectric.buildActivity(MenuActivity.class).setup().get();
        menu.findViewById(R.id.btn_rules).performClick();
        assertTrue(Overlay.isShowing(menu));
        save(menu.getWindow().getDecorView(), 1080, 2340, "overlay_rules_menu.png");
        menu.findViewById(R.id.overlay_primary).performClick();
        assertFalse("closing the overlay removes it", Overlay.isShowing(menu));

        Intent i = new Intent(menu, GameActivity.class).putExtra(GameActivity.EXTRA_LEVEL, 1);
        GameActivity g = Robolectric.buildActivity(GameActivity.class, i).setup().get();
        ShadowLooper.idleMainLooper();
        g.findViewById(R.id.btn_rules).performClick();
        save(g.getWindow().getDecorView(), 1080, 2340, "overlay_rules_game.png");
    }

    @Test public void resultOverlayShowsAfterWinAndButtonsWork() throws Exception {
        Intent i = new Intent(RuntimeEnvironment.getApplication(), GameActivity.class).putExtra(GameActivity.EXTRA_TWO_PLAYERS, true);
        GameActivity g = Robolectric.buildActivity(GameActivity.class, i).setup().get();
        ShadowLooper.idleMainLooper();
        Engine.State s = g.stateForTest();
        s.score[0] = 2; s.score[1] = 1;
        // human 1 walks to a beacon: just force the end state through the real flow
        s.beacons.clear(); s.beacons.add(new int[]{s.pos[0][0], s.pos[0][1] - 1});
        java.util.List<Engine.Move> ms = Engine.moves(s, 0);
        Engine.Move up = null;
        for (Engine.Move m : ms) if (m != null && m.d == 0 && m.n == 1) up = m;
        assertNotNull(up);
        g.onMoveChosen(up);
        ShadowLooper.idleMainLooper(2, java.util.concurrent.TimeUnit.SECONDS);
        assertEquals(0, g.stateForTest().winner);
        assertTrue("result overlay visible", Overlay.isShowing(g));
        save(g.getWindow().getDecorView(), 1080, 2340, "overlay_result.png");
        g.findViewById(R.id.overlay_primary).performClick();   // play again
        ShadowLooper.idleMainLooper(2, java.util.concurrent.TimeUnit.SECONDS);
        assertFalse(Overlay.isShowing(g));
        assertEquals(-1, g.stateForTest().winner);
        assertEquals(0, g.stateForTest().score[0]);
    }

    @Test public void continueMatchSurvivesActivityBeingDestroyed() throws Exception {
        Intent i = new Intent(RuntimeEnvironment.getApplication(), GameActivity.class)
                .putExtra(GameActivity.EXTRA_LEVEL, 2).putExtra(GameActivity.EXTRA_TWO_PLAYERS, true);
        org.robolectric.android.controller.ActivityController<GameActivity> c = Robolectric.buildActivity(GameActivity.class, i).setup();
        GameActivity g = c.get();
        ShadowLooper.idleMainLooper();
        Engine.Move m = Engine.moves(g.stateForTest(), 0).get(1);
        g.onMoveChosen(m);
        ShadowLooper.idleMainLooper(2, java.util.concurrent.TimeUnit.SECONDS);
        int[] before = g.stateForTest().toArray();
        int turnsBefore = g.stateForTest().n;
        assertTrue(turnsBefore >= 1);
        c.pause().stop().destroy();           // like the app being swiped away (no saved-instance bundle)
        assertTrue(GameActivity.hasSaved(RuntimeEnvironment.getApplication()));

        Activity menu = Robolectric.buildActivity(MenuActivity.class).setup().get();
        View cont = menu.findViewById(R.id.btn_continue);
        assertEquals(View.VISIBLE, cont.getVisibility());
        save(menu.getWindow().getDecorView(), 1080, 2340, "menu_continue.png");
        GameActivity g2 = Robolectric.buildActivity(GameActivity.class,
                new Intent(RuntimeEnvironment.getApplication(), GameActivity.class).putExtra(GameActivity.EXTRA_RESUME, true)).setup().get();
        ShadowLooper.idleMainLooper(2, java.util.concurrent.TimeUnit.SECONDS);
        assertEquals(turnsBefore, g2.stateForTest().n);
        assertArrayEquals(before[0] == -1 ? before : new int[]{before[0], before[1], before[2], before[3], before[4], before[5]},
                new int[]{g2.stateForTest().toArray()[0], g2.stateForTest().toArray()[1], g2.stateForTest().toArray()[2],
                        g2.stateForTest().toArray()[3], g2.stateForTest().toArray()[4], g2.stateForTest().toArray()[5]});
    }

    @Test public void corruptSaveIsIgnored() {
        RuntimeEnvironment.getApplication().getSharedPreferences(GameActivity.PREFS, 0).edit().putString("state", "1,2,x").commit();
        assertFalse(GameActivity.hasSaved(RuntimeEnvironment.getApplication()));
    }

    @Test @Config(qualifiers = "w320dp-h568dp-mdpi")
    public void smallPhoneBigFontOverlay() throws Exception {
        RuntimeEnvironment.setFontScale(1.5f);
        Activity menu = Robolectric.buildActivity(MenuActivity.class).setup().get();
        save(menu.getWindow().getDecorView(), 320, 568, "bigfont_menu.png");
        menu.findViewById(R.id.btn_rules).performClick();
        save(menu.getWindow().getDecorView(), 320, 568, "bigfont_rules.png");
        Intent i = new Intent(menu, GameActivity.class).putExtra(GameActivity.EXTRA_LEVEL, 1);
        GameActivity g = Robolectric.buildActivity(GameActivity.class, i).setup().get();
        ShadowLooper.idleMainLooper();
        save(g.getWindow().getDecorView(), 320, 568, "bigfont_game.png");
    }

    @Test public void launcherIconRenders() throws Exception {
        android.graphics.drawable.Drawable d = RuntimeEnvironment.getApplication().getDrawable(R.drawable.ic_launcher);
        assertNotNull(d);
        Bitmap bm = Bitmap.createBitmap(432, 432, Bitmap.Config.ARGB_8888);
        d.setBounds(0, 0, 432, 432);
        d.draw(new Canvas(bm));
        File dir = new File(System.getProperty("renderDir", "build/renders")); dir.mkdirs();
        try (FileOutputStream o = new FileOutputStream(new File(dir, "icon.png"))) { bm.compress(Bitmap.CompressFormat.PNG, 100, o); }
        assertEquals("icon pack id", R.drawable.ic_launcher,
                RuntimeEnvironment.getApplication().getPackageManager().getApplicationInfo(
                        RuntimeEnvironment.getApplication().getPackageName(), 0).icon);
    }
                           }
