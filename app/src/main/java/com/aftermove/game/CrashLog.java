package com.aftermove.game;

import android.content.Context;
import android.content.SharedPreferences;

/** Keeps the last uncaught crash (time, thread, stack trace, no personal data) so it can be copied from Settings and read without a computer. */
final class CrashLog {
    private CrashLog() {}
    private static boolean installed;
    private static SharedPreferences sp(Context c) { return c.getApplicationContext().getSharedPreferences("waimzel_crash", Context.MODE_PRIVATE); }
    static synchronized void install(Context c) {
        if (installed) return; installed = true;
        final Context app = c.getApplicationContext();
        final Thread.UncaughtExceptionHandler prev = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((t, e) -> {
            try { sp(app).edit().putString("last", format(t, e)).commit(); } catch (Throwable ignored) { }
            if (prev != null) prev.uncaughtException(t, e);
        });
    }
    static String format(Thread t, Throwable e) {
        java.io.StringWriter w = new java.io.StringWriter(); e.printStackTrace(new java.io.PrintWriter(w));
        String s = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.US).format(new java.util.Date()) + " thread=" + t.getName() + "\n" + w;
        return s.length() > 6000 ? s.substring(0, 6000) : s;
    }
    /** Records a handled problem the same way, so a failure that did not crash the app can still be read. */
    static void note(Context c, Throwable e) { try { sp(c).edit().putString("last", format(Thread.currentThread(), e)).commit(); } catch (Throwable ignored) { } }
    static String last(Context c) { String s = sp(c).getString("last", ""); return s.isEmpty() ? null : s; }
    static void clear(Context c) { sp(c).edit().clear().commit(); }
}
