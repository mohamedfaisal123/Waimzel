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
import java.util.Arrays;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

/** Renders the real views with Robolectric native graphics and saves PNGs for visual inspection. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
public class RenderTest {
    static void save(View v, String name) throws Exception {
        int w = 1080, h = 2340;
        v.measure(MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(h, MeasureSpec.EXACTLY));
        v.layout(0, 0, w, h);
        Bitmap bm = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        v.draw(new Canvas(bm));
        File dir = new File(System.getProperty("renderDir", "build/renders")); dir.mkdirs();
        try (FileOutputStream o = new FileOutputStream(new File(dir, name))) { bm.compress(Bitmap.CompressFormat.PNG, 100, o); }
    }

    @Test public void renderMenuAndGame() throws Exception {
        Activity menu = Robolectric.buildActivity(MenuActivity.class).setup().get();
        save(menu.getWindow().getDecorView(), "menu.png");
        Intent i = new Intent(menu, GameActivity.class).putExtra(GameActivity.EXTRA_LEVEL, 2);
        GameActivity g = Robolectric.buildActivity(GameActivity.class, i).setup().get();
        ShadowLooper.idleMainLooper();
        save(g.getWindow().getDecorView(), "game_start.png");
    }

    /** Drives a whole match through GameActivity: human taps random legal moves, computer answers on its thread. */
    @Test public void playFullMatchThroughActivity() throws Exception {
        for (int level = 1; level <= 2; level++) {
            Intent i = new Intent(org.robolectric.RuntimeEnvironment.getApplication(), GameActivity.class)
                    .putExtra(GameActivity.EXTRA_LEVEL, level);
            GameActivity g = Robolectric.buildActivity(GameActivity.class, i).setup().get();
            java.util.Random r = new java.util.Random(5 + level);
            int humanMoves = 0, shots = 0;
            for (int step = 0; step < 4000 && g.stateForTest().winner < 0; step++) {
                ShadowLooper.idleMainLooper(120, java.util.concurrent.TimeUnit.MILLISECONDS);
                Thread.sleep(2);
                Engine.State s = g.stateForTest();
                if (!g.isBusyForTest() && s.winner < 0 && s.turn == 0) {
                    java.util.List<Engine.Move> ms = Engine.moves(s, 0);
                    Engine.Move m = ms.get(r.nextInt(ms.size()));
                    if (m != null) {   // tap the tile like a finger would, through the view's own hit mapping
                        int c = s.pos[0][0] + Engine.DIRS[m.d][0] * m.n, rr = s.pos[0][1] + Engine.DIRS[m.d][1] * m.n;
                        assertEquals(m, g.boardForTest().moveForTile(c, rr));
                    }
                    g.onMoveChosen(m);
                    humanMoves++;
                    if (level == 2 && humanMoves == 6 && shots == 0) {
                        ShadowLooper.idleMainLooper(260, java.util.concurrent.TimeUnit.MILLISECONDS);
                        save(g.getWindow().getDecorView(), "game_mid.png"); shots++;
                    }
                }
            }
            assertTrue("match finished at level " + level, g.stateForTest().winner >= 0);
            if (level == 2) save(g.getWindow().getDecorView(), "game_end.png");
            System.out.println("LEVEL " + level + " finished: winner=" + g.stateForTest().winner + " turns=" + g.stateForTest().n + " score=" + Arrays.toString(g.stateForTest().score));
        }
    }
}
