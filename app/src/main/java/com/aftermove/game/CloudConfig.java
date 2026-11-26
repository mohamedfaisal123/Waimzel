package com.aftermove.game;

/** Cloud backend settings. Account service (Cloudflare Pages + D1, free plan). Empty would mean no cloud at all. */
final class CloudConfig {
    private CloudConfig() {}
    static final String ENDPOINT = "https://waimzel-accounts.pages.dev";
    static boolean configured() { return !ENDPOINT.isEmpty(); }
}
