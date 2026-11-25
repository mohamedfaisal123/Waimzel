package com.aftermove.game;

import android.content.Context;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Reads every reward value from assets/economy.json, so numbers change in one file and no game
 * code holds them. A game reports plain facts (for example "complete", "win", "beacon" with a
 * count) and the config turns them into Coins: sum of parts (each part optionally capped),
 * cut at the game's usual maximum, then scaled by the computer level when played solo.
 */
public final class RewardConfig {
    private final JSONObject root;
    public RewardConfig(String json) {
        try { root = new JSONObject(json); } catch (JSONException e) { throw new IllegalArgumentException(e); }
    }
    private static RewardConfig cached;
    public static synchronized RewardConfig get(Context c) {
        if (cached == null) {
            try (InputStream in = c.getAssets().open("economy.json")) {
                ByteArrayOutputStream o = new ByteArrayOutputStream(); byte[] b = new byte[4096]; int n;
                while ((n = in.read(b)) > 0) o.write(b, 0, n);
                cached = new RewardConfig(o.toString("UTF-8"));
            } catch (Exception e) { throw new IllegalStateException(e); }
        }
        return cached;
    }

    public int coinAdReward() { return root.optJSONObject("ads").optJSONObject("coin").optInt("reward"); }
    public int coinAdDaily() { return root.optJSONObject("ads").optJSONObject("coin").optInt("daily"); }
    public int diamondAdReward() { return root.optJSONObject("ads").optJSONObject("diamond").optInt("reward"); }
    public int diamondAdDaily() { return root.optJSONObject("ads").optJSONObject("diamond").optInt("daily"); }
    public int dailyLogin() { return root.optInt("dailyLogin"); }

    /**
     * level 0 = played against people, 1 Easy, 2 Medium, 3 Hard.
     * Rules enforced here, not trusted from the game: a fact counts once unless the part is marked
     * "count"; parts in the same "group" pay only the best one (win or draw, escape or stop, places);
     * parts marked "extra" are explicit bonuses added after the usual-max cut; solo scaling applies last.
     */
    public int matchCoins(String game, Map<String, Integer> facts, int level) {
        JSONObject g = root.optJSONObject("games").optJSONObject(game);
        if (g == null) return 0;
        Integer done = facts.get("complete");
        if (done == null || done < 1) return 0;                 // an unfinished match earns nothing
        JSONArray parts = g.optJSONArray("parts");
        java.util.Map<String, Integer> bestInGroup = new java.util.HashMap<>();
        int sum = 0, extra = 0;
        for (int i = 0; i < parts.length(); i++) {
            JSONObject p = parts.optJSONObject(i);
            Integer n = facts.get(p.optString("fact"));
            if (n == null || n < 1) continue;
            int add = p.optInt("each") * (p.optBoolean("count") ? n : 1);
            if (p.has("cap")) add = Math.min(add, p.optInt("cap"));
            if (p.has("group")) {
                String k = p.optString("group");
                Integer prev = bestInGroup.get(k);
                if (prev != null && prev >= add) continue;
                if (prev != null) { if (p.optBoolean("extra")) extra -= prev; else sum -= prev; }
                bestInGroup.put(k, add);
            }
            if (p.optBoolean("extra")) extra += add; else sum += add;
        }
        sum = Math.min(sum, g.optInt("max")) + extra;
        if (level >= 1 && level <= 3) sum = (int) Math.round(sum * root.optJSONObject("solo").optDouble(String.valueOf(level), 1.0));
        return sum;
    }

    /** Non-empty when the spec leaves a cap question open for this game. */
    public String unresolved(String game) { return root.optJSONObject("games").optJSONObject(game).optString("unresolved", ""); }
}
