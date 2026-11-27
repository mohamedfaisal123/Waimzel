package com.aftermove.game.net;

import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Base64;
import java.util.regex.Pattern;

/**
 * Client for a stage room: up to 10 players, relayed by the server (no host phone), live character presence, dance ids, chat and push-to-talk voice.
 * Protocol (lines over a Transport; the server stamps the seat on everything it forwards):
 *   out: H|join|name|outfit|level, P|x|y|face|dance, E|dance, F|base64(voice), C|text, L|level
 *   in:  OK|seat|token, seat|J|name|outfit|level, seat|Z, seat|P|x|y|face|dance, seat|E|dance, seat|F|base64, seat|C|text, seat|L|level, X (full)
 * Voice goes out as batches of {@link #BATCH} codec frames (100 ms) so a talker sends 10 messages a second, not 50.
 * Simulation only: tested with in-memory links and local loopback servers, not on a device.
 */
public final class StageClient implements Transport.Listener {
    public static final int BATCH = 5, SEATS = 10;
    private static final Pattern CODE = Pattern.compile("^[A-Z0-9]{8}$");

    public interface Events {
        void onSeat(int seat);
        void onRoomMax(int max);                                         // the size the creator set (10 for an open room)
        void onJoin(int seat, String name, int outfit, int level);
        void onLeave(int seat);
        void onPresence(int seat, int x, int y, int face, int dance);   // x and y 0..1000 across the stage
        void onDance(int seat, int dance);
        void onChat(int seat, String text);
        void onLevel(int seat, int level);
        void onVoice(int seat, byte[] frame);                            // one codec frame (160 bytes)
        void onClosed(boolean full);
    }

    private final Transport t; private final Events ev;
    private int seat = -1; private final java.io.ByteArrayOutputStream batch = new java.io.ByteArrayOutputStream(); private int inBatch;
    private int sentPresence;

    public StageClient(Transport t, Events ev) { this.t = t; this.ev = ev; t.setListener(this); }

    public void join(String name, int outfit, int level) { t.send("H|join|" + name.replace("|", " ").replace("\n", " ") + "|" + outfit + "|" + level); }
    public int seat() { return seat; }
    public void sendPresence(int x, int y, int face, int dance) { sentPresence++; t.send("P|" + clamp(x, 0, 1000) + "|" + clamp(y, 0, 1000) + "|" + clamp(face, 0, 10) + "|" + clamp(dance, -1, 9)); }
    public int presenceSent() { return sentPresence; }
    public void sendDance(int dance) { t.send("E|" + clamp(dance, -1, 9)); }
    public void sendChat(String text) { t.send("C|" + text.replace("|", " ").replace("\n", " ")); }
    public void sendLevel(int level) { t.send("L|" + level); }
    /** Collects codec frames and sends one message per {@link #BATCH} frames. */
    public synchronized void sendVoiceFrame(byte[] frame) {
        if (frame == null || frame.length != VoiceCodec.FRAME) return;
        batch.write(frame, 0, frame.length);
        if (++inBatch >= BATCH) flushVoice();
    }
    public synchronized void flushVoice() {
        if (inBatch == 0) return;
        t.send("F|" + Base64.getEncoder().encodeToString(batch.toByteArray())); batch.reset(); inBatch = 0;
    }
    public void close() { t.close(); }

    @Override public void onLine(String line) {
        if (line.equals("X")) { ev.onClosed(true); return; }
        String[] p = line.split("\\|", -1);
        try {
            if (p[0].equals("OK") && p.length >= 2) { seat = Integer.parseInt(p[1]); ev.onSeat(seat); if (p.length >= 4) { int mx = Integer.parseInt(p[3]); if (mx >= 2 && mx <= SEATS) ev.onRoomMax(mx); } return; }
            if (p.length < 2) return;
            int s = Integer.parseInt(p[0]);
            if (s < 0 || s >= SEATS) return;
            switch (p[1]) {
                case "J": if (p.length >= 5) ev.onJoin(s, p[2], Integer.parseInt(p[3]), Integer.parseInt(p[4])); break;
                case "Z": ev.onLeave(s); break;
                case "P": if (p.length >= 6) ev.onPresence(s, Integer.parseInt(p[2]), Integer.parseInt(p[3]), Integer.parseInt(p[4]), Integer.parseInt(p[5])); break;
                case "E": if (p.length >= 3) ev.onDance(s, Integer.parseInt(p[2])); break;
                case "C": ev.onChat(s, line.substring(line.indexOf("|C|") + 3)); break;
                case "L": if (p.length >= 3) ev.onLevel(s, Integer.parseInt(p[2])); break;
                case "F": if (p.length >= 3) unpack(s, p[2]); break;
                default: break;
            }
        } catch (NumberFormatException | ArrayIndexOutOfBoundsException ignored) { }
    }

    private void unpack(int s, String b64) {
        byte[] all;
        try { all = Base64.getDecoder().decode(b64); } catch (IllegalArgumentException e) { return; }
        if (all.length == 0 || all.length % VoiceCodec.FRAME != 0 || all.length > BATCH * VoiceCodec.FRAME * 2) return;
        for (int o = 0; o < all.length; o += VoiceCodec.FRAME) ev.onVoice(s, java.util.Arrays.copyOfRange(all, o, o + VoiceCodec.FRAME));
    }

    @Override public void onClosed() { ev.onClosed(false); }

    private static int clamp(int v, int a, int b) { return Math.max(a, Math.min(b, v)); }

    // ---- REST: create a room, or ask the matcher for one near a level (blocking: run off the UI thread)
    /** max 0 = open room (up to 10); 2..10 = a fixed size the server never lets anyone exceed. */
    public static String create(String base, int max) throws java.io.IOException { return post(base + "/stage/create" + (max >= 2 ? "?max=" + max : "")); }
    public static String match(String base, int level) throws java.io.IOException { return post(base + "/stage/match?level=" + level); }
    private static String post(String url) throws java.io.IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setRequestMethod("POST"); c.setConnectTimeout(8000); c.setReadTimeout(8000); c.setDoOutput(true); c.setFixedLengthStreamingMode(0);
        try {
            if (c.getResponseCode() != 200) throw new java.io.IOException("refused " + c.getResponseCode());
            java.io.ByteArrayOutputStream b = new java.io.ByteArrayOutputStream(); byte[] buf = new byte[256]; int n;
            java.io.InputStream in = c.getInputStream();
            while ((n = in.read(buf)) > 0) { b.write(buf, 0, n); if (b.size() > 1024) throw new java.io.IOException("reply too large"); }
            String s = b.toString("UTF-8"); int i = s.indexOf("\"code\""); if (i < 0) throw new java.io.IOException("bad reply");
            int a = s.indexOf('"', s.indexOf(':', i) + 1), e = s.indexOf('"', a + 1);
            String code = a < 0 || e < 0 ? "" : s.substring(a + 1, e);
            if (!CODE.matcher(code).matches()) throw new java.io.IOException("bad code");
            return code;
        } finally { c.disconnect(); }
    }
    public static boolean validCode(String c) { return c != null && CODE.matcher(c).matches(); }
}
