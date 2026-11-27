package com.aftermove.game;

import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import com.aftermove.game.net.MatchRoomSession;

/** AFTERMOVE in a room, 2 to 4 phones plus host-run computers. UNVERIFIED on real Bluetooth. No points awarded in rooms. */
public class RoomMatchActivity extends BaseActivity implements BoardView.Listener {
    static MatchRoomSession pendingSession;
    private static RoomMatchActivity live;
    private BoardView board; private HudView hud; private MatchRoomSession session; private boolean finished;
    private final Handler main = new Handler(Looper.getMainLooper());

    static MatchRoomSession.Listener listener() {
        return new MatchRoomSession.Listener() {
            @Override public void onState(Game.State s) { RoomMatchActivity a = live; if (a != null) a.main.post(() -> a.onState(s)); }
            @Override public void onRejected(String why) { }
            @Override public void onHostLeft() { RoomMatchActivity a = live; if (a != null) a.main.post(a::hostLeft); }
        };
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Look.apply(Points.skin(this));
        live = this;
        setContentView(R.layout.activity_game);
        board = findViewById(R.id.board); hud = findViewById(R.id.hud);
        NetBar.attach(this);
        board.setListener(this);
        findViewById(R.id.btn_home).setOnClickListener(v -> finish());
        findViewById(R.id.btn_help).setOnClickListener(v -> { if (!Overlay.isShowing(this)) Overlay.showView(this, new LegendView(this), R.string.close, null); });
        findViewById(R.id.btn_restart).setVisibility(View.INVISIBLE);
        findViewById(R.id.btn_pass).setOnClickListener(v -> { if (session != null && !Overlay.isShowing(this)) session.local(null); });
        session = pendingSession; pendingSession = null;
        if (session == null) { finish(); return; }
        onState(session.state());
    }

    private void onState(Game.State s) {
        board.setState(s); hud.set(s, new int[4]);
        if (s.winner >= 0) { result(s); return; }
        int me = session.mySeat;
        board.setSelectable(s.turn == me ? me : -1, s.turn == me ? Game.moves(s, me) : null);
        if (session.computersTurn()) main.postDelayed(() -> { if (!isFinishing()) session.hostTick(); }, 600);
    }

    private void hostLeft() {
        if (finished || isFinishing()) return; finished = true; board.setSelectable(-1, null);
        Overlay.show(this, getString(R.string.link_lost), "", R.string.menu, this::finish, 0, null);
    }

    private void result(Game.State s) {
        if (finished) return; finished = true;
        String title = s.winner == Game.DRAW ? getString(R.string.draw) : getString(R.string.winner_is, getString(R.string.player_n, s.winner + 1));
        String body = session == null ? "" : RoomActivity.award(this, "aftermove", "aftermove:room:" + System.identityHashCode(session) + ":" + s.n, session.mySeat, session.humans, s.winner, Game.DRAW, s.score, "");
        Overlay.show(this, title, body, R.string.menu, this::finish, 0, null);
    }

    @Override public void onMoveChosen(Game.Move m) { if (session != null && !Overlay.isShowing(this)) session.local(m); }
    @Override protected void onDestroy() { super.onDestroy(); if (live == this) live = null; }
    MatchRoomSession sessionForTest() { return session; }
}
