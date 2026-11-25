package com.aftermove.game.net;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * Minimal RFC 6455 text-frame client over a {@link Socket} (use an SSLSocket for wss). No dependencies.
 * Every outgoing line is sent as "n|line" with n strictly increasing, which the rooms server checks (order and replay).
 * Incoming text frames are delivered to the listener one line each. Not run against the real server; tested against a local loopback server only.
 */
public final class WebSocketTransport implements Transport {
    private static final int MAX_FRAME = 1 << 16;
    private final Socket sock; private final InputStream in; private final OutputStream out;
    private final SecureRandom rnd = new SecureRandom();
    private Listener l; private volatile boolean open; private long seq;

    /** Performs the HTTP upgrade on an already connected socket. Throws IOException if the server does not answer 101 with the right accept key. */
    public WebSocketTransport(Socket s, String host, String path) throws IOException {
        sock = s; in = s.getInputStream(); out = s.getOutputStream();
        byte[] k = new byte[16]; rnd.nextBytes(k);
        String key = Base64.getEncoder().encodeToString(k);
        String req = "GET " + path + " HTTP/1.1\r\nHost: " + host + "\r\nUpgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Key: " + key + "\r\nSec-WebSocket-Version: 13\r\n\r\n";
        out.write(req.getBytes(StandardCharsets.US_ASCII)); out.flush();
        String head = readHead();
        if (!head.startsWith("HTTP/1.1 101")) throw new IOException("upgrade refused");
        String want;
        try { want = Base64.getEncoder().encodeToString(MessageDigest.getInstance("SHA-1").digest((key + "258EAFA5-E914-47DA-95CA-C5AB0DC85B11").getBytes(StandardCharsets.US_ASCII))); }
        catch (java.security.NoSuchAlgorithmException e) { throw new IOException(e); }
        boolean ok = false;
        for (String line : head.split("\r\n")) if (line.toLowerCase().startsWith("sec-websocket-accept:") && line.substring(21).trim().equals(want)) ok = true;
        if (!ok) throw new IOException("bad accept key");
        open = true;
    }

    private String readHead() throws IOException {
        ByteArrayOutputStream b = new ByteArrayOutputStream(); int c, state = 0;
        while (state < 4 && (c = in.read()) != -1) {
            b.write(c);
            state = (c == '\r' && (state == 0 || state == 2)) ? state + 1 : (c == '\n' && (state == 1 || state == 3)) ? state + 1 : 0;
            if (b.size() > 8192) throw new IOException("header too large");
        }
        if (state < 4) throw new IOException("closed");
        return b.toString("US-ASCII");
    }

    /** Starts the reader thread; call after setListener. */
    public void start() {
        Thread t = new Thread(this::loop, "ws-read"); t.setDaemon(true); t.start();
    }

    @Override public void setListener(Listener x) { l = x; }
    @Override public boolean isOpen() { return open; }
    @Override public synchronized void send(String line) {
        if (!open) return;
        try { frame(0x1, ("" + (++seq) + "|" + line).getBytes(StandardCharsets.UTF_8)); } catch (IOException e) { shut(); }
    }
    @Override public void close() { if (open) { try { frame(0x8, new byte[0]); } catch (IOException ignored) { } } shut(); }

    private synchronized void frame(int op, byte[] p) throws IOException {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        b.write(0x80 | op);
        if (p.length < 126) b.write(0x80 | p.length);
        else if (p.length < 65536) { b.write(0x80 | 126); b.write(p.length >> 8); b.write(p.length); }
        else throw new IOException("frame too large");
        byte[] m = new byte[4]; rnd.nextBytes(m); b.write(m);
        for (int i = 0; i < p.length; i++) b.write(p[i] ^ m[i & 3]);
        out.write(b.toByteArray()); out.flush();
    }

    private void loop() {
        try {
            ByteArrayOutputStream msg = new ByteArrayOutputStream();
            while (open) {
                int b0 = in.read(), b1 = in.read(); if (b0 < 0 || b1 < 0) break;
                int op = b0 & 0x0f; boolean fin = (b0 & 0x80) != 0; long len = b1 & 0x7f;
                if ((b1 & 0x80) != 0) break;   // servers must not mask
                if (len == 126) len = (in.read() << 8) | in.read();
                else if (len == 127) break;    // frames over 64 KB are not accepted
                if (len > MAX_FRAME) break;
                byte[] p = new byte[(int) len]; int got = 0;
                while (got < len) { int r = in.read(p, got, (int) len - got); if (r < 0) throw new IOException("eof"); got += r; }
                if (op == 0x8) break;
                if (op == 0x9) { frame(0xA, p); continue; }
                if (op == 0xA) continue;
                msg.write(p);
                if (msg.size() > MAX_FRAME) break;
                if (fin && (op == 0x1 || op == 0x0)) { String s = new String(msg.toByteArray(), StandardCharsets.UTF_8); msg.reset(); if (l != null) l.onLine(s); }
            }
        } catch (IOException ignored) { }
        shut();
    }

    private void shut() {
        boolean was = open; open = false;
        try { sock.close(); } catch (IOException ignored) { }
        if (was && l != null) l.onClosed();
    }
}
