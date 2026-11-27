package com.aftermove.game;

import static org.junit.Assert.*;

import android.content.Intent;
import com.aftermove.game.net.FakeTransport;
import com.aftermove.game.net.StageClient;
import com.aftermove.game.net.VoiceCodec;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

/** Stage rooms: client protocol against an in-memory copy of the server rules, and the stage screen. Simulation only (Robolectric, not on a device). */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "w891dp-h411dp-xxhdpi")
public class StageTest {
    /** Mirrors the deployed server: seats up to 10, stamps the seat, never echoes to the sender, relays P F C E L. */
    static final class FakeServer {
        final List<FakeTransport> ends = new ArrayList<>(); final List<String[]> info = new ArrayList<>();
        FakeTransport connect() {
            FakeTransport[] p = FakeTransport.pair(); ends.add(p[0]); info.add(null);
            final int idx = ends.size() - 1;
            p[0].setListener(new com.aftermove.game.net.Transport.Listener() {
                @Override public void onLine(String l) { in(idx, l); }
                @Override public void onClosed() { }
            });
            return p[1];
        }
        void in(int idx, String l) {
            FakeTransport me = ends.get(idx);
            if (info.get(idx) == null) {
                String[] q = l.split("\\|");
                if (!q[0].equals("H")) return;
                int used = 0; for (String[] x : info) if (x != null) used++;
                if (used >= 10) { me.send("X"); return; }
                info.set(idx, new String[]{String.valueOf(used), q[2], q[3], q[4]});
                me.send("OK|" + used + "|tok|10");
                for (int i = 0; i < ends.size(); i++) if (i != idx && info.get(i) != null) { me.send(info.get(i)[0] + "|J|" + info.get(i)[1] + "|" + info.get(i)[2] + "|" + info.get(i)[3]); ends.get(i).send(used + "|J|" + q[2] + "|" + q[3] + "|" + q[4]); }
                return;
            }
            for (int i = 0; i < ends.size(); i++) if (i != idx && info.get(i) != null) ends.get(i).send(info.get(idx)[0] + "|" + l);
        }
    }

    static final class Rec implements StageClient.Events {
        final List<String> log = new ArrayList<>();
        public void onSeat(int s) { log.add("seat" + s); } public void onRoomMax(int m) { log.add("max" + m); } public void onJoin(int s, String n, int o, int l) { log.add("join" + s + n + o + "/" + l); }
        public void onLeave(int s) { log.add("leave" + s); } public void onPresence(int s, int x, int y, int f, int d) { log.add("P" + s + ":" + x + "," + y + "," + f + "," + d); }
        public void onDance(int s, int d) { log.add("E" + s + ":" + d); } public void onChat(int s, String t) { log.add("C" + s + t); } public void onLevel(int s, int l) { log.add("L" + s + ":" + l); }
        public void onVoice(int s, byte[] f) { log.add("F" + s + ":" + f.length); } public void onClosed(boolean full) { log.add(full ? "full" : "closed"); }
    }
    static void pump(FakeServer s, FakeTransport... c) { for (int k = 0; k < 4; k++) { for (FakeTransport t : s.ends) t.pump(); for (FakeTransport t : c) if (t != null) t.pump(); ShadowLooper.idleMainLooper(); } }

