package com.aftermove.game;

import android.content.Context;
import java.util.Map;

/** Pays a finished solo-vs-computer party match once. The computer level scales the Coins (Wallet and RewardConfig own the numbers). */
public final class PartyRewards {
    private PartyRewards() {}
    /** matchKey must be unique per match (a repeat pays nothing). Returns Coins added. */
    public static int pay(Context c, String game, String matchKey, Map<String, Integer> facts) {
        facts.put("complete", 1);
        return Wallet.awardMatch(c, game + ":" + matchKey, game, facts, Feedback.level(c));
    }
}
