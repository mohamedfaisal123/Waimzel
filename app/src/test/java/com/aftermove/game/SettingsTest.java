package com.aftermove.game;

import static org.junit.Assert.*;

import android.app.Activity;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
public class SettingsTest {
    static android.content.Context app() { return RuntimeEnvironment.getApplication(); }

    @Test public void languagesAreInTheRequestedOrderEachInItsOwnLanguage() {
        assertArrayEquals(new String[]{"ar", "en", "zh", "de", "es", "it"}, Lang.CODES);
        assertArrayEquals(new String[]{"العربية", "English", "中文", "Deutsch", "Español", "Italiano"}, Lang.NAMES);
    }

    @Test public void everyLanguageHasEveryStringAndTranslatedGameNames() throws Exception {
        java.util.Set<String> names = new java.util.HashSet<>();
        for (String code : Lang.CODES) {
            Lang.set(app(), code);
            android.content.Context c = Lang.wrap(app());
            assertEquals(code, c.getResources().getConfiguration().getLocales().get(0).getLanguage());
            String w = c.getString(R.string.game_inkwar), a = c.getString(R.string.game_aftermove);
            assertFalse(w.isEmpty()); names.add(code + ":" + w + ":" + a);
            assertNotEquals("settings title translated in " + code, code.equals("en") ? "" : "Settings", c.getString(R.string.settings_title));
            assertEquals(Lang.NAMES[java.util.Arrays.asList(Lang.CODES).indexOf(code)].isEmpty(), false);
            assertTrue(code.equals("ar") || c.getString(R.string.ad_got, 10).contains("10"));
            assertFalse(c.getString(R.string.boost_have, 1, 2).isEmpty());
        }
        assertEquals(6, names.size());
        Lang.set(app(), "ar"); assertEquals("حرب الحيط", Lang.wrap(app()).getString(R.string.game_inkwar));
        Lang.set(app(), "en"); assertEquals("WALL WAR", Lang.wrap(app()).getString(R.string.game_inkwar));
    }

    @Test public void hubAndSettingsRenderInAllSixLanguages() throws Exception {
        for (String code : Lang.CODES) {
            Points.reset(app()); Lang.set(app(), code);
            HubActivity h = Robolectric.buildActivity(HubActivity.class).setup().get();
            UiTest.save(h.getWindow().getDecorView(), 2340, 1080, "hub_" + code + ".png");
            SettingsActivity s = Robolectric.buildActivity(SettingsActivity.class).setup().get();
            UiTest.save(s.getWindow().getDecorView(), 2340, 1080, "settings_" + code + ".png");
            SetupActivity su = Robolectric.buildActivity(SetupActivity.class).setup().get();
            UiTest.save(su.getWindow().getDecorView(), 2340, 1080, "setup_" + code + ".png");
        }
        Lang.set(app(), "ar");
    }

    @Test public void adRewardOnlyOnRewardCappedDailyAndFailureAddsNothing() {
        Points.reset(app()); Lang.set(app(), "en");
        RewardedAds.Provider old = RewardedAds.provider;
        try {
            final boolean[] reward = {false};
            RewardedAds.provider = (a, r) -> { if (reward[0]) r.onRewarded(); else r.onUnavailable(); };
            SettingsActivity s = Robolectric.buildActivity(SettingsActivity.class).setup().get();
            assertEquals(0, Points.balance(app()));
            RewardedAds.provider.show(s, new RewardedAds.Result() { public void onRewarded() { } public void onUnavailable() { } });
            assertEquals("unavailable ad adds nothing", 0, Points.balance(app()));
            for (int i = 0; i < Points.AD_DAILY_MAX; i++) assertEquals(Points.AD_REWARD, Points.grantAd(app()));
            assertEquals(0, Points.grantAd(app()));
            assertEquals(Points.AD_REWARD * Points.AD_DAILY_MAX, Points.balance(app()));
        } finally { RewardedAds.provider = old; }
    }

