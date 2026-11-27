package com.aftermove.game;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import com.aftermove.game.net.RoomClient;
import com.aftermove.game.net.RoomHub;
import com.aftermove.game.net.Transport;
import java.util.ArrayList;
import java.util.List;

/**
 * Room lobby for 2 to 4 phones: seat names, named text chat, mic target button and sound button.
 * The mic and sound buttons set who may hear whom (enforced by the host in RoomHub). Audio capture and playback use AudioIo (not yet run on a device).
 * Host: pendingHostLinks holds the first guest link(s); more can be added with {@link #addGuestLink}. Guest: pendingGuest.
 * UNVERIFIED on real Bluetooth.
 */
public class RoomActivity extends BaseActivity implements Ui.Themed, RoomClient.Events, RoomHub.Events {
    static Transport pendingGuest; static String pendingName = "";
    static final List<Transport> pendingHostLinks = new ArrayList<>();
    static boolean pendingHost;

    static RoomHub liveHub; static RoomClient liveClient;
    private RoomHub hub; private RoomClient client; private boolean host;
    private boolean inkGame = true;
    private int cpuSetting;   // 0 none, then (count,level) combos
    private ImageButton cpuBtn; private TextView cpuLabel;
    private static final int[][] CPU = {{0, 0}, {1, 1}, {1, 2}, {1, 3}, {2, 2}, {2, 3}, {3, 3}};
    private int[] outfitState = {1, 1, 1, 1}; private boolean[] readyState = new boolean[4]; private boolean myReady; private Button readyBtn; private ImageButton goBtn;
    private int mySeat; private String[] names = new String[4];
    private LinearLayout seatsBox, chatBox; private ScrollView chatScroll; private EditText input;
    private ImageButton micBtn, soundBtn; private TextView micTarget;
    private int micMode = RoomHub.TO_NOBODY; private boolean sound = true;
    private final Handler main = new Handler(Looper.getMainLooper());
    private com.aftermove.game.net.VoiceSession voice;
    private static final int REQ_MIC = 41;

    /** Starts capture and playback. Capture needs RECORD_AUDIO; without it the session still plays what others send. */
    private synchronized void startVoice() {
        if (voice != null) return;
        try {
            voice = new com.aftermove.game.net.VoiceSession(new AudioIo.Mic(), new AudioIo.Speaker(), f -> { if (host) hub.hostVoice(f); else client.sendVoice(f); });
            voice.setSoundOn(sound); voice.setMicOn(micMode != RoomHub.TO_NOBODY);
            voice.start();
        } catch (RuntimeException e) { voice = null; }
    }

    private synchronized void stopVoice() { if (voice != null) { voice.stop(); voice = null; } }

