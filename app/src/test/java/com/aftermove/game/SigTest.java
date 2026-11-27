package com.aftermove.game;

import static org.junit.Assert.*;
import org.junit.Test;

public class SigTest {
    /** Vectors produced by the server code (server/src/snap.js) for the same inputs: the phone and the server must agree byte for byte. */
    @Test public void matchesTheServer() {
        String token = "ab".repeat(32);
        assertEquals("31b335d65417286c3fc5642f8794d08c96ffb02a9f3a6f10a0f29225b4c426d3", Sig.keyOf(token));
        assertEquals("9784e5826fed2384736eb79f298f7218b85c7241acce99521556bb677d558814", Sig.sign(token, 1700000000000L, "nonce12345", "POST", "/acct/snapshot", "{\"rev\":0}"));
    }
    @Test public void bodyChangeChangesTheSignature() {
        String t = "cd".repeat(32);
        assertNotEquals(Sig.sign(t, 1L, "n", "POST", "/acct/buy", "{\"id\":3}"), Sig.sign(t, 1L, "n", "POST", "/acct/buy", "{\"id\":4}"));
        assertEquals(24, Sig.nonce().length());
    }
}