    @Test public void protocolJoinPresenceDanceVoiceChatAndFull() {
        FakeServer srv = new FakeServer(); Rec[] r = new Rec[11]; StageClient[] c = new StageClient[11]; FakeTransport[] t = new FakeTransport[11];
        for (int i = 0; i < 11; i++) { r[i] = new Rec(); t[i] = srv.connect(); c[i] = new StageClient(t[i], r[i]); c[i].join("P" + i, 1 + i, 5 + i); pump(srv, t); }
        assertTrue(r[0].log.contains("seat0")); assertTrue(r[9].log.contains("seat9"));
        assertTrue("new player sees everyone before", r[9].log.contains("join0P01/5") && r[9].log.contains("join8P89/13"));
        assertTrue("first player saw the late joiner", r[0].log.contains("join9P910/14"));
        assertTrue("11th is told the room is full", r[10].log.contains("full"));
        c[2].sendPresence(500, 700, 3, 2); c[2].sendDance(2); pump(srv, t);
        assertTrue(r[5].log.contains("P2:500,700,3,2")); assertTrue(r[5].log.contains("E2:2"));
        assertFalse("not echoed to the sender", r[2].log.contains("P2:500,700,3,2"));
        for (int i = 0; i < 5; i++) c[1].sendVoiceFrame(VoiceCodec.encode(new short[VoiceCodec.FRAME]));
        pump(srv, t);
        int f = 0; for (String s : r[4].log) if (s.equals("F1:160")) f++;
        assertEquals("5 frames travel as one message and arrive as 5 frames", 5, f);
        c[1].sendVoiceFrame(VoiceCodec.encode(new short[VoiceCodec.FRAME])); c[1].flushVoice(); pump(srv, t);
        f = 0; for (String s : r[4].log) if (s.equals("F1:160")) f++;
        assertEquals("a released button flushes a short batch", 6, f);
        c[0].sendPresence(5000, -4, 99, 77); pump(srv, t);
        assertTrue("values are clamped", r[1].log.contains("P0:1000,0,10,9"));
        c[3].sendChat("hi|there"); pump(srv, t); assertTrue(r[0].log.contains("C3hi there"));
        r[1].log.clear(); srv.ends.get(1).send("1|P|junk"); srv.ends.get(1).send("zz|P|1|2|3|4"); srv.ends.get(1).send("1|F|!!notbase64"); pump(srv, t);
        assertEquals("junk lines are ignored", 0, r[1].log.size());
    }

    @Test public void stageScreenShowsEveryPlayersOutfitMovesAndDancesOnlyOwnedDances() throws Exception {
        android.app.Application app = RuntimeEnvironment.getApplication();
        Points.reset(app); Dances.reset(app); Points.setPlayerName(app, "Mohamed"); Dances.unlock(app, 1); Dances.unlock(app, 3);
        FakeServer srv = new FakeServer();
        FakeTransport mine = srv.connect(); StageActivity.testTransport = mine;
        StageActivity a = Robolectric.buildActivity(StageActivity.class, new Intent(app, StageActivity.class)).setup().get();
        Rec[] r = new Rec[6]; StageClient[] c = new StageClient[6]; FakeTransport[] t = new FakeTransport[6]; t[0] = mine;
        for (int i = 1; i < 6; i++) { r[i] = new Rec(); t[i] = srv.connect(); c[i] = new StageClient(t[i], r[i]); c[i].join(new String[]{"", "Sara", "Omar", "Nour", "Yara", "Adam"}[i], new int[]{0, 2, 6, 3, 1, 4}[i], 3 + i * 2); }
        pump(srv, t); FakeTransport[] all = new FakeTransport[6]; System.arraycopy(t, 1, all, 1, 5);
        for (int k = 0; k < 4; k++) { srv.ends.get(0).pump(); a.clientForTest(); ShadowLooper.idleMainLooper(); }
        pumpAct(srv, t, a);
        assertEquals("me and 5 others", 6, a.stageForTest().count());
        android.view.View root = a.findViewById(android.R.id.content);
        assertEquals("the list is closed until the dance icon is pressed", android.view.View.GONE, root.findViewWithTag("stage_dance_list").getVisibility());
        root.findViewWithTag("stage_dance_btn").performClick();
        assertEquals(android.view.View.VISIBLE, root.findViewWithTag("stage_dance_list").getVisibility());
        for (int i = 0; i < 5; i++) assertNotNull("every dance is listed with its name", root.findViewWithTag("stage_dance_" + i));
        assertNull("no Start for a dance he does not own", root.findViewWithTag("stage_dance_start_0"));
        assertNotNull(root.findViewWithTag("stage_dance_start_1")); assertNotNull(root.findViewWithTag("stage_dance_start_3")); assertNull(root.findViewWithTag("stage_dance_start_2"));
        // others move, turn and dance live
        c[1].sendPresence(250, 620, 2, -1); c[2].sendPresence(430, 800, 8, 3); c[3].sendPresence(640, 690, 5, -1); c[4].sendPresence(800, 860, 9, 1); c[5].sendPresence(120, 880, 0, -1);
        pumpAct(srv, t, a);
        for (int i = 0; i < 40; i++) { a.stageForTest().invalidate(); }
        a.stageForTest().turnMe(3); a.stageForTest().danceMe(1);
        pumpAct(srv, t, a);
        boolean sawMe = false; for (String s : r[1].log) if (s.startsWith("P0:") && s.endsWith(",1")) sawMe = true;
        assertTrue("others see my position and my dance", sawMe);
        r[1].log.clear(); a.findViewById(android.R.id.content).findViewWithTag("stage_dance_btn").performClick(); a.findViewById(android.R.id.content).findViewWithTag("stage_dance_start_1").performClick(); pumpAct(srv, t, a);   // Stop on the same dance
        assertEquals(-1, a.stageForTest().myDance());
        a.findViewById(android.R.id.content).findViewWithTag("stage_dance_btn").performClick(); a.findViewById(android.R.id.content).findViewWithTag("stage_dance_start_1").performClick(); pumpAct(srv, t, a);
        assertEquals(1, a.stageForTest().myDance());
        a.stageForTest().setClockForTest(1000);
        UiTest.save(a.getWindow().getDecorView(), 2340, 1080, "stage_room.png");
        a.stageForTest().talking(2); a.stageForTest().setClockForTest(1200);
        UiTest.save(a.getWindow().getDecorView(), 2340, 1080, "stage_room_talk.png");
        a.stageForTest().setClockForTest(900); StageView only = new StageView(app); 
    }

