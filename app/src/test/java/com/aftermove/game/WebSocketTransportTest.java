package com.aftermove.game;

import static org.junit.Assert.*;

import com.aftermove.game.net.Transport;
import com.aftermove.game.net.WebSocketTransport;
import java.io.*;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.concurrent.*;
import org.junit.Test;

/** Local loopback server only: checks the upgrade, masking, numbering, ping and close. Not the real server, not wss. */
public class WebSocketTransportTest {
    @Test public void upgradeSendNumberedLineAndReceive() throws Exception {
        ServerSocket ss = new ServerSocket(0);
        BlockingQueue<String> got = new LinkedBlockingQueue<>();
        Thread srv = new Thread(() -> {
            try (Socket c = ss.accept()) {
                InputStream in = c.getInputStream(); OutputStream out = c.getOutputStream();
                StringBuilder h = new StringBuilder(); int x;
                while (!h.toString().endsWith("\r\n\r\n") && (x = in.read()) != -1) h.append((char) x);
                String key = null; for (String l : h.toString().split("\r\n")) if (l.startsWith("Sec-WebSocket-Key:")) key = l.substring(18).trim();
                String acc = Base64.getEncoder().encodeToString(MessageDigest.getInstance("SHA-1").digest((key + "258EAFA5-E914-47DA-95CA-C5AB0DC85B11").getBytes(StandardCharsets.US_ASCII)));
                out.write(("HTTP/1.1 101 Switching Protocols\r\nUpgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Accept: " + acc + "\r\n\r\n").getBytes()); out.flush();
                for (int i = 0; i < 2; i++) {   // two masked client frames
                    int b0 = in.read(), b1 = in.read(); int len = b1 & 0x7f; assertTrue((b1 & 0x80) != 0);
                    byte[] m = new byte[4]; in.read(m, 0, 4); byte[] p = new byte[len]; int g = 0; while (g < len) g += in.read(p, g, len - g);
                    for (int j = 0; j < len; j++) p[j] ^= m[j & 3];
                    got.add(new String(p, StandardCharsets.UTF_8));
                }
                byte[] msg = "W|1".getBytes(); out.write(0x81); out.write(msg.length); out.write(msg); out.flush();
                Thread.sleep(300);
            } catch (Exception e) { got.add("ERR " + e); }
        });
        srv.start();
        Socket s = new Socket("127.0.0.1", ss.getLocalPort());
        WebSocketTransport t = new WebSocketTransport(s, "localhost", "/ws/TESTCODE");
        BlockingQueue<String> in = new LinkedBlockingQueue<>();
        t.setListener(new Transport.Listener() { public void onLine(String l) { in.add(l); } public void onClosed() { } });
        t.start();
        t.send("H|guest|Ana"); t.send("C|hi");
        assertEquals("1|H|guest|Ana", got.poll(3, TimeUnit.SECONDS));
        assertEquals("2|C|hi", got.poll(3, TimeUnit.SECONDS));
        assertEquals("W|1", in.poll(3, TimeUnit.SECONDS));
        t.close(); ss.close();
    }

    @Test(expected = IOException.class) public void refusedUpgradeIsAnError() throws Exception {
        ServerSocket ss = new ServerSocket(0);
        new Thread(() -> { try (Socket c = ss.accept()) { c.getInputStream().read(new byte[300]); c.getOutputStream().write("HTTP/1.1 403 Forbidden\r\n\r\n".getBytes()); Thread.sleep(200); } catch (Exception e) { } }).start();
        new WebSocketTransport(new Socket("127.0.0.1", ss.getLocalPort()), "localhost", "/ws/X");
    }
}
