package com.aftermove.game;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * Offline player record: individual match records (last {@link #MAX_RECORDS}), per-game totals, local player ID, achievements and titles.
 * Everything is stored on this phone and works with no internet. Games and achievements use stable ids, never display names.
 * Only facts the game can measure are stored: result, game, mode, opponent kind, AI level, player count, duration, time.
 * Resetting statistics clears records and totals only; coins, diamonds, outfits, level and unlocked achievements stay.
 */
public final class PlayerStats {
    private PlayerStats() {}
    private static final String PREFS = "waimzel_stats";
    static final int SCHEMA = 1, MAX_RECORDS = 100;

    /** Stable game ids. Must match the ids used for rewards. */
    public static final String[] GAMES = {"aftermove", "wallwar"};
    public static final String LOCAL = "local", BLUETOOTH = "bluetooth", INVITE = "invite", RANDOM = "random";
    public static final String VS_AI = "ai", VS_HUMAN = "human";
    public static final int WIN = 1, DRAW = 0, LOSS = -1;

    private static SharedPreferences sp(Context c) { return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE); }

    // ---- identity
    /** Local player ID such as WMZ-008421. It names this phone's record, it is not a cloud account ID. */
    public static synchronized String playerId(Context c) {
        SharedPreferences s = sp(c);
        String id = s.getString("pid", null);
        if (id == null) {
            id = String.format(java.util.Locale.US, "WMZ-%06d", new java.util.Random().nextInt(1000000));
            s.edit().putString("pid", id).putLong("created", System.currentTimeMillis()).putInt("schema", SCHEMA).commit();
        }
        return id;
    }
    public static long createdAt(Context c) { playerId(c); return sp(c).getLong("created", System.currentTimeMillis()); }
    public static long lastPlayed(Context c) { return sp(c).getLong("last", 0); }
    public static String nickname(Context c) { return Points.playerName(c); }
    public static void setNickname(Context c, String n) {
        String t = n == null ? "" : n.trim();
        if (t.length() > 16) t = t.substring(0, 16);
        if (t.isEmpty()) return;
        Points.setPlayerName(c, t);
    }
    public static String favoriteGame(Context c) { return sp(c).getString("fav", ""); }
    public static void setFavoriteGame(Context c, String game) { sp(c).edit().putString("fav", game == null ? "" : game).apply(); }

    // ---- recording
    /**
     * Writes one finished match. matchId makes it idempotent (a screen that shows its result twice records once).
     * result: WIN, DRAW or LOSS from this player's point of view. aiLevel is 0 for human opponents, else 1..3.
     */
    public static synchronized boolean record(Context c, String matchId, String game, String mode, String opponent, int aiLevel,
                                              int result, int players, long durationMs) {
        if (game == null || game.isEmpty()) return false;
        SharedPreferences s = sp(c);
        String key = "rec:" + matchId;
        if (matchId != null && !matchId.isEmpty() && s.getString("seen", "").contains("|" + matchId + "|")) return false;
        long now = System.currentTimeMillis();
        try {
            JSONArray arr = new JSONArray(s.getString("records", "[]"));
            JSONObject r = new JSONObject();
            r.put("id", matchId == null ? "" : matchId).put("game", game).put("mode", mode).put("opp", opponent).put("ai", aiLevel)
                .put("res", result).put("n", players).put("dur", Math.max(0, durationMs)).put("at", now);
            JSONArray out = new JSONArray();
            out.put(r);
            for (int i = 0; i < arr.length() && out.length() < MAX_RECORDS; i++) out.put(arr.get(i));   // newest first
            JSONObject agg = new JSONObject(s.getString("agg", "{}"));
            JSONObject g = agg.optJSONObject(game); if (g == null) g = new JSONObject();
            g.put("m", g.optInt("m") + 1).put("t", g.optLong("t") + Math.max(0, durationMs));
            if (result == WIN) { g.put("w", g.optInt("w") + 1); int cs = g.optInt("cs") + 1; g.put("cs", cs); g.put("bs", Math.max(g.optInt("bs"), cs)); }
            else { g.put(result == DRAW ? "d" : "l", g.optInt(result == DRAW ? "d" : "l") + 1); g.put("cs", 0); }
            agg.put(game, g);
            JSONObject modes = new JSONObject(s.getString("modes", "{}"));
            JSONObject mo = modes.optJSONObject(mode); if (mo == null) mo = new JSONObject();
            mo.put("m", mo.optInt("m") + 1); if (result == WIN) mo.put("w", mo.optInt("w") + 1); modes.put(mode, mo);
            JSONObject ai = new JSONObject(s.getString("ai", "{}"));
            if (aiLevel >= 1 && aiLevel <= 3) {
                JSONObject a = ai.optJSONObject("" + aiLevel); if (a == null) a = new JSONObject();
                a.put("m", a.optInt("m") + 1); if (result == WIN) a.put("w", a.optInt("w") + 1); ai.put("" + aiLevel, a);
            }
            String seen = s.getString("seen", "");
            if (matchId != null && !matchId.isEmpty()) { seen = seen + "|" + matchId + "|"; if (seen.length() > 4000) seen = seen.substring(seen.length() - 3000); }
            playerId(c);
            s.edit().putString("records", out.toString()).putString("agg", agg.toString()).putString("modes", modes.toString())
                .putString("ai", ai.toString()).putString("seen", seen).putLong("last", now).commit();
        } catch (JSONException e) { return false; }
        checkAchievements(c);
        return true;
    }

    // ---- reading
    /** {matches, wins, losses, draws, currentStreak, bestStreak, timeMs} for one game. */
    public static long[] game(Context c, String game) {
        long[] o = new long[7];
        try {
            JSONObject g = new JSONObject(sp(c).getString("agg", "{}")).optJSONObject(game);
            if (g != null) { o[0] = g.optInt("m"); o[1] = g.optInt("w"); o[2] = g.optInt("l"); o[3] = g.optInt("d"); o[4] = g.optInt("cs"); o[5] = g.optInt("bs"); o[6] = g.optLong("t"); }
        } catch (JSONException ignored) { }
        return o;
    }
    /** Totals over every game. Streaks are per game only, so [4] and [5] stay 0 here. */
    public static long[] overall(Context c) {
        long[] t = new long[7];
        for (String g : GAMES) { long[] x = game(c, g); for (int i = 0; i < 4; i++) t[i] += x[i]; t[6] += x[6]; }
        return t;
    }
    /** Wins over completed matches (draws count as completed). 0 to 100, or -1 when no matches. */
    public static int winRate(long[] g) { return g[0] <= 0 ? -1 : (int) Math.round(100.0 * g[1] / g[0]); }
    /** {matches, wins} against AI level 1..3. */
    public static int[] ai(Context c, int level) {
        try { JSONObject a = new JSONObject(sp(c).getString("ai", "{}")).optJSONObject("" + level); if (a != null) return new int[]{a.optInt("m"), a.optInt("w")}; }
        catch (JSONException ignored) { }
        return new int[2];
    }
    public static int hardestAiBeaten(Context c) { for (int l = 3; l >= 1; l--) if (ai(c, l)[1] > 0) return l; return 0; }
    /** {matches, wins} for a mode id. */
    public static int[] mode(Context c, String mode) {
        try { JSONObject a = new JSONObject(sp(c).getString("modes", "{}")).optJSONObject(mode); if (a != null) return new int[]{a.optInt("m"), a.optInt("w")}; }
        catch (JSONException ignored) { }
        return new int[2];
    }

    public static final class Rec { public String game, mode, opponent; public int ai, result, players; public long durationMs, at; }
    /** Newest first. game null = all; result Integer.MIN_VALUE = all; opp null = all, else VS_AI or VS_HUMAN. */
    public static List<Rec> history(Context c, String game, int result, String opp) {
        List<Rec> out = new ArrayList<>();
        try {
            JSONArray arr = new JSONArray(sp(c).getString("records", "[]"));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                if (game != null && !game.equals(o.optString("game"))) continue;
                if (result != Integer.MIN_VALUE && result != o.optInt("res")) continue;
                if (opp != null && !opp.equals(o.optString("opp"))) continue;
                Rec r = new Rec(); r.game = o.optString("game"); r.mode = o.optString("mode"); r.opponent = o.optString("opp"); r.ai = o.optInt("ai");
                r.result = o.optInt("res"); r.players = o.optInt("n"); r.durationMs = o.optLong("dur"); r.at = o.optLong("at"); out.add(r);
            }
        } catch (JSONException ignored) { }
        return out;
    }

    /** Clears records and totals. Keeps the player ID, coins, diamonds, outfits, level and unlocked achievements. */
    public static synchronized void resetStats(Context c) {
        sp(c).edit().remove("records").remove("agg").remove("modes").remove("ai").remove("seen").remove("last").commit();
    }
    static void wipeAll(Context c) { sp(c).edit().clear().commit(); }

    // ---- collection (real ownership from the catalogue)
    public static int outfitsOwned(Context c) { int n = 0; for (int i = 0; i <= Outfits.COUNT; i++) if (Outfits.owned(c, i)) n++; return n; }
    public static int outfitsTotal() { return Outfits.COUNT + 1; }

    // ---- achievements
    public static final class Ach { public final String id; public final int target, titleRes, nameRes, descRes; Ach(String id, int target, int name, int desc, int title) { this.id = id; this.target = target; this.nameRes = name; this.descRes = desc; this.titleRes = title; } }
    public static final Ach[] ACHS = {
        new Ach("first_match", 1, R.string.ach_first_match, R.string.ach_first_match_d, R.string.title_beginner),
        new Ach("first_win", 1, R.string.ach_first_win, R.string.ach_first_win_d, 0),
        new Ach("wins_10", 10, R.string.ach_wins_10, R.string.ach_wins_10_d, R.string.title_challenger),
        new Ach("wins_50", 50, R.string.ach_wins_50, R.string.ach_wins_50_d, R.string.title_champion),
        new Ach("wins_100", 100, R.string.ach_wins_100, R.string.ach_wins_100_d, R.string.title_master),
        new Ach("matches_10", 10, R.string.ach_matches_10, R.string.ach_matches_10_d, 0),
        new Ach("matches_100", 100, R.string.ach_matches_100, R.string.ach_matches_100_d, R.string.title_veteran),
        new Ach("ai_hard_10", 10, R.string.ach_ai_hard_10, R.string.ach_ai_hard_10_d, R.string.title_ai_slayer),
        new Ach("streak_5", 5, R.string.ach_streak_5, R.string.ach_streak_5_d, 0),
        new Ach("outfits_5", 5, R.string.ach_outfits_5, R.string.ach_outfits_5_d, R.string.title_collector),
        new Ach("human_win", 1, R.string.ach_human_win, R.string.ach_human_win_d, 0),
        new Ach("both_games", 2, R.string.ach_both_games, R.string.ach_both_games_d, 0),
    };
    /** Current progress toward an achievement, measured from real data. */
    public static int progress(Context c, String id) {
        long[] o = overall(c);
        switch (id) {
            case "first_match": case "matches_10": case "matches_100": return (int) o[0];
            case "first_win": case "wins_10": case "wins_50": case "wins_100": return (int) o[1];
            case "ai_hard_10": return ai(c, 3)[1];
            case "streak_5": { long b = 0; for (String g : GAMES) b = Math.max(b, game(c, g)[5]); return (int) b; }
            case "outfits_5": return Math.max(0, outfitsOwned(c) - 3);   // the three free starter outfits do not count
            case "human_win": return mode(c, BLUETOOTH)[1] + mode(c, INVITE)[1] + mode(c, RANDOM)[1];
            case "both_games": { int n = 0; for (String g : GAMES) if (game(c, g)[0] > 0) n++; return n; }
            default: return 0;
        }
    }
    /** Unlock time in ms, or 0 when locked. Unlocks are sticky: a statistics reset does not relock them. */
    public static long unlockedAt(Context c, String id) { return sp(c).getLong("ach:" + id, 0); }
    public static synchronized List<String> checkAchievements(Context c) {
        List<String> fresh = new ArrayList<>();
        SharedPreferences.Editor e = sp(c).edit();
        for (Ach a : ACHS) if (unlockedAt(c, a.id) == 0 && progress(c, a.id) >= a.target) { e.putLong("ach:" + a.id, System.currentTimeMillis()); fresh.add(a.id); }
        e.commit();
        for (int i = 0; i < fresh.size(); i++) GiftBox.queue(c, "A", Level.level(c));
        return fresh;
    }
    public static int unlockedCount(Context c) { checkAchievements(c); int n = 0; for (Ach a : ACHS) if (unlockedAt(c, a.id) > 0) n++; return n; }
    /** Titles the player has earned, as achievement ids (the achievement that grants the title). */
    public static List<Ach> titlesEarned(Context c) {
        List<Ach> l = new ArrayList<>();
        for (Ach a : ACHS) if (a.titleRes != 0 && unlockedAt(c, a.id) > 0) l.add(a);
        return l;
    }
    /** Active title: the chosen one if still earned, else the highest earned, else null. */
    public static Ach activeTitle(Context c) {
        String pick = sp(c).getString("title", "");
        List<Ach> e = titlesEarned(c);
        for (Ach a : e) if (a.id.equals(pick)) return a;
        return e.isEmpty() ? null : e.get(e.size() - 1);
    }
    public static boolean setActiveTitle(Context c, String achId) {
        for (Ach a : titlesEarned(c)) if (a.id.equals(achId)) { sp(c).edit().putString("title", achId).commit(); return true; }
        return false;
    }
}
