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
public class NetInkActivity extends Activity implements InkUi.Listener, InkLink.Events {
    private InkUi.Board board; private InkUi.Hud hud; private InkLink link;
    private boolean host, finished, animating; private int len = 1;
    private ImageButton lenBtn;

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
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL); root.setBackgroundColor(Look.BG); root.setPadding(dp(12), dp(12), dp(12), dp(12));
        root.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        hud = new InkUi.Hud(this); root.addView(hud, new LinearLayout.LayoutParams(-1, -2));
        board = new InkUi.Board(this); board.setListener(this);
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-1, 0, 1f); bp.topMargin = dp(8); bp.bottomMargin = dp(8);
        root.addView(board, bp);
        LinearLayout row = new LinearLayout(this); row.setGravity(Gravity.CENTER);
        icon(R.drawable.ic_home, R.string.menu, row).setOnClickListener(v -> finish());
        icon(R.drawable.ic_help, R.string.how_to_play, row).setOnClickListener(v -> { if (!Overlay.isShowing(this)) Overlay.showView(this, new InkUi.Legend(this), R.string.close, null); });
        lenBtn = icon(R.drawable.ic_len1, R.string.wall_length, row);
        lenBtn.setOnClickListener(v -> { len = len % 3 + 1; lenBtn.setImageResource(len == 1 ? R.drawable.ic_len1 : len == 2 ? R.drawable.ic_len2 : R.drawable.ic_len3); board.setLen(len); });
        icon(R.drawable.ic_check, R.string.draw_wall, row).setOnClickListener(v -> {
            int idx = board.preview();
            if (link != null && !animating && idx >= 0 && InkGame.legal(link.state(), idx) && !Overlay.isShowing(this)) link.place(idx);
        });
        icon(R.drawable.ic_pass, R.string.pass_turn, row).setOnClickListener(v -> { if (link != null && !animating && !Overlay.isShowing(this)) link.place(-1); });
        root.addView(row, new LinearLayout.LayoutParams(-1, -2));
        setContentView(root);
        Transport t = NetGameActivity.pendingTransport; host = NetGameActivity.pendingHost; NetGameActivity.pendingTransport = null;
        if (t == null) { finish(); return; }
        link = new InkLink(t, host, this);
        if (host) link.start(new Random().nextInt(2));
    }

    @Override public void onPreview(int idx) { }

    @Override public void onState(final InkGame.State s, List<InkGame.Step> steps) {
        hud.set(s, new int[4]);
        if (steps != null && !steps.isEmpty()) {
            animating = true; board.setSelecting(false);
            board.setState(s);
            board.play(steps, () -> { animating = false; refresh(s); });
        } else { board.setState(s); refresh(s); }
    }

    private void refresh(InkGame.State s) {
        hud.set(s, new int[4]);
        if (s.winner >= 0) { finish(s); return; }
        board.setSelecting(s.placer() == (host ? 0 : 1));
    }

    private void finish(InkGame.State s) {
        if (finished) return; finished = true;
        String title, body = "";
        if (s.winner == InkGame.DRAW) title = getString(R.string.draw);
        else {
            int d = Points.humanMatch(this, s.winner == (host ? 0 : 1));
            title = getString(R.string.winner_is, getString(R.string.player_n, s.winner + 1));
            body = d > 0 ? getString(R.string.points_won, d) : d < 0 ? getString(R.string.points_lost, -d) : getString(R.string.points_cap);
        }
        Overlay.show(this, title, body, R.string.menu, this::finish, 0, null);
    }

    @Override public void onRejected(String why) { }
    @Override public void onClosed() {
        if (!finished && !isFinishing()) runOnUiThread(() -> { finished = true; Overlay.show(this, getString(R.string.link_lost), "", R.string.menu, this::finish, 0, null); });
    }
    InkLink linkForTest() { return link; }
    InkUi.Board boardForTest() { return board; }
    @Override protected void onDestroy() { super.onDestroy(); if (link != null) link.close(); }
}
