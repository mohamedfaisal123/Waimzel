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
        wireDance(a, dance);
        paint(mic, snd);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.END);
        lp.setMargins(0, (int) (6 * d), (int) (8 * d), 0);
        a.addContentView(row, lp);
        return row;
    }

    /** Dance shows a short routine of the sender's hero at the bottom left for everyone in the room. Cosmetic only. Cycles through the 5 routines. */
    private static void wireDance(Activity a, ImageButton dance) {
        final com.aftermove.game.net.RoomHub hub = RoomActivity.liveHub; final com.aftermove.game.net.RoomClient client = RoomActivity.liveClient;
        if (hub == null && client == null) { dance.setAlpha(.3f); dance.setOnClickListener(v -> unavailable(a)); return; }
        float d = a.getResources().getDisplayMetrics().density;
        final BoyView boy = new BoyView(a); boy.setTag("dance_boy");
        final android.widget.TextView who = new android.widget.TextView(a); who.setTag("dance_who"); who.setTextColor(0xFFFFFFFF); who.setTextSize(12); who.setGravity(Gravity.CENTER);
        final LinearLayout stage = new LinearLayout(a); stage.setTag("dance_stage"); stage.setOrientation(LinearLayout.VERTICAL); stage.setVisibility(View.GONE);
        stage.addView(boy, new LinearLayout.LayoutParams((int) (90 * d), (int) (130 * d))); stage.addView(who, new LinearLayout.LayoutParams((int) (90 * d), -2));
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.START); lp.setMargins((int) (8 * d), 0, 0, (int) (8 * d));
        a.addContentView(stage, lp);
        final android.os.Handler h = new android.os.Handler(android.os.Looper.getMainLooper());
        final int me = hub != null ? 0 : client.seat;
        com.aftermove.game.net.RoomClient.DanceListener cl = (seat, idx) -> h.post(() -> show(a, boy, who, stage, h, seat, idx, me, hub));
        if (hub != null) hub.setDanceListener((seat, idx) -> h.post(() -> show(a, boy, who, stage, h, seat, idx, me, hub))); else client.setDanceListener(cl);
        final int[] next = {0};
        dance.setOnClickListener(v -> {
            java.util.List<Integer> mine = new java.util.ArrayList<>(); for (int q = 0; q < Dances.COUNT && q < com.aftermove.game.net.RoomHub.DANCES; q++) if (Dances.owned(a, q)) mine.add(q);
            if (mine.isEmpty()) { Toast.makeText(a, R.string.store_locked, Toast.LENGTH_SHORT).show(); return; }
            int i = mine.get(next[0]++ % mine.size()); if (hub != null) hub.dance(i); else client.dance(i); });
    }
    private static void show(Activity a, BoyView boy, android.widget.TextView who, LinearLayout stage, android.os.Handler h, int seat, int idx, int me, com.aftermove.game.net.RoomHub hub) {
        if (a.isFinishing() || idx < 0 || idx >= BoyView.DANCES.length) return;
        int outfit = seat == me ? Outfits.current(a) : hub != null && seat < hub.outfits().length ? hub.outfits()[seat] : Outfits.DEFAULT;
        boy.setOutfit(outfit); who.setText(seat == me ? a.getString(R.string.you) : a.getString(R.string.player_n, seat + 1));
        stage.setVisibility(View.VISIBLE); boy.play(BoyView.DANCES[idx], 1, 140);
        h.removeCallbacksAndMessages(null); h.postDelayed(() -> { boy.stopAll(); stage.setVisibility(View.GONE); }, 2500);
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
