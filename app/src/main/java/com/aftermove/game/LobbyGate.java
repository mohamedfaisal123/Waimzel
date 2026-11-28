package com.aftermove.game;

import java.util.concurrent.atomic.AtomicBoolean;

/** The lobby settles exactly once: found, failed (timeout) or cancelled. The first caller wins; later callbacks do nothing, so a late timeout never shows failure after a player was found. */
final class LobbyGate {
    private final AtomicBoolean settled = new AtomicBoolean();
    boolean settle() { return settled.compareAndSet(false, true); }
    boolean isSettled() { return settled.get(); }
}
