package com.aftermove.game;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.aftermove.game.net.OnlineClient;
import com.aftermove.game.net.StageClient;
import com.aftermove.game.net.Transport;
import com.aftermove.game.net.VoiceSession;

/**
 * Online stage room: up to 10 players, each shown as their own character with their outfit, walking, turning and dancing live.
 * Dances: only the ones this player owns. Voice: push-to-talk. Modes: "match" (a room near my level), "create" (new room, share the invite) or "code".
 * Simulation only (Robolectric and loopback tests). Voice and the real network were never run on a device.
 */
public class StageActivity extends BaseActivity implements StageClient.Events {
    static final String EXTRA_MODE = "mode", EXTRA_CODE = "code", EXTRA_MAX = "max";
    private static final int REQ_MIC = 52;
    /** Tests hand in an in-memory link instead of the network. */
    static Transport testTransport;

    private final Handler main = new Handler(Looper.getMainLooper());
    private StageView stage; private TextView status, codeLabel; private LinearLayout danceRow;
    private StageClient client; private VoiceSession voice; private String code = "";
    private int[] lastSent = null; private long lastSentAt;
    private volatile boolean closed; private boolean talking;
    private final Runnable pump = new Runnable() { @Override public void run() { sendPresence(false); if (!closed) main.postDelayed(this, 125); } };

    private int dp(int v) { return Ui.dp(this, v); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        FrameLayout root = new FrameLayout(this); root.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        stage = new StageView(this); stage.setMe((x, y, f, d) -> sendPresence(true));
        root.addView(stage, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout top = new LinearLayout(this); top.setGravity(Gravity.CENTER_VERTICAL); top.setPadding(dp(12), dp(8), dp(12), 0);
        top.addView(Wz.back(this), new LinearLayout.LayoutParams(dp(48), dp(48)));
        LinearLayout mid = new LinearLayout(this); mid.setOrientation(LinearLayout.VERTICAL); mid.setPadding(dp(14), dp(4), dp(14), dp(4));
        mid.setBackground(Wz.panel(this, 0xB31C1747, 0x66FFFFFF, 16));
        status = new TextView(this); status.setTextColor(0xFFFFE27A); status.setTextSize(15); status.setTypeface(Wz.heavy()); status.setTag("stage_status"); status.setText(R.string.stage_connecting);
        codeLabel = new TextView(this); codeLabel.setTextColor(0xFFFFFFFF); codeLabel.setTextSize(12); codeLabel.setTag("stage_code");
        LinearLayout codeRow = new LinearLayout(this); codeRow.setGravity(Gravity.CENTER_VERTICAL); codeRow.addView(codeLabel);
        TextView copy = new TextView(this); copy.setText(R.string.stage_copy); copy.setTextColor(0xFF2B1459); copy.setTextSize(11); copy.setTypeface(Wz.heavy()); copy.setGravity(Gravity.CENTER); copy.setTag("stage_copy");
        copy.setBackground(Wz.fill(this, 0xFFFFE27A, 0xFFE08A00, 10)); copy.setPadding(dp(10), 0, dp(10), 0); copy.setVisibility(View.GONE); copy.setOnClickListener(v -> copyCode());
        LinearLayout.LayoutParams cpl = new LinearLayout.LayoutParams(-2, dp(20)); cpl.leftMargin = dp(8); codeRow.addView(copy, cpl);
        mid.addView(status); mid.addView(codeRow);
        LinearLayout.LayoutParams ml = new LinearLayout.LayoutParams(-2, -2); ml.leftMargin = dp(10); ml.rightMargin = dp(10);
        top.addView(mid, ml); top.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
        Button invite = pill(getString(R.string.stage_invite), v -> invite()); invite.setTag("stage_invite");
        invite.setCompoundDrawablesWithIntrinsicBounds(R.drawable.ic_send, 0, 0, 0); invite.setCompoundDrawableTintList(android.content.res.ColorStateList.valueOf(0xFFFFE27A)); invite.setCompoundDrawablePadding(dp(6)); invite.setPadding(dp(16), 0, dp(18), 0);
        top.addView(invite, new LinearLayout.LayoutParams(-2, dp(48)));
        root.addView(top, new FrameLayout.LayoutParams(-1, -2, Gravity.TOP));

        LinearLayout bottom = new LinearLayout(this); bottom.setGravity(Gravity.CENTER_VERTICAL); bottom.setPadding(dp(14), 0, dp(14), dp(10));
        danceRow = new LinearLayout(this); danceRow.setGravity(Gravity.CENTER_VERTICAL);
        bottom.addView(danceRow, new LinearLayout.LayoutParams(0, -2, 1f));
        View left = round(R.drawable.ic_back_arrow, 0xFF8A63F0, Wz.PURPLE, 0xCCFFFFFF, 56, false); left.setTag("stage_turn_left"); left.setOnClickListener(v -> stage.turnMe(-1)); left.setContentDescription("turn left");
        View right = round(R.drawable.ic_back_arrow, 0xFF8A63F0, Wz.PURPLE, 0xCCFFFFFF, 56, true); right.setTag("stage_turn_right"); right.setOnClickListener(v -> stage.turnMe(1)); right.setContentDescription("turn right");
        LinearLayout.LayoutParams al = new LinearLayout.LayoutParams(dp(56), dp(56)); al.leftMargin = dp(8);
        bottom.addView(left, al); bottom.addView(right, new LinearLayout.LayoutParams(al));
        View talk = round(R.drawable.ic_mic, 0xFFFFE27A, Wz.GOLD, Wz.GOLD_D, 76, false); talk.setTag("stage_talk"); talk.setContentDescription(getString(R.string.stage_talk));
        talk.setOnTouchListener((v, e) -> { if (e.getActionMasked() == MotionEvent.ACTION_DOWN) { talk(true); return true; } if (e.getActionMasked() == MotionEvent.ACTION_UP || e.getActionMasked() == MotionEvent.ACTION_CANCEL) { talk(false); return true; } return true; });
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(dp(76), dp(76)); tl.leftMargin = dp(18);
        bottom.addView(talk, tl);
        root.addView(bottom, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));
        setContentView(root);
        buildDances();

        if (testTransport != null) { Transport t = testTransport; testTransport = null; attach(t); }
        else connect(getIntent().getStringExtra(EXTRA_MODE), getIntent().getStringExtra(EXTRA_CODE));
    }

