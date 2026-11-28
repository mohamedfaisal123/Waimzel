package com.aftermove.game;

import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** One INK WAR match on this phone, 2 to 4 seats (person or computer level). */
public class InkActivity extends BaseActivity implements InkUi.Listener {
    @Override protected boolean padForSystemBars() { return false; }
    @Override protected void onBarsChanged() { if (screen != null) screen.applyBars(bars); }
    static final String EXTRA_GUEST = "guest";
    static final String EXTRA_SEATS = GameActivity.EXTRA_SEATS, EXTRA_TEMPLATE = GameActivity.EXTRA_TEMPLATE;
    private InkUi.Board board;
    private InkUi.Hud hud;
    private View okBtn;
    private InkGame.State state;
    private final int[] seats = {0, 1, -1, -1};
    private final int[] types = new int[4];
    private final Random rng = new Random();
    private final Handler main = new Handler(Looper.getMainLooper());
    private int gameId;
    private boolean busy;

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }

    private ImageButton icon(int res, int desc, LinearLayout row) {
        ImageButton b = new ImageButton(this);
        b.setImageResource(res); b.setContentDescription(getString(desc));
        b.setBackgroundResource(R.drawable.btn_neon);
        b.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
        b.setPadding(dp(12), dp(12), dp(12), dp(12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(56), 1f);
        lp.setMargins(dp(3), 0, dp(3), 0);
        row.addView(b, lp);
        return b;
    }

    private InkScreen screen;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Look.apply(Points.skin(this));
        screen = new InkScreen(this, true, this);
        board = screen.board; hud = screen.hud;
        okBtn = null;
        setContentView(screen.root); screen.applyBars(bars);
        screen.leaveBody = this::leaveNote;
        screen.wire(this::confirm, this::withdraw, this::newGame);
        int[] ex = getIntent().getIntArrayExtra(EXTRA_SEATS);
        if (ex != null && ex.length == 4) System.arraycopy(ex, 0, seats, 0, 4);
        newGame();
    }

    @Override public void onPreview(int idx) { }

    /** Points a withdrawal costs: leaving an unfinished match against computers counts as a loss to the strongest computer, same as losing. */
    private int withdrawCost() {
        if (state == null || state.winner >= 0 || busy && false) return 0;
        int humans = 0, comps = 0, top = 0;
        for (int i = 0; i < state.players; i++) if (types[i] == 0) humans++; else { comps++; top = Math.max(top, types[i]); }
        if (humans != 1 || comps < 1) return 0;
        return Math.min(Points.balance(this), Points.LOSS_PENALTY[Math.max(1, Math.min(3, top))]);
    }
    private CharSequence leaveNote() {
        int c = withdrawCost();
        return c > 0 ? getString(R.string.ww_leave_cost, c) : getString(R.string.ww_leave_body);
    }
    private void withdraw() {
        if (withdrawCost() > 0 && !left) {
            int top = 0; for (int i = 0; i < state.players; i++) top = Math.max(top, types[i]);
            Points.loseToComputer(this, top);
        }
        left = true; finish();
    }
    private boolean left;

    private void confirm() {
        if (busy || Overlay.isShowing(this)) return;
        int idx = board.preview();
        if (idx >= 0 && InkGame.legal(state, idx)) submit(idx);
    }

    private long startedAt = System.currentTimeMillis();
    private String matchId;
    private String matchId() { if (matchId == null) matchId = java.util.UUID.randomUUID().toString(); return matchId; }
    private void newGame() {
        gameId++; busy = false; matchId = null; startedAt = System.currentTimeMillis();
        Overlay.dismiss(this);
        List<Integer> act = new ArrayList<>();
        for (int i = 0; i < 4; i++) if (seats[i] >= 0) act.add(i);
        int n = Math.max(2, act.size());
        for (int i = 0; i < 4; i++) types[i] = 0;
        for (int i = 0; i < n && i < act.size(); i++) types[i] = Math.max(0, seats[act.get(i)]);
        int tpl = getIntent().getIntExtra(EXTRA_TEMPLATE, 0);
        if (tpl < 0 || tpl >= InkGame.TEMPLATE_COUNT || !Points.isUnlocked(this, tpl)) tpl = 0;
        state = InkGame.newGame(n, tpl, Points.BOOST_ENABLED ? Points.wallBoost(this) : 0);
        state.first = rng.nextInt(n);
        board.setState(state); hud.set(state, types);
        next();
    }

    private void next() {
        final int id = gameId, p = state.placer();
        hud.set(state, types);
        if (InkGame.legalActions(state).isEmpty()) { busy = true; board.setSelecting(false); main.postDelayed(() -> { if (id == gameId) submit(-1); }, 600); }
        else if (types[p] == 0) { busy = false; board.setSelecting(true); }
        else {
            busy = true; board.setSelecting(false);
            final InkGame.State snap = state.copy();
            final int lvl = types[p];
            new Thread(() -> {
                final int idx = InkGame.choose(snap, lvl, rng);
                main.postDelayed(() -> { if (id == gameId) submit(idx); }, 450);
            }).start();
        }
    }

    private void submit(int idx) {
        final int id = gameId;
        busy = true; board.setSelecting(false);
        Feedback.move(this, board);
        List<InkGame.Step> steps = InkGame.place(state, idx);
        board.setState(state); hud.set(state, types);
        if (!steps.isEmpty()) {
            board.play(steps, () -> { if (id == gameId) { board.setState(state); after(); } });
        } else after();
    }

    private void after() {
        hud.set(state, types);
        if (state.winner >= 0) result(); else next();
    }

    private void result() {
        AdPolicy.noteMatchFinished(this);
        busy = true;
        int humans = 0, comps = 0, top = 0;
        for (int i = 0; i < state.players; i++) if (types[i] == 0) humans++; else { comps++; top = Math.max(top, types[i]); }
        if (humans == 1 && comps >= 1) {
            int me = 0; for (int i = 0; i < state.players; i++) if (types[i] == 0) me = i;
            PlayerStats.record(this, "wallwar:" + matchId(), "wallwar", PlayerStats.LOCAL, PlayerStats.VS_AI, top,
                state.winner == InkGame.DRAW ? PlayerStats.DRAW : state.winner == me ? PlayerStats.WIN : PlayerStats.LOSS, state.players, System.currentTimeMillis() - startedAt);
        }
        String title, body = "";
        if (state.winner == InkGame.DRAW) title = getString(R.string.draw);
        else {
            title = getString(R.string.winner_is, getString(R.string.player_n, state.winner + 1));
            if (humans == 1 && comps >= 1 && types[state.winner] == 0) {
                int add = Points.awardComputerWin(this, top);
                
            } else if (humans == 1 && comps >= 1 && types[state.winner] != 0) {
                int pen = Points.loseToComputer(this, types[state.winner]);
                
            }
        }
        if (humans == 1 && comps >= 1) {
            java.util.Map<String, Integer> f = new java.util.HashMap<>();
            f.put("complete", 1);
            if (state.winner >= 0 && state.winner != InkGame.DRAW && types[state.winner] == 0) { f.put("win", 1); if (Level.closeScore(state.walls, state.winner)) f.put("close", 1); } else if (state.winner == InkGame.DRAW) f.put("draw", 1);
            if (top >= 3) f.put("src", Level.SRC_HARD);
            int got = Wallet.awardMatch(this, "wallwar:" + matchId(), "wallwar", f, top);
            if (got > 0) body = (body.isEmpty() ? "" : body + "\n") + getString(R.string.coins_earned, got);
        }
        StringBuilder sc = new StringBuilder();
        for (int i = 0; i < state.players; i++) sc.append(i == 0 ? "" : "  -  ").append(state.walls[i]);
        if (getIntent().getBooleanExtra(EXTRA_GUEST, false) && !Session.hasAccount(this)) {
            if (state.winner != InkGame.DRAW && state.winner >= 0 && types[state.winner] != 0) title = getString(R.string.guest_cpu_won);
            Overlay.show(this, title, getString(R.string.guest_result_msg) + "\n" + sc, R.string.play_again, () -> Ads.afterMatch(this, this::newGame), R.string.guest_create, () -> startActivity(new android.content.Intent(this, ProfileActivity.class)));
            return;
        }
        Overlay.show(this, title, (body.isEmpty() ? "" : body + "\n") + sc, R.string.play_again, () -> Ads.afterMatch(this, this::newGame), R.string.menu, () -> Ads.afterMatch(this, this::finish));
    }

    InkGame.State stateForTest() { return state; }
    boolean isBusyForTest() { return busy; }
    InkUi.Board boardForTest() { return board; }
    void submitForTest(int idx) { if (!busy) submit(idx); }

    @Override protected void onDestroy() { gameId++; super.onDestroy(); }
}
