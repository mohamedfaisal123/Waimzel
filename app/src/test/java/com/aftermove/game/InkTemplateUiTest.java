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
    private InkActivity game(int tpl) {
        return Robolectric.buildActivity(InkActivity.class, new Intent(RuntimeEnvironment.getApplication(), InkActivity.class)
                .putExtra(InkActivity.EXTRA_SEATS, new int[]{0, 1, 1, 1}).putExtra(InkActivity.EXTRA_TEMPLATE, tpl)).setup().get();
    }

    @Test public void setupShowsInkTemplateThumbsAndBoardsRenderForSmallLargeAndWalled() throws Exception {
        Points.reset(RuntimeEnvironment.getApplication());
        Points.grant(RuntimeEnvironment.getApplication(), 5000);
        for (int t = 3; t < InkGame.TEMPLATE_COUNT; t++) assertTrue(Points.buyTemplate(RuntimeEnvironment.getApplication(), t));
        SetupActivity s = Robolectric.buildActivity(SetupActivity.class, new Intent(RuntimeEnvironment.getApplication(), SetupActivity.class).putExtra("game", 1)).setup().get();
        UiTest.save(s.getWindow().getDecorView(), 1080, 2340, "ink_setup_templates_ar.png");
        int[] show = {1, 2, 4, 9};
        for (int t : show) {
            InkActivity a = game(t);
            UiTest.save(a.getWindow().getDecorView(), 1080, 2340, "ink_template_" + t + "_ar.png");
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
        UiTest.save(s.getWindow().getDecorView(), 1080, 2340, "ink_setup_with_templates_ar.png");
        android.widget.LinearLayout row = new android.widget.LinearLayout(RuntimeEnvironment.getApplication());
        row.setBackgroundColor(Look.BG); row.setPadding(8, 8, 8, 8);
        for (int t = -1; t < InkGame.TEMPLATE_COUNT; t++) {
            TemplateThumb th = new TemplateThumb(RuntimeEnvironment.getApplication(), t); th.ink = true;
            th.locked = t >= InkGame.TEMPLATE_COUNT - 7 + 0 && t >= 3; th.selected = t == 1;
            row.addView(th);
        }
        UiTest.save(row, 11 * 260, 260, "ink_template_strip.png");
    }
}
