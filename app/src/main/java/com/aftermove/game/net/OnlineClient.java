package com.aftermove.game.net;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;
import javax.net.ssl.SSLSocketFactory;

/**
 * Client side of the online rooms server: create a room (HTTPS POST /create), then open a WebSocket to /ws/CODE and say hello.
 * The room code only finds a room. A host proves itself with the hostKey from /create; a guest gets a per-session token from the server.
 * Not run against a deployed server (none is deployed); tested against local loopback servers only. TLS: the certificate chain is checked by the platform and the host name is checked explicitly (endpoint identification plus a hostname verifier); plain ws is for loopback tests only. The TLS path itself is not exercised by tests yet. Blocking calls: run off the UI thread.
 */
public final class OnlineClient {
    private static final Pattern CODE = Pattern.compile("^[A-Z0-9]{8}$"), KEY = Pattern.compile("^[0-9a-f]{32}$");

    public static final class Created {
        public final String code, hostKey;
        Created(String c, String k) { code = c; hostKey = k; }
    }

    /** What the server said after hello: our seat (0 is the host) and, for a guest, the reconnect token. */
    public static final class Seat {
        public final int seat; public final String token;
        Seat(int s, String t) { seat = s; token = t; }
    }

    /** POST base + "/create". Rejects anything that is not exactly {code, hostKey} in the expected shape. */
    public static Created create(String base) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(base + "/create").openConnection();
        c.setRequestMethod("POST"); c.setConnectTimeout(8000); c.setReadTimeout(8000); c.setDoOutput(true); c.setFixedLengthStreamingMode(0);
        try {
            if (c.getResponseCode() != 200) throw new IOException("create refused: " + c.getResponseCode());
            String body = readAll(c.getInputStream(), 2048);
            String code = field(body, "code"), key = field(body, "hostKey");
            if (code == null || key == null || !CODE.matcher(code).matches() || !KEY.matcher(key).matches()) throw new IOException("bad create reply");
            return new Created(code, key);
        } finally { c.disconnect(); }
    }

    /** Opens the socket (TLS when tls is true), upgrades, and returns the transport. The caller sets a listener, calls start(), then {@link #hello}. */
    public static WebSocketTransport open(String host, int port, boolean tls, String code) throws IOException {
        if (!CODE.matcher(code).matches()) throw new IOException("bad code");
        return openPath(host, port, tls, "/ws/" + code);
    }

    /** Same as {@link #open} for any server path (the stage rooms use /stage/CODE). */
    public static WebSocketTransport openPath(String host, int port, boolean tls, String path) throws IOException {
        Socket raw = new Socket(); raw.connect(new InetSocketAddress(host, port), 8000); raw.setSoTimeout(0);
        Socket s = raw;
        if (tls) {
            javax.net.ssl.SSLSocket ss = (javax.net.ssl.SSLSocket) ((SSLSocketFactory) SSLSocketFactory.getDefault()).createSocket(raw, host, port, true);
            javax.net.ssl.SSLParameters sp = ss.getSSLParameters(); sp.setEndpointIdentificationAlgorithm("HTTPS"); ss.setSSLParameters(sp);   // verify the certificate matches the host name
            ss.startHandshake();
            if (!javax.net.ssl.HttpsURLConnection.getDefaultHostnameVerifier().verify(host, ss.getSession())) { ss.close(); throw new IOException("host name does not match the certificate"); }
            s = ss;
        }
        return new WebSocketTransport(s, host, path);
    }

    /** Host hello needs the hostKey; a guest hello carries a display name (no separators allowed in it). */
    public static void hello(Transport t, String hostKey, String guestName) {
        if (hostKey != null) t.send("H|host|" + hostKey);
        else t.send("H|guest|" + guestName.replace("|", " ").replace("\n", " "));
    }

    /** Install first (before start()), then hello, then await. Forwards every line after the first ("OK|seat[|token]") to the real listener. */
    public static final class Handshake {
        private final BlockingQueue<Seat> q = new LinkedBlockingQueue<>();
        /** Returns the seat, or null on timeout, refusal or a closed link. */
        public Seat await(long timeoutMs) throws InterruptedException {
            Seat s = q.poll(timeoutMs, TimeUnit.MILLISECONDS);
            return s == null || s.seat < 0 ? null : s;
        }
    }

    public static Handshake listen(Transport t, final Transport.Listener after) {
        final Handshake h = new Handshake(); final boolean[] seated = {false};
        t.setListener(new Transport.Listener() {
            @Override public void onLine(String line) {
                if (!seated[0]) {
                    seated[0] = true;
                    String[] p = line.split("\\|");
                    try { h.q.add(p.length >= 2 && p[0].equals("OK") ? new Seat(Integer.parseInt(p[1]), p.length > 2 ? p[2] : null) : new Seat(-1, null)); }
                    catch (NumberFormatException e) { h.q.add(new Seat(-1, null)); }
                    return;
                }
                if (after != null) after.onLine(line);
            }
            @Override public void onClosed() { h.q.add(new Seat(-1, null)); if (after != null) after.onClosed(); }
        });
        return h;
    }

    private static String readAll(InputStream in, int max) throws IOException {
        ByteArrayOutputStream b = new ByteArrayOutputStream(); byte[] buf = new byte[512]; int n;
        while ((n = in.read(buf)) > 0) { b.write(buf, 0, n); if (b.size() > max) throw new IOException("reply too large"); }
        return new String(b.toByteArray(), StandardCharsets.UTF_8);
    }

    private static String field(String json, String name) {
        int i = json.indexOf("\"" + name + "\""); if (i < 0) return null;
        int a = json.indexOf('"', json.indexOf(':', i) + 1); if (a < 0) return null;
        int b = json.indexOf('"', a + 1); return b < 0 ? null : json.substring(a + 1, b);
    }
}
