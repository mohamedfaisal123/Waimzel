package com.aftermove.game;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import java.util.Locale;

/** App language. Order: Arabic, English, Chinese, German, Spanish, Italian. Each name is written in its own language. */
public final class Lang {
    private Lang() {}
    public static final String[] CODES = {"ar", "en", "zh", "de", "es", "it"};
    public static final String[] NAMES = {"العربية", "English", "中文", "Deutsch", "Español", "Italiano"};
    private static SharedPreferences sp(Context c) { return c.getSharedPreferences("aftermove_settings", Context.MODE_PRIVATE); }

    /** Saved choice; first run follows the phone language when it is one of the six, else English. */
    public static String get(Context c) {
        String s = sp(c).getString("lang", null);
        if (s != null) return s;
        String sys = Locale.getDefault().getLanguage();
        for (String k : CODES) if (k.equals(sys)) return k;
        return "en";
    }
    public static void set(Context c, String code) { sp(c).edit().putString("lang", code).apply(); }

    public static Context wrap(Context base) {
        Locale l = new Locale(get(base));
        Locale.setDefault(l);
        Configuration cfg = new Configuration(base.getResources().getConfiguration());
        cfg.setLocale(l); cfg.setLayoutDirection(l);
        return base.createConfigurationContext(cfg);
    }
}
