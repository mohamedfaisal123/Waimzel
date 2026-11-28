package com.aftermove.game;

import android.content.Context;
import android.content.SharedPreferences;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.os.Handler;
import android.os.Looper;
import android.view.HapticFeedbackConstants;
import android.view.View;

/** Move feedback (short tick and vibration) plus the saved controls for it and for new-match defaults. */
public final class Feedback {
    private Feedback() { }

    private static SharedPreferences sp(Context c) { return c.getSharedPreferences("aftermove_settings", Context.MODE_PRIVATE); }

    public static boolean sound(Context c) { return sp(c).getBoolean("sound", true); }
    public static boolean haptics(Context c) { return sp(c).getBoolean("haptics", true); }
    public static void setSound(Context c, boolean on) { sp(c).edit().putBoolean("sound", on).apply(); }
    /** Calm background music, on unless the player turns it off. */
    public static boolean music(Context c) { return sp(c).getBoolean("music", true); }
    public static void setMusic(Context c, boolean on) { sp(c).edit().putBoolean("music", on).apply(); }
    public static void setHaptics(Context c, boolean on) { sp(c).edit().putBoolean("haptics", on).apply(); }

    /** Effects volume 1 (low) to 3 (high); 2 is the normal level the game had before this setting existed. */
    public static int volume(Context c) { return Math.max(1, Math.min(3, sp(c).getInt("volume", 2))); }
    public static void setVolume(Context c, int v) { sp(c).edit().putInt("volume", Math.max(1, Math.min(3, v))).apply(); }
    /** Music volume, separate from the sound effects volume above (1 low, 2 medium, 3 high). */
    public static int musicVolume(Context c) { return Math.max(1, Math.min(3, sp(c).getInt("music_volume", 2))); }
    public static void setMusicVolume(Context c, int v) { sp(c).edit().putInt("music_volume", Math.max(1, Math.min(3, v))).apply(); }
    public static float musicScale(Context c) { int v = musicVolume(c); return v == 1 ? 0.5f : v == 3 ? 1.6f : 1f; }
    public static float volumeScale(Context c) { int v = volume(c); return v == 1 ? 0.5f : v == 3 ? 1.6f : 1f; }

    /** Computer level used for new seats: 1 to 3. */
    public static int level(Context c) { return Math.max(1, Math.min(3, sp(c).getInt("level", 2))); }
    public static void setLevel(Context c, int v) { sp(c).edit().putInt("level", Math.max(1, Math.min(3, v))).apply(); }
    /** Seats filled at the start of a new setup: 2 to 4. */
    public static int players(Context c) { return Math.max(2, Math.min(4, sp(c).getInt("players", 2))); }
    public static void setPlayers(Context c, int v) { sp(c).edit().putInt("players", Math.max(2, Math.min(4, v))).apply(); }

    /** One short tick and vibration for a move, each only when switched on. */
    public static void move(Context c, View v) {
        if (haptics(c) && v != null) {
            try { v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY); } catch (RuntimeException ignored) { }
        }
        if (sound(c)) {
            try {
                final ToneGenerator tg = new ToneGenerator(AudioManager.STREAM_MUSIC, Math.min(100, Math.round(35 * volumeScale(c))));
                tg.startTone(ToneGenerator.TONE_PROP_BEEP, 40);
                new Handler(Looper.getMainLooper()).postDelayed(tg::release, 200);
            } catch (RuntimeException ignored) { }
        }
    }
}
