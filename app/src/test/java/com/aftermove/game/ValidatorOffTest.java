package com.aftermove.game;

import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

/** The AdMob Native Validator popup (test ads only) is switched off in the manifest. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class ValidatorOffTest {
    @Test public void flagIsFalse() throws Exception {
        android.app.Application a = RuntimeEnvironment.getApplication();
        ApplicationInfo ai = a.getPackageManager().getApplicationInfo(a.getPackageName(), PackageManager.GET_META_DATA);
        assertTrue(ai.metaData.containsKey("com.google.android.gms.ads.flag.NATIVE_AD_DEBUGGER_ENABLED"));
        assertFalse(ai.metaData.getBoolean("com.google.android.gms.ads.flag.NATIVE_AD_DEBUGGER_ENABLED", true));
    }
}
