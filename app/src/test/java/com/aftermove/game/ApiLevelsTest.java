package com.aftermove.game;

import static org.junit.Assert.*;

import android.content.Intent;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

/** Menu, game start, a move and the rules overlay on the oldest, a middle and the newest supported API level. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = {24, 28, 34})
public class ApiLevelsTest {
    @Test public void menuGameAndOverlayWork() {
        MenuActivity menu = Robolectric.buildActivity(MenuActivity.class).setup().get();
        menu.findViewById(R.id.btn_rules).performClick();
        assertTrue(Overlay.isShowing(menu));
        Intent i = new Intent(RuntimeEnvironment.getApplication(), GameActivity.class).putExtra(GameActivity.EXTRA_LEVEL, 2);
        GameActivity g = Robolectric.buildActivity(GameActivity.class, i).setup().get();
        ShadowLooper.idleMainLooper();
        g.onMoveChosen(Engine.moves(g.stateForTest(), 0).get(1));
        ShadowLooper.idleMainLooper(3, java.util.concurrent.TimeUnit.SECONDS);
        assertTrue(g.stateForTest().n >= 1);
    }
}