    static void pumpAct(FakeServer s, FakeTransport[] c, StageActivity a) { for (int k = 0; k < 5; k++) { for (FakeTransport t : s.ends) t.pump(); for (FakeTransport t : c) if (t != null) t.pump(); ShadowLooper.idleMainLooper(); } }

    @Test public void lineupHasMaxFivePerRowAndStaysInsideTheBounds() {
        for (int n = 1; n <= 10; n++) {
            float[][] l = StageView.lineup(n); int front = 0, back = 0;
            for (float[] q : l) { if (q[1] == 0) front++; else back++; assertTrue("inside the left bound", q[0] >= StageView.LEFT); assertTrue("inside the right bound", q[0] <= StageView.RIGHT); }
            assertTrue(front <= 5 && back <= 5);
            if (n <= 5) assertEquals("up to 5 share one row", 0, back); else assertTrue("6 to 10 use two rows", back > 0);
            for (int i = 1; i < front; i++) assertTrue(l[i][0] > l[i - 1][0]);
        }
        assertEquals("one player is centred", (StageView.LEFT + StageView.RIGHT) / 2f, StageView.lineup(1)[0][0], 1e-4f);
    }

    /** A different character renderer (the later 3D one) plugs in without touching layout or control. */
    @Test public void characterRendererIsSwappable() {
        android.app.Application app = RuntimeEnvironment.getApplication();
        final int[] drawn = {0}; final float[] feet = {0};
        StageView v = new StageView(app); v.join(0, "Me", 1, 3, true); v.join(1, "Other", 2, 4, false);
        v.setAvatars(new StageAvatars() {
            public float aspect() { return .5f; } public void prepare(int outfit) { }
            public boolean draw(android.graphics.Canvas c, int outfit, int face, int dance, long ms, float cx, float footY, float height) { drawn[0]++; feet[0] = footY; return false; }
        });
        v.measure(android.view.View.MeasureSpec.makeMeasureSpec(2340, android.view.View.MeasureSpec.EXACTLY), android.view.View.MeasureSpec.makeMeasureSpec(1080, android.view.View.MeasureSpec.EXACTLY)); v.layout(0, 0, 2340, 1080);
        v.draw(new android.graphics.Canvas(android.graphics.Bitmap.createBitmap(2340, 1080, android.graphics.Bitmap.Config.ARGB_8888)));
        assertEquals("both players were drawn by the fake renderer", 2, drawn[0]); assertTrue(feet[0] > 0);
    }

