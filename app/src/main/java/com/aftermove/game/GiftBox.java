package com.aftermove.game;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Reward boxes. Queued by level ups and a few hidden achievements, opened on the Home screen. Each box holds 1 to 3 different gifts:
 * Coins, Diamonds, a dance or an outfit the player does not own yet. Amounts are random integers inside a range that grows with the level.
 * The result is rolled once and paid at once, then shown, so closing the app mid-animation can neither lose nor repeat a box.
 */
final class GiftBox {
    private GiftBox() {}
    static final int COIN = 0, DIAMOND = 1, DANCE = 2, OUTFIT = 3;
    static final class Gift { final int type, amount, id; Gift(int t, int a, int i) { type = t; amount = a; id = i; } }
    private static final String PREFS = "waimzel_box";
    private static SharedPreferences sp(Context c) { return Store.prefs(c, PREFS); }

    // ---- queue ("L:3" level up to 3, "S:3" streak at level 3, "W:3" win milestone at level 3)
    static synchronized void queue(Context c, String kind, int level) { queue(c, kind, level, 0f); }
    /** quality 0..1 pushes the amounts toward the top of the range and makes a dance or outfit more likely (opponent strength, size of the achievement). */
    static synchronized void queue(Context c, String kind, int level, float quality) {
        if (!Store.canEarn(c)) return;
        String e = kind + ":" + level + ":" + Math.round(Math.max(0f, Math.min(1f, quality)) * 100);
        String p = sp(c).getString("pending", ""); sp(c).edit().putString("pending", p.isEmpty() ? e : p + "," + e).commit();
    }
    static String pendingRaw(Context c) { return sp(c).getString("pending", ""); }
    static void setPending(Context c, String p) { sp(c).edit().putString("pending", p == null ? "" : p).commit(); }
    static int pending(Context c) { String p = sp(c).getString("pending", ""); return p.isEmpty() ? 0 : p.split(",").length; }
    /** Kind and level of the next box, or null. */
    static String[] peek(Context c) { String p = sp(c).getString("pending", ""); return p.isEmpty() ? null : p.split(",")[0].split(":"); }
    private static void pop(Context c) { String p = sp(c).getString("pending", ""); int i = p.indexOf(','); sp(c).edit().putString("pending", i < 0 ? "" : p.substring(i + 1)).commit(); }

    // ---- ranges by level
    private static int tier(int level) { return level <= 3 ? 0 : level <= 6 ? 1 : level <= 9 ? 2 : level <= 12 ? 3 : 4; }
    static final int[][] COINS = {{100, 500}, {300, 1200}, {800, 2500}, {1500, 4000}, {2500, 5000}};
    static final int[][] GEMS = {{1, 3}, {1, 5}, {2, 8}, {3, 12}, {5, 15}};
    private static final int[] OUTFIT_MAX_PRICE = {1500, 5000, 12000, 40000, Integer.MAX_VALUE};
    static float rareChance(int level) { return 0.06f + 0.02f * (Math.max(1, level) - 1); }

    /** Random integer in the range; quality 0..1 moves the lower end up so a strong reward is never at the bottom. */
    private static int amt(Random r, int[] range, float q) { int lo = range[0] + Math.round((range[1] - range[0]) * 0.6f * q); return between(r, lo, range[1]); }
    private static int between(Random r, int lo, int hi) { return lo + r.nextInt(hi - lo + 1); }