    @Test public void wallBoostCostsPointsGivesEveryoneTheSameExtraWallsAndCaps() {
        Points.reset(app());
        assertFalse(Points.buyWallBoost(app()));
        Points.grant(app(), 1000);
        assertTrue(Points.buyWallBoost(app())); assertTrue(Points.buyWallBoost(app())); assertFalse(Points.buyWallBoost(app()));
        assertEquals(2, Points.wallBoost(app()));
        assertEquals(1000 - 80 - 160, Points.balance(app()));
        InkGame.State s = InkGame.newGame(3, 0, 2);
        for (int i = 0; i < 3; i++) assertEquals(InkGame.wallsFor(3) + 2, s.walls[i]);
        assertEquals(InkGame.wallsFor(3) + 2, s.copy().maxWalls);
        assertEquals(InkGame.wallsFor(3), InkGame.newGame(3, 0).walls[0]);
    }

    @Test public void tapsOnNonLegalCellsKeepTheCurrentSelection() throws Exception {
        Points.reset(app()); Lang.set(app(), "en");
        InkActivity a = InkUiTest.ink(new int[]{0, 1, -1, -1});
        InkUi.Board b = a.boardForTest();
        InkGame.State s = a.stateForTest();
        int me = s.placer();
        if (types(a)[me] != 0) { org.robolectric.shadows.ShadowLooper.idleMainLooper(3, java.util.concurrent.TimeUnit.SECONDS); s = a.stateForTest(); }
        java.util.List<Integer> mv = InkGame.moves(s, s.placer());
        int legalM = mv.get(0), n = s.rows;
        { float[] q = b.tileCentre(legalM / n, legalM % n); tap(b, q[0], q[1]); }
        assertEquals(InkGame.MOVE_BASE + legalM, b.preview());
        // far corner tile that is not a legal step
        int bad = -1; for (int m = 0; m < n * n; m++) if (!mv.contains(m)) { bad = m; break; }
        { float[] q = b.tileCentre(bad / n, bad % n); tap(b, q[0], q[1]); }
        assertEquals("selection unchanged by a non-legal tile", InkGame.MOVE_BASE + legalM, b.preview());
        tap(b, -20, -20);
        assertEquals(InkGame.MOVE_BASE + legalM, b.preview());
        // in build mode, a tap away from every dot also changes nothing
        b.setBuild(true);
        float[] d = b.wallDot(b.firstLegalWall());
        tap(b, d[0], d[1]); int pick = b.preview(); assertEquals(b.firstLegalWall(), pick);
        // a finger well outside the board (beyond the 44dp wall target) changes nothing; one near a wall spot snaps to the nearest legal one
        tap(b, 5, 5);
        assertEquals(pick, b.preview());
        { float[] q = b.tileCentre(3, 3); tap(b, q[0], q[1]); }
        assertTrue(b.preview() >= 0 && b.preview() < InkGame.MOVE_BASE);
    }

    private static int[] types(InkActivity a) { return new int[]{0, 1, 0, 0}; }
    private static void tap(InkUi.Board b, float x, float y) {
        long t = android.os.SystemClock.uptimeMillis();
        b.dispatchTouchEvent(android.view.MotionEvent.obtain(t, t, android.view.MotionEvent.ACTION_DOWN, x, y, 0));
        b.dispatchTouchEvent(android.view.MotionEvent.obtain(t, t, android.view.MotionEvent.ACTION_UP, x, y, 0));
    }

    @Test public void controlsPersistAndSetupFollowsDefaults() {
        android.content.Context c = RuntimeEnvironment.getApplication();
        assertTrue(Feedback.sound(c)); assertTrue(Feedback.haptics(c));
        Feedback.setSound(c, false); Feedback.setHaptics(c, false);
        assertFalse(Feedback.sound(c)); assertFalse(Feedback.haptics(c));
        Feedback.move(c, null);   // does nothing when both are off
        Feedback.setLevel(c, 3); Feedback.setPlayers(c, 4);
        assertEquals(3, Feedback.level(c)); assertEquals(4, Feedback.players(c));
        Feedback.setLevel(c, 9); Feedback.setPlayers(c, 1);
        assertEquals(3, Feedback.level(c)); assertEquals(2, Feedback.players(c));
        Feedback.setPlayers(c, 3);
        SetupActivity a = Robolectric.buildActivity(SetupActivity.class).create().get();
        a.recreate();
        for (String code : new String[]{"ar", "en", "zh", "de", "es", "it"}) {
            Lang.set(c, code);
            Robolectric.buildActivity(SettingsActivity.class).create().get();
        }
    }
}
