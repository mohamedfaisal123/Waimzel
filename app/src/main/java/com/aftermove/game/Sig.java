package com.aftermove.game;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Request signing for the account server. The key is derived from the session token the phone already holds, so nothing extra is stored.
 * The server checks method, path, body, time and a one-time nonce, so an edited, old or replayed request is refused.
 * Honest limit: a modified app can still sign, so the server rules and caps are the real protection.
 */
final class Sig {
    private Sig() {}
    static String hex(byte[] b) { StringBuilder s = new StringBuilder(); for (byte x : b) s.append(String.format("%02x", x & 0xff)); return s.toString(); }
    static String sha256(String s) { try { return hex(MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8))); } catch (Exception e) { throw new IllegalStateException(e); } }
    static String keyOf(String token) { return sha256("sig:" + token); }
    /** HMAC-SHA256 over "ts.nonce.METHOD.path.sha256(body)", keyed by the hex key text. Same string the server builds. */
    static String sign(String token, long ts, String nonce, String method, String path, String body) {
        try {
            Mac m = Mac.getInstance("HmacSHA256"); m.init(new SecretKeySpec(keyOf(token).getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return hex(m.doFinal((ts + "." + nonce + "." + method + "." + path + "." + sha256(body == null ? "" : body)).getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) { throw new IllegalStateException(e); }
    }
    static String nonce() { byte[] b = new byte[12]; new java.security.SecureRandom().nextBytes(b); return hex(b); }
}
