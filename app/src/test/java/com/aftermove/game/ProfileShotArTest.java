package com.aftermove.game;

import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

/** Same Profile checks and pictures in Arabic (simulation only, mock data). */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "ar-w780dp-h360dp-xxhdpi")
public class ProfileShotArTest extends ProfileShotTest {
    @Override String lang() { return "ar"; }
}
