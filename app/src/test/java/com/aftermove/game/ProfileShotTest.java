package com.aftermove.game;

import android.app.Application;
import android.content.Intent;
import android.view.View;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;
import static org.junit.Assert.*;

/** Profile redesign: header, Friends and Settings tabs, other player view (simulation only, mock data, not on a device). */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "w780dp-h360dp-xxhdpi")
public class ProfileShotTest {
    String lang() { return System.getProperty("lang", "en"); }
    private Application setup() { Application a = RuntimeEnvironment.getApplication(); Wallet.reset(a); Lang.set(a, lang()); Session.reset(a); Session.setAccount(a, "acct1"); return a; }
    private StatsActivity open(Application a, int tab) throws Exception {
        StatsActivity s = Robolectric.buildActivity(StatsActivity.class, new Intent(a, StatsActivity.class)).setup().get(); ShadowLooper.idleMainLooper();
        JSONObject p = new JSONObject("{username:'Sara_Ahmed',avatar:0}");
        JSONObject f = new JSONObject("{friends:[{code:'AAA1111',username:'Omar99',avatar:2},{code:'BBB2222',username:'Lina_K',avatar:0}],incoming:[{code:'CCC3333',username:'Yusuf',avatar:1}],outgoing:[],mine:'XYZ1234'}");
        s.setDataForTest(p, f, tab); ShadowLooper.idleMainLooper(); return s;
    }
    private String sh() { return System.getProperty("shot", "after"); }
    @Test public void header() throws Exception {
        StatsActivity s = open(setup(), 0); View r = s.getWindow().getDecorView();
        assertNotNull(r.findViewWithTag("profile_header")); assertNotNull(r.findViewWithTag("profile_header"));
        assertNotNull(r.findViewWithTag("tab_friends")); assertNotNull(r.findViewWithTag("tab_settings"));
        UiTest.save(r, 2340, 1080, "prof7_header_" + lang() + "_" + sh() + ".png");
    }
    @Test public void friends() throws Exception {
        StatsActivity s = open(setup(), 5); View r = s.getWindow().getDecorView();
        assertNotNull(r.findViewWithTag("friend_Omar99")); assertNotNull(r.findViewWithTag("request_Yusuf")); assertNotNull(r.findViewWithTag("friend_add"));
        UiTest.save(r, 2340, 1080, "prof7_friends_" + lang() + "_" + sh() + ".png");
    }
    @Test public void settings() throws Exception {
        StatsActivity s = open(setup(), 6); View r = s.getWindow().getDecorView();
        assertNotNull(r.findViewWithTag("prof_sign_out")); assertNotNull(r.findViewWithTag("prof_change_name")); assertNotNull(r.findViewWithTag("avatar_1"));
        UiTest.save(r, 2340, 1080, "prof7_settings_" + lang() + "_" + sh() + ".png");
        SettingsActivity st = Robolectric.buildActivity(SettingsActivity.class, new Intent(RuntimeEnvironment.getApplication(), SettingsActivity.class)).setup().get(); ShadowLooper.idleMainLooper();
        assertNull("sign out left the main Settings", st.getWindow().getDecorView().findViewWithTag("set_sign_out"));
    }
    @Test public void other() throws Exception {
        Application a = setup();
        Intent i = new Intent(a, PlayerActivity.class).putExtra("name", "Omar99").putExtra("json", "{username:'Omar99',avatar:2,xp:1200,friends:7,since:1760000000000,relation:'none',self:false}");
        PlayerActivity p = Robolectric.buildActivity(PlayerActivity.class, i).setup().get(); ShadowLooper.idleMainLooper();
        View r = p.getWindow().getDecorView(); assertNotNull(r.findViewWithTag("player_add"));
        UiTest.save(r, 2340, 1080, "prof7_player_" + lang() + "_" + sh() + ".png");
    }
}
