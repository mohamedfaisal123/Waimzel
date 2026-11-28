package com.aftermove.game;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONObject;

/** In-memory stand-in for the account Worker (simulation only, Robolectric). It mimics the server rules the phone depends on: price, balance, once per id, daily ad limit. */
final class FakeServer implements AccountSync.Api {
    int coins, diamonds, adsToday; final Set<String> adTx = new HashSet<>(); final Set<Integer> outfits = new HashSet<>(); final Map<Integer, String> boxes = new HashMap<>();
    int boxCalls, buyCalls; boolean offline;
    FakeServer(int coins, int diamonds) { this.coins = coins; this.diamonds = diamonds; }
    private JSONObject state() throws Exception { return new JSONObject().put("coins", coins).put("diamonds", diamonds); }
    private JSONObject inv() throws Exception { JSONArray o = new JSONArray(); for (int i : outfits) o.put(i); return new JSONObject().put("outfits", o).put("dances", new JSONArray()); }
    @Override public String get(String path) { return offline ? null : "{}"; }
    @Override public String post(String path, String body) {
        if (offline) return null;
        try {
            JSONObject in = new JSONObject(body), out = new JSONObject();
            if (path.equals("/acct/ad")) {
                String tx = in.getString("tx");
                if (adsToday >= 4 || !adTx.add(tx)) return out.put("error", "cap_reached").toString();
                adsToday++; coins += 100; diamonds += 1;
                return out.put("ok", true).put("coins", 100).put("state", state()).toString();
            }
            if (path.equals("/acct/buy")) {
                buyCalls++;
                int id = in.getInt("id"); boolean dia = Outfits.featured(id); int cost = dia ? Outfits.diamondPrice(id) : Outfits.price(id);
                if (outfits.contains(id)) return out.put("ok", true).put("already", true).put("state", state()).put("inventory", inv()).toString();
                if ((dia ? diamonds : coins) < cost) return out.put("error", "insufficient").toString();
                if (dia) diamonds -= cost; else coins -= cost; outfits.add(id);
                return out.put("ok", true).put("state", state()).put("inventory", inv()).toString();
            }
            if (path.equals("/acct/box/open")) {
                int n = in.getInt("n"); boxCalls++;
                if (!boxes.containsKey(n)) { coins += 150; diamonds += 2; boxes.put(n, "[{\"type\":0,\"amount\":150,\"id\":0},{\"type\":1,\"amount\":2,\"id\":0}]"); }
                return out.put("ok", true).put("gifts", new JSONArray(boxes.get(n))).put("state", state()).put("inventory", inv()).toString();
            }
            return out.put("error", "not_found").toString();
        } catch (Exception e) { throw new RuntimeException(e); }
    }
}