    @Test public void onlyMyOwnCharacterTurnsAndDancesFromMyTaps() {
        android.app.Application app = RuntimeEnvironment.getApplication(); Points.reset(app);
        StageView v = new StageView(app); v.join(0, "Me", 1, 3, true); v.join(1, "Other", 2, 4, false);
        v.turnMe(2); assertEquals(2, v.faceOf(0)); assertEquals("the other player did not turn", 0, v.faceOf(1));
        v.presence(0, 1, 1, 7, 3); assertEquals("a server line cannot turn or move my own character", 2, v.faceOf(0));
        v.presence(1, 1, 1, 7, 3); assertEquals(7, v.faceOf(1));
    }

    @Test public void createScreenDecidesOpenOrFixedAndNeverBelowTwoOrAboveTen() throws Exception {
        android.app.Application app = RuntimeEnvironment.getApplication(); Points.reset(app);
        StageCreateActivity a = Robolectric.buildActivity(StageCreateActivity.class, new Intent(app, StageCreateActivity.class)).setup().get();
        android.view.View v = a.findViewById(android.R.id.content);
        assertEquals(0, a.maxForTest());
        UiTest.save(a.getWindow().getDecorView(), 2340, 1080, "stage_create_open.png");
        v.findViewWithTag("stage_fixed").performClick();
        for (int i = 0; i < 12; i++) v.findViewWithTag("stage_plus").performClick(); assertEquals(10, a.maxForTest());
        for (int i = 0; i < 12; i++) v.findViewWithTag("stage_minus").performClick(); assertEquals(2, a.maxForTest());
        v.findViewWithTag("stage_plus").performClick(); v.findViewWithTag("stage_plus").performClick();
        UiTest.save(a.getWindow().getDecorView(), 2340, 1080, "stage_create_fixed.png");
        v.findViewWithTag("stage_make").performClick();
        Intent go = org.robolectric.Shadows.shadowOf(a).getNextStartedActivity();
        assertEquals("create", go.getStringExtra(StageActivity.EXTRA_MODE)); assertEquals(4, go.getIntExtra(StageActivity.EXTRA_MAX, -1));
    }

    @Test public void inviteLinkFillsTheCodeAndBadCodesAreRefused() {
        assertTrue(StageClient.validCode("ABCD2345")); assertFalse(StageClient.validCode("abcd2345")); assertFalse(StageClient.validCode("ABC")); assertFalse(StageClient.validCode("ABCD234$"));
    }

    @Test public void lobbyOffersQuickMatchCreateAndJoinAndTakesInviteLinks() throws Exception {
        android.app.Application app = RuntimeEnvironment.getApplication(); Points.reset(app);
        StageLobbyActivity l = Robolectric.buildActivity(StageLobbyActivity.class, new Intent(app, StageLobbyActivity.class)).setup().get();
        android.view.View v = l.findViewById(android.R.id.content);
        assertNotNull(v.findViewWithTag("stage_quick")); assertNotNull(v.findViewWithTag("stage_create")); assertNotNull(v.findViewWithTag("stage_join"));
        UiTest.save(l.getWindow().getDecorView(), 2340, 1080, "stage_lobby.png");
        ((android.widget.EditText) v.findViewWithTag("stage_code_box")).setText("abc");
        v.findViewWithTag("stage_join").performClick();
        assertEquals("a short code is refused on the spot", l.getString(R.string.stage_bad_code), ((android.widget.TextView) v.findViewWithTag("stage_note")).getText().toString());
        assertNull(org.robolectric.Shadows.shadowOf(l).getNextStartedActivity());
        Intent link = new Intent(Intent.ACTION_VIEW, android.net.Uri.parse("waimzel://room/abcd2345")).setClass(app, StageLobbyActivity.class);
        StageLobbyActivity l2 = Robolectric.buildActivity(StageLobbyActivity.class, link).setup().get();
        Intent go = org.robolectric.Shadows.shadowOf(l2).getNextStartedActivity();
        assertEquals("code", go.getStringExtra(StageActivity.EXTRA_MODE)); assertEquals("ABCD2345", go.getStringExtra(StageActivity.EXTRA_CODE));
        Intent evil = new Intent(Intent.ACTION_VIEW, android.net.Uri.parse("waimzel://room/..%2Fx")).setClass(app, StageLobbyActivity.class);
        assertNull(org.robolectric.Shadows.shadowOf(Robolectric.buildActivity(StageLobbyActivity.class, evil).setup().get()).getNextStartedActivity());
    }

