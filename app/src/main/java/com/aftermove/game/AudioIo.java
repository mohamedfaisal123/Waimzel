package com.aftermove.game;

import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioRecord;
import android.media.AudioTrack;
import android.media.MediaRecorder;
import com.aftermove.game.net.VoiceCodec;
import com.aftermove.game.net.VoiceSession;

/** Real microphone and speaker for voice rooms. Needs RECORD_AUDIO granted before the source is started. Not run on a device yet. */
final class AudioIo {
    private AudioIo() {}

    static final class Mic implements VoiceSession.Source {
        private AudioRecord rec;
        @SuppressWarnings("MissingPermission")
        @Override public void start() {
            int min = AudioRecord.getMinBufferSize(VoiceCodec.RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
            rec = new AudioRecord(MediaRecorder.AudioSource.VOICE_COMMUNICATION, VoiceCodec.RATE, AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT, Math.max(min, VoiceCodec.FRAME * 8));
            if (rec.getState() == AudioRecord.STATE_INITIALIZED) rec.startRecording();
        }
        @Override public int read(short[] buf) {
            if (rec == null || rec.getState() != AudioRecord.STATE_INITIALIZED) return -1;
            int got = 0;
            while (got < buf.length) { int r = rec.read(buf, got, buf.length - got); if (r <= 0) return -1; got += r; }
            return got;
        }
        @Override public void stop() { if (rec != null) { try { rec.stop(); } catch (IllegalStateException ignored) { } rec.release(); rec = null; } }
    }

    static final class Speaker implements VoiceSession.Sink {
        private AudioTrack track;
        @Override public void start() {
            int min = AudioTrack.getMinBufferSize(VoiceCodec.RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT);
            track = new AudioTrack(AudioManager.STREAM_VOICE_CALL, VoiceCodec.RATE, AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT, Math.max(min, VoiceCodec.FRAME * 16), AudioTrack.MODE_STREAM);
            track.play();
        }
        @Override public void write(short[] pcm) { if (track != null) track.write(pcm, 0, pcm.length); }
        @Override public void stop() { if (track != null) { try { track.stop(); } catch (IllegalStateException ignored) { } track.release(); track = null; } }
    }
}
