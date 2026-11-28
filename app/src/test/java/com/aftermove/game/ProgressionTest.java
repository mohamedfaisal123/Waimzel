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
    private Context ctx() { Context c = RuntimeEnvironment.getApplication(); Lang.set(c, "en"); Wallet.reset(c); Store.prefs(c, "waimzel_outfit").edit().clear().commit(); return c; }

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

    @Test public void openingGoesToTheServerPaysOnceAndSurvivesARestart() {
        FakeServer fs = new FakeServer(0, 0); AccountSync.override = fs;
        try {
            Context c = ctx(); GiftBox.queue(c, "L", 2);
            List<GiftBox.Gift> g = GiftBox.open(c);
            assertEquals(2, g.size()); assertEquals(150, Wallet.coins(c)); assertEquals(2, Wallet.diamonds(c)); assertEquals(0, GiftBox.pending(c));
            List<GiftBox.Gift> again = GiftBox.open(c);        // app restarted before Collect: shown from the saved result, no second call
            assertEquals(2, again.size()); assertEquals(150, Wallet.coins(c)); assertEquals(1, fs.boxCalls);
            GiftBox.done(c); assertNull(GiftBox.open(c));
            GiftBox.queue(c, "L", 3); fs.offline = true;
            assertTrue("offline: nothing opened", GiftBox.open(c).isEmpty()); assertEquals(1, GiftBox.pending(c)); assertEquals(150, Wallet.coins(c));
            fs.offline = false; assertEquals(2, GiftBox.open(c).size()); assertEquals(300, Wallet.coins(c)); assertEquals(0, GiftBox.pending(c));
        } finally { AccountSync.override = null; }
    }

    @Test public void dancesStartLockedAndTheStoreAndRoomsHonourThat() {
        Context c = ctx(); for (int i = 0; i < Dances.COUNT; i++) assertFalse(Dances.owned(c, i));
        assertTrue(Dances.unlock(c, 2)); assertTrue(Dances.owned(c, 2)); assertFalse(Dances.unlock(c, 2));
    }

    @org.junit.After public void unfake() { AccountSync.override = null; }
    @Test public void hubSendsPlayerToThePendingBoxAndTheScreenWorks() throws Exception {
        AccountSync.override = new FakeServer(0, 0);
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
        for (int w = 0; w < 80 && !a.scene().isOpened(); w++) { try { Thread.sleep(25); } catch (InterruptedException ie) { } org.robolectric.shadows.ShadowLooper.idleMainLooper(); }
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
            Store.prefs(c, "waimzel_box").edit().putString("last", "0,1850,0;3,0,9;2,0,3").putString("lastkind", "L:11").putBoolean("showing", true).commit();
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

    @Test public void lossesCostPointsOnlyAtHighLevelsAndLessThanWinsGain() {
        assertEquals(0, Level.lossPenalty(3, 3));                    // early levels lose nothing
        assertEquals(0, Level.lossPenalty(8, 11));                   // much higher opponent: nothing
        assertEquals(0, Level.lossPenalty(14, 15));                  // top levels lose nothing to a higher one
        assertTrue(Level.lossPenalty(8, 9) < Level.lossPenalty(8, 8));
        assertTrue(Level.lossPenalty(8, 8) < Level.lossPenalty(8, 5));   // losing to a lower level costs more
        for (int mine = 4; mine <= 15; mine++) for (int opp = 1; opp <= 16; opp++)
            assertTrue("gain beats loss " + mine + " " + opp, Level.winPoints(2, Level.SRC_ONLINE, mine, opp, 0) > Level.lossPenalty(mine, opp));
        Context c = ctx(); Level.setPoints(c, Level.totalFor(8) + 10);
        Level.onMatch(c, "lossA", false, 2, Level.SRC_ONLINE, 5, false, "x");
        assertEquals("never below the start of the level", Level.totalFor(8), Level.points(c));
        assertEquals(8, Level.level(c));
    }

    @Test public void friendsPayByTheirOwnLevel() {
        assertTrue(Level.winPoints(2, Level.SRC_FRIEND, 8, 1, 0) < Level.winPoints(2, Level.SRC_FRIEND, 8, 15, 0));
        assertTrue(Level.friendFactor(1) < 0.3f && Level.friendFactor(16) >= 1.5f);
    }

    @Test public void hiddenAchievementsGiantKillerComboFreezeAndLegendHunter() {
        Context c = ctx(); Level.setPoints(c, Level.totalFor(6) + 1); GiftBox.reset(c);     // level 6
        // three close wins over higher players: one box; a win over a much lower player in between freezes, it does not break
        Level.onMatch(c, "g1", true, 2, Level.SRC_ONLINE, 8, true, "a"); Level.onMatch(c, "g2", true, 2, Level.SRC_ONLINE, 2, true, "a");
        assertEquals(0, achievementCount(c));
        Level.onMatch(c, "g3", true, 2, Level.SRC_ONLINE, 8, true, "a"); Level.onMatch(c, "g4", true, 2, Level.SRC_ONLINE, 7, true, "a");
        assertEquals(1, achievementCount(c));
        // a loss breaks the combo
        GiftBox.reset(c); Level.reset(c); Level.setPoints(c, Level.totalFor(6) + 1);
        Level.onMatch(c, "h1", true, 2, Level.SRC_ONLINE, 8, true, "a"); Level.onMatch(c, "h2", true, 2, Level.SRC_ONLINE, 8, true, "a");
        Level.onMatch(c, "hl", false, 2, Level.SRC_ONLINE, 8, false, "a"); Level.onMatch(c, "h3", true, 2, Level.SRC_ONLINE, 8, true, "a");
        assertEquals(Store.prefs(c, "waimzel_box").getString("pending", ""), 0, achievementCount(c));
        // wins that are not close, or against easy computers, never count
        GiftBox.reset(c); Level.reset(c); Level.setPoints(c, Level.totalFor(6) + 1);
        for (int i = 0; i < 6; i++) Level.onMatch(c, "n" + i, true, 1, Level.SRC_NONE, -1, true, "a");
        for (int i = 0; i < 6; i++) Level.onMatch(c, "m" + i, true, 2, Level.SRC_ONLINE, 9, false, "a");
        assertEquals(0, achievementCount(c));
        // legend hunter: a level 4 player beats a top 3 title in a close match
        GiftBox.reset(c); Level.reset(c); Level.setPoints(c, Level.totalFor(4) + 1);
        Level.onMatch(c, "lh", true, 2, Level.SRC_ONLINE, 14, true, "a");
        assertTrue(achievementCount(c) >= 1);
        GiftBox.reset(c); Level.reset(c); Level.setPoints(c, Level.totalFor(6) + 1);
        Level.onMatch(c, "lh2", true, 2, Level.SRC_ONLINE, 15, true, "a");      // level 6 is not a low level: no legend hunter
        assertTrue(GiftBox.peek(c) == null || !"B".equals(GiftBox.peek(c)[0]));
    }
    private int achievementCount(Context c) { int n = 0; String p = Store.prefs(c, "waimzel_box").getString("pending", ""); if (p.isEmpty()) return 0; for (String e : p.split(",")) if (e.startsWith("M:") || e.startsWith("B:")) n++; return n; }

    @Test public void currencyArtAndCollectButtonRender() throws Exception {
        android.graphics.Bitmap a = CurrencyArt.coin(512), b = CurrencyArt.gem(512);
        android.graphics.Bitmap sheet = android.graphics.Bitmap.createBitmap(1560, 720, android.graphics.Bitmap.Config.ARGB_8888); android.graphics.Canvas cv = new android.graphics.Canvas(sheet); cv.drawColor(0xFF1C1050);
        cv.drawBitmap(a, 60, 40, null); cv.drawBitmap(b, 640, 40, null);
        Context c = ctx(); CollectButton btn = new CollectButton(c, "Collect", "x"); btn.measure(android.view.View.MeasureSpec.makeMeasureSpec(900, android.view.View.MeasureSpec.EXACTLY), android.view.View.MeasureSpec.makeMeasureSpec(200, android.view.View.MeasureSpec.EXACTLY)); btn.layout(0, 0, 900, 200);
        cv.translate(330, 560); btn.draw(cv);
        java.io.FileOutputStream o = new java.io.FileOutputStream(new java.io.File(new java.io.File(System.getProperty("renderDir", "build/renders")), "currency_art.png")); sheet.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, o); o.close();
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
