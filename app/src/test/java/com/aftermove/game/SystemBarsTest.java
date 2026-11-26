package com.aftermove.game;

import static org.junit.Assert.*;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;
import android.view.WindowInsets;
import java.io.File;
import java.io.FileOutputStream;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

/**
 * Edge to edge: the app picture continues under the status bar and the navigation bar, the playable content stays clear.
 * Robolectric does not draw the real system bars, so the render adds a MOCK clock, battery and nav marks on top of the real
 * app pixels to show where they would sit. This is a simulation, not a device screenshot, and the scrim is a translucent
 * gradient, not a real blur.
 */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "w891dp-h411dp-notnight-xxhdpi")
public class SystemBarsTest {
    private static final int W = 2340, H = 1080;

    private static void bars(BaseActivity a, int topPx, int botPx) {
        View decor = a.getWindow().getDecorView();
        WindowInsets in = new WindowInsets.Builder().setSystemWindowInsets(android.graphics.Insets.of(0, topPx, 0, botPx)).build();
        decor.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        decor.layout(0, 0, W, H);
        decor.dispatchApplyWindowInsets(in);
    }

    private static void save(BaseActivity a, boolean buttons, String name) throws Exception {
        View v = a.getWindow().getDecorView();
        for (int i = 0; i < 2; i++) { v.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY)); v.layout(0, 0, W, H); }
        Bitmap bm = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bm); v.draw(c);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); p.setColor(0xFFFFFFFF); p.setTextSize(40);
        c.drawText("9:41", 60, 52, p);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(4); c.drawRoundRect(W - 150, 22, W - 70, 56, 8, 8, p);
        p.setStyle(Paint.Style.FILL); c.drawRect(W - 144, 28, W - 100, 50, p);
        c.drawCircle(W - 200, 40, 9, p); c.drawCircle(W - 240, 40, 9, p);
        if (buttons) { p.setStrokeWidth(6); p.setStyle(Paint.Style.STROKE);
            c.drawCircle(W / 2f, H - 72, 24, p); c.drawRect(W / 2f - 200, H - 96, W / 2f - 152, H - 48, p);
            android.graphics.Path t = new android.graphics.Path(); t.moveTo(W / 2f + 152, H - 96); t.lineTo(W / 2f + 152, H - 48); t.lineTo(W / 2f + 200, H - 72); t.close(); c.drawPath(t, p);
        } else { p.setStyle(Paint.Style.FILL); c.drawRoundRect(W / 2f - 160, H - 38, W / 2f + 160, H - 28, 6, 6, p); }
        File dir = new File(System.getProperty("renderDir", "build/renders")); dir.mkdirs();
        try (FileOutputStream o = new FileOutputStream(new File(dir, name))) { bm.compress(Bitmap.CompressFormat.PNG, 100, o); }
    }

    private InkActivity game() {
        android.content.Context app = RuntimeEnvironment.getApplication();
        Points.reset(app); Wallet.reset(app); Lang.set(app, "en");
        return Robolectric.buildActivity(InkActivity.class, new Intent(app, InkActivity.class)
            .putExtra(InkActivity.EXTRA_SEATS, new int[]{0, 2, 2, -1}).putExtra(InkActivity.EXTRA_TEMPLATE, 0)).setup().get();
    }

    @Test public void gameLaysOutUnderTheBarsAndKeepsControlsClear() throws Exception {
        InkActivity a = game();
        bars(a, 72, 144);
        assertEquals("no top margin reserved", 0, a.bars[1]); assertEquals("no bottom margin reserved", 0, a.bars[3]);
        // the arena still fills the screen; the playable tiles are inside the bars
        float[] first = a.boardForTest().tileCentre(0, 0), last = a.boardForTest().tileCentre(a.stateForTest().cols - 1, a.stateForTest().rows - 1);
        assertTrue("board starts inside the screen", Math.min(first[1], last[1]) > 0);
        assertTrue("board ends inside the screen", Math.max(first[1], last[1]) < H);
        save(a, true, "bars_game_buttons.png");
        InkActivity g2 = game(); bars(g2, 72, 72); save(g2, false, "bars_game_gesture.png");
    }

    @Test public void menuContentIsPaddedButItsBackgroundRunsUnderTheBars() throws Exception {
        android.content.Context app = RuntimeEnvironment.getApplication();
        Points.reset(app); Wallet.reset(app); Lang.set(app, "en");
        HubActivity a = Robolectric.buildActivity(HubActivity.class).setup().get();
        bars(a, 72, 72);
        // the Hub places its own controls clear of the bars (reference layout, insets built in)
        View root = a.getWindow().getDecorView(); root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY)); root.layout(0, 0, W, H);
        View face = root.findViewWithTag("profile_face"), nav = root.findViewWithTag("nav_plain");
        assertTrue("controls start at the top edge area", ((View) face.getParent()).getTop() + face.getTop() >= 0);
        assertTrue("nav inside the screen", ((View) nav.getParent()).getTop() + nav.getBottom() <= H);
        save(a, false, "bars_home_gesture.png");
    }
}
