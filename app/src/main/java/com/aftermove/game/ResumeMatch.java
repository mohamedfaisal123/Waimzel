package com.aftermove.game;

import android.app.Activity;
import android.content.Intent;
import org.json.JSONObject;

/** Session recovery (v0.42): on Home, ask the server whether this account has a running match (or one whose result it has not seen) and offer to go back to it. */
final class ResumeMatch {
    private ResumeMatch() {}
    static WwTest test;
    interface WwTest { JSONObject active(); }
    private static long lastAsk;
    static void check(final Activity a) {
        if (!CloudConfig.configured() || !Session.hasAccount(a)) return;
        long now = System.currentTimeMillis(); if (now - lastAsk < 5000) return; lastAsk = now;
        new Thread(() -> {
            JSONObject r = test != null ? test.active() : WwApi.call(a, "GET", "/ww/active", null);
            final String code = r == null ? "" : r.optString("code", ""); final boolean done = r != null && "done".equals(r.optString("status"));
            if (code.isEmpty() || "null".equals(code)) return;
            a.runOnUiThread(() -> {
                if (a.isFinishing() || a.isDestroyed()) return;
                new WzDialog(a).title(a.getString(R.string.ww_resume_title)).message(a.getString(done ? R.string.ww_resume_done : R.string.ww_resume_body))
                    .yes(a.getString(R.string.ww_resume), () -> a.startActivity(new Intent(a, OnlineInkActivity.class).putExtra(OnlineInkActivity.EXTRA_CODE, code)))
                    .no(a.getString(R.string.not_now), null).show();
            });
        }).start();
    }
}
