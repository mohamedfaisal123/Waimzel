package com.aftermove.game;

import static org.junit.Assert.*;

import android.content.Context;
import java.util.List;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

/** Simulation only (Robolectric), not a device: offline player record, achievements, reset rules, Profile stats page. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "w780dp-h360dp-notnight-xxhdpi")
public class PlayerStatsTest {
    private Context app;
    @Before public void fresh() { app = RuntimeEnvironment.getApplication(); PlayerStats.wipeAll(app); Points.reset(app); Wallet.reset(app); Account.reset(app); Lang.set(app, "en"); }

    private void rec(String id, String game, int res, int ai) { PlayerStats.record(app, id, game, PlayerStats.LOCAL, ai > 0 ? PlayerStats.VS_AI : PlayerStats.VS_HUMAN, ai, res, 2, 60000); }

    @Test public void idIsStableAndFormatted() {
        String a = PlayerStats.playerId(app);
        assertTrue(a.matches("WMZ-\\d{6}"));
        assertEquals(a, PlayerStats.playerId(app));
    }

    @Test public void countsWinsLossesDrawsStreaksPerGame() {
        rec("a1", "aftermove", PlayerStats.WIN, 2); rec("a2", "aftermove", PlayerStats.WIN, 2); rec("a3", "aftermove", PlayerStats.LOSS, 3);
        rec("a4", "aftermove", PlayerStats.DRAW, 1); rec("a5", "aftermove", PlayerStats.WIN, 1); rec("w1", "wallwar", PlayerStats.WIN, 3);
        long[] g = PlayerStats.game(app, "aftermove");
        assertEquals(5, g[0]); assertEquals(3, g[1]); assertEquals(1, g[2]); assertEquals(1, g[3]);
        assertEquals("current streak resets on loss/draw then counts again", 1, g[4]); assertEquals("best streak", 2, g[5]);
        assertEquals(60, PlayerStats.winRate(g));
        long[] w = PlayerStats.game(app, "wallwar");
        assertEquals(1, w[0]); assertEquals("games never combined", 1, w[1]);
        long[] all = PlayerStats.overall(app);
        assertEquals(6, all[0]); assertEquals(4, all[1]);
        assertEquals(-1, PlayerStats.winRate(new long[7]));
    }

    @Test public void sameMatchIdRecordsOnce() {
        assertTrue(PlayerStats.record(app, "m1", "aftermove", PlayerStats.LOCAL, PlayerStats.VS_AI, 1, PlayerStats.WIN, 2, 1000));
        assertFalse(PlayerStats.record(app, "m1", "aftermove", PlayerStats.LOCAL, PlayerStats.VS_AI, 1, PlayerStats.WIN, 2, 1000));
        assertEquals(1, PlayerStats.game(app, "aftermove")[0]);
    }

    @Test public void historyKeepsLast100NewestFirstAndFilters() {
        for (int i = 0; i < 120; i++) rec("h" + i, i % 2 == 0 ? "aftermove" : "wallwar", i % 3 == 0 ? PlayerStats.WIN : PlayerStats.LOSS, 1);
        List<PlayerStats.Rec> all = PlayerStats.history(app, null, Integer.MIN_VALUE, null);
        assertEquals(100, all.size());
        assertEquals("totals keep counting past the 100 record cap", 120, PlayerStats.overall(app)[0]);
        assertTrue(all.get(0).at >= all.get(99).at);
        for (PlayerStats.Rec r : PlayerStats.history(app, "wallwar", PlayerStats.WIN, PlayerStats.VS_AI)) { assertEquals("wallwar", r.game); assertEquals(PlayerStats.WIN, r.result); }
        assertTrue(PlayerStats.history(app, null, Integer.MIN_VALUE, PlayerStats.VS_HUMAN).isEmpty());
    }

    @Test public void aiAndModeStats() {
        rec("x1", "aftermove", PlayerStats.WIN, 1); rec("x2", "aftermove", PlayerStats.LOSS, 3);
        assertEquals(1, PlayerStats.hardestAiBeaten(app));
        rec("x3", "aftermove", PlayerStats.WIN, 3);
        assertEquals(3, PlayerStats.hardestAiBeaten(app));
        assertEquals(2, PlayerStats.ai(app, 3)[0]); assertEquals(1, PlayerStats.ai(app, 3)[1]);
        PlayerStats.record(app, "b1", "wallwar", PlayerStats.BLUETOOTH, PlayerStats.VS_HUMAN, 0, PlayerStats.WIN, 2, 5000);
        assertEquals(1, PlayerStats.mode(app, PlayerStats.BLUETOOTH)[1]);
        assertEquals(0, PlayerStats.mode(app, PlayerStats.RANDOM)[0]);
    }

    @Test public void achievementsUnlockOnceAndTitlesComeFromThem() {
        assertEquals(0, PlayerStats.unlockedCount(app));
        for (int i = 0; i < 10; i++) rec("t" + i, "aftermove", PlayerStats.WIN, 1);
        assertTrue(PlayerStats.unlockedAt(app, "first_win") > 0);
        assertTrue(PlayerStats.unlockedAt(app, "wins_10") > 0);
        assertTrue(PlayerStats.unlockedAt(app, "streak_5") > 0);
        assertEquals(0, PlayerStats.unlockedAt(app, "wins_50"));
        long t = PlayerStats.unlockedAt(app, "first_win"); PlayerStats.checkAchievements(app);
        assertEquals("unlock date does not change", t, PlayerStats.unlockedAt(app, "first_win"));
        assertNotNull(PlayerStats.activeTitle(app));
        assertTrue(PlayerStats.setActiveTitle(app, "first_match"));
        assertEquals("first_match", PlayerStats.activeTitle(app).id);
        assertFalse("cannot pick a title not earned", PlayerStats.setActiveTitle(app, "wins_100"));
    }

    @Test public void resetKeepsCoinsDiamondsOutfitsLevelAchievementsAndId() {
        String id = PlayerStats.playerId(app);
        Wallet.seedCoins(app, "t1", 500); Wallet.seedDiamonds(app, "t2", 7); Account.addXp(app, "x", 250);
        rec("r1", "aftermove", PlayerStats.WIN, 1);
        int lvl = Account.level(app), owned = PlayerStats.outfitsOwned(app), coins = Wallet.coins(app);
        PlayerStats.resetStats(app);
        assertEquals(0, PlayerStats.overall(app)[0]); assertTrue(PlayerStats.history(app, null, Integer.MIN_VALUE, null).isEmpty());
        assertEquals(coins, Wallet.coins(app)); assertEquals(7, Wallet.diamonds(app)); assertEquals(lvl, Account.level(app)); assertEquals(owned, PlayerStats.outfitsOwned(app));
        assertTrue("achievement stays unlocked", PlayerStats.unlockedAt(app, "first_win") > 0);
        assertEquals(id, PlayerStats.playerId(app));
    }

    @Test public void outfitsOwnedComesFromTheRealCatalogue() {
        assertEquals("three starter outfits (1, 2, 6) are free", 3, PlayerStats.outfitsOwned(app));
        assertEquals(22, PlayerStats.outfitsTotal());
    }

    @Test public void lifetimeEarnedIsNotTheBalance() {
        Wallet.seedCoins(app, "l1", 300); Wallet.seedSpendCoins(app, "l2", 200);
        assertEquals(100, Wallet.coins(app)); assertEquals(300, Wallet.lifetimeCoins(app));
    }

    @Test public void nicknameEditKeepsProgress() {
        rec("n1", "aftermove", PlayerStats.WIN, 1);
        PlayerStats.setNickname(app, "  Faisal  "); assertEquals("Faisal", PlayerStats.nickname(app));
        PlayerStats.setNickname(app, "   "); assertEquals("blank is refused", "Faisal", PlayerStats.nickname(app));
        assertEquals(1, PlayerStats.overall(app)[0]);
    }

    private android.view.View find(android.view.View v, String tag) {
        if (tag.equals(v.getTag())) return v;
        if (v instanceof android.view.ViewGroup) { android.view.ViewGroup g = (android.view.ViewGroup) v; for (int i = 0; i < g.getChildCount(); i++) { android.view.View f = find(g.getChildAt(i), tag); if (f != null) return f; } }
        return null;
    }

    private void click(android.view.View root, String tag) { android.view.View v = find(root, tag); assertNotNull(tag, v); v.performClick(); org.robolectric.shadows.ShadowLooper.idleMainLooper(); org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle(); }
    @Test public void statsPageShowsRealNumbersAndRendersEnglishAndArabic() throws Exception {
        Session.setAccount(app, "acct-test");
        rec("p1", "aftermove", PlayerStats.WIN, 2); rec("p2", "wallwar", PlayerStats.LOSS, 1); rec("p3", "aftermove", PlayerStats.WIN, 3);
        new java.io.File("build/renders").mkdirs();
        for (String lang : new String[]{"en", "ar"}) {
            Lang.set(app, lang);
            Session.setAccount(RuntimeEnvironment.getApplication(), "acct-test"); StatsActivity a = Robolectric.buildActivity(StatsActivity.class).setup().get();
            android.view.View root = a.findViewById(android.R.id.content);
            TextViewHolder.check(find(root, "stats_overall"), "3");
            assertNotNull(find(root, "stats_id")); assertNotNull(find(root, "stats_boy")); assertNotNull(find(root, "recent_0")); assertNotNull(find(root, "perf_wallwar"));
            shot(a, "build/renders/p_" + lang + "_0.png");
            click(root, "tab_games"); assertNotNull(find(root, "stats_game_aftermove")); assertNotNull(find(root, "stats_mode_local")); assertNull(find(root, "stats_mode_random")); shot(a, "build/renders/p_" + lang + "_1.png");
            click(root, "tab_achievements"); assertNotNull(find(root, "ach_first_win")); shot(a, "build/renders/p_" + lang + "_2.png");
            click(root, "tab_history"); assertNotNull(find(root, "hist_0")); assertNotNull(find(root, "stats_reset")); shot(a, "build/renders/p_" + lang + "_3.png");
            click(root, "f_win"); assertNotNull(find(root, "hist_0")); assertNull(find(root, "hist_2"));
        }
        Lang.set(app, "en");
    }
    private static final class TextViewHolder { static void check(android.view.View v, String contains) { assertNotNull(v); assertTrue(((android.widget.TextView) v).getText().toString().contains(contains)); } }

    @Test public void emptyProfileShowsDashNotFakeZeroRate() {
        Session.setAccount(RuntimeEnvironment.getApplication(), "acct-test"); StatsActivity a = Robolectric.buildActivity(StatsActivity.class).setup().get();
        android.view.View root = a.findViewById(android.R.id.content);
        assertEquals("-", ((android.widget.TextView) find(root, "stats_rate")).getText().toString());
        assertNotNull(find(root, "stats_play"));
    }
    @Test public void homeAndRewardsShotsForDesignReference() throws Exception {
        new java.io.File("build/renders").mkdirs();
        HubActivity h = Robolectric.buildActivity(HubActivity.class).setup().get();
        shot(h, "build/renders/ref_home.png");
        RewardsActivity r = Robolectric.buildActivity(RewardsActivity.class).setup().get();
        shot(r, "build/renders/ref_rewards.png");
    }
    private void shot(android.app.Activity a, String path) throws Exception {
        android.view.View v = a.getWindow().getDecorView();
        int W = a.getResources().getDisplayMetrics().widthPixels, H = a.getResources().getDisplayMetrics().heightPixels;
        v.measure(android.view.View.MeasureSpec.makeMeasureSpec(W, android.view.View.MeasureSpec.EXACTLY), android.view.View.MeasureSpec.makeMeasureSpec(H, android.view.View.MeasureSpec.EXACTLY));
        v.layout(0, 0, W, H);
        android.graphics.Bitmap bm = android.graphics.Bitmap.createBitmap(W, H, android.graphics.Bitmap.Config.ARGB_8888);
        v.draw(new android.graphics.Canvas(bm));
        android.graphics.Bitmap sm = android.graphics.Bitmap.createScaledBitmap(bm, 1560, 720, true);
        try (java.io.FileOutputStream o = new java.io.FileOutputStream(path)) { sm.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, o); }
    }
}
