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
    private VoiceSafety safety;
    private StageView stage; private TextView status, codeLabel, micLabel; private LinearLayout danceList; private MicView mic;
    private StageClient client; private VoiceSession voice; private String code = "";
    private int[] lastSent = null; private long lastSentAt;
    private volatile boolean closed; private boolean talking;
    private final Runnable pump = new Runnable() { @Override public void run() { sendPresence(false); if (!closed) main.postDelayed(this, 125); } };

    private int dp(int v) { return Ui.dp(this, v); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        FrameLayout root = new FrameLayout(this); root.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        stage = new StageView(this); stage.setMe((x, y, f, d) -> sendPresence(true)); safety = new VoiceSafety(this); stage.setTap(this::playerMenu);
        root.addView(stage, new FrameLayout.LayoutParams(-1, -1));
        int pad = dp(14);
        // top left: back, room code with Copy, player count. Top right: Invite. Small dark glass chips, nothing glossy.
        LinearLayout top = new LinearLayout(this); top.setGravity(Gravity.CENTER_VERTICAL);
        android.widget.ImageView back = new android.widget.ImageView(this); back.setImageResource(R.drawable.ic_back_arrow); back.setImageTintList(android.content.res.ColorStateList.valueOf(0xFFFFE27A)); back.setPadding(dp(10), dp(10), dp(10), dp(10));
        back.setBackground(glass(24)); back.setTag("back"); back.setContentDescription(getString(R.string.close)); back.setOnClickListener(v -> finish());
        top.addView(back, new LinearLayout.LayoutParams(dp(44), dp(44)));
        LinearLayout codeChip = new LinearLayout(this); codeChip.setGravity(Gravity.CENTER_VERTICAL); codeChip.setBackground(glass(22)); codeChip.setPadding(dp(14), 0, dp(6), 0);
        codeLabel = chipText(0xFFFFE27A, 15); codeLabel.setTag("stage_code");
        TextView copy = chipText(0xFFFFFFFF, 12); copy.setText(R.string.stage_copy); copy.setTag("stage_copy"); copy.setBackground(Wz.panel(this, 0x22FFFFFF, 0x88FFFFFF, 12)); copy.setPadding(dp(10), dp(3), dp(10), dp(3)); copy.setVisibility(View.GONE); copy.setOnClickListener(v -> copyCode());
        codeChip.addView(codeLabel); LinearLayout.LayoutParams cpl = new LinearLayout.LayoutParams(-2, -2); cpl.leftMargin = dp(8); codeChip.addView(copy, cpl);
        LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(-2, dp(40)); cl.leftMargin = dp(10); top.addView(codeChip, cl);
        status = chipText(0xFFFFFFFF, 14); status.setTag("stage_status"); status.setText(R.string.stage_connecting); status.setBackground(glass(20)); status.setPadding(dp(14), 0, dp(14), 0); status.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(-2, dp(40)); sl.leftMargin = dp(10); top.addView(status, sl);
        FrameLayout.LayoutParams tp = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.START); tp.setMargins(pad, dp(10), 0, 0); root.addView(top, tp);
        TextView invite = chipText(0xFFFFE27A, 15); invite.setText(R.string.stage_invite); invite.setTag("stage_invite"); invite.setBackground(glass(22)); invite.setGravity(Gravity.CENTER); invite.setPadding(dp(20), 0, dp(20), 0); invite.setOnClickListener(v -> invite());
        FrameLayout.LayoutParams ip = new FrameLayout.LayoutParams(-2, dp(44), Gravity.TOP | Gravity.END); ip.setMargins(0, dp(10), pad, 0); root.addView(invite, ip);

        // bottom: one dance icon (left); turn arrows and the mic (right). Floating circles, no plates.
        View danceBtn = icon(R.drawable.ic_dance, 48); danceBtn.setTag("stage_dance_btn"); danceBtn.setContentDescription(getString(R.string.dance_btn)); danceBtn.setOnClickListener(v -> toggleDanceList());
        FrameLayout.LayoutParams dbp = new FrameLayout.LayoutParams(dp(48), dp(48), Gravity.BOTTOM | Gravity.START); dbp.setMargins(pad, 0, 0, dp(14)); root.addView(danceBtn, dbp);
        LinearLayout right = new LinearLayout(this); right.setOrientation(LinearLayout.VERTICAL); right.setGravity(Gravity.CENTER_HORIZONTAL); LinearLayout arrows = new LinearLayout(this);
        View l = icon(R.drawable.ic_back_arrow, 40); l.setTag("stage_turn_left"); l.setContentDescription(getString(R.string.a11y_turn_left)); l.setOnClickListener(v -> stage.turnMe(-1));
        View r = icon(R.drawable.ic_back_arrow, 40); r.setScaleX(-1f); r.setTag("stage_turn_right"); r.setContentDescription(getString(R.string.a11y_turn_right)); r.setOnClickListener(v -> stage.turnMe(1));
        LinearLayout.LayoutParams al = new LinearLayout.LayoutParams(dp(40), dp(40)); al.rightMargin = dp(12);
        al.rightMargin = dp(6); arrows.addView(l, al); arrows.addView(r, new LinearLayout.LayoutParams(al)); LinearLayout.LayoutParams arl = new LinearLayout.LayoutParams(-2, -2); arl.bottomMargin = dp(10); right.addView(arrows, arrl(arl));
        mic = new MicView(this); mic.setTag("stage_talk"); mic.setContentDescription(getString(R.string.stage_talk));
        mic.setOnTouchListener((v, e) -> { if (e.getActionMasked() == MotionEvent.ACTION_DOWN) { talk(true); return true; } if (e.getActionMasked() == MotionEvent.ACTION_UP || e.getActionMasked() == MotionEvent.ACTION_CANCEL) { talk(false); return true; } return true; });
        LinearLayout micCol = new LinearLayout(this); micCol.setOrientation(LinearLayout.VERTICAL); micCol.setGravity(Gravity.CENTER_HORIZONTAL);
        micLabel = chipText(0xFFFFFFFF, 11); micLabel.setText(R.string.stage_talk); micLabel.setMaxLines(1); micLabel.setGravity(Gravity.CENTER); micLabel.setShadowLayer(6, 0, 2, 0xFF140838); micCol.addView(micLabel); micCol.addView(mic, new LinearLayout.LayoutParams(dp(56), dp(56)));
        right.addView(micCol, new LinearLayout.LayoutParams(dp(96), -2));
        FrameLayout.LayoutParams rp = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.END); rp.setMargins(0, 0, pad, dp(10)); root.addView(right, rp);

        danceList = new LinearLayout(this); danceList.setOrientation(LinearLayout.VERTICAL); danceList.setTag("stage_dance_list"); danceList.setBackground(Wz.panel(this, 0xE6180C46, 0x66FFFFFF, 18)); danceList.setPadding(dp(16), dp(10), dp(16), dp(10)); danceList.setVisibility(View.GONE);
        FrameLayout.LayoutParams dlp = new FrameLayout.LayoutParams(dp(250), -2, Gravity.BOTTOM | Gravity.START); dlp.setMargins(pad, 0, 0, dp(70)); root.addView(danceList, dlp);
        setContentView(root);
        buildDances();

        if (testTransport != null) { Transport t = testTransport; testTransport = null; attach(t); }
        else connect(getIntent().getStringExtra(EXTRA_MODE), getIntent().getStringExtra(EXTRA_CODE));
    }

    private android.graphics.drawable.Drawable glass(int radiusDp) { return Wz.panel(this, 0x99140838, 0x55FFFFFF, radiusDp); }
    private static LinearLayout.LayoutParams arrl(LinearLayout.LayoutParams p) { return p; }
    private TextView chipText(int color, int sp) { TextView t = new TextView(this); t.setTextColor(color); t.setTextSize(sp); t.setTypeface(Wz.heavy()); t.setGravity(Gravity.CENTER_VERTICAL); return t; }
    /** A small floating circle with a white icon: dark glass fill, thin white ring, no plate. */
    private View icon(int res, int sizeDp) {
        android.widget.ImageView v = new android.widget.ImageView(this); v.setImageResource(res); v.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
        int p = dp(sizeDp / 4); v.setPadding(p, p, p, p); v.setImageTintList(android.content.res.ColorStateList.valueOf(0xFFFFFFFF));
        android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable(); g.setShape(android.graphics.drawable.GradientDrawable.OVAL); g.setColor(0x80140838); g.setStroke(dp(2), 0xCCFFFFFF); v.setBackground(g); return v;
    }

    /** Microphone circle: muted (grey, slashed) until the button is held, then open (green ring and glow). */
    static final class MicView extends View {
        boolean open; private final android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG); private final android.graphics.drawable.Drawable ic;
        MicView(android.content.Context c) { super(c); ic = c.getDrawable(R.drawable.ic_mic).mutate(); }
        void set(boolean o) { open = o; invalidate(); }
        @Override protected void onDraw(android.graphics.Canvas c) {
            float w = getWidth(), cx = w / 2f, cy = getHeight() / 2f, r = w * .42f;
            if (open) { p.setStyle(android.graphics.Paint.Style.FILL); p.setColor(0x5550E68C); c.drawCircle(cx, cy, w * .5f, p); }
            p.setStyle(android.graphics.Paint.Style.FILL); p.setColor(open ? 0x99143C28 : 0x80140838); c.drawCircle(cx, cy, r, p);
            p.setStyle(android.graphics.Paint.Style.STROKE); p.setStrokeWidth(w * .05f); p.setColor(open ? 0xFF5AF096 : 0x99FFFFFF); c.drawCircle(cx, cy, r, p);
            int s = (int) (r * 1.05f); ic.setBounds((int) (cx - s / 2f), (int) (cy - s / 2f), (int) (cx + s / 2f), (int) (cy + s / 2f)); ic.setTint(open ? 0xFFFFFFFF : 0xFFC8C8D7); ic.draw(c);
            if (!open) { p.setColor(0xFFFF5A5A); p.setStrokeWidth(w * .06f); p.setStrokeCap(android.graphics.Paint.Cap.ROUND); c.drawLine(cx - r * .6f, cy - r * .6f, cx + r * .6f, cy + r * .6f, p); }
        }
    }

    // ---- dances: one floating button opens the list; each dance has its name and a Start (or Stop) button; unowned ones are greyed
    private void toggleDanceList() { buildDances(); danceList.setVisibility(danceList.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE); }
    private void buildDances() {
        danceList.removeAllViews();
        TextView h = chipText(0xFFFFE27A, 16); h.setText(R.string.dance_btn); h.setPadding(0, 0, 0, dp(6)); danceList.addView(h);
        int[] names = {R.string.dance_1, R.string.dance_2, R.string.dance_3, R.string.dance_4, R.string.dance_5};
        for (int i = 0; i < Dances.COUNT; i++) {
            final int d = i; boolean own = Dances.owned(this, i), on = stage != null && stage.myDance() == i;
            LinearLayout row = new LinearLayout(this); row.setGravity(Gravity.CENTER_VERTICAL); row.setTag("stage_dance_" + i); row.setPadding(0, dp(5), 0, dp(5));
            TextView nm = chipText(own ? 0xFFFFFFFF : 0xFF9A9AB0, 15); nm.setText(names[i]); row.addView(nm, new LinearLayout.LayoutParams(0, -2, 1f));
            TextView act = chipText(0xFFFFE27A, 13); act.setGravity(Gravity.CENTER); act.setPadding(dp(14), dp(5), dp(14), dp(5));
            if (own) {
                act.setText(on ? R.string.stage_stop : R.string.stage_start); act.setTag("stage_dance_start_" + i);
                if (on) { act.setBackground(Wz.fill(this, 0xFFFFE27A, 0xFFE08A00, 14)); act.setTextColor(0xFF2B1459); } else act.setBackground(Wz.panel(this, 0x22FFFFFF, 0xFFFFE27A, 14));
                act.setOnClickListener(v -> { stage.danceMe(stage.myDance() == d ? -1 : d); danceList.setVisibility(View.GONE); });
            } else { act.setText(R.string.stage_locked); act.setTextColor(0xFF9A9AB0); }
            row.addView(act); danceList.addView(row);
        }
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
        codeLabel.setText(code.isEmpty() ? "" : code);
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
        mic.set(on); micLabel.setText(on ? R.string.stage_talking : R.string.stage_talk);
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
    @Override public void onJoin(int seat, String name, int outfit, int level) { main.post(() -> { safety.seen(seat, name); stage.join(seat, name, outfit, level, false); updateCount(); }); }
    @Override public void onLeave(int seat) { main.post(() -> { safety.left(seat); stage.leave(seat); updateCount(); }); }
    @Override public void onPresence(int seat, int x, int y, int face, int dance) { main.post(() -> stage.presence(seat, x, y, face, dance)); }
    @Override public void onDance(int seat, int dance) { main.post(() -> stage.dance(seat, dance)); }
    @Override public void onChat(int seat, String text) { }
    @Override public void onLevel(int seat, int level) { main.post(() -> stage.level(seat, level)); }
    @Override public void onVoice(int seat, byte[] frame) { main.post(() -> { if (safety.isMuted(seat)) return; startVoice(); if (voice != null) voice.onFrame(frame); stage.talking(seat); }); }
    @Override public void onClosed(boolean full) { main.post(() -> { if (full) fail(R.string.stage_full); else if (!closed) fail(R.string.stage_lost); }); }

    /** Tap on another player: mute, block or report. Nothing here touches the other player's phone. */
    void playerMenu(final int seat, final String name) {
        if (Overlay.isShowing(this)) return;
        final boolean muted = safety.isMuted(seat);
        LinearLayout box = new LinearLayout(this); box.setOrientation(LinearLayout.VERTICAL); box.setPadding(dp(8), dp(8), dp(8), dp(8));
        TextView title = new TextView(this); title.setText(name); title.setTextColor(0xFFFFC84A); title.setTextSize(18); title.setGravity(android.view.Gravity.CENTER); title.setTypeface(Wz.heavy()); box.addView(title);
        box.addView(menuButton(muted ? R.string.safety_unmute : R.string.safety_mute, "safety_mute", () -> { Overlay.dismiss(this); if (muted) safety.unmute(seat); else safety.mute(seat); }));
        box.addView(menuButton(R.string.safety_block, "safety_block", () -> { Overlay.dismiss(this); safety.block(seat); status.setText(getString(R.string.safety_blocked, name)); }));
        box.addView(menuButton(R.string.safety_report, "safety_report", () -> {
            Overlay.dismiss(this);
            if (!Session.hasAccount(this)) { status.setText(R.string.safety_report_account); return; }
            final String room = code; final AccountSync.Api api = AccountSync.http(this);
            new Thread(() -> { boolean ok = VoiceSafety.report(this, api, room, seat, name, "abuse"); main.post(() -> status.setText(ok ? R.string.safety_reported : R.string.safety_report_failed)); }).start();
            safety.mute(seat);
        }));
        Overlay.showView(this, box, R.string.close, null);
    }
    private TextView menuButton(int label, String tag, Runnable r) {
        TextView t = new TextView(this); t.setText(label); t.setTag(tag); t.setTextColor(android.graphics.Color.WHITE); t.setTextSize(16); t.setGravity(android.view.Gravity.CENTER); t.setTypeface(Wz.heavy());
        t.setBackground(Wz.button(this, 0xFF7A4DE8, 0xFF4B2BB0, 0xFFE6B84A, 22)); t.setPadding(dp(12), dp(10), dp(12), dp(10));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2); lp.topMargin = dp(8); t.setLayoutParams(lp); t.setOnClickListener(v -> r.run()); return t;
    }

    private void updateCount() {
        int max = roomMax;
        if (stage.count() > 1) status.setText(max > 0 ? getString(R.string.stage_players_max, stage.count(), max) : getString(R.string.stage_players, stage.count())); else if (max > 0) status.setText(getString(R.string.stage_players_max, stage.count(), max)); else status.setText(R.string.stage_waiting);
    }

    @Override protected void onDestroy() { super.onDestroy(); closed = true; main.removeCallbacksAndMessages(null); stopVoice(); if (client != null) client.close(); }

    void micUiForTest(boolean on) { mic.set(on); micLabel.setText(on ? R.string.stage_talking : R.string.stage_talk); }
    VoiceSafety safetyForTest() { return safety; }
    StageView stageForTest() { return stage; } StageClient clientForTest() { return client; } TextView statusForTest() { return status; }
}
