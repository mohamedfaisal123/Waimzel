package com.aftermove.game;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import org.json.JSONObject;

/**
 * WALL WAR on the server. The server keeps the board, checks every move and decides the winner and the reward; this screen polls it about every 1.5 s
 * and sends the move the player confirms. Not run on a device or against several phones; the server side was tested live with scripted accounts.
 */
public class OnlineInkActivity extends BaseActivity implements InkUi.Listener {
    static final String EXTRA_CODE = "code", EXTRA_TEMPLATE = "template", EXTRA_CREATE = "create";
    @Override protected boolean padForSystemBars() { return false; }
    @Override protected void onBarsChanged() { if (screen != null) screen.applyBars(bars); }
    InkScreen screen; InkUi.Board board; private InkUi.Hud hud;
    private final Handler main = new Handler(Looper.getMainLooper());
    private String code; int seat = -1, ver = -1, fails; private boolean stopped, busy, finished, waitingShown, sending, selOn; private InkGame.State cur;
    private static final long POLL_MS = 1500, GIVE_UP_MS = 60000; private long downSince; private boolean reconShown, oppShown;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Look.apply(Points.skin(this));
        screen = new InkScreen(this, false, this); board = screen.board; hud = screen.hud;
        setContentView(screen.root); screen.applyBars(bars);
        screen.wire(this::confirm, this::finish, null);
        board.setSelecting(false);
        code = getIntent().getStringExtra(EXTRA_CODE);
        if (getIntent().getBooleanExtra(EXTRA_CREATE, false)) {
            final int tpl = getIntent().getIntExtra(EXTRA_TEMPLATE, 0);
            new Thread(() -> { JSONObject r = WwApi.create(this, 2, tpl); main.post(() -> {
                if (r.has("error") || r.optString("code").isEmpty()) { fatal(why(r)); return; }
                code = r.optString("code"); seat = r.optInt("seat", 0); poll(); }); }).start();
        } else if (code == null || code.isEmpty()) { finish(); } else poll();
    }

    private String why(JSONObject r) {
        String e = r.optString("error");
        if ("network".equals(e)) return getString(R.string.ww_net_down);
        if ("no_account".equals(e) || "unauthorized".equals(e)) return getString(R.string.ww_net_signin);
        if ("not_open".equals(e) || "full".equals(e) || "bad_code".equals(e) || "not_seated".equals(e)) return getString(R.string.ww_net_room);
        return getString(R.string.ww_net_failed);
    }

    private void fatal(String msg) {
        if (finished || isFinishing()) return; finished = true; stopped = true; board.setSelecting(false);
        Overlay.dismiss(this);
        Overlay.show(this, getString(R.string.ww_mode_online), msg, R.string.menu, this::finish, 0, null);
    }

    private void poll() {
        if (stopped || isFinishing()) return;
        if (busy || code == null) { main.postDelayed(this::poll, POLL_MS); return; }
        busy = true; final String c = code;
        new Thread(() -> { JSONObject r = WwApi.state(this, c); main.post(() -> { busy = false; onPoll(r); }); }).start();
    }

    void onPoll(JSONObject r) {
        if (stopped || isFinishing()) return;
        if (r.has("error")) {
            String e = r.optString("error");
            if (!"network".equals(e)) { fatal(why(r)); return; }
            // Session recovery: a lost connection is not the end of the match. The server keeps it; keep asking and show RECONNECTING for up to 60 s.
            if (fails == 0) downSince = System.currentTimeMillis();
            fails++;
            if (System.currentTimeMillis() - downSince > GIVE_UP_MS) { fatal(getString(R.string.ww_net_down_resume)); return; }
            if (!reconShown && !waitingShown) { reconShown = true; Overlay.show(this, getString(R.string.ww_reconnecting), getString(R.string.ww_reconnecting_body), R.string.menu, this::finish, 0, null); }
            main.postDelayed(this::poll, POLL_MS); return;
        }
        if (reconShown) { reconShown = false; Overlay.dismiss(this); }
        fails = 0; seat = r.optInt("seat", seat); int v = r.optInt("ver", ver); String status = r.optString("status");
        if ("expired".equals(status)) { fatal(getString(R.string.ww_net_expired)); return; }
        if ("open".equals(status)) {
            if (!waitingShown) { waitingShown = true; Overlay.show(this, getString(R.string.ww_wait_title), getString(R.string.ww_wait_body, code), R.string.menu, this::finish, 0, null); }
            main.postDelayed(this::poll, POLL_MS); return;
        }
        if (waitingShown) { waitingShown = false; Overlay.dismiss(this); }
        InkGame.State s = WwApi.toState(r.optJSONObject("state"));
        if (s == null) { fatal(getString(R.string.ww_net_failed)); return; }
        if (v != ver || cur == null) { ver = v; cur = s; board.setState(s); hud.set(s, new int[4]); hud.setMine(seat); }
        org.json.JSONArray oth = r.optJSONArray("others"); boolean opp = false;
        for (int i = 0; oth != null && i < oth.length(); i++) if (oth.optJSONObject(i).optBoolean("reconnecting")) opp = true;
        if (opp && !oppShown) android.widget.Toast.makeText(this, R.string.ww_opp_reconnecting, android.widget.Toast.LENGTH_LONG).show();
        oppShown = opp;
        boolean mine = "playing".equals(status) && s.placer() == seat;
        // Only when it changes: setSelecting clears the wall or piece the player is lining up, and this runs on every poll (1.5 s). Calling it each time erased the preview before Confirm.
        boolean want = mine && !sending; if (want != selOn) { selOn = want; board.setSelecting(want); }
        if ("done".equals(status) || s.winner >= 0) { result(s, r); return; }
        if (mine && !sending && InkGame.legalActions(s).isEmpty()) { send(-1); return; }
        main.postDelayed(this::poll, POLL_MS);
    }

    private void confirm() {
        if (cur == null || sending || finished || Overlay.isShowing(this)) return;
        int a = board.preview();
        if (a != -2 && cur.placer() == seat && InkGame.legal(cur, a)) send(a);
    }

    private void send(final int action) {
        sending = true; selOn = false; board.setSelecting(false); final String c = code; final int v = ver;
        new Thread(() -> { JSONObject r = WwApi.move(this, c, action, v); main.post(() -> {
            sending = false;
            if (r.has("error") && !"stale".equals(r.optString("error")) && !"not_your_turn".equals(r.optString("error"))) { if ("network".equals(r.optString("error"))) { main.postDelayed(this::poll, POLL_MS); return; } fatal(why(r)); return; }
            poll(); }); }).start();
    }

    @Override public void onPreview(int a) { }

    private void result(InkGame.State s, JSONObject r) {
        if (finished) return; finished = true; stopped = true; board.setSelecting(false);
        String title = s.winner == InkGame.DRAW ? getString(R.string.draw) : s.winner == seat ? getString(R.string.ww_you_won) : getString(R.string.winner_is, getString(R.string.player_n, s.winner + 1));
        int reward = r.optInt("reward", 0);
        String body = reward > 0 ? getString(R.string.ww_reward_server, reward) : getString(R.string.ww_no_reward);
        Overlay.show(this, title, body, R.string.menu, this::finish, 0, null);
        final String cc = code; final android.content.Context app = getApplicationContext();
        new Thread(() -> WwApi.call(app, "GET", "/ww/state?code=" + cc + "&ack=1", null)).start();      // the result was shown: the server stops offering this match
        CloudAuth.pullAsync(this, null);   // the server credit joins the one balance on this phone
    }

    @Override protected void onDestroy() { super.onDestroy(); stopped = true; main.removeCallbacksAndMessages(null); }
}
