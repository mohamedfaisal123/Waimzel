package com.aftermove.game;

import static org.junit.Assert.*;

import android.app.AlertDialog;
import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.util.DisplayMetrics;
import android.view.View;
import android.view.View.MeasureSpec;
import java.io.File;
import java.io.FileOutputStream;
import java.util.Arrays;
import java.util.concurrent.TimeUnit;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowAlertDialog;
import org.robolectric.shadows.ShadowLooper;

/** Layout on small and large screens, dialogs, and state surviving Activity recreation. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class ScreenSizesTest {
    static void save(Activity a, String name) throws Exception { save(a.getWindow().getDecorView(), a.getResources().getDisplayMetrics(), name); }

    static void save(View v, DisplayMetrics dm, String name) throws Exception {
        int w = dm.widthPixels, h = dm.heightPixels;
        v.measure(MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(h, MeasureSpec.EXACTLY));
        v.layout(0, 0, w, h);
        Bitmap bm = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        v.draw(new Canvas(bm));
        File dir = new File("build/renders"); dir.mkdirs();
        try (FileOutputStream o = new FileOutputStream(new File(dir, name))) { bm.compress(Bitmap.CompressFormat.PNG, 100, o); }
    }

    private GameActivity game(boolean two) {
        Intent i = new Intent(org.robolectric.RuntimeEnvironment.getApplication(), GameActivity.class)
                .putExtra(GameActivity.EXTRA_LEVEL, 2).putExtra(GameActivity.EXTRA_TWO_PLAYERS, two);
        GameActivity g = Robolectric.buildActivity(GameActivity.class, i).setup().get();
        ShadowLooper.idleMainLooper(800, TimeUnit.MILLISECONDS);
        return g;
    }

    private void checkNoOverlap(Activity a) {
        View board = a.findViewById(R.id.board), pass = a.findViewById(R.id.btn_pass);
        int[] bl = new int[2], pl = new int[2];
        a.getWindow().getDecorView().measure(MeasureSpec.makeMeasureSpec(a.getResources().getDisplayMetrics().widthPixels, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(a.getResources().getDisplayMetrics().heightPixels, MeasureSpec.EXACTLY));
        a.getWindow().getDecorView().layout(0, 0, a.getResources().getDisplayMetrics().widthPixels, a.getResources().getDisplayMetrics().heightPixels);
        assertTrue("board has height", board.getHeight() > 200);
        assertTrue("board above buttons", board.getBottom() <= ((View) pass.getParent()).getTop());
        assertTrue("buttons inside screen", ((View) pass.getParent()).getBottom() <= a.getResources().getDisplayMetrics().heightPixels);
    }

    @Test @Config(sdk = 34, qualifiers = "w320dp-h568dp-xhdpi")
    public void smallPhone() throws Exception {
        GameActivity g = game(false); save(g, "small_game.png"); checkNoOverlap(g);
        save(Robolectric.buildActivity(MenuActivity.class).setup().get(), "small_menu.png");
    }

    @Test @Config(sdk = 34, qualifiers = "w800dp-h1280dp-xhdpi")
    public void tablet() throws Exception {
        GameActivity g = game(true); save(g, "tablet_game.png"); checkNoOverlap(g);
    }

    @Test @Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
    public void rulesDialogAndRecreate() throws Exception {
        Intent i = new Intent(org.robolectric.RuntimeEnvironment.getApplication(), GameActivity.class).putExtra(GameActivity.EXTRA_LEVEL, 2);
        ActivityController<GameActivity> ctl = Robolectric.buildActivity(GameActivity.class, i).setup();
        GameActivity g = ctl.get();
        ShadowLooper.idleMainLooper(800, TimeUnit.MILLISECONDS);
        // play two human turns (the computer answers in between)
        for (int k = 0; k < 2; k++) {
            for (int w = 0; w < 200 && (g.isBusyForTest() || g.stateForTest().turn != 0); w++) { ShadowLooper.idleMainLooper(120, TimeUnit.MILLISECONDS); Thread.sleep(3); }
            Engine.State s = g.stateForTest();
            g.onMoveChosen(Engine.moves(s, 0).get(k == 0 ? 1 : 5));
        }
        for (int w = 0; w < 200 && (g.isBusyForTest() || g.stateForTest().turn != 0); w++) { ShadowLooper.idleMainLooper(120, TimeUnit.MILLISECONDS); Thread.sleep(3); }
        int[] before = g.stateForTest().toArray();
        ctl.recreate();
        GameActivity g2 = ctl.get();
        ShadowLooper.idleMainLooper(800, TimeUnit.MILLISECONDS);
        for (int w = 0; w < 200 && (g2.isBusyForTest() || g2.stateForTest().turn != 0); w++) { ShadowLooper.idleMainLooper(120, TimeUnit.MILLISECONDS); Thread.sleep(3); }
        assertNotSame(g, g2);
        assertArrayEquals("state survives recreation", before, g2.stateForTest().toArray());
        assertTrue(g2.stateForTest().n >= 4);
        // rules dialog
        g2.findViewById(R.id.btn_rules).performClick();
        AlertDialog d = ShadowAlertDialog.getLatestAlertDialog();
        assertNotNull(d); assertTrue(d.isShowing());
        save(d.getWindow().getDecorView(), g2.getResources().getDisplayMetrics(), "dialog_rules.png");
    }

    @Test public void savedStateRoundTripAndGarbage() {
        Engine.State s = Engine.newGame();
        Engine.play(s, 0, new Engine.Move(0, 3)); Engine.play(s, 1, new Engine.Move(1, 2));
        assertArrayEquals(s.toArray(), Engine.State.fromArray(s.toArray()).toArray());
        assertNull(Engine.State.fromArray(null));
        assertNull(Engine.State.fromArray(new int[]{1, 2, 3}));
        int[] bad = s.toArray(); bad[0] = 99;
        assertNull(Engine.State.fromArray(bad));
    }

    @Test @Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
    public void resultDialogShows() throws Exception {
        GameActivity g = game(true);   // two players: drive both sides to a result
        java.util.Random r = new java.util.Random(3);
        for (int step = 0; step < 3000 && g.stateForTest().winner < 0; step++) {
            ShadowLooper.idleMainLooper(120, TimeUnit.MILLISECONDS);
            if (!g.isBusyForTest()) { Engine.State s = g.stateForTest(); java.util.List<Engine.Move> ms = Engine.moves(s, s.turn); g.onMoveChosen(ms.get(r.nextInt(ms.size()))); }
        }
        ShadowLooper.idleMainLooper(800, TimeUnit.MILLISECONDS);
        assertTrue(g.stateForTest().winner >= 0);
        AlertDialog d = ShadowAlertDialog.getLatestAlertDialog();
        assertNotNull("result dialog", d); assertTrue(d.isShowing());
        save(d.getWindow().getDecorView(), g.getResources().getDisplayMetrics(), "dialog_result.png");
        System.out.println("TWO-PLAYER random match winner=" + g.stateForTest().winner + " turns=" + g.stateForTest().n + " score=" + Arrays.toString(g.stateForTest().score));
    }
}
