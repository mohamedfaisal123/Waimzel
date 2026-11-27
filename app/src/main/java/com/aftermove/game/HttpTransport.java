package com.aftermove.game;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/** HTTPS-only transport to the account Worker. Refuses any endpoint that is not https. Not exercised against a real server yet. */
final class HttpTransport implements CloudSync.Transport {
    private final String base;
    HttpTransport(String base) throws IOException { if (base == null || !base.startsWith("https://")) throw new IOException("https only"); this.base = base.endsWith("/") ? base.substring(0, base.length() - 1) : base; }
    private String call(String method, String path, String token, String body) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(base + path).openConnection();
        c.setConnectTimeout(8000); c.setReadTimeout(10000); c.setRequestMethod(method); c.setRequestProperty("authorization", "Bearer " + token);
        if (body != null) { c.setDoOutput(true); c.setRequestProperty("content-type", "application/json"); c.getOutputStream().write(body.getBytes("UTF-8")); }
        if (c.getResponseCode() != 200) return null;
        try (InputStream in = c.getInputStream()) { ByteArrayOutputStream o = new ByteArrayOutputStream(); byte[] b = new byte[4096]; int n; while ((n = in.read(b)) > 0) o.write(b, 0, n); return o.toString("UTF-8"); }
    }
    @Override public long lastSeq(String token) throws IOException {
        String r = call("GET", "/acct/state", token, null); if (r == null) return -1;
        try { return new org.json.JSONObject(r).getLong("lastSeq"); } catch (org.json.JSONException e) { return -1; }
    }
    @Override public String post(String token, String eventsJson) throws IOException { return call("POST", "/acct/events", token, "{\"events\":" + eventsJson + "}"); }

    /** Signed call for requests that change account data: time, a one-time nonce and an HMAC of the exact body (see Sig). Returns the JSON text of the answer (also for 4xx, which carry a reason) or null when the network failed. */
    String signed(String method, String path, String token, String body) {
        try {
            HttpURLConnection c = (HttpURLConnection) new URL(base + path).openConnection();
            long ts = System.currentTimeMillis(); String nonce = Sig.nonce();
            c.setConnectTimeout(8000); c.setReadTimeout(10000); c.setRequestMethod(method); c.setRequestProperty("authorization", "Bearer " + token);
            c.setRequestProperty("x-ts", String.valueOf(ts)); c.setRequestProperty("x-nonce", nonce); c.setRequestProperty("x-sig", Sig.sign(token, ts, nonce, method, path, body == null ? "" : body));
            if (body != null) { c.setDoOutput(true); c.setRequestProperty("content-type", "application/json"); c.getOutputStream().write(body.getBytes("UTF-8")); }
            int code = c.getResponseCode();
            try (InputStream in = code < 400 ? c.getInputStream() : c.getErrorStream()) { if (in == null) return null; ByteArrayOutputStream o = new ByteArrayOutputStream(); byte[] b = new byte[4096]; int n; while ((n = in.read(b)) > 0) o.write(b, 0, n); String r = o.toString("UTF-8"); return r.isEmpty() ? null : r; }
        } catch (IOException e) { return null; }
    }
    String get(String path, String token) { return call0("GET", path, token); }
    private String call0(String method, String path, String token) { try { return call(method, path, token, null); } catch (IOException e) { return null; } }
}
