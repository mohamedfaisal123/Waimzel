package com.aftermove.game;

import android.app.Activity;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import com.aftermove.game.net.InkLink;
import com.aftermove.game.net.Transport;
import java.util.List;
import java.util.Random;

/** INK WAR between two phones over Bluetooth. Host is seat 1. Unverified on real devices. */
public class NetInkActivity extends BaseActivity implements InkUi.Listener, InkLink.Events {
    static Transport pendingTransport;          // handed over by BluetoothActivity (or a test)
    static boolean pendingHost;
    @Override protected boolean padForSystemBars() { return false; }
    @Override protected void onBarsChanged() { if (screen != null) screen.applyBars(bars); }
    private InkScreen screen;
    private InkUi.Board board; private InkUi.Hud hud; private InkLink link;
    private boolean host, finished, animating;
    private final long startedAt = System.currentTimeMillis();


    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }
    private ImageButton icon(int res, int desc, LinearLayout row) {
        ImageButton b = new ImageButton(this);
        b.setImageResource(res); b.setContentDescription(getString(desc)); b.setBackgroundResource(R.drawable.btn_neon);
        b.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER); b.setPadding(dp(12), dp(12), dp(12), dp(12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(56), 1f); lp.setMargins(dp(3), 0, dp(3), 0);
        row.addView(b, lp); return b;
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Look.apply(Points.skin(this));
        screen = new InkScreen(this, false, this);
        board = screen.board; hud = screen.hud;
        setContentView(screen.root); screen.applyBars(bars);
        screen.wire(() -> {
            int idx = board.preview();
            if (link != null && !animating && idx >= 0 && InkGame.legal(link.state(), idx) && !Overlay.isShowing(this)) link.place(idx);
        }, this::withdraw, null);
        screen.leaveBody = () -> finished ? getString(R.string.ww_leave_body) : getString(R.string.ww_leave_cost, Math.min(Points.balance(this), Points.HUMAN_LOSS));
        Transport t = pendingTransport; host = pendingHost; pendingTransport = null;
        if (t == null) { finish(); return; }
        link = new InkLink(t, host, this);
        link.sendLevel(Level.level(this));
        if (host) link.start(new Random().nextInt(2));
    }

    @Override public void onPreview(int idx) { }

    @Override public void onState(final InkGame.State s, List<InkGame.Step> steps) {
        hud.set(s, new int[4]); hud.setMine(host ? 0 : 1);
        if (steps != null && !steps.isEmpty()) {
            animating = true; board.setSelecting(false);
            board.setState(s);
            board.play(steps, () -> { animating = false; refresh(s); });
        } else { board.setState(s); refresh(s); }
    }

    private void refresh(InkGame.State s) {
        hud.set(s, new int[4]); hud.setMine(host ? 0 : 1);
        if (s.winner >= 0) { finish(s); return; }
        board.setSelecting(s.placer() == (host ? 0 : 1));
        if (s.winner < 0 && s.placer() == (host ? 0 : 1) && InkGame.legalActions(s).isEmpty() && link != null) link.place(-1);
    }

    private void finish(InkGame.State s) {
        if (finished) return; finished = true;
        PlayerStats.record(this, "wallwar:net:" + System.nanoTime(), "wallwar", PlayerStats.BLUETOOTH, PlayerStats.VS_HUMAN, 0,
            s.winner == InkGame.DRAW ? PlayerStats.DRAW : s.winner == (host ? 0 : 1) ? PlayerStats.WIN : PlayerStats.LOSS, 2, System.currentTimeMillis() - startedAt);
        String title, body = "";
        if (s.winner == InkGame.DRAW) title = getString(R.string.draw);
        else {
            int d = Points.humanMatch(this, s.winner == (host ? 0 : 1));
            title = getString(R.string.winner_is, getString(R.string.player_n, s.winner + 1));
        }
        body = Wallet.awardHuman(this, "wallwar:net:" + startedAt, "wallwar", Level.SRC_FRIEND, link == null ? -1 : link.oppLevel, s.winner == InkGame.DRAW ? 0 : (s.winner == (host ? 0 : 1) ? 1 : -1), s.walls, s.winner, body);
        Overlay.show(this, title, body, R.string.menu, this::finish, 0, null);
    }

    /** Leaving an unfinished match against a person counts as a loss, same points as losing. */
    private void withdraw() {
        if (!finished) { finished = true; Points.humanMatch(this, false); PlayerStats.record(this, "wallwar:net:" + System.nanoTime(), "wallwar", PlayerStats.BLUETOOTH, PlayerStats.VS_HUMAN, 0, PlayerStats.LOSS, 2, System.currentTimeMillis() - startedAt); }
        finish();
    }

    @Override public void onRejected(String why) { }
    @Override public void onClosed() {
        if (!finished && !isFinishing()) runOnUiThread(() -> { finished = true; Overlay.show(this, getString(R.string.link_lost), "", R.string.menu, this::finish, 0, null); });
    }
    InkLink linkForTest() { return link; }
    InkUi.Board boardForTest() { return board; }
    @Override protected void onDestroy() { super.onDestroy(); if (link != null) link.close(); }
}
