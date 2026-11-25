package com.aftermove.game.net;

import java.util.concurrent.ArrayBlockingQueue;

/**
 * Voice for a room: capture thread (Source) to frames to the room link, and incoming frames to a playback thread (Sink).
 * Who hears whom is decided by the host (RoomHub); this class only captures while the mic is on and plays while sound is on.
 */
public final class VoiceSession {
    public interface Source { void start(); int read(short[] buf); void stop(); }   // read blocks, returns samples read or -1
    public interface Sink { void start(); void write(short[] pcm); void stop(); }
    public interface Sender { void send(byte[] frame); }

    private final Source source; private final Sink sink; private final Sender sender;
    private volatile boolean micOn, soundOn = true, running;
    private final ArrayBlockingQueue<byte[]> inbox = new ArrayBlockingQueue<>(25);   // 500 ms; oldest frames dropped when full
    private Thread cap, play;
    private int sent, played, dropped;

    public VoiceSession(Source source, Sink sink, Sender sender) { this.source = source; this.sink = sink; this.sender = sender; }

    public synchronized void start() {
        if (running) return;
        running = true;
        sink.start();
        cap = new Thread(() -> {
            source.start();
            short[] buf = new short[VoiceCodec.FRAME];
            while (running) {
                int n = source.read(buf);
                if (n < 0) break;
                if (n == buf.length && micOn) { sender.send(VoiceCodec.encode(buf)); sent++; }
            }
            source.stop();
        }, "voice-capture");
        play = new Thread(() -> {
            while (running) {
                try {
                    byte[] f = inbox.poll(100, java.util.concurrent.TimeUnit.MILLISECONDS);
                    if (f != null) { sink.write(VoiceCodec.decode(f)); played++; }
                } catch (InterruptedException e) { break; }
            }
            sink.stop();
        }, "voice-play");
        cap.start(); play.start();
    }

    public synchronized void stop() {
        running = false;
        if (cap != null) cap.interrupt();
        if (play != null) play.interrupt();
    }

    public void setMicOn(boolean on) { micOn = on; }
    public void setSoundOn(boolean on) { soundOn = on; if (!on) inbox.clear(); }

    /** Frame from the room (any thread). */
    public void onFrame(byte[] frame) {
        if (!running || !soundOn || frame == null || frame.length == 0 || frame.length > 4 * VoiceCodec.FRAME) return;
        while (!inbox.offer(frame)) { inbox.poll(); dropped++; }
    }

    public int sentFrames() { return sent; } public int playedFrames() { return played; } public int droppedFrames() { return dropped; }
}
