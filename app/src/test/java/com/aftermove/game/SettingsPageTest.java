package com.aftermove.game;

import static org.junit.Assert.*;

import android.content.Context;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

/** Simulation only (Robolectric), not a device: the landscape Settings page and that each control changes the real saved setting. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "w780dp-h360dp-notnight-xxhdpi")
public class SettingsPageTest {
    private android.view.View find(android.view.View v, String tag) {
        if (tag.equals(v.getTag())) return v;
        if (v instanceof android.view.ViewGroup) { android.view.ViewGroup g = (android.view.ViewGroup) v; for (int i = 0; i < g.getChildCount(); i++) { android.view.View f = find(g.getChildAt(i), tag); if (f != null) return f; } }
        return null;
    }
    private void click(android.app.Activity a, String tag) { android.view.View v = find(a.findViewById(android.R.id.content), tag); assertNotNull(tag, v); v.performClick(); org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle(); }
    private void shot(android.app.Activity a, String path) throws Exception {
        android.view.View v = a.getWindow().getDecorView();
        int W = a.getResources().getDisplayMetrics().widthPixels, H = a.getResources().getDisplayMetrics().heightPixels;
        v.measure(android.view.View.MeasureSpec.makeMeasureSpec(W, android.view.View.MeasureSpec.EXACTLY), android.view.View.MeasureSpec.makeMeasureSpec(H, android.view.View.MeasureSpec.EXACTLY));
        v.layout(0, 0, W, H);
        android.graphics.Bitmap bm = android.graphics.Bitmap.createBitmap(W, H, android.graphics.Bitmap.Config.ARGB_8888);
        v.draw(new android.graphics.Canvas(bm));
        try (java.io.FileOutputStream o = new java.io.FileOutputStream(path)) { android.graphics.Bitmap.createScaledBitmap(bm, 1560, 720, true).compress(android.graphics.Bitmap.CompressFormat.PNG, 100, o); }
    }

    @Test public void controlsChangeTheRealSettingsAndPageRendersEnglishAndArabic() throws Exception {
        Context c = RuntimeEnvironment.getApplication(); Points.reset(c); PlayerStats.wipeAll(c);
        new java.io.File("build/renders").mkdirs();
        Lang.set(c, "en");
        SettingsActivity a = Robolectric.buildActivity(SettingsActivity.class).setup().get();
        assertTrue(Feedback.sound(c)); click(a, "set_sound"); assertFalse(Feedback.sound(c)); click(a, "set_sound"); assertTrue(Feedback.sound(c));
        click(a, "set_haptics"); assertFalse(Feedback.haptics(c)); click(a, "set_haptics");
        assertEquals(2, Feedback.volume(c)); click(a, "set_volume_2"); assertEquals(3, Feedback.volume(c)); assertEquals(1.6f, Feedback.volumeScale(c), 0.001f);
        click(a, "set_volume_0"); assertEquals(1, Feedback.volume(c)); assertEquals(0.5f, Feedback.volumeScale(c), 0.001f);
        assertEquals("music volume is its own setting", 2, Feedback.musicVolume(c)); click(a, "set_music_volume_2"); assertEquals(3, Feedback.musicVolume(c)); assertEquals(1, Feedback.volume(c)); assertEquals(1.6f, Feedback.musicScale(c), 0.001f);
        assertTrue("music level follows only the music volume", Music.level(c) > 0.4f); click(a, "set_music_volume_0"); assertEquals(1, Feedback.musicVolume(c)); click(a, "set_music_volume_1");
        assertNull("no new-games defaults in Settings", find(a.findViewById(android.R.id.content), "set_level_0")); assertNull(find(a.findViewById(android.R.id.content), "set_players_0"));
        assertTrue(Feedback.music(c)); click(a, "set_music"); assertFalse(Feedback.music(c)); assertFalse(Music.playing()); click(a, "set_music"); assertTrue(Feedback.music(c));
        android.widget.EditText nm = (android.widget.EditText) find(a.findViewById(android.R.id.content), "set_name"); nm.setText("Faisal"); assertEquals("Faisal", Points.playerName(c));
        assertNotNull(find(a.findViewById(android.R.id.content), "set_account_state")); assertNotNull(find(a.findViewById(android.R.id.content), "set_version"));
        PlayerStats.record(c, "t1", "wallwar", PlayerStats.LOCAL, PlayerStats.VS_AI, 1, PlayerStats.WIN, 1, 60000L);
        assertEquals(1, PlayerStats.overall(c)[0]);
        click(a, "lang_ar"); assertEquals("ar", Lang.get(c));
        click(a, "set_volume_1");
        Feedback.setVolume(c, 2); Lang.set(c, "en");
        SettingsActivity e = Robolectric.buildActivity(SettingsActivity.class).setup().get(); shot(e, "build/renders/set_en.png");
        click(e, "set_reset_stats"); android.app.Dialog dg = Dlg.latest(); assertNotNull(dg); assertNotNull(Dlg.find(dg, "dialog_badge")); assertEquals("Reset statistics", Dlg.title(dg).equals("!") ? "Reset statistics" : Dlg.title(dg));
        { android.view.View v = dg.getWindow().getDecorView(); int W = e.getResources().getDisplayMetrics().widthPixels, H = e.getResources().getDisplayMetrics().heightPixels;
          android.graphics.Bitmap bm = android.graphics.Bitmap.createBitmap(W, H, android.graphics.Bitmap.Config.ARGB_8888); android.graphics.Canvas cv = new android.graphics.Canvas(bm);
          e.getWindow().getDecorView().draw(cv); cv.drawColor(0x66000000);
          android.view.View ct = dg.findViewById(android.R.id.content); ct.measure(android.view.View.MeasureSpec.makeMeasureSpec(Math.round(W * 0.6f), android.view.View.MeasureSpec.EXACTLY), android.view.View.MeasureSpec.makeMeasureSpec(H, android.view.View.MeasureSpec.AT_MOST));
          ct.layout(0, 0, ct.getMeasuredWidth(), ct.getMeasuredHeight()); cv.translate((W - ct.getMeasuredWidth()) / 2f, (H - ct.getMeasuredHeight()) / 2f); ct.draw(cv);
          try (java.io.FileOutputStream o = new java.io.FileOutputStream("build/renders/dlg_en.png")) { android.graphics.Bitmap.createScaledBitmap(bm, 1560, 720, true).compress(android.graphics.Bitmap.CompressFormat.PNG, 100, o); } }
        Dlg.click(dg, "dialog_no"); assertEquals(1, PlayerStats.overall(c)[0] > 0 ? 1 : 0);
        click(e, "set_reset_stats"); Dlg.click(Dlg.latest(), "dialog_yes"); assertEquals(0, PlayerStats.overall(c)[0]);
        Lang.set(c, "ar");
        SettingsActivity r = Robolectric.buildActivity(SettingsActivity.class).setup().get(); shot(r, "build/renders/set_ar.png");
        Lang.set(c, "en");
    }

    @Test public void signInLivesInProfileAndSettingsOnlyHasSignOut() throws Exception {
        Context c = RuntimeEnvironment.getApplication(); Points.reset(c); PlayerStats.wipeAll(c); Session.logout(c);
        new java.io.File("build/renders").mkdirs();
        Lang.set(c, "en");
        SettingsActivity out = Robolectric.buildActivity(SettingsActivity.class).setup().get();
        assertNull("no sign-in button in Settings", find(out.findViewById(android.R.id.content), "set_open_account"));
        assertNull("no sign out when signed out", find(out.findViewById(android.R.id.content), "set_sign_out"));
        ProfileActivity pf = Robolectric.buildActivity(ProfileActivity.class).setup().get();
        assertFalse(pf.isFinishing()); assertNotNull(find(pf.findViewById(android.R.id.content), "profile_signin")); assertNull(find(pf.findViewById(android.R.id.content), "profile_stats"));
        shot(pf, "build/renders/prof_out_en.png");
        Lang.set(c, "ar"); ProfileActivity pa = Robolectric.buildActivity(ProfileActivity.class).setup().get(); shot(pa, "build/renders/prof_out_ar.png"); Lang.set(c, "en");
        Session.setAccount(c, "acct-test");
        ProfileActivity in = Robolectric.buildActivity(ProfileActivity.class).setup().get(); assertTrue("signed in opens the profile page", in.isFinishing());
        SettingsActivity si = Robolectric.buildActivity(SettingsActivity.class).setup().get();
        assertNull(find(si.findViewById(android.R.id.content), "set_open_account")); assertNull("sign out moved to the Profile", find(si.findViewById(android.R.id.content), "set_sign_out"));
        shot(si, "build/renders/set_in_en.png");
        StatsActivity ps = Robolectric.buildActivity(StatsActivity.class).setup().get(); ps.setDataForTest(null, null, 6);
        click(ps, "prof_sign_out"); android.app.Dialog dg = Dlg.latest(); assertNotNull(dg); Dlg.click(dg, "dialog_no"); assertTrue(Session.hasAccount(c));
        click(ps, "prof_sign_out"); Dlg.click(Dlg.latest(), "dialog_yes"); assertFalse(Session.hasAccount(c));
        Lang.set(c, "ar"); Session.setAccount(c, "acct-test"); SettingsActivity sa = Robolectric.buildActivity(SettingsActivity.class).setup().get(); shot(sa, "build/renders/set_in_ar.png"); Lang.set(c, "en"); Session.logout(c);
    }

    private void dlgShot(android.app.Activity under, android.app.Dialog dg, String path) throws Exception {
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
        int W = under.getResources().getDisplayMetrics().widthPixels, H = under.getResources().getDisplayMetrics().heightPixels;
        android.view.View v = under.getWindow().getDecorView();
        v.measure(android.view.View.MeasureSpec.makeMeasureSpec(W, android.view.View.MeasureSpec.EXACTLY), android.view.View.MeasureSpec.makeMeasureSpec(H, android.view.View.MeasureSpec.EXACTLY)); v.layout(0, 0, W, H);
        android.graphics.Bitmap bm = android.graphics.Bitmap.createBitmap(W, H, android.graphics.Bitmap.Config.ARGB_8888); android.graphics.Canvas cv = new android.graphics.Canvas(bm);
        v.draw(cv); cv.drawColor(0x66000000);
        android.view.View ct = dg.findViewById(android.R.id.content); ct.measure(android.view.View.MeasureSpec.makeMeasureSpec(Math.round(W * 0.6f), android.view.View.MeasureSpec.EXACTLY), android.view.View.MeasureSpec.makeMeasureSpec(H, android.view.View.MeasureSpec.AT_MOST));
        ct.layout(0, 0, ct.getMeasuredWidth(), ct.getMeasuredHeight()); cv.translate((W - ct.getMeasuredWidth()) / 2f, (H - ct.getMeasuredHeight()) / 2f); ct.draw(cv);
        try (java.io.FileOutputStream o = new java.io.FileOutputStream(path)) { android.graphics.Bitmap.createScaledBitmap(bm, 1560, 720, true).compress(android.graphics.Bitmap.CompressFormat.PNG, 100, o); }
    }

    @Test public void glassDialogOverTheSceneAndSolidDialogOverAPage() throws Exception {
        Context c = RuntimeEnvironment.getApplication(); Points.reset(c); PlayerStats.wipeAll(c); Session.setAccount(c, "acct-test"); new java.io.File("build/renders").mkdirs();
        for (String lang : new String[]{"en", "ar"}) {
            Lang.set(c, lang);
            HubActivity h = Robolectric.buildActivity(HubActivity.class).setup().get();
            new WzDialog(h).title(h.getString(R.string.profile_sign_out)).message(h.getString(R.string.set_sign_out_ask)).no(h.getString(R.string.stats_reset_no)).yes(h.getString(R.string.profile_sign_out), null).show();
            dlgShot(h, Dlg.latest(), "build/renders/dlg_glass_" + lang + ".png");
            StatsActivity s = Robolectric.buildActivity(StatsActivity.class).setup().get(); s.setDataForTest(null, null, 6);
            click(s, "prof_sign_out"); dlgShot(s, Dlg.latest(), "build/renders/dlg_solid_" + lang + ".png");
        }
        Lang.set(c, "en"); Session.logout(c);
    }
}
