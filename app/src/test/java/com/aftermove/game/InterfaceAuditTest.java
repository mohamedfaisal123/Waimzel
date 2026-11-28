package com.aftermove.game;

import android.content.Context;
import android.view.View;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.shadows.ShadowLooper;

/** Renders the account-backed screens for review. Simulation only (Robolectric, not on a device); data is fake. */
@RunWith(RobolectricTestRunner.class)
@org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
@org.robolectric.annotation.Config(sdk = 34, qualifiers = "w780dp-h360dp-notnight-xxhdpi")
public class InterfaceAuditTest {
    private static void settle() { for (int i = 0; i < 30; i++) { try { Thread.sleep(25); } catch (Exception e) { } ShadowLooper.idleMainLooper(); } }
    private static void shot(android.app.Activity a, String name) throws Exception {
        new java.io.File("build/renders").mkdirs();
        View v = a.getWindow().getDecorView();
        int W = a.getResources().getDisplayMetrics().widthPixels, H = a.getResources().getDisplayMetrics().heightPixels;
        v.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY)); v.layout(0, 0, W, H);
        android.graphics.Bitmap bm = android.graphics.Bitmap.createBitmap(W, H, android.graphics.Bitmap.Config.ARGB_8888); v.draw(new android.graphics.Canvas(bm));
        try (java.io.FileOutputStream o = new java.io.FileOutputStream("build/renders/aud_" + name + ".png")) { android.graphics.Bitmap.createScaledBitmap(bm, 1560, 720, true).compress(android.graphics.Bitmap.CompressFormat.PNG, 100, o); }
    }
    private static String tasks(String p, int n, int coins, int gems) {
        StringBuilder s = new StringBuilder("[");
        for (int i = 0; i < n; i++) s.append(i == 0 ? "" : ",").append("{\"slot\":" + i + ",\"type\":\"" + (i % 2 == 0 ? "play" : "win") + "\",\"need\":" + (3 + i) + ",\"have\":" + (i == 0 ? 3 : i) + ",\"coins\":" + coins + ",\"gems\":" + gems + ",\"state\":\"" + (i == 0 ? "claim" : i == 1 ? "claimed" : "progress") + "\"}");
        return "\"" + p + "\":{\"key\":\"k\",\"endsInDays\":1,\"tasks\":" + s + "]}";
    }
    @Test public void renderScreens() throws Exception {
        for (String lang : new String[]{"en", "ar"}) {
            Context c = RuntimeEnvironment.getApplication(); Lang.set(c, lang); Wallet.reset(c);
            TasksActivity.testApi = new AccountSync.Api() {
                public String get(String p) { return p.startsWith("/acct/state") ? "{\"state\":{\"coins\":1234,\"diamonds\":7}}" : "{\"rerollsLeft\":1,\"periods\":{" + tasks("daily", 3, 120, 0) + "," + tasks("weekly", 3, 900, 8) + "," + tasks("monthly", 3, 4000, 20) + "}}"; }
                public String post(String p, String b) { return null; } };
            TasksActivity t = Robolectric.buildActivity(TasksActivity.class).setup().get(); settle(); shot(t, "tasks_" + lang); TasksActivity.testApi = null;
            BoardActivity.testApi = new AccountSync.Api() {
                public String get(String p) { return "{\"top\":[{\"rank\":1,\"code\":\"AAA1111\",\"points\":190,\"me\":false},{\"rank\":2,\"code\":\"BBB2222\",\"points\":140,\"me\":true},{\"rank\":3,\"code\":\"CCC3333\",\"points\":90,\"me\":false}],\"me\":{\"code\":\"BBB2222\",\"rank\":2,\"points\":140},\"minMatches\":10,\"minOpponents\":5,\"prizes\":[{\"to\":1,\"coins\":3000,\"gems\":30},{\"to\":2,\"coins\":2000,\"gems\":20},{\"to\":3,\"coins\":1200,\"gems\":12},{\"to\":10,\"coins\":500,\"gems\":5},{\"to\":20,\"coins\":200,\"gems\":0}],\"prize\":{\"rank\":2,\"coins\":2000,\"gems\":20,\"claimed\":false}}"; }
                public String post(String p, String b) { return null; } };
            BoardActivity bd = Robolectric.buildActivity(BoardActivity.class).setup().get(); settle(); shot(bd, "board_" + lang); BoardActivity.testApi = null;
            FriendsActivity.testApi = new AccountSync.Api() {
                public String get(String p) { return "{\"mine\":\"MINE234\",\"friends\":[{\"code\":\"FRND234\"},{\"code\":\"FRND999\"}],\"incoming\":[{\"code\":\"REQ2345\"}],\"outgoing\":[{\"code\":\"OUT2345\"}]}"; }
                public String post(String p, String b) { return null; } };
            FriendsActivity f = Robolectric.buildActivity(FriendsActivity.class).setup().get(); settle(); shot(f, "friends_" + lang); FriendsActivity.testApi = null;
            InviteActivity.testApi = new AccountSync.Api() {
                public String get(String p) { return "{\"code\":\"ABC2345\",\"joined\":2,\"reward\":{\"inviter\":1000,\"invitee\":500,\"inviterGems\":10,\"inviteeGems\":5}}"; }
                public String post(String p, String b) { return null; } };
            InviteActivity iv = Robolectric.buildActivity(InviteActivity.class).setup().get(); settle(); shot(iv, "invite_" + lang); InviteActivity.testApi = null;
            DailyActivity.testApi = new AccountSync.Api() {
                public String get(String p) { return p.equals("/acct/state") ? "{\"state\":{\"coins\":900,\"diamonds\":3}}" : "{\"day\":1,\"streak\":2,\"claimed\":false,\"nextCoins\":100,\"ladder\":[60,80,100,120,150,180,300],\"tasks\":[],\"season\":{\"month\":1,\"points\":120,\"tiers\":[{\"pts\":1500,\"coins\":4000},{\"pts\":600,\"coins\":1500},{\"pts\":200,\"coins\":500}],\"endsInDays\":3,\"prevReward\":500}}"; }
                public String post(String p, String b) { return null; } };
            DailyActivity d = Robolectric.buildActivity(DailyActivity.class).setup().get(); settle(); shot(d, "daily_" + lang); DailyActivity.testApi = null;
        }
    }
    @Test public void renderMatch() throws Exception {
        for (String lang : new String[]{"en", "ar"}) {
            Context c = RuntimeEnvironment.getApplication(); Lang.set(c, lang);
            InkActivity a = InkUiTest.ink(new int[]{0, 2, -1, -1}); settle(); shot(a, "match_" + lang);
            a.findViewById(android.R.id.content).findViewWithTag("mode_wall").performClick(); settle(); shot(a, "matchwall_" + lang);
            HubActivity h = Robolectric.buildActivity(HubActivity.class).setup().get(); settle(); shot(h, "hub_" + lang);
        }
    }
    @Test public void renderOthers() throws Exception {
        for (String lang : new String[]{"ar"}) {
            Context c = RuntimeEnvironment.getApplication(); Lang.set(c, lang);
            HubActivity h = Robolectric.buildActivity(HubActivity.class).setup().get(); settle();
            h.findViewById(android.R.id.content).findViewWithTag("nav_shop").performClick(); settle(); shot(h, "shop_" + lang);
            h.findViewById(android.R.id.content).findViewWithTag("nav_board").performClick(); settle(); shot(h, "lb_" + lang);
            h.findViewById(android.R.id.content).findViewWithTag("nav_more").performClick(); settle(); shot(h, "more_" + lang);
            shot(Robolectric.buildActivity(RewardsActivity.class).setup().get(), "rewards_" + lang);
            shot(Robolectric.buildActivity(ProfileActivity.class).setup().get(), "profile_" + lang);
            shot(Robolectric.buildActivity(SettingsActivity.class).setup().get(), "settings_" + lang);
            shot(Robolectric.buildActivity(StatsActivity.class).setup().get(), "stats_" + lang);
        }
    }
}
