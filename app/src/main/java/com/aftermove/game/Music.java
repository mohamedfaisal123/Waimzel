package com.aftermove.game;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.media.MediaPlayer;
import android.os.Handler;
import android.os.Looper;

/** Energetic looping background music (self-generated, see tools/gen_energetic_music.py). Plays while any screen is visible and Music is on. */
final class Music {
    private Music() { }
    private static MediaPlayer mp;
    private static int visible;
    private static final Handler H = new Handler(Looper.getMainLooper());
    private static final Runnable PAUSE = () -> { if (visible <= 0 && mp != null) { try { if (mp.isPlaying()) mp.pause(); } catch (RuntimeException ignored) { } } };

    static boolean playing() { try { return mp != null && mp.isPlaying(); } catch (RuntimeException e) { return false; } }
    static float level(Context c) { return Math.min(0.5f, 0.28f * Feedback.musicScale(c)); }   // own volume, not the sound effects one

    static void screenShown(Context c) { visible++; H.removeCallbacks(PAUSE); sync(c.getApplicationContext()); }
    static void screenHidden() { visible = Math.max(0, visible - 1); H.removeCallbacks(PAUSE); H.postDelayed(PAUSE, 700); }

    /** Applies the saved on/off and volume to the player (also called right after a Settings change). */
    static void sync(Context c) {
        try {
            if (!Feedback.music(c)) { if (mp != null && mp.isPlaying()) mp.pause(); return; }
            if (visible <= 0) return;
            if (mp == null) {
                mp = new MediaPlayer();
                try (AssetFileDescriptor fd = c.getAssets().openFd("music/energetic.ogg")) { mp.setDataSource(fd.getFileDescriptor(), fd.getStartOffset(), fd.getLength()); }
                mp.setLooping(true); mp.prepare();
            }
            float v = level(c); mp.setVolume(v, v);
            if (!mp.isPlaying()) mp.start();
        } catch (Exception e) { try { if (mp != null) mp.release(); } catch (RuntimeException ignored) { } mp = null; }
    }
}
