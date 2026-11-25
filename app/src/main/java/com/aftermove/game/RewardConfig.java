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

    /** level 0 = played against people, 1 Easy, 2 Medium, 3 Hard. */
    public int matchCoins(String game, Map<String, Integer> facts, int level) {
        JSONObject g = root.optJSONObject("games").optJSONObject(game);
        if (g == null) return 0;
        Integer done = facts.get("complete");
        if (done == null || done < 1) return 0;                 // an unfinished match earns nothing
        JSONArray parts = g.optJSONArray("parts");
        int sum = 0;
        for (int i = 0; i < parts.length(); i++) {
            JSONObject p = parts.optJSONObject(i);
            Integer n = facts.get(p.optString("fact"));
            if (n == null || n < 1) continue;
            int add = p.optInt("each") * (p.optString("fact").equals("complete") ? 1 : n);
            if (p.has("cap")) add = Math.min(add, p.optInt("cap"));
            sum += add;
        }
        sum = Math.min(sum, g.optInt("max"));
        if (level >= 1 && level <= 3) sum = (int) Math.round(sum * root.optJSONObject("solo").optDouble(String.valueOf(level), 1.0));
        return sum;
    }
}
