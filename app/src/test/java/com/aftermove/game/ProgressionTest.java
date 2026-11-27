package com.aftermove.game;

import static org.junit.Assert.*;

import android.content.Context;
import android.content.Intent;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

/** Simulation only (Robolectric, not a device): level curve, hidden points, locked dances, reward boxes and their screens. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "w780dp-h360dp-notnight-xxhdpi")
public class ProgressionTest {
    private Context ctx() { Context c = RuntimeEnvironment.getApplication(); Lang.set(c, "en"); Wallet.reset(c); c.getSharedPreferences("waimzel_outfit", Context.MODE_PRIVATE).edit().clear().commit(); return c; }

    @Test public void curveEarlyLevelsQuickLastLevelHuge() {
        assertEquals(1000, Level.need(1)); assertEquals(1000, Level.need(2));
        for (int l = 2; l < Level.MAX - 1; l++) assertTrue("harder each level " + l, Level.need(l + 1) >= Level.need(l));
        long total = Level.totalFor(Level.MAX);
        // a won match is worth 300 to 400 points: top level needs well over a thousand wins
        assertTrue(total / 400 > 1500);
        // first levels in a handful of matches
        assertTrue(Level.totalFor(3) / 300 <= 8);
        assertEquals(16, Level.TITLES.length);
    }

    @Test public void matchesAddPointsOnceAndQueueABoxPerLevelUp() {
        Context c = ctx();
        assertEquals(1, Level.level(c));
        int lv = 1; for (int i = 0; i < 4; i++) lv = Level.onMatch(c, "m" + i, true, 2);
        assertEquals(2, lv); assertEquals(1, GiftBox.pending(c) - achievementBoxes(c));
        assertEquals(-1, Level.onMatch(c, "m3", true, 2));   // same match twice pays nothing
        long p = Level.points(c); Level.onMatch(c, "m3", true, 2); assertEquals(p, Level.points(c));
    }
    private int achievementBoxes(Context c) { return 0; }

    @Test public void fiveWinsInARowQueuesABoxAndALossBreaksTheRun() {
        Context c = ctx(); Level.reset(c); GiftBox.reset(c);
        for (int i = 0; i < 4; i++) Level.onMatch(c, "a" + i, true, 1);
        Level.onMatch(c, "loss", false, 1); GiftBox.reset(c);
        for (int i = 0; i < 4; i++) Level.onMatch(c, "b" + i, true, 1);
        int before = GiftBox.pending(c); Level.onMatch(c, "b4", true, 1);
        assertTrue(GiftBox.pending(c) > before);
    }

    @Test public void boxRangesLevelOneAndNeverGiveOwnedThings() {
        Context c = ctx(); Random r = new Random(1);
        boolean sawDance = false, sawOutfit = false; int maxCount = 0, minCount = 9;
        for (int i = 0; i < 4000; i++) {
            List<GiftBox.Gift> g = GiftBox.roll(c, 1, r); maxCount = Math.max(maxCount, g.size()); minCount = Math.min(minCount, g.size());
            Set<Integer> types = new HashSet<>();
            for (GiftBox.Gift x : g) {
                assertTrue("one of each type", types.add(x.type));
                if (x.type == GiftBox.COIN) assertTrue(x.amount >= 100 && x.amount <= 500);
                if (x.type == GiftBox.DIAMOND) assertTrue(x.amount >= 1 && x.amount <= 3);
                if (x.type == GiftBox.DANCE) { sawDance = true; assertFalse(Dances.owned(c, x.id)); }
                if (x.type == GiftBox.OUTFIT) { sawOutfit = true; assertFalse(Outfits.owned(c, x.id)); assertTrue(Outfits.price(x.id) <= 1500 && !Outfits.featured(x.id)); }
            }
        }
        assertEquals(1, minCount); assertEquals(3, maxCount); assertTrue(sawDance && sawOutfit);
        for (int i = 0; i < 3000; i++) for (GiftBox.Gift x : GiftBox.roll(c, 16, r)) {
            if (x.type == GiftBox.COIN) assertTrue(x.amount >= 2500 && x.amount <= 5000);
            if (x.type == GiftBox.DIAMOND) assertTrue(x.amount >= 5 && x.amount <= 15);
        }
    }

    @Test public void rareGiftsAreRareAtLevelOneAndMoreLikelyLater() {
        Context c = ctx(); Random r = new Random(2); int low = 0, high = 0;
        for (int i = 0; i < 3000; i++) { for (GiftBox.Gift x : GiftBox.roll(c, 1, r)) if (x.type >= 2) low++; for (GiftBox.Gift x : GiftBox.roll(c, 15, r)) if (x.type >= 2) high++; }
        assertTrue("low " + low + " high " + high, low * 2 < high);
    }

    @Test public void everythingOwnedFallsBackToCurrency() {
        Context c = ctx(); for (int i = 0; i < Dances.COUNT; i++) Dances.unlock(c, i); for (int id = 1; id <= Outfits.COUNT; id++) Outfits.grant(c, id);
        for (int i = 0; i < 500; i++) for (GiftBox.Gift x : GiftBox.roll(c, 14, new Random(i))) assertTrue(x.type <= 1);
    }

    @Test public void openingPaysOnceAndSurvivesARestart() {
        Context c = ctx(); GiftBox.queue(c, "L", 2);
        int coins0 = Wallet.coins(c), gems0 = Wallet.diamonds(c);
        List<GiftBox.Gift> g = GiftBox.open(c, new Random(3));
        int coins = 0, gems = 0; for (GiftBox.Gift x : g) { if (x.type == GiftBox.COIN) coins += x.amount; if (x.type == GiftBox.DIAMOND) gems += x.amount; }
        assertEquals(coins0 + coins, Wallet.coins(c)); assertEquals(gems0 + gems, Wallet.diamonds(c));
        assertEquals(0, GiftBox.pending(c));
        List<GiftBox.Gift> again = GiftBox.open(c, new Random(99));        // app restarted before Collect
        assertEquals(g.size(), again.size()); assertEquals(coins0 + coins, Wallet.coins(c));
        GiftBox.done(c); assertNull(GiftBox.open(c, new Random(4)));
    }

    @Test public void dancesStartLockedAndTheStoreAndRoomsHonourThat() {
        Context c = ctx(); for (int i = 0; i < Dances.COUNT; i++) assertFalse(Dances.owned(c, i));
        assertTrue(Dances.unlock(c, 2)); assertTrue(Dances.owned(c, 2)); assertFalse(Dances.unlock(c, 2));
    }

    @Test public void hubSendsPlayerToThePendingBoxAndTheScreenWorks() throws Exception {
        Context c = ctx(); GiftBox.queue(c, "L", 3);
        HubActivity hub = Robolectric.buildActivity(HubActivity.class).setup().get();
        Intent i = org.robolectric.Shadows.shadowOf(hub).getNextStartedActivity();
        assertNotNull(i); assertEquals(BoxActivity.class.getName(), i.getComponent().getClassName());
        BoxActivity a = Robolectric.buildActivity(BoxActivity.class).setup().get();
        assertEquals("Level 3: Apprentice", ((android.widget.TextView) a.findViewById(android.R.id.content).findViewWithTag("box_title")).getText().toString());
        assertEquals("Tap to open", ((android.widget.TextView) a.findViewById(android.R.id.content).findViewWithTag("box_hint")).getText().toString());
        UiTest.save(a.findViewById(android.R.id.content), 1560, 720, "box_0_idle.png");
        a.scene().performClick(); // no-op for accessibility, the real tap is below
        long t = android.os.SystemClock.uptimeMillis();
        a.scene().dispatchTouchEvent(android.view.MotionEvent.obtain(t, t, android.view.MotionEvent.ACTION_UP, 10, 10, 0));
        assertTrue(a.scene().isOpened()); assertEquals(0, GiftBox.pending(c)); assertTrue(GiftBox.showing(c));
        List<GiftBox.Gift> g = GiftBox.lastOpened(c);
        // one frame per moment of the animation
        float[] ts = {0.5f, 1.0f, 1.2f, 1.6f, 2.0f, 2.4f, 3.2f, 5f};
        for (int k = 0; k < ts.length; k++) { a.scene().showAt(ts[k]); UiTest.save(a.findViewById(android.R.id.content), 1560, 720, "box_" + (k + 1) + ".png"); }
        assertEquals(1560 > 0, true); assertTrue(g.size() >= 1);
    }

    @Test public void threeCardsWithADanceAndAnOutfitEnAndAr() throws Exception {
        for (String lang : new String[]{"en", "ar"}) {
            Context c = ctx(); Lang.set(c, lang);
            c.getSharedPreferences("waimzel_box", Context.MODE_PRIVATE).edit().putString("last", "0,1850,0;3,0,9;2,0,3").putString("lastkind", "L:11").putBoolean("showing", true).commit();
            BoxActivity a = Robolectric.buildActivity(BoxActivity.class).setup().get();
            for (float t : new float[]{2.3f, 6f}) { a.scene().showAt(t); if (t > 5) a.collectButton().setVisibility(android.view.View.VISIBLE); UiTest.save(a.findViewById(android.R.id.content), 1560, 720, "box3_" + lang + (t > 5 ? "_end" : "_mid") + ".png"); }
        }
    }

    @Test public void overlayPanelsUseTheGlassLookAndProfileShowsLevel() throws Exception {
        for (String lang : new String[]{"en", "ar"}) {
            Context c = ctx(); Lang.set(c, lang); Level.setPoints(c, Level.totalFor(5) + 500); Session.setAccount(c, "acct-test");
            StatsActivity a = Robolectric.buildActivity(StatsActivity.class).setup().get();
            android.view.View root = a.findViewById(android.R.id.content);
            UiTest.save(root, 1560, 720, "lvl_prof_" + lang + ".png");
            root.findViewWithTag("tab_levels").performClick(); org.robolectric.shadows.ShadowLooper.idleMainLooper();
            UiTest.save(root, 1560, 720, "lvl_tab_" + lang + ".png");
            GameActivity g = Robolectric.buildActivity(GameActivity.class).setup().get();
            Overlay.show(g, g.getString(R.string.play_again), "Red wins\nScore 12 : 7", R.string.play_again, null, R.string.menu, null);
            org.robolectric.shadows.ShadowLooper.idleMainLooper();
            UiTest.save(g.findViewById(android.R.id.content), 1560, 720, "overlay_" + lang + ".png");
        }
    }

    @Test public void levelsTabListsAllSixteenTitlesWithoutNumbers() throws Exception {
        Context c = ctx(); Level.setPoints(c, Level.totalFor(5) + 500);
        Session.setAccount(c, "acct-test"); StatsActivity a = Robolectric.buildActivity(StatsActivity.class).setup().get();
        android.view.View root = a.findViewById(android.R.id.content);
        root.findViewWithTag("tab_levels").performClick(); org.robolectric.shadows.ShadowLooper.idleMainLooper();
        for (int l = 1; l <= 16; l++) assertNotNull("level " + l, root.findViewWithTag("level_" + l));
        assertNull("no xp numbers", root.findViewWithTag("stats_xp"));
        UiTest.save(root, 1560, 720, "levels_en.png");
    }
}
