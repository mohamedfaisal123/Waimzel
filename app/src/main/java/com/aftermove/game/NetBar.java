package com.aftermove.game;

import android.app.Activity;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.Toast;

/** Small mic, sound and dance buttons at the top right of room play. A button whose service does not work is drawn unavailable and says so. */
final class NetBar {
    private NetBar() {}

    static LinearLayout attach(Activity a) {
        float d = a.getResources().getDisplayMetrics().density;
        LinearLayout row = new LinearLayout(a);
        row.setTag("net_bar");
        ImageButton mic = btn(a, R.drawable.ic_mic, R.string.mic_btn, "net_mic", d, row);
        ImageButton snd = btn(a, R.drawable.ic_speaker, R.string.sound_btn, "net_sound", d, row);
        ImageButton dance = btn(a, R.drawable.ic_dance, R.string.dance_btn, "net_dance", d, row);
        boolean voice = RoomActivity.voiceAvailable();
        mic.setOnClickListener(v -> { if (RoomActivity.voiceAvailable()) { RoomActivity.gameCycleMic(); paint(mic, snd); } else unavailable(a); });
        snd.setOnClickListener(v -> { if (RoomActivity.voiceAvailable()) { RoomActivity.gameToggleSound(); paint(mic, snd); } else unavailable(a); });
        // Room play has no dance message between phones yet, so this button is drawn unavailable.
        dance.setAlpha(.3f); dance.setOnClickListener(v -> unavailable(a));
        paint(mic, snd);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.END);
        lp.setMargins(0, (int) (6 * d), (int) (8 * d), 0);
        a.addContentView(row, lp);
        return row;
    }

    private static void paint(ImageButton mic, ImageButton snd) {
        boolean v = RoomActivity.voiceAvailable();
        mic.setAlpha(!v ? .3f : RoomActivity.gameMicMode() == com.aftermove.game.net.RoomHub.TO_NOBODY ? .6f : 1f);
        snd.setAlpha(!v ? .3f : RoomActivity.gameSoundOn() ? 1f : .45f);
    }

    private static void unavailable(Activity a) { Toast.makeText(a, R.string.net_unavailable, Toast.LENGTH_SHORT).show(); }

    private static ImageButton btn(Activity a, int icon, int desc, String tag, float d, LinearLayout row) {
        ImageButton b = new ImageButton(a);
        b.setTag(tag); b.setImageResource(icon); b.setContentDescription(a.getString(desc));
        b.setBackgroundResource(R.drawable.btn_neon); b.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
        int p = (int) (6 * d); b.setPadding(p, p, p, p);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams((int) (34 * d), (int) (34 * d)); lp.setMargins((int) (3 * d), 0, (int) (3 * d), 0);
        row.addView(b, lp); return b;
    }
}
