package com.aftermove.game;

import static org.junit.Assert.*;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/** Upload logic against a fake transport (no network, no server). */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class CloudSyncTest {
    static class Fake implements CloudSync.Transport {
        long last = 10; String lastBody; String reply;
        public long lastSeq(String t) { return last; }
        public String post(String t, String body) { lastBody = body; return reply; }
    }
    @Test public void drainNumbersFromServerAndAcksSettledOnly() throws Exception {
        android.content.Context a = RuntimeEnvironment.getApplication(); Wallet.reset(a);
        CloudSync.TEST_OVERRIDE = true;
        try {
            Wallet.seedCoins(a, "match:m1", 30); Wallet.seedSpendCoins(a, "outfit:2", 10); Wallet.seedCoins(a, "ad:x", 5);
            assertEquals(3, CloudSync.pending(a));
            Fake f = new Fake(); f.reply = "{\"results\":[{\"tx\":\"match:m1\",\"status\":\"unverified_claim\"},{\"tx\":\"outfit:2\",\"status\":\"applied\"},{\"tx\":\"ad:x\",\"status\":\"stale_seq\"}]}";
            assertEquals(2, CloudSync.drain(a, f, "tok"));
            org.json.JSONArray sent = new org.json.JSONArray(f.lastBody);
            assertEquals(11, sent.getJSONObject(0).getLong("seq")); assertEquals(13, sent.getJSONObject(2).getLong("seq"));
            assertEquals("spend", sent.getJSONObject(1).getString("source")); assertEquals("ad", sent.getJSONObject(2).getString("source"));
            assertEquals(1, CloudSync.pending(a)); assertEquals(1, CloudSync.unverified(a));
            assertFalse(CloudSync.savedToCloud(a));
            assertEquals(0, CloudSync.drain(a, f, ""));            // no token: nothing leaves the phone
            f.reply = null; assertEquals(0, CloudSync.drain(a, f, "tok")); assertEquals(1, CloudSync.pending(a));
        } finally { CloudSync.TEST_OVERRIDE = false; }
    }
}
