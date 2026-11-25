package com.aftermove.game;

import static org.junit.Assert.*;

import com.aftermove.game.net.OnlineClient;
import com.aftermove.game.net.WebSocketTransport;
import java.io.*;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.concurrent.*;
import org.junit.Test;

/** Local loopback servers only (plain http/ws). Not the deployed server (none exists), not TLS. */
public class OnlineClientTest {
    private static void http(ServerSocket ss, String status, String body) {
        Thread t = new Thread(() -> {
            try (Socket c = ss.accept()) {
                InputStream in = c.getInputStream(); StringBuilder h = new StringBuilder(); int x;
                while (!h.toString().endsWith("\r\n\r\n") && (x = in.read()) != -1) h.append((char) x);
                assertTrue(h.toString().startsWith("POST /create "));
                byte[] b = body.getBytes(StandardCharsets.UTF_8);
                c.getOutputStream().write(("HTTP/1.1 " + status + "\r\nContent-Length: " + b.length + "\r\nConnection: close\r\n\r\n").getBytes());
                c.getOutputStream().write(b); c.getOutputStream().flush();
            } catch (Exception ignored) { }
        });
        t.setDaemon(true); t.start();
    }

    @Test public void createParsesAValidReply() throws Exception {
        ServerSocket ss = new ServerSocket(0);
        http(ss, "200 OK", "{\"code\":\"ABCD2345\",\"hostKey\":\"0123456789abcdef0123456789abcdef\"}");
        OnlineClient.Created c = OnlineClient.create("http://127.0.0.1:" + ss.getLocalPort());
        assertEquals("ABCD2345", c.code); assertEquals("0123456789abcdef0123456789abcdef", c.hostKey);
    }

    @Test public void createRejectsMalformedOrRefusedReplies() throws Exception {
        String[][] bad = {{"200 OK", "{\"code\":\"abc\",\"hostKey\":\"0123456789abcdef0123456789abcdef\"}"}, {"200 OK", "{\"code\":\"ABCD2345\",\"hostKey\":\"short\"}"}, {"200 OK", "{}"}, {"503 Service Unavailable", "busy"}};
        for (String[] b : bad) {
            ServerSocket ss = new ServerSocket(0); http(ss, b[0], b[1]);
            try { OnlineClient.create("http://127.0.0.1:" + ss.getLocalPort()); fail("accepted " + b[1]); } catch (IOException expected) { }
        }
    }

    @Test public void openRejectsABadCodeWithoutConnecting() throws Exception {
        try { OnlineClient.open("127.0.0.1", 1, false, "bad code"); fail(); } catch (IOException | RuntimeException expected) { }
    }

    @Test public void guestHelloGetsASeatAndTokenThenLinesFlow() throws Exception {
        ServerSocket ss = new ServerSocket(0);
        BlockingQueue<String> got = new LinkedBlockingQueue<>();
        Thread srv = new Thread(() -> {
            try (Socket c = ss.accept()) {
                InputStream in = c.getInputStream(); OutputStream out = c.getOutputStream();
                StringBuilder h = new StringBuilder(); int x;
                while (!h.toString().endsWith("\r\n\r\n") && (x = in.read()) != -1) h.append((char) x);
                String key = null; for (String l : h.toString().split("\r\n")) if (l.startsWith("Sec-WebSocket-Key:")) key = l.substring(18).trim();
                assertTrue(h.toString().startsWith("GET /ws/ABCD2345 "));
                String acc = Base64.getEncoder().encodeToString(MessageDigest.getInstance("SHA-1").digest((key + "258EAFA5-E914-47DA-95CA-C5AB0DC85B11").getBytes()));
                out.write(("HTTP/1.1 101 Switching Protocols\r\nUpgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Accept: " + acc + "\r\n\r\n").getBytes());
                int b0 = in.read(), b1 = in.read(); int len = b1 & 0x7f; byte[] m = new byte[4]; in.read(m, 0, 4); byte[] p = new byte[len]; int g = 0; while (g < len) g += in.read(p, g, len - g);
                for (int j = 0; j < len; j++) p[j] ^= m[j & 3];
                got.add(new String(p, StandardCharsets.UTF_8));
                for (String s : new String[]{"OK|2|tok123", "W|hello"}) { byte[] msg = s.getBytes(); out.write(0x81); out.write(msg.length); out.write(msg); }
                out.flush(); Thread.sleep(300);
            } catch (Exception e) { got.add("ERR " + e); }
        });
        srv.setDaemon(true); srv.start();
        WebSocketTransport t = OnlineClient.open("127.0.0.1", ss.getLocalPort(), false, "ABCD2345");
        BlockingQueue<String> lines = new LinkedBlockingQueue<>();
        OnlineClient.Handshake hs = OnlineClient.listen(t, new com.aftermove.game.net.Transport.Listener() {
            @Override public void onLine(String l) { lines.add(l); }
            @Override public void onClosed() { }
        });
        t.start();
        OnlineClient.hello(t, null, "Sam|x");
        OnlineClient.Seat seat = hs.await(3000);
        assertNotNull(seat); assertEquals(2, seat.seat); assertEquals("tok123", seat.token);
        assertEquals("W|hello", lines.poll(3, TimeUnit.SECONDS));
        assertEquals("1|H|guest|Sam x", got.poll(3, TimeUnit.SECONDS));
    }
}
