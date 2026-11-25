package com.aftermove.game;

import android.app.Activity;
import android.content.Context;

/** Applies the language chosen in Settings and rebuilds the screen when it changes. */
public class BaseActivity extends Activity {
    private String lang;
    @Override protected void attachBaseContext(Context base) { lang = Lang.get(base); super.attachBaseContext(Lang.wrap(base)); }
    @Override protected void onResume() { super.onResume(); if (!lang.equals(Lang.get(this))) recreate(); }
}
