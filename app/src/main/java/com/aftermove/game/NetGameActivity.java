package com.aftermove.game;

import android.app.Activity;
import android.os.Bundle;
import android.view.View;
import com.aftermove.game.net.MatchLink;
import com.aftermove.game.net.Transport;
import java.util.Random;

/** AFTERMOVE between two phones over a Transport (Bluetooth). Host is seat 1 (circle), guest is seat 2. Unverified on real devices. */
public class NetGameActivity extends BaseActivity implements BoardView.Listener, MatchLink.Events {
    static Transport pendingTransport;          // handed over by BluetoothActivity (or a test)
    static boolean pendingHost;

    private BoardView board;
    private HudView hud;
    private MatchLink link;
    private boolean host, finished;
    private final long startedAt = System.currentTimeMillis();

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Look.apply(Points.skin(this));
        setContentView(R.layout.activity_game);
        board = findViewById(R.id.board); hud = findViewById(R.id.hud);
        board.setListener(this);
        findViewById(R.id.btn_home).setOnClickListener(v -> finish());
        findViewById(R.id.btn_help).setOnClickListener(v -> { if (!Overlay.isShowing(this)) Overlay.showView(this, new LegendView(this), R.string.close, null); });
        findViewById(R.id.btn_restart).setVisibility(View.INVISIBLE);
        findViewById(R.id.btn_pass).setOnClickListener(v -> { if (link != null) link.play(null); });
        Transport t = pendingTransport; host = pendingHost; pendingTransport = null;
        if (t == null) { finish(); return; }
        link = new MatchLink(t, host, host ? 0 : 1, this);
        link.sendLevel(Level.level(this));
        if (host) link.start(new Random().nextInt(Points.FREE_TEMPLATES), 2, new Random().nextInt(2));
    }

    @Override public void onState(Game.State s) {
        board.setState(s);
        hud.set(s, new int[4]);
        int me = host ? 0 : 1;
        if (s.winner >= 0) { result(s); return; }
        board.setSelectable(s.turn == me ? me : -1, s.turn == me ? Game.moves(s, me) : null);
    }

    private void result(Game.State s) {
        if (finished) return;
        finished = true;
        int me = host ? 0 : 1;
        PlayerStats.record(this, "aftermove:net:" + System.nanoTime(), "aftermove", PlayerStats.BLUETOOTH, PlayerStats.VS_HUMAN, 0,
            s.winner == Game.DRAW ? PlayerStats.DRAW : s.winner == me ? PlayerStats.WIN : PlayerStats.LOSS, 2, System.currentTimeMillis() - startedAt);
        String title, body = "";
        if (s.winner == Game.DRAW) title = getString(R.string.draw);
        else {
            boolean won = s.winner == me;
            title = getString(R.string.winner_is, getString(R.string.player_n, s.winner + 1));
            int d = Points.humanMatch(this, won);
        }
        body = Wallet.awardHuman(this, "aftermove:net:" + startedAt, "aftermove", Level.SRC_FRIEND, link == null ? -1 : link.oppLevel, s.winner == Game.DRAW ? 0 : (s.winner == me ? 1 : -1), s.score, s.winner, body);
        Overlay.show(this, title, body, R.string.menu, this::finish, 0, null);
    }

    @Override public void onMoveChosen(Game.Move m) { if (link != null && !Overlay.isShowing(this)) link.play(m); }
    @Override public void onRejected(String why) { }
    @Override public void onClosed() {
        if (!finished && !isFinishing()) runOnUiThread(() -> { finished = true; Overlay.show(this, getString(R.string.link_lost), "", R.string.menu, this::finish, 0, null); });
    }
    MatchLink linkForTest() { return link; }
    BoardView boardForTest() { return board; }
    @Override protected void onDestroy() { super.onDestroy(); if (link != null) link.close(); }
}
