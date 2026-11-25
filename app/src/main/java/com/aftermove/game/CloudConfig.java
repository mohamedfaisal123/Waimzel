package com.aftermove.game;

/** Cloud backend settings. ENDPOINT is empty until a backend is approved and deployed, so this build has no cloud at all. */
final class CloudConfig {
    private CloudConfig() {}
    static final String ENDPOINT = "";
    static boolean configured() { return !ENDPOINT.isEmpty(); }
}
