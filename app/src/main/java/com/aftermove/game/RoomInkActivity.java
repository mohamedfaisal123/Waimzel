package com.aftermove.game;

import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import com.aftermove.game.net.InkRoomSession;
import java.util.List;

/** INK WAR in a room, 2 to 4 phones plus host-run computers. UNVERIFIED on real Bluetooth. No points are awarded here. */
public class RoomInkActivity extends BaseActivity implements InkUi.Listener {
    static InkRoomSession pendingSession; static String pendingParam;
    private static InkRoomSession.Listener pendingListener;
    private static RoomInkActivity live;
    private InkUi.Board board; private InkUi.Hud hud; private InkRoomSession session;
    private boolean animating, finished;
    private final Handler main = new Handler(Looper.getMainLooper());

    /** Listener handed to the session before the screen exists; it forwards to the screen once it is up. */
    static InkRoomSession.Listener listener() {
        return new InkRoomSession.Listener() {
            @Override public void onState(InkGame.State s, List<InkGame.Step> steps) { RoomInkActivity a = live; if (a != null) a.main.post(() -> a.onState(s, steps)); }
            @Override public void onRejected(String why) { }
            @Override public void onHostLeft() { RoomInkActivity a = live; if (a != null) a.main.post(a::hostLeft); }
        };
    }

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
        live = this;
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
        final ImageButton wallBtn = icon(R.drawable.ic_wall, R.string.build_wall, row);
        wallBtn.setOnClickListener(v -> { if (!Overlay.isShowing(this)) board.toggleBuild(); });
        board.setBuildListener(() -> wallBtn.setAlpha(board.isBuild() ? 1f : .6f));
        wallBtn.setAlpha(.6f);
        icon(R.drawable.ic_check, R.string.draw_wall, row).setOnClickListener(v -> {
            int a = board.preview();
            if (session != null && !animating && a != -2 && InkGame.legal(session.state(), a) && !Overlay.isShowing(this)) session.local(a);
        });
        root.addView(row, new LinearLayout.LayoutParams(-1, -2));
        setContentView(root);
        if (pendingSession != null) { session = pendingSession; pendingSession = null; }
        else if (pendingParam != null && RoomActivity.liveClient != null) {
            final String param = pendingParam; pendingParam = null;
            session = InkRoomSession.guest(RoomActivity.liveClient, param, listener());
        }
        if (session == null) { finish(); return; }
        onState(session.state(), null);
    }

    @Override public void onPreview(int a) { }

    private void onState(final InkGame.State s, List<InkGame.Step> steps) {
        hud.set(s, new int[4]);
        if (steps != null && !steps.isEmpty()) { animating = true; board.setState(s); board.play(steps, () -> { animating = false; after(s); }); }
        else { board.setState(s); after(s); }
    }

    private void after(InkGame.State s) {
        board.setState(s); hud.set(s, new int[4]);
        if (s.winner >= 0) { result(s); return; }
        int me = session.mySeat;
        board.setSelecting(s.placer() == me);
        if (s.placer() == me && InkGame.legalActions(s).isEmpty()) session.local(-1);
        else if (session.computersTurn()) main.postDelayed(() -> { if (!isFinishing()) session.hostTick(); }, 500);
        else if (s.placer() < session.humans && s.placer() != me && false) { }
    }

    private void hostLeft() {
        if (finished || isFinishing()) return; finished = true; board.setSelecting(false);
        Overlay.show(this, getString(R.string.link_lost), "", R.string.menu, this::finish, 0, null);
    }

    private void result(InkGame.State s) {
        if (finished) return; finished = true; board.setSelecting(false);
        String title = s.winner == InkGame.DRAW ? getString(R.string.draw) : getString(R.string.winner_is, getString(R.string.player_n, s.winner + 1));
        Overlay.show(this, title, "", R.string.menu, this::finish, 0, null);
    }

    @Override protected void onDestroy() { super.onDestroy(); if (live == this) live = null; }
    InkRoomSession sessionForTest() { return session; }
    InkUi.Board boardForTest() { return board; }
}
