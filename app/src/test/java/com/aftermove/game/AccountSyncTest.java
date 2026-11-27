package com.aftermove.game;

import static org.junit.Assert.*;
import android.content.Context;
import org.json.JSONObject;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

/** Simulation only (Robolectric, not on a device): the phone side of the server-held account data, against a fake server answer. */
@RunWith(RobolectricTestRunner.class)
public class AccountSyncTest {
    private Context c;
    @Before public void setUp() { c = RuntimeEnvironment.getApplication(); Wallet.reset(c); }

    private static final String SNAP = "{\"rev\":4,\"data\":{\"points\":900,\"worn\":4,\"nick\":\"Sara\"},\"inventory\":{\"outfits\":[4,9],\"dances\":[2]},\"state\":{\"coins\":777,\"diamonds\":12}}";

    @Test public void secondPhoneRestoresEverythingFromTheServer() {
        AccountSync.Api api = new AccountSync.Api() { public String get(String p) { return SNAP; } public String post(String p, String b) { return null; } };
        assertTrue(AccountSync.pull(c, api));
        assertEquals(777, Wallet.coins(c)); assertEquals(12, Wallet.diamonds(c));
        assertTrue(Outfits.owned(c, 4)); assertTrue(Outfits.owned(c, 9));
        assertEquals(900, Level.points(c)); assertEquals(4, Outfits.current(c));
        assertEquals(4, AccountSync.rev(c));
    }
    @Test public void guestSyncsNothing() {
        Session.setAccount(c, "");
        AccountSync.Api api = new AccountSync.Api() { public String get(String p) { fail("no call"); return null; } public String post(String p, String b) { fail("no call"); return null; } };
        assertFalse(AccountSync.pull(c, api)); assertFalse(AccountSync.push(c, api));
    }
    @Test public void editedBalanceFileReadsZeroThenServerRestoresIt() {
        Wallet.setFromServer(c, 500, 5);
        assertEquals(500, Wallet.coins(c));
        Store.prefs(c, "waimzel_wallet").edit().putInt("coins", 999999).commit();
        assertEquals(0, Wallet.coins(c)); assertTrue(Wallet.tampered(c));
        AccountSync.pull(c, new AccountSync.Api() { public String get(String p) { return SNAP; } public String post(String p, String b) { return null; } });
        assertEquals(777, Wallet.coins(c)); assertFalse(Wallet.tampered(c));
    }
    @Test public void staleAnswerReplacesTheLocalCopy() {
        AccountSync.Api api = new AccountSync.Api() { public String get(String p) { return null; } public String post(String p, String b) { return "{\"error\":\"stale\",\"snapshot\":" + SNAP + "}"; } };
        assertFalse(AccountSync.push(c, api));
        assertEquals(777, Wallet.coins(c)); assertEquals(900, Level.points(c));
    }
    @Test public void pushSendsProgressOnlyNeverBalances() throws Exception {
        final String[] sent = new String[1];
        AccountSync.Api api = new AccountSync.Api() { public String get(String p) { return null; } public String post(String p, String b) { sent[0] = b; return "{\"ok\":true,\"rev\":1}"; } };
        Wallet.setFromServer(c, 50, 1);
        assertTrue(AccountSync.push(c, api));
        assertFalse(sent[0].contains("coins")); assertFalse(sent[0].contains("diamonds"));
        assertEquals(1, AccountSync.rev(c));
    }
    @Test public void serverBuyAnswerSetsBalanceAndOutfit() {
        AccountSync.Api api = new AccountSync.Api() { public String get(String p) { return null; } public String post(String p, String b) { return "{\"ok\":true,\"state\":{\"coins\":10,\"diamonds\":0},\"inventory\":{\"outfits\":[3]}}"; } };
        assertTrue(AccountSync.buy(c, api, 3));
        assertEquals(10, Wallet.coins(c)); assertTrue(Outfits.owned(c, 3));
    }

    @Test public void serverXpFromAWitnessedMatchAddsPointsOnce() {
        long before = Level.points(c);
        assertTrue(Wallet.applyServer(c, "xp", "wwxp:ABC", 30));
        assertFalse(Wallet.applyServer(c, "xp", "wwxp:ABC", 30));
        assertEquals(before + 30, Level.points(c));
    }
    @Test public void boxItemGoesToTheServerOnlyForAccounts() {
        final String[] sent = new String[1];
        AccountSync.Api api = new AccountSync.Api() { public String get(String p) { return null; } public String post(String p, String b) { sent[0] = p + b; return "{\"ok\":true}"; } };
        assertTrue(AccountSync.boxItem(c, api, "dance", 3));
        assertTrue(sent[0].startsWith("/acct/box-item"));
        Session.setAccount(c, ""); assertFalse(AccountSync.boxItem(c, api, "dance", 3));
    }
}
