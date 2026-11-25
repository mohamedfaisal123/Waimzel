package com.aftermove.game.net;

import java.util.ArrayDeque;

/** In-memory pair used by tests. Delivery is explicit (pump) so tests control ordering. */
public final class FakeTransport implements Transport {
    private FakeTransport peer;
    private Listener listener;
    private boolean open = true;
    private final ArrayDeque<String> inbox = new ArrayDeque<>();

    public static FakeTransport[] pair() {
        FakeTransport a = new FakeTransport(), b = new FakeTransport();
        a.peer = b; b.peer = a;
        return new FakeTransport[]{a, b};
    }
    @Override public void setListener(Listener l) { listener = l; }
    @Override public void send(String line) { if (open && peer != null && peer.open) peer.inbox.add(line); }
    @Override public void close() { if (!open) return; open = false; if (peer != null && peer.open) { peer.open = false; if (peer.listener != null) peer.listener.onClosed(); } }
    @Override public boolean isOpen() { return open; }
    /** Delivers everything waiting. Returns how many lines were delivered. */
    public int pump() {
        int n = 0;
        while (!inbox.isEmpty() && listener != null) { listener.onLine(inbox.poll()); n++; }
        return n;
    }
}
