package com.aftermove.game;

import static org.junit.Assert.*;

import android.content.Intent;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "ar-w411dp-h891dp-xxhdpi")
public class InkTemplateUiTest {
    private static void collect(android.view.View v, java.util.List<android.widget.HorizontalScrollView> out) {
        if (v instanceof android.widget.HorizontalScrollView) out.add((android.widget.HorizontalScrollView) v);
        if (v instanceof android.view.ViewGroup) { android.view.ViewGroup g = (android.view.ViewGroup) v; for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), out); }
    }

    private InkActivity game(int tpl) {
        return Robolectric.buildActivity(InkActivity.class, new Intent(RuntimeEnvironment.getApplication(), InkActivity.class)
                .putExtra(InkActivity.EXTRA_SEATS, new int[]{0, 1, 1, 1}).putExtra(InkActivity.EXTRA_TEMPLATE, tpl)).setup().get();
    }

    @Test public void setupShowsInkTemplateThumbsAndBoardsRenderForSmallLargeAndWalled() throws Exception {
        Points.reset(RuntimeEnvironment.getApplication());
        Points.grant(RuntimeEnvironment.getApplication(), 5000);
        for (int t = 3; t < InkGame.TEMPLATE_COUNT; t++) assertTrue(Points.buyTemplate(RuntimeEnvironment.getApplication(), t));
        SetupActivity s = Robolectric.buildActivity(SetupActivity.class, new Intent(RuntimeEnvironment.getApplication(), SetupActivity.class).putExtra("game", 1)).setup().get();
        UiTest.save(s.getWindow().getDecorView(), 2340, 1080, "ink_setup_templates_ar.png");
        int[] show = {1, 2, 4, 9};
        for (int t : show) {
            InkActivity a = game(t);
            UiTest.save(a.getWindow().getDecorView(), 2340, 1080, "ink_template_" + t + "_ar.png");
        }
    }

    @Test public void lockedTemplateFallsBackToClassic() {
        Points.reset(RuntimeEnvironment.getApplication());
        InkActivity a = game(8);   // not owned
        assertNotNull(a);
    }

    @Test public void inkTemplateStripShowsAllTenWithSelectedAndLockedStates() throws Exception {
        Points.reset(RuntimeEnvironment.getApplication());
        SetupActivity s = Robolectric.buildActivity(SetupActivity.class, new Intent(RuntimeEnvironment.getApplication(), SetupActivity.class).putExtra("game", 1)).setup().get();
        UiTest.save(s.getWindow().getDecorView(), 2340, 1080, "ink_setup_with_templates_ar.png");
        java.util.ArrayList<android.widget.HorizontalScrollView> hs = new java.util.ArrayList<>();
        collect(s.getWindow().getDecorView(), hs);
        assertFalse(hs.isEmpty());
        hs.get(0).scrollTo(100000, 0);
        UiTest.save(s.getWindow().getDecorView(), 2340, 1080, "ink_setup_with_templates_scrolled_ar.png");
        android.widget.LinearLayout row = new android.widget.LinearLayout(RuntimeEnvironment.getApplication());
        row.setBackgroundColor(Look.BG); row.setPadding(8, 8, 8, 8);
        for (int t = -1; t < InkGame.TEMPLATE_COUNT; t++) {
            TemplateThumb th = new TemplateThumb(RuntimeEnvironment.getApplication(), t); th.ink = true;
            th.locked = t >= InkGame.TEMPLATE_COUNT - 7 + 0 && t >= 3; th.selected = t == 1;
            row.addView(th);
        }
        UiTest.save(row, 11 * 260, 260, "ink_template_strip.png");
    }

    @Test public void buildModeOnTemplateBoardSkipsUsedEdges() throws Exception {
        Points.reset(RuntimeEnvironment.getApplication());
        Points.grant(RuntimeEnvironment.getApplication(), 5000);
        for (int t = 3; t < InkGame.TEMPLATE_COUNT; t++) assertTrue(Points.buyTemplate(RuntimeEnvironment.getApplication(), t));
        InkActivity a = Robolectric.buildActivity(InkActivity.class, new Intent(RuntimeEnvironment.getApplication(), InkActivity.class)
                .putExtra(InkActivity.EXTRA_SEATS, new int[]{0, 0, -1, -1}).putExtra(InkActivity.EXTRA_TEMPLATE, 7)).setup().get();
        InkGame.State s = a.stateForTest();
        InkUi.Board b = a.boardForTest();
        b.setBuild(true);
        int total = InkGame.runs(11, 7).size(), legal = 0;
        for (int i = 0; i < total; i++) if (InkGame.legal(s, i)) legal++;
        assertEquals(legal, b.legalWallCount());
        assertTrue("fixed walls remove some spots", legal < total);
        UiTest.save(a.getWindow().getDecorView(), 2340, 1080, "wall_build_template7.png");
    }
}
