package com.aftermove.game;

/** Cloud backend settings. Account service (Cloudflare Pages + D1, free plan). Empty would mean no cloud at all. */
final class CloudConfig {
    private CloudConfig() {}
    static final String ENDPOINT = "https://waimzel-accounts.pages.dev";
    /** Online rooms server (Cloudflare Worker + Durable Objects, free plan). */
    static final String ROOMS = "https://waimzel-rooms.waimzelgame.workers.dev";
    /** Google Web client id (public, not a secret). Empty until the owner creates it in his Google Cloud project; Google sign-in is shown as unavailable until then. */
    static final String GOOGLE_WEB_CLIENT_ID = "288472066568-13jteeqmfkeegl626ha1dmestobjjovf.apps.googleusercontent.com";
    /** Google refuses sign-in (code 10) until an Android OAuth client for this package and signing SHA-1 exists in the same Google Cloud project. Flip to true once the owner has created it. */
    static final boolean GOOGLE_ANDROID_REGISTERED = false;
    static boolean googleConfigured() { return GOOGLE_ANDROID_REGISTERED && !GOOGLE_WEB_CLIENT_ID.isEmpty(); }
    static boolean configured() { return !ENDPOINT.isEmpty(); }
}
