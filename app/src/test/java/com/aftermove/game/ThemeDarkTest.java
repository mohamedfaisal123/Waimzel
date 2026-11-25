package com.aftermove.game;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-night-xxhdpi")
public class ThemeDarkTest {
    @Test public void darkRenders() throws Exception { ThemeTest.renders("dark", true); }
}
