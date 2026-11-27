package com.aftermove.game;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;

/**
 * Quiet page-change sounds, made in code (no audio files, no music). A short airy whoosh for a tab change and a longer whoosh with a soft rising
 * chime for the Profile page. They follow the existing Sound switch and stay at low volume. Also opens a page with the shared motion.
 */
final class Sfx {
    private Sfx() {}
    static final int RATE = 22050;
    static final float VOLUME = 0.22f;
    static boolean quiet;   // set while a caller already played its own sound
    static int plays;   // counted for tests

    /** Mono 16-bit samples: band-moving noise with a smooth envelope, optionally with a soft chime tail. */
    static short[] whoosh(int ms, float sweepFrom, float sweepTo, boolean chime) {
        int n = RATE * ms / 1000; short[] out = new short[n];
        java.util.Random r = new java.util.Random(7); float lp = 0, hp = 0, prev = 0;
        for (int i = 0; i < n; i++) {
            float t = i / (float) n, env = (float) Math.sin(Math.PI * Math.min(1f, t * 1.15f)); env *= env;
            float a = sweepFrom + (sweepTo - sweepFrom) * t;                    // low-pass cut moves: the "air" travels
            float x = r.nextFloat() * 2f - 1f; lp += a * (x - lp); hp = lp - prev * 0.0f; prev = lp;
            float s = lp * 2.2f * env * 0.8f;
            if (chime) { float ct = Math.max(0f, t - 0.45f); float ce = (float) Math.exp(-6f * ct) * (t > 0.45f ? 1f : 0f);
                s += 0.35f * ce * (float) (Math.sin(2 * Math.PI * 880 * i / RATE) + 0.5 * Math.sin(2 * Math.PI * 1320 * i / RATE)) / 1.5f; }
            out[i] = (short) Math.max(-32767, Math.min(32767, s * 32767 * 0.5f));
        }
        return out;
    }

    private static void play(Context c, short[] pcm) {
        if (!Feedback.sound(c)) return;
        plays++;
        try {
            AudioTrack t = new AudioTrack.Builder()
                .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                .setAudioFormat(new AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(RATE).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setBufferSizeInBytes(pcm.length * 2).setTransferMode(AudioTrack.MODE_STATIC).build();
            t.write(pcm, 0, pcm.length); t.setVolume(Math.min(1f, VOLUME * Feedback.volumeScale(c))); t.play();
            new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(t::release, pcm.length * 1000L / RATE + 300);
        } catch (RuntimeException ignored) { }
    }

    private static short[] tab, page;
    static void tab(Context c) { if (tab == null) tab = whoosh(260, 0.05f, 0.30f, false); play(c, tab); }
    static void profile(Context c) { if (page == null) page = whoosh(480, 0.04f, 0.35f, true); play(c, page); }

    /** Opens a page (Profile, Rewards) with the shared slide-up/scale/fade motion and its sound. */
    static void open(Activity a, Intent i, boolean profile) {
        if (profile) profile(a); else tab(a);
        quiet = true; try { a.startActivity(i); } finally { quiet = false; }
        a.overridePendingTransition(R.anim.page_in, R.anim.page_behind);
    }
}