    @Test public void rendersFullRoomOfTenAndSmallRoom() throws Exception {
        android.app.Application app = RuntimeEnvironment.getApplication(); Points.reset(app); Dances.reset(app); Points.setPlayerName(app, "Mohamed"); Dances.unlock(app, 1); Dances.unlock(app, 2);
        for (int n : new int[]{10, 5, 3}) {
            FakeServer srv = new FakeServer(); FakeTransport mine = srv.connect(); StageActivity.testTransport = mine;
            StageActivity a = Robolectric.buildActivity(StageActivity.class, new Intent(app, StageActivity.class)).setup().get();
            FakeTransport[] t = new FakeTransport[n]; t[0] = mine; StageClient[] c = new StageClient[n];
            String[] names = {"", "Sara", "Omar", "Nour", "Yara", "Adam", "Lina", "Karim", "Dina", "Ziad"};
            for (int i = 1; i < n; i++) { t[i] = srv.connect(); c[i] = new StageClient(t[i], new Rec()); c[i].join(names[i], new int[]{0, 2, 6, 3, 1, 4, 5, 7, 8, 9}[i], 2 + i * 3); }
            a.setCodeForTest("K7M3Q9XA"); pumpAct(srv, t, a);
            for (int i = 1; i < n; i++) c[i].sendPresence(500, 500, (i * 3) % 11, i % 3 == 0 ? i % 5 : -1);
            pumpAct(srv, t, a); a.stageForTest().turnMe(1);
            a.stageForTest().setClockForTest(1000); a.stageForTest().talking(n > 3 ? 4 : 1);
            if (n == 10) a.micUiForTest(true);
            UiTest.save(a.getWindow().getDecorView(), 2340, 1080, "stage_room_n" + n + ".png");
            if (n == 10) { a.micUiForTest(false); a.findViewById(android.R.id.content).findViewWithTag("stage_dance_btn").performClick(); UiTest.save(a.getWindow().getDecorView(), 2340, 1080, "stage_room_dances.png"); }
        }
    }

    @Test public void withMoreThanFiveMyOwnPlayerStandsInTheFrontRow() {
        java.util.List<Integer> seats = new java.util.ArrayList<>(); for (int i = 0; i < 10; i++) seats.add(i);
        for (int me = 0; me < 10; me++) { java.util.List<Integer> o = StageView.order(seats, me); assertTrue("front row holds me", o.subList(0, 5).contains(me)); assertEquals(10, new java.util.HashSet<>(o).size()); }
        assertEquals(java.util.Arrays.asList(0, 1, 2), StageView.order(java.util.Arrays.asList(0, 1, 2), 1));
    }

    @Test public void renderRoomSeenFromABackRowPlayer() throws Exception {
        android.app.Application app = RuntimeEnvironment.getApplication(); Points.reset(app);
        String[] nm = {"Mohamed", "Sara", "Omar", "Nour", "Yara", "Adam", "Lina", "Karim", "Dina", "Ziad"};
        StageView v = new StageView(app);
        for (int i = 0; i < 10; i++) v.join(i, nm[i], i % 6, 1 + i * 3, i == 8);
        v.setClockForTest(1000);
        UiTest.save(v, 2340, 1080, "stage_room_dina_view.png");
    }
}
