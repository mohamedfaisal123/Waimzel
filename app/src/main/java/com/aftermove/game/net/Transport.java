package com.aftermove.game.net;

/** A line-based, ordered, reliable link to one other phone. Implementations: Bluetooth RFCOMM (unverified on devices) and an in-memory fake for tests. */
public interface Transport {
    interface Listener {
        void onLine(String line);
        void onClosed();
    }
    void setListener(Listener l);
    void send(String line);
    void close();
    boolean isOpen();
}