    private Button pill(String s, View.OnClickListener l) {
        Button x = new Button(this); x.setText(s); x.setAllCaps(false); x.setTextColor(0xFFFFFFFF); x.setTypeface(Wz.heavy()); x.setBackground(Wz.button(this, 0xFF8A63F0, Wz.PURPLE, Wz.GOLD, 14)); x.setOnClickListener(l); return x;
    }

    /** A round glossy purple or gold button with an icon, the same look as the back button. */
    private View round(int icon, int top, int bottom, int rim, int sizeDp, boolean flip) {
        android.widget.ImageView v = new android.widget.ImageView(this); v.setImageResource(icon); v.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
        int p = dp(sizeDp / 4); v.setPadding(p, p, p, p); if (flip) v.setScaleX(-1f);
        boolean gold = top == 0xFFFFE27A; v.setImageTintList(android.content.res.ColorStateList.valueOf(gold ? 0xFF2B1459 : 0xFFFFFFFF));
        android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM, new int[]{top, bottom, gold ? Wz.GOLD_D : Wz.PURPLE_D});
        g.setShape(android.graphics.drawable.GradientDrawable.OVAL); g.setStroke(dp(3), rim); v.setBackground(g); v.setElevation(dp(3)); return v;
    }

    /** One button per dance the player owns; tapping again stops it. */
    private void buildDances() {
        danceRow.removeAllViews(); int n = 0;
        for (int i = 0; i < Dances.COUNT; i++) {
            if (!Dances.owned(this, i)) continue;
            final int d = i; n++;
            FrameLayout f = new FrameLayout(this); f.setTag("stage_dance_" + i); f.setContentDescription("dance " + (i + 1));
            f.addView(round(R.drawable.ic_dance, 0xFF8A63F0, Wz.PURPLE, 0xCCFFFFFF, 56, false), new FrameLayout.LayoutParams(dp(56), dp(56)));
            TextView nb = new TextView(this); nb.setText(String.valueOf(i + 1)); nb.setTextColor(0xFF2B1459); nb.setTextSize(11); nb.setTypeface(Wz.heavy()); nb.setGravity(Gravity.CENTER); nb.setBackground(Wz.fill(this, 0xFFFFE27A, 0xFFE08A00, 9));
            nb.setElevation(dp(8)); f.addView(nb, new FrameLayout.LayoutParams(dp(18), dp(18), Gravity.BOTTOM | Gravity.END));
            f.setOnClickListener(v -> stage.danceMe(stage.myDance() == d ? -1 : d));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(56), dp(56)); lp.rightMargin = dp(8); danceRow.addView(f, lp);
        }
        if (n == 0) { TextView t = new TextView(this); t.setText(R.string.stage_no_dances); t.setTextColor(0xFFFFFFFF); t.setTextSize(13); t.setBackground(Wz.panel(this, 0xB31C1747, 0x66FFFFFF, 14)); t.setPadding(dp(12), dp(6), dp(12), dp(6)); t.setTag("stage_no_dances"); danceRow.addView(t); }
    }

    // ---- connecting
    private void connect(final String mode, final String wantCode) {
        new Thread(() -> {
            try {
                String base = CloudConfig.ROOMS, c;
                if ("code".equals(mode)) { c = wantCode; if (!StageClient.validCode(c)) throw new java.io.IOException("bad code"); }
                else if ("create".equals(mode)) c = StageClient.create(base, getIntent().getIntExtra(EXTRA_MAX, 0));
                else c = StageClient.match(base, Level.level(this));
                final String room = c;
                java.net.URL u = new java.net.URL(base);
                com.aftermove.game.net.WebSocketTransport t = OnlineClient.openPath(u.getHost(), u.getPort() > 0 ? u.getPort() : 443, u.getProtocol().equals("https"), "/stage/" + room);
                main.post(() -> { code = room; attach(t); t.start(); });
            } catch (Exception e) { main.post(() -> fail(R.string.stage_failed)); }
        }, "stage-connect").start();
    }

    void attach(Transport t) {
        client = new StageClient(t, this);
        client.join(Points.playerName(this), Outfits.current(this), Level.level(this));
        main.post(pump);
    }

    private void fail(int msg) { if (!closed) { status.setText(msg); } }

    // ---- sending
    private void sendPresence(boolean force) {
        int[] m = stage.mine(); if (client == null || m == null || client.seat() < 0) return;
        long t = android.os.SystemClock.uptimeMillis();
        boolean same = lastSent != null && java.util.Arrays.equals(lastSent, m);
        if (same && !force && t - lastSentAt < 2000) return;   // quiet when nothing changes, a heartbeat every 2 s
        if (!force && t - lastSentAt < 110) return;
        lastSent = m; lastSentAt = t; client.sendPresence(m[0], m[1], m[2], m[3]);
    }

    private void showCode() {
        codeLabel.setText(code.isEmpty() ? "" : getString(R.string.stage_code, code));
        View c = findViewById(android.R.id.content).findViewWithTag("stage_copy"); if (c != null) c.setVisibility(code.isEmpty() ? View.GONE : View.VISIBLE);
    }
    void setCodeForTest(String c) { code = c; showCode(); }

    private void copyCode() {
        if (code.isEmpty()) return;
        ((android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(android.content.ClipData.newPlainText("room", code));
        android.widget.Toast.makeText(this, R.string.stage_copied, android.widget.Toast.LENGTH_SHORT).show();
    }

    private void invite() {
        if (code.isEmpty()) return;
        String msg = getString(R.string.stage_invite_text, "waimzel://room/" + code, code);
        startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, msg), getString(R.string.stage_invite)));
    }

    // ---- voice (push to talk)
    private synchronized void startVoice() {
        if (voice != null) return;
        try { voice = new VoiceSession(new AudioIo.Mic(), new AudioIo.Speaker(), f -> { if (client != null) client.sendVoiceFrame(f); }); voice.start(); }
        catch (RuntimeException e) { voice = null; }
    }
    private synchronized void stopVoice() { if (voice != null) { voice.stop(); voice = null; } }
    void talk(boolean on) {
        if (on && checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) { requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQ_MIC); return; }
        talking = on;
        if (on) { startVoice(); if (voice != null) voice.setMicOn(true); if (client != null && client.seat() >= 0) stage.talking(client.seat()); }
        else { if (voice != null) voice.setMicOn(false); if (client != null) client.flushVoice(); }
    }
    @Override public void onRequestPermissionsResult(int rc, String[] p, int[] r) {
        if (rc == REQ_MIC && !(r.length > 0 && r[0] == PackageManager.PERMISSION_GRANTED)) status.setText(R.string.stage_mic_denied);
    }

    // ---- events (called on the connection thread)
    @Override public void onRoomMax(int max) { main.post(() -> { roomMax = max; updateCount(); }); }
    private int roomMax = 0;
    @Override public void onSeat(int seat) { main.post(() -> { stage.join(seat, Points.playerName(this), Outfits.current(this), Level.level(this), true); status.setText(R.string.stage_waiting); showCode(); updateCount(); sendPresence(true); }); }
    @Override public void onJoin(int seat, String name, int outfit, int level) { main.post(() -> { stage.join(seat, name, outfit, level, false); updateCount(); }); }
    @Override public void onLeave(int seat) { main.post(() -> { stage.leave(seat); updateCount(); }); }
    @Override public void onPresence(int seat, int x, int y, int face, int dance) { main.post(() -> stage.presence(seat, x, y, face, dance)); }
    @Override public void onDance(int seat, int dance) { main.post(() -> stage.dance(seat, dance)); }
    @Override public void onChat(int seat, String text) { }
    @Override public void onLevel(int seat, int level) { main.post(() -> stage.level(seat, level)); }
    @Override public void onVoice(int seat, byte[] frame) { main.post(() -> { startVoice(); if (voice != null) voice.onFrame(frame); stage.talking(seat); }); }
    @Override public void onClosed(boolean full) { main.post(() -> { if (full) fail(R.string.stage_full); else if (!closed) fail(R.string.stage_lost); }); }

    private void updateCount() {
        int max = roomMax;
        if (stage.count() > 1) status.setText(max > 0 ? getString(R.string.stage_players_max, stage.count(), max) : getString(R.string.stage_players, stage.count())); else if (max > 0) status.setText(getString(R.string.stage_players_max, stage.count(), max)); else status.setText(R.string.stage_waiting);
    }

    @Override protected void onDestroy() { super.onDestroy(); closed = true; main.removeCallbacksAndMessages(null); stopVoice(); if (client != null) client.close(); }

    StageView stageForTest() { return stage; } StageClient clientForTest() { return client; } TextView statusForTest() { return status; }
}
