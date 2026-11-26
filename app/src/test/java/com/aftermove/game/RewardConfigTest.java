package com.aftermove.game;

import static org.junit.Assert.*;
import java.io.File;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.Map;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

@RunWith(RobolectricTestRunner.class)
public class RewardConfigTest {
    private RewardConfig cfg() throws Exception {
        return new RewardConfig(new String(Files.readAllBytes(new File("src/main/assets/economy.json").toPath()), "UTF-8"));
    }
    private static Map<String, Integer> f(Object... kv) {
        Map<String, Integer> m = new HashMap<>();
        for (int i = 0; i < kv.length; i += 2) m.put((String) kv[i], (Integer) kv[i + 1]);
        return m;
    }
    @Test public void adValuesFollowLatestOverride() throws Exception {
        RewardConfig c = cfg();
        assertEquals(200, c.coinAdReward()); assertEquals(4, c.coinAdDaily());
        assertEquals(10, c.diamondAdReward()); assertEquals(2, c.diamondAdDaily());
        assertEquals(25, c.dailyLogin());
    }
    @Test public void aftermoveWinAgainstPeopleIsCappedAtForty() throws Exception {
        // 20 + 4 beacons*2 + win 12 = 40 (exactly the cap)
        assertEquals(40, cfg().matchCoins("aftermove", f("complete", 1, "beacon", 4, "win", 1), 0));
        // loser with 2 beacons: 20 + 4
        assertEquals(24, cfg().matchCoins("aftermove", f("complete", 1, "beacon", 2), 0));
    }
    @Test public void soloMultiplierRoundsToNearest() throws Exception {
        Map<String, Integer> m = f("complete", 1, "beacon", 1);   // 22
        assertEquals(13, cfg().matchCoins("aftermove", m, 1));    // 13.2
        assertEquals(18, cfg().matchCoins("aftermove", m, 2));    // 17.6
        assertEquals(22, cfg().matchCoins("aftermove", m, 3));
    }
    @Test public void unfinishedMatchEarnsNothing() throws Exception {
        assertEquals(0, cfg().matchCoins("wallwar", f("win", 1), 0));
        assertEquals(0, cfg().matchCoins("wallwar", f("complete", 0, "win", 1), 0));
    }
    @Test public void traceCatchCappedAtNineAndOverallAtFortyFour() throws Exception {
        assertEquals(20 + 9, cfg().matchCoins("trace", f("complete", 1, "catch", 5), 0));
        // hunter: 20 + 9 (catch cap) + 15 (stop) = 44 = max
        assertEquals(44, cfg().matchCoins("trace", f("complete", 1, "catch", 5, "stop", 1), 0));
    }
    @Test public void rooftopDeliveryCapAtFifteen() throws Exception {
        assertEquals(20 + 15 + 15, cfg().matchCoins("rooftop", f("complete", 1, "delivery", 9, "win", 1), 0));
    }
    @Test public void bombTagPlacesAndTeamBonus() throws Exception {
        assertEquals(35, cfg().matchCoins("bombtag", f("complete", 1, "first", 1), 0));
        assertEquals(30, cfg().matchCoins("bombtag", f("complete", 1, "second", 1), 0));
        assertEquals(35, cfg().matchCoins("bombtag", f("complete", 1, "other", 1, "teamwin", 1), 0));
    }
    @Test public void teamWinBonusIsExplicitExtraAboveUsualMax() throws Exception {
        // first place 35 (the usual max) + 10 team bonus = 45
        assertEquals(45, cfg().matchCoins("bombtag", f("complete", 1, "first", 1, "teamwin", 1), 0));
    }
    @Test public void exclusiveGroupsPayOnlyTheBest() throws Exception {
        RewardConfig c = cfg();
        assertEquals(20 + 12, c.matchCoins("aftermove", f("complete", 1, "win", 1, "draw", 1), 0));
        assertEquals(20 + 15, c.matchCoins("trace", f("complete", 1, "escape", 1, "stop", 1), 0));
        assertEquals(20 + 15, c.matchCoins("bombtag", f("complete", 1, "first", 1, "second", 1, "other", 1), 0));
        assertEquals(25 + 10, c.matchCoins("casezero", f("complete", 1, "teamsolve", 1), 0));
    }
    @Test public void gameCannotInflateOnceOnlyFacts() throws Exception {
        assertEquals(20 + 12, cfg().matchCoins("aftermove", f("complete", 5, "win", 9), 0));
    }
    @Test public void caseZeroPaysPerItemForgerMayReach45() throws Exception {
        RewardConfig c = cfg();
        assertEquals(45, c.matchCoins("casezero", f("complete", 1, "forgerwin", 1), 0));
        assertEquals(43, c.matchCoins("casezero", f("complete", 1, "teamsolve", 1, "rightvote", 1), 0));
    }
    @Test public void courtRoleAndVoteCountPerCaseAndStopAtTheUsualMax() throws Exception {
        RewardConfig c = cfg();
        assertEquals(20 + 5 + 5, c.matchCoins("court404", f("complete", 1, "role", 1, "rightvote", 1), 0));
        assertEquals(20 + 10 + 5, c.matchCoins("court404", f("complete", 1, "win", 1, "role", 1), 0));
        assertEquals(40, c.matchCoins("court404", f("complete", 1, "win", 1, "role", 2, "rightvote", 2), 0));
    }
}