    @Override public void onRequestPermissionsResult(int code, String[] perms, int[] res) {
        if (code != REQ_MIC) return;
        if (res.length > 0 && res[0] == android.content.pm.PackageManager.PERMISSION_GRANTED) { stopVoice(); startVoice(); }
        else { micMode = RoomHub.TO_NOBODY; if (host) hub.setMic(micMode); else client.setMic(micMode); refresh(); }
    }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Look.apply(Points.skin(this));
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.HORIZONTAL); root.setBackgroundColor(Ui.bg(this));
        final LinearLayout left = new LinearLayout(this); left.setOrientation(LinearLayout.VERTICAL);
        final LinearLayout right = new LinearLayout(this); right.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams lpL = new LinearLayout.LayoutParams(0, -1, 1f); lpL.rightMargin = dp(8);
        root.addView(left, lpL); root.addView(right, new LinearLayout.LayoutParams(0, -1, 1f));
        root.setPadding(dp(12), dp(12), dp(12), dp(12)); root.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        seatsBox = new LinearLayout(this); seatsBox.setOrientation(LinearLayout.VERTICAL);
        left.addView(seatsBox, new LinearLayout.LayoutParams(-1, 0, 1f));
        TextView hint = new TextView(this); hint.setText(R.string.room_hint); hint.setTextColor(Ui.muted(this)); hint.setTextSize(12);
        hint.setPadding(dp(4), dp(6), dp(4), dp(6)); hint.setSingleLine(false); right.addView(hint, new LinearLayout.LayoutParams(-1, -2));
        chatScroll = new ScrollView(this);
        chatBox = new LinearLayout(this); chatBox.setOrientation(LinearLayout.VERTICAL); chatBox.setPadding(dp(8), dp(8), dp(8), dp(8));
        chatBox.setBackground(Ui.card(this, Ui.stroke(this)));
        chatScroll.addView(chatBox);
        right.addView(chatScroll, new LinearLayout.LayoutParams(-1, 0, 1f));
        LinearLayout inRow = new LinearLayout(this); inRow.setGravity(Gravity.CENTER_VERTICAL);
        input = new EditText(this); input.setTextColor(Ui.text(this)); input.setHintTextColor(Ui.muted(this));
        input.setSingleLine(true); input.setTextSize(16); input.setHintTextColor(Ui.muted(this)); input.setPadding(dp(8), 0, dp(8), 0); input.setGravity(Gravity.CENTER_VERTICAL);
        android.widget.FrameLayout inBox = new android.widget.FrameLayout(this);
        inBox.addView(input, new android.widget.FrameLayout.LayoutParams(-1, -1));
        final TextView ph = new TextView(this); ph.setText(R.string.chat_hint); ph.setTextColor(Ui.muted(this)); ph.setTextSize(16);
        ph.setGravity(Gravity.CENTER_VERTICAL); ph.setPadding(dp(8), 0, dp(8), 0); ph.setClickable(false);
        inBox.addView(ph, new android.widget.FrameLayout.LayoutParams(-1, -1));
        input.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            public void onTextChanged(CharSequence s, int a, int b, int c) { ph.setVisibility(s.length() == 0 ? View.VISIBLE : View.GONE); }
            public void afterTextChanged(android.text.Editable s) { }
        });
        inRow.addView(inBox, new LinearLayout.LayoutParams(0, dp(52), 1f));
        ImageButton send = icon(R.drawable.ic_send, R.string.send_btn, inRow);
        send.setOnClickListener(v -> sendChat());
        right.addView(inRow, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout row = new LinearLayout(this); row.setGravity(Gravity.CENTER);
        ImageButton home = icon(R.drawable.ic_home, R.string.menu, row); home.setOnClickListener(v -> finish());
        micBtn = icon(R.drawable.ic_mic, R.string.mic_btn, row); micBtn.setOnClickListener(v -> cycleMic());
        micTarget = new TextView(this); micTarget.setTextSize(18); micTarget.setTextColor(Ui.gold(this)); micTarget.setGravity(Gravity.CENTER);
        row.addView(micTarget, new LinearLayout.LayoutParams(dp(28), -2));
        soundBtn = icon(R.drawable.ic_speaker, R.string.sound_btn, row); soundBtn.setOnClickListener(v -> toggleSound());
        LinearLayout row2 = new LinearLayout(this); row2.setGravity(Gravity.CENTER);
        readyBtn = new Button(this); readyBtn.setAllCaps(false); readyBtn.setTag("ready_btn"); readyBtn.setTextColor(Ui.text(this)); readyBtn.setBackground(Ui.button(this, Ui.cyan(this))); readyBtn.setOnClickListener(v -> toggleReady());
        row.addView(readyBtn, new LinearLayout.LayoutParams(0, dp(52), 1f));
        if (pendingHost) {
            cpuBtn = icon(R.drawable.ic_ink, R.string.room_cpu, row2);
            cpuLabel = new TextView(this); cpuLabel.setTextColor(Ui.gold(this)); cpuLabel.setTextSize(15); cpuLabel.setGravity(Gravity.CENTER);
            row2.addView(cpuLabel, new LinearLayout.LayoutParams(dp(56), -2));
            cpuBtn.setOnClickListener(v -> { cpuSetting = (cpuSetting + 1) % CPU.length; refresh(); });
            Button gm = new Button(this); gm.setText("INK"); gm.setTextColor(Ui.gold(this)); gm.setAllCaps(false); gm.setBackground(Ui.button(this, Ui.cyan(this)));
            gm.setOnClickListener(v -> { inkGame = !inkGame; gm.setText(inkGame ? "INK" : "AFTER"); });
            row2.addView(gm, new LinearLayout.LayoutParams(0, dp(56), 1f));
            ImageButton go = icon(R.drawable.ic_check, R.string.room_start, row2); goBtn = go;
            go.setOnClickListener(v -> startGame());
        }
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(-1, -2); rp.topMargin = dp(8);
        left.addView(row, rp);
        if (pendingHost) { LinearLayout.LayoutParams rp2 = new LinearLayout.LayoutParams(-1, -2); rp2.topMargin = dp(8); left.addView(row2, rp2); }
        setContentView(root);

        live = this;
        host = pendingHost;
        if (host) {
            hub = new RoomHub(Points.playerName(this), 4, this, System::currentTimeMillis);
            for (Transport t : pendingHostLinks) hub.addLink(t);
            pendingHostLinks.clear(); mySeat = 0;
            hub.setHostOutfit(Outfits.current(this)); hub.setHostLevel(Level.level(this)); names = hub.names(); liveHub = hub; liveClient = null;
        } else {
            Transport t = pendingGuest; pendingGuest = null;
            if (t == null) { finish(); return; }
            client = new RoomClient(t, pendingName, Outfits.current(this), Level.level(this), this); liveClient = client; liveHub = null;
        }
        refresh();
    }

    private ImageButton icon(int res, int desc, LinearLayout row) {
        ImageButton b = new ImageButton(this);
        b.setImageResource(res); b.setImageTintList(android.content.res.ColorStateList.valueOf(Ui.text(this))); b.setContentDescription(getString(desc)); b.setBackground(Ui.button(this, Ui.cyan(this)));
        b.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER); b.setPadding(dp(12), dp(12), dp(12), dp(12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(64), dp(52)); lp.setMargins(dp(3), 0, dp(3), 0);
        row.addView(b, lp); return b;
    }

    private static volatile RoomActivity live;
    /** Host: a further phone connected (from the accept thread). */
    static void addLater(Transport t) {
        RoomActivity a = live;
        if (a != null) a.main.post(() -> a.addGuestLink(t)); else pendingHostLinks.add(t);
    }
    void addGuestLink(Transport t) { if (hub != null) hub.addLink(t); }

    private void startGame() {
        if (!hub.allReady()) return;
        int humans = hub.seats(), c = CPU[cpuSetting][0];
        if (humans + c < 2) return;
        if (humans + c > 4) c = 4 - humans;
        int[] lv = new int[c]; java.util.Arrays.fill(lv, CPU[cpuSetting][1]);
        if (inkGame) {
            RoomInkActivity.pendingSession = com.aftermove.game.net.InkRoomSession.host(hub, humans, lv, System.nanoTime(), RoomInkActivity.listener());
            startActivity(new Intent(this, RoomInkActivity.class));
        } else {
            RoomMatchActivity.pendingSession = com.aftermove.game.net.MatchRoomSession.host(hub, humans, lv, new java.util.Random().nextInt(Points.FREE_TEMPLATES), System.nanoTime(), RoomMatchActivity.listener());
            startActivity(new Intent(this, RoomMatchActivity.class));
        }
    }

    private void sendChat() {
        String t = input.getText().toString().trim();
        if (t.isEmpty()) return;
        input.setText("");
        if (host) hub.say(t); else client.say(t);
    }

    /** off, then all, then each other occupied seat. */
    static boolean voiceAvailable() { return live != null; }
    static int gameMicMode() { RoomActivity a = live; return a == null ? RoomHub.TO_NOBODY : a.micMode; }
    static boolean gameSoundOn() { RoomActivity a = live; return a != null && a.sound; }
    static void gameCycleMic() { RoomActivity a = live; if (a != null) a.cycleMic(); }
    static void gameToggleSound() { RoomActivity a = live; if (a != null) a.toggleSound(); }
    private void cycleMic() {
        List<Integer> opts = new ArrayList<>(); opts.add(RoomHub.TO_NOBODY); opts.add(RoomHub.TO_ALL);
        for (int i = 0; i < names.length; i++) if (i != mySeat && names[i] != null) opts.add(i);
        int at = opts.indexOf(micMode);
        micMode = opts.get((at + 1) % opts.size());
        if (host) hub.setMic(micMode); else client.setMic(micMode);
        if (micMode != RoomHub.TO_NOBODY && checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{android.Manifest.permission.RECORD_AUDIO}, REQ_MIC);
        } else if (micMode != RoomHub.TO_NOBODY) { startVoice(); }
        if (voice != null) voice.setMicOn(micMode != RoomHub.TO_NOBODY);
        refresh();
    }

    private void toggleSound() {
        sound = !sound;
        if (host) hub.setSound(sound); else client.setSound(sound);
        if (voice != null) voice.setSoundOn(sound);
        refresh();
    }

    private void toggleReady() {
        myReady = !myReady;
        if (host) hub.setReady(myReady); else client.setReady(myReady);
        if (host) readyState = java.util.Arrays.copyOf(hub.ready(), 4);
        refresh();
    }

    private void refresh() {
        if (host && hub != null) outfitState = java.util.Arrays.copyOf(hub.outfits(), 4);
        seatsBox.removeAllViews();
        for (int i = 0; i < 4; i++) {
            LinearLayout r = new LinearLayout(this); r.setGravity(Gravity.CENTER_VERTICAL); r.setPadding(dp(10), dp(4), dp(10), dp(4));
            android.widget.ImageView ball = new android.widget.ImageView(this); ball.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
            if (names[i] != null) ball.setImageBitmap(InkAvatars.sprite(this, outfitState[i], InkAvatars.FRONT));
            else { android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable(); g.setShape(android.graphics.drawable.GradientDrawable.OVAL); g.setColor(Ui.stroke(this)); ball.setBackground(g); }
            r.addView(ball, new LinearLayout.LayoutParams(dp(44), dp(44)));
            TextView n = new TextView(this); n.setText(names[i] == null ? "-" : names[i] + (i == mySeat ? "  \u2605" : "") + (readyState[i] ? "  \u2714 " + getString(R.string.ww_is_ready) : "  \u2026"));
            n.setTextColor(names[i] == null ? Ui.muted(this) : Ui.text(this)); n.setTextSize(16); n.setPadding(dp(10), 0, 0, 0);
            r.addView(n);
            seatsBox.addView(r, new LinearLayout.LayoutParams(-1, 0, 1f));
        }
        if (readyBtn != null) { readyBtn.setText(myReady ? R.string.room_unready : R.string.room_ready); readyBtn.setAlpha(myReady ? 1f : .8f); }
        if (goBtn != null) goBtn.setAlpha(hub != null && hub.allReady() ? 1f : .4f);
        if (cpuLabel != null) cpuLabel.setText(CPU[cpuSetting][0] == 0 ? "" : CPU[cpuSetting][0] + "\u00D7AI" + CPU[cpuSetting][1]);
        micBtn.setAlpha(micMode == RoomHub.TO_NOBODY ? .45f : 1f);
        micTarget.setText(micMode == RoomHub.TO_NOBODY ? "" : micMode == RoomHub.TO_ALL ? "\u25CF\u25CF" : "\u25CF");
        micTarget.setTextColor(micMode >= 0 ? Look.COLORS[micMode] : Ui.gold(this));
        soundBtn.setAlpha(sound ? 1f : .35f);
    }

    private void addChat(int seat, String text) {
        TextView t = new TextView(this);
        String nm = seat >= 0 && seat < names.length && names[seat] != null ? names[seat] : "?";
        t.setText(nm + ": " + text); t.setTextColor(seat >= 0 && seat < 4 ? Look.COLORS[seat] : Ui.text(this)); t.setTextSize(15);
        chatBox.addView(t);
        chatScroll.post(() -> chatScroll.fullScroll(View.FOCUS_DOWN));
    }

    // ---- guest events (called on any thread)
    @Override public void onSeat(int seat) { main.post(() -> { mySeat = seat; refresh(); }); }
    @Override public void onLobby(String[] n) { main.post(() -> { names = java.util.Arrays.copyOf(n, 4); refresh(); }); }
    static volatile int[] guestLevels = new int[0];
    /** Everyone's claimed level by seat, -1 when unknown. */
    static int[] levelsNow() { RoomHub h = liveHub; return h != null ? h.levels() : guestLevels; }
    /** Pays a finished room match to this phone. Counts only when 2 or more people played; the other people's best level is the opponent level. winner is a seat, or the draw value. */
    static String award(android.content.Context c, String game, String matchId, int mySeat, int humans, int winner, int drawValue, int[] scores, String body) {
        if (humans < 2) return body;
        int[] lv = levelsNow(); int opp = -1;
        for (int i = 0; i < humans && i < lv.length; i++) if (i != mySeat) opp = Math.max(opp, lv[i]);
        int res = winner == drawValue ? 0 : winner == mySeat ? 1 : -1;
        return Wallet.awardHuman(c, matchId, game, Level.SRC_FRIEND, opp, res, scores, winner, body);
    }
    @Override public void onLevels(int[] l) { guestLevels = l; }
    @Override public void onGuestOutfits(int[] o) { main.post(() -> { outfitState = java.util.Arrays.copyOf(o, 4); refresh(); }); }
    @Override public void onGuestReady(boolean[] r) { main.post(() -> { readyState = java.util.Arrays.copyOf(r, 4); if (client != null && mySeat < 4) myReady = readyState[mySeat]; refresh(); }); }
    @Override public void onChat(int seat, String text) { main.post(() -> addChat(seat, text)); }
    @Override public void onAction(int seat, String payload) { }
    @Override public void onGameStart(String game, String param) {
        if (client == null) return;
        if (game.equals("aftermove")) {
            RoomMatchActivity.pendingSession = com.aftermove.game.net.MatchRoomSession.guest(client, param, RoomMatchActivity.listener());
            main.post(() -> startActivity(new Intent(this, RoomMatchActivity.class)));
            return;
        }
        if (!game.equals("ink")) return;
        // create the session right here so no broadcast that follows the start line can be missed
        RoomInkActivity.pendingSession = com.aftermove.game.net.InkRoomSession.guest(client, param, RoomInkActivity.listener());
        main.post(() -> startActivity(new Intent(this, RoomInkActivity.class)));
    }
    @Override public void onVoice(int fromSeat, byte[] frame) { if (sound) { startVoice(); if (voice != null) voice.onFrame(frame); } }
    @Override public void onRejected() { main.post(this::finish); }
    @Override public void onClosed() { main.post(() -> { if (!isFinishing()) finish(); }); }
    // ---- host events
    @Override public void onChat(int seat, String name, String text) { main.post(() -> addChat(seat, text)); }
    @Override public void onGuestAction(int seat, String payload) { }
    @Override public void onHostReady(boolean[] r) { main.post(() -> { readyState = java.util.Arrays.copyOf(r, 4); refresh(); }); }
    @Override public void onGuestLeft(int seat) { }

    @Override protected void onDestroy() { super.onDestroy(); stopVoice(); if (live == this) live = null; if (client != null) client.close(); }

    // test hooks
    void cpuForTest(int k) { cpuSetting = k; } void startGameForTest() { startGame(); }
    RoomHub hubForTest() { return hub; } RoomClient clientForTest() { return client; }
    void sendChatForTest(String t) { input.setText(t); sendChat(); }
    void toggleReadyForTest() { toggleReady(); } boolean[] readyForTest() { return readyState; }
    void cycleMicForTest() { cycleMic(); } void toggleSoundForTest() { toggleSound(); }
    String[] namesForTest() { return names; }
}