    /** Rolls the contents for a box earned at this level. Never offers something the player already owns. */
    static List<Gift> roll(Context c, int level, Random r) { return roll(c, level, r, 0f); }
    static List<Gift> roll(Context c, int level, Random r, float quality) {
        int t = tier(level);
        float pn = r.nextFloat(); int n = pn < 0.62f ? 1 : pn < 0.90f ? 2 : 3;     // most boxes hold one gift, three is rare
        List<Integer> kinds = new ArrayList<>(); kinds.add(COIN); kinds.add(DIAMOND); kinds.add(DANCE); kinds.add(OUTFIT);
        List<Gift> out = new ArrayList<>();
        while (out.size() < n && !kinds.isEmpty()) {
            float rare = Math.min(0.6f, rareChance(level) * (1f + quality));
            float wc = 1f, wd = 0.6f, wda = rare, wo = rare;
            List<Integer> dances = new ArrayList<>(); for (int i = 0; i < Dances.COUNT; i++) if (!Dances.owned(c, i)) dances.add(i);
            List<Integer> outfits = eligibleOutfits(c, t);
            float[] w = {kinds.contains(COIN) ? wc : 0, kinds.contains(DIAMOND) ? wd : 0, kinds.contains(DANCE) && !dances.isEmpty() ? wda : 0, kinds.contains(OUTFIT) && !outfits.isEmpty() ? wo : 0};
            float sum = w[0] + w[1] + w[2] + w[3]; if (sum <= 0) break;
            boolean onlyRare = w[0] + w[1] <= 0;
            if (onlyRare && r.nextFloat() >= Math.min(1f, 3 * rare)) break;   // a third gift is only sometimes a dance or outfit
            float x = r.nextFloat() * sum; int k = 0; while (k < 3 && x >= w[k]) { x -= w[k]; k++; }
            kinds.remove((Integer) k);
            if (k == COIN) out.add(new Gift(COIN, amt(r, COINS[t], quality), 0));
            else if (k == DIAMOND) out.add(new Gift(DIAMOND, amt(r, GEMS[t], quality), 0));
            else if (k == DANCE) out.add(new Gift(DANCE, 0, dances.get(r.nextInt(dances.size()))));
            else out.add(new Gift(OUTFIT, 0, outfits.get(r.nextInt(outfits.size()))));
        }
        if (out.isEmpty()) out.add(new Gift(COIN, amt(r, COINS[t], quality), 0));
        return out;
    }
    private static List<Integer> eligibleOutfits(Context c, int t) {
        List<Integer> l = new ArrayList<>();
        for (int id = 1; id <= Outfits.COUNT; id++) {
            if (Outfits.owned(c, id)) continue;
            boolean dia = Outfits.featured(id); int price = dia ? Integer.MAX_VALUE - 1 : Outfits.price(id);
            if (!dia && price <= 0) continue;
            if (price <= OUTFIT_MAX_PRICE[t] && (!dia || t == 4)) l.add(id);
        }
        return l;
    }

    // ---- opening
    /** Opens the next box: rolls, pays and stores the result so it can be shown again after a restart. Returns null when nothing is queued. */
    static synchronized List<Gift> open(Context c, Random r) {
        List<Gift> cur = lastOpened(c); if (cur != null && sp(c).getBoolean("showing", false)) return cur;
        String[] k = peek(c); if (k == null) return null;
        int level = Math.max(1, Math.min(Level.MAX, Integer.parseInt(k[1])));
        float q = k.length > 2 ? Integer.parseInt(k[2]) / 100f : 0f;
        List<Gift> g = roll(c, level, r, q);
        String id = "box" + sp(c).getInt("n", 0);
        for (Gift x : g) {
            if (x.type == COIN) Wallet.addCoins(c, id + ":c", x.amount);
            else if (x.type == DIAMOND) Wallet.addDiamonds(c, id + ":d", x.amount);
            else if (x.type == DANCE) Dances.unlock(c, x.id);
            else Outfits.grant(c, x.id);
            AccountSync.boxItemAsync(c, x.type == DANCE ? "dance" : "outfit", x.id);   // the server keeps the item (3 box items a day)
        }
        StringBuilder sb = new StringBuilder(); for (Gift x : g) { if (sb.length() > 0) sb.append(';'); sb.append(x.type).append(',').append(x.amount).append(',').append(x.id); }
        sp(c).edit().putInt("n", sp(c).getInt("n", 0) + 1).putString("last", sb.toString()).putString("lastkind", k[0] + ":" + k[1]).putBoolean("showing", true).commit();
        pop(c);
        return g;
    }
    static List<Gift> lastOpened(Context c) {
        String s = sp(c).getString("last", ""); if (s.isEmpty()) return null;
        List<Gift> g = new ArrayList<>(); for (String p : s.split(";")) { String[] q = p.split(","); g.add(new Gift(Integer.parseInt(q[0]), Integer.parseInt(q[1]), Integer.parseInt(q[2]))); }
        return g;
    }
    /** "L:3" style tag of the box being shown (kind and level). */
    static String[] lastKind(Context c) { String s = sp(c).getString("lastkind", "L:1"); return s.split(":"); }
    static boolean showing(Context c) { return sp(c).getBoolean("showing", false); }
    static void done(Context c) { sp(c).edit().putBoolean("showing", false).commit(); }
    static void reset(Context c) { sp(c).edit().clear().commit(); }
}
