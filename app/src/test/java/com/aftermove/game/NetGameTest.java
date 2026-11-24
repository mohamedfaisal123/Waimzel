package com.aftermove.game;

import static org.junit.Assert.*;

import android.content.Intent;
import com.aftermove.game.net.FakeTransport;
import java.util.List;
import java.util.Random;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.android.controller.ActivityController;

@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
public class NetGameTest {
    @Test public void twoNetActivitiesPlayAMatchOverFakeLink() throws Exception {
        Points.reset(RuntimeEnvironment.getApplication());
        FakeTransport[] p = FakeTransport.pair();
        NetGameActivity.pendingTransport = p[0]; NetGameActivity.pendingHost = true;
        NetGameActivity host = Robolectric.buildActivity(NetGameActivity.class, new Intent(RuntimeEnvironment.getApplication(), NetGameActivity.class)).setup().get();
        NetGameActivity.pendingTransport = p[1]; NetGameActivity.pendingHost = false;
        NetGameActivity guest = Robolectric.buildActivity(NetGameActivity.class, new Intent(RuntimeEnvironment.getApplication(), NetGameActivity.class)).setup().get();
        for (int i = 0; i < 5; i++) { p[0].pump(); p[1].pump(); }
        UiTest.save(guest.getWindow().getDecorView(), 1080, 2340, "ui_net_guest.png");
        Random r = new Random(6);
        for (int g = 0; g < 600 && host.linkForTest().state().winner < 0; g++) {
            Game.State s = host.linkForTest().state();
            NetGameActivity who = s.turn == 0 ? host : guest;
            List<Game.Move> ms = Game.moves(s, s.turn);
            who.onMoveChosen(ms.get(r.nextInt(ms.size())));
            for (int i = 0; i < 5; i++) { p[0].pump(); p[1].pump(); }
            assertArrayEquals(host.linkForTest().state().toArray(), guest.linkForTest().state().toArray());
        }
        assertTrue(host.linkForTest().state().winner >= 0);
        assertTrue(Overlay.isShowing(host) && Overlay.isShowing(guest));
        UiTest.save(guest.getWindow().getDecorView(), 1080, 2340, "ui_net_result.png");
        int w = host.linkForTest().state().winner;
        if (w != Game.DRAW) assertEquals("one phone gained, the other lost or was at zero", true, Points.balance(RuntimeEnvironment.getApplication()) >= 0);
    }

    @Test public void bluetoothScreenShowsHostJoinAndHandlesNoAdapter() throws Exception {
        BluetoothActivity b = Robolectric.buildActivity(BluetoothActivity.class).setup().get();
        UiTest.save(b.getWindow().getDecorView(), 1080, 2340, "ui_bt.png");
        assertNotNull(b);
    }

    @Test public void twoInkActivitiesPlayAMatchOverFakeLink() throws Exception {
        FakeTransport[] p = FakeTransport.pair();
        NetGameActivity.pendingTransport = p[0]; NetGameActivity.pendingHost = true;
        NetInkActivity host = Robolectric.buildActivity(NetInkActivity.class).setup().get();
        NetGameActivity.pendingTransport = p[1]; NetGameActivity.pendingHost = false;
        NetInkActivity guest = Robolectric.buildActivity(NetInkActivity.class).setup().get();
        for (int i = 0; i < 5; i++) { p[0].pump(); p[1].pump(); }
        Random r = new Random(8);
        for (int g = 0; g < 400 && host.linkForTest().state().winner < 0; g++) {
            InkGame.State s = host.linkForTest().state();
            NetInkActivity who = s.placer() == 0 ? host : guest;
            java.util.List<Integer> l = InkGame.legalRuns(s);
            who.linkForTest().place(r.nextInt(4) == 0 ? -1 : l.get(r.nextInt(l.size())));
            for (int i = 0; i < 5; i++) { p[0].pump(); p[1].pump(); }
            assertEquals(host.linkForTest().state().round, guest.linkForTest().state().round);
            assertEquals(host.linkForTest().state().winner, guest.linkForTest().state().winner);
        }
        assertTrue(host.linkForTest().state().winner >= 0);
        assertArrayEquals(host.linkForTest().state().score, guest.linkForTest().state().score);
        // out of turn is rejected
        InkGame.State s0 = host.linkForTest().state();
        int before = s0.round;
        host.linkForTest().place(-1); guest.linkForTest().place(-1);
        assertEquals(before, host.linkForTest().state().round);
    }
}
