package com.aftermove.game;

import static org.junit.Assert.*;
import android.content.Context;
import android.content.res.Configuration;
import java.util.Locale;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

/** Simulation only (Robolectric, not on a device). The core player-facing strings exist in de, es, it, zh and keep their placeholders. */
@RunWith(RobolectricTestRunner.class)
public class LocaleCoreTest {
    private String get(String lang, int id, Object... a) {
        Configuration c = new Configuration(RuntimeEnvironment.getApplication().getResources().getConfiguration()); c.setLocale(new Locale(lang));
        Context x = RuntimeEnvironment.getApplication().createConfigurationContext(c); return x.getString(id, a);
    }
    @Test public void coreStringsAreTranslated() {
        String en = get("en", R.string.profile_err_login);
        for (String l : new String[]{"de", "es", "it", "zh"}) {
            assertNotEquals(l + " login error", en, get(l, R.string.profile_err_login));
            assertNotEquals(l + " tier", get("en", R.string.tier_3), get(l, R.string.tier_3));
            assertTrue(l + " positional args", get(l, R.string.store_confirm_coins, "X", 500).contains("500"));
            assertTrue(l + " name arg", get(l, R.string.store_confirm_coins, "X", 500).contains("X"));
        }
    }
}
