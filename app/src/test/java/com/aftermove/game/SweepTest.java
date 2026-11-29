package com.aftermove.game;

import android.app.Activity;
import android.app.Application;
import android.content.Intent;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

/** Render sweep: one screen per test, English and Arabic (simulation only). */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
public class SweepTest {
    private void shot(Class<? extends Activity> k, String lang) throws Exception {
        Application a = RuntimeEnvironment.getApplication(); Wallet.reset(a); Lang.set(a, lang);
        Activity act = Robolectric.buildActivity(k, new Intent(a, k).putExtra("account", true)).setup().get();
        org.robolectric.shadows.ShadowLooper.idleMainLooper(); try { Thread.sleep(400); } catch (Exception ignored) { } org.robolectric.shadows.ShadowLooper.idleMainLooper();
        UiTest.save(act.getWindow().getDecorView(), 2340, 1080, "sw_" + k.getSimpleName().replace("Activity", "") + "_" + lang + ".png");
    }
    @Test public void Settings_en() throws Exception { shot(SettingsActivity.class, "en"); }
    @Test public void Settings_ar() throws Exception { shot(SettingsActivity.class, "ar"); }
    @Test public void Profile_en() throws Exception { shot(ProfileActivity.class, "en"); }
    @Test public void Profile_ar() throws Exception { shot(ProfileActivity.class, "ar"); }
    @Test public void Rewards_en() throws Exception { shot(RewardsActivity.class, "en"); }
    @Test public void Rewards_ar() throws Exception { shot(RewardsActivity.class, "ar"); }
    @Test public void Stats_en() throws Exception { shot(StatsActivity.class, "en"); }
    @Test public void Stats_ar() throws Exception { shot(StatsActivity.class, "ar"); }
    @Test public void Lobby_en() throws Exception { shot(LobbyActivity.class, "en"); }
    @Test public void Lobby_ar() throws Exception { shot(LobbyActivity.class, "ar"); }
    @Test public void WallWarEntry_en() throws Exception { shot(WallWarEntryActivity.class, "en"); }
    @Test public void WallWarEntry_ar() throws Exception { shot(WallWarEntryActivity.class, "ar"); }
    @Test public void StageLobby_en() throws Exception { shot(StageLobbyActivity.class, "en"); }
    @Test public void StageLobby_ar() throws Exception { shot(StageLobbyActivity.class, "ar"); }
    @Test public void StageCreate_en() throws Exception { shot(StageCreateActivity.class, "en"); }
    @Test public void StageCreate_ar() throws Exception { shot(StageCreateActivity.class, "ar"); }
    @Test public void Daily_en() throws Exception { shot(DailyActivity.class, "en"); }
    @Test public void Daily_ar() throws Exception { shot(DailyActivity.class, "ar"); }
    @Test public void Invite_en() throws Exception { shot(InviteActivity.class, "en"); }
    @Test public void Invite_ar() throws Exception { shot(InviteActivity.class, "ar"); }
    @Test public void Tasks_en() throws Exception { shot(TasksActivity.class, "en"); }
    @Test public void Tasks_ar() throws Exception { shot(TasksActivity.class, "ar"); }
    @Test public void Friends_en() throws Exception { shot(FriendsActivity.class, "en"); }
    @Test public void Friends_ar() throws Exception { shot(FriendsActivity.class, "ar"); }
    @Test public void Hub_en() throws Exception { shot(HubActivity.class, "en"); }
    @Test public void Hub_ar() throws Exception { shot(HubActivity.class, "ar"); }
}
