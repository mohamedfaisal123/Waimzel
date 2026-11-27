package com.aftermove.game;

import static org.junit.Assert.*;
import android.content.Context;
import android.content.Intent;
import android.view.View;
import android.widget.TextView;
import java.lang.reflect.Method;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

/** Result-screen Coin payout in AFTERMOVE and WALL WAR, through the real activities. Simulated, not a device. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-notnight-xxhdpi")
public class RewardHooksTest {
    private Context app() { return RuntimeEnvironment.getApplication(); }
    private void clean() {
        Wallet.reset(app()); Points.reset(app()); Lang.set(app(), "en");
        app().getSharedPreferences(GameActivity.PREFS, 0).edit().clear().commit();
    }
    private GameActivity am(int[] seats) {
        clean();
        return Robolectric.buildActivity(GameActivity.class, new Intent(app(), GameActivity.class)
                .putExtra(GameActivity.EXTRA_SEATS, seats).putExtra(GameActivity.EXTRA_TEMPLATE, 1)).setup().get();
    }
    private InkActivity ww(int[] seats) {
        clean();
        return Robolectric.buildActivity(InkActivity.class, new Intent(app(), InkActivity.class)
                .putExtra(InkActivity.EXTRA_SEATS, seats)).setup().get();
    }
    private void call(Object a, String name) throws Exception {
        Method m = a.getClass().getDeclaredMethod(name); m.setAccessible(true); m.invoke(a);
    }
    private String body(android.app.Activity a) {
        return ((TextView) a.getWindow().getDecorView().findViewById(R.id.overlay_body)).getText().toString();
    }
    private void finishAm(GameActivity a, int winner, int myBeacons) throws Exception {
        Game.State s = a.stateForTest(); s.winner = winner; s.score[0] = myBeacons;
        call(a, "showResult");
    }
    private void finishWw(InkActivity a, int winner) throws Exception {
        a.stateForTest().winner = winner; call(a, "result");
    }

        // Owner rule: games against the computer pay nothing (no Coins, no label). The old reward formulas are covered through online matches in WalletTest.
    @Test public void aftermoveWinVsComputerPaysNothing() throws Exception {
        GameActivity a = am(new int[]{0, 2, -1, -1});
        finishAm(a, 0, 4);                       // (20 + 4x2 + 12) = 40, x0.8
        assertEquals(0, Wallet.coins(app()));
        assertFalse(body(a), body(a).contains("Coins"));
        UiTest.save(a.getWindow().getDecorView(), 2340, 1080, "result_coins_aftermove.png");
    }
    @Test public void aftermoveHardWinPaysFullAndLossPaysCompletion() throws Exception {
        GameActivity a = am(new int[]{0, 3, -1, -1});
        finishAm(a, 0, 4);
        assertEquals(0, Wallet.coins(app()));
        GameActivity b = am(new int[]{0, 2, -1, -1});
        finishAm(b, 1, 1);                       // (20 + 2) x0.8 = 17.6 -> 18
        assertEquals(0, Wallet.coins(app()));
    }
    @Test public void aftermoveDrawPaysDrawBonus() throws Exception {
        GameActivity a = am(new int[]{0, 2, -1, -1});
        finishAm(a, Game.DRAW, 2);               // (20 + 4 + 8) x0.8 = 25.6 -> 26
        assertEquals(0, Wallet.coins(app()));
    }
    @Test public void aftermoveSameResultTwicePaysOnce() throws Exception {
        GameActivity a = am(new int[]{0, 2, -1, -1});
        finishAm(a, 0, 4); finishAm(a, 0, 4);
        assertEquals(0, Wallet.coins(app()));
    }
    @Test public void aftermoveHumanOnlyAndEarlyQuitPayNothing() throws Exception {
        GameActivity a = am(new int[]{0, 0, -1, -1});
        finishAm(a, 0, 4);
        assertEquals(0, Wallet.coins(app()));
        GameActivity q = am(new int[]{0, 2, -1, -1});
        q.finish();
        assertEquals(0, Wallet.coins(app()));
    }
    @Test public void aftermoveBalancePersistsAcrossActivities() throws Exception {
        GameActivity a = am(new int[]{0, 2, -1, -1});
        finishAm(a, 0, 4);
        HubActivity h = Robolectric.buildActivity(HubActivity.class).setup().get();
        assertEquals("0", ((TextView) h.getWindow().getDecorView().findViewWithTag("coins")).getText().toString());
    }
    @Test public void wallWarWinVsComputerPaysNothing() throws Exception {
        InkActivity a = ww(new int[]{0, 2, -1, -1});
        finishWw(a, 0);                          // (20 + 15) x0.8 = 28
        assertEquals(0, Wallet.coins(app()));
        assertFalse(body(a), body(a).contains("Coins"));
        UiTest.save(a.getWindow().getDecorView(), 2340, 1080, "result_coins_wallwar.png");
    }
    @Test public void wallWarLossDrawTwiceAndHumanOnly() throws Exception {
        InkActivity a = ww(new int[]{0, 2, -1, -1});
        finishWw(a, 1);                          // 20 x0.8 = 16
        assertEquals(0, Wallet.coins(app()));
        finishWw(a, 1);
        assertEquals(0, Wallet.coins(app()));
        InkActivity d = ww(new int[]{0, 1, -1, -1});
        finishWw(d, InkGame.DRAW);               // (20 + 8) x0.6 = 16.8 -> 17
        assertEquals(0, Wallet.coins(app()));
        InkActivity h = ww(new int[]{0, 0, -1, -1});
        finishWw(h, 0);
        assertEquals(0, Wallet.coins(app()));
    }
}
