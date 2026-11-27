package com.aftermove.game;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** One AFTERMOVE match, 2 to 4 runners. Each seat is a person on this phone or a computer level. */
public class GameActivity extends BaseActivity implements BoardView.Listener {
    public static final String EXTRA_SEATS = "seats";         // int[4]: -1 empty, 0 human, 1..3 computer level
    public static final String EXTRA_TEMPLATE = "template";   // -1 random among owned
    public static final String EXTRA_RESUME = "resume";
    static final String PREFS = "aftermove_saved";
    private static final String KEY_STATE = "state", KEY_ECHO = "echo", KEY_SEATS = "seats_saved";

    private BoardView board;
    private HudView hud;
    private Game.State state;
    private int[] seats = {0, 1, -1, -1};    // human vs easy by default
    private int players;
    private final Random rng = new Random();
    private final Handler main = new Handler(Looper.getMainLooper());
    private int gameId;
    private boolean busy, echoFired;
    private int[] seatTypes = new int[4];

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Look.apply(Points.skin(this));
        setContentView(R.layout.activity_game);
        board = findViewById(R.id.board);
        hud = findViewById(R.id.hud);
        board.setListener(this);
        findViewById(R.id.btn_pass).setOnClickListener(v -> { if (!busy && !Overlay.isShowing(this)) onMoveChosen(null); });
        findViewById(R.id.btn_help).setOnClickListener(v -> showHelp());
        findViewById(R.id.btn_restart).setOnClickListener(v -> newGame());
        findViewById(R.id.btn_home).setOnClickListener(v -> finish());

        int[] ex = getIntent().getIntArrayExtra(EXTRA_SEATS);
        if (ex != null && ex.length == 4) seats = ex;
        Game.State saved = b == null ? null : Game.State.fromArray(b.getIntArray(KEY_STATE));
        boolean echoDone = b != null && b.getBoolean(KEY_ECHO);
        if (saved != null && b.getIntArray(KEY_SEATS) != null) seats = b.getIntArray(KEY_SEATS);
        if (saved == null && getIntent().getBooleanExtra(EXTRA_RESUME, false)) {
            SharedPreferences sp = getSharedPreferences(PREFS, MODE_PRIVATE);
            saved = parse(sp.getString(KEY_STATE, null));
            if (saved != null) {
                echoDone = sp.getBoolean(KEY_ECHO, false);
                int[] sv = parseInts(sp.getString(KEY_SEATS, null));
                if (sv != null && sv.length == 4) seats = sv;
            }
        }
        if (saved != null && saved.winner < 0) resumeGame(saved, echoDone); else newGame();
    }

    static int[] parseInts(String csv) {
        if (csv == null || csv.isEmpty()) return null;
        try {
            String[] p = csv.split(",");
            int[] a = new int[p.length];
            for (int i = 0; i < p.length; i++) a[i] = Integer.parseInt(p[i].trim());
            return a;
        } catch (RuntimeException e) { return null; }
    }
    static Game.State parse(String csv) {
        Game.State s = Game.State.fromArray(parseInts(csv));
        return s != null && s.winner < 0 ? s : null;
    }
    static String join(int[] a) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < a.length; i++) sb.append(i == 0 ? "" : ",").append(a[i]);
        return sb.toString();
    }
    static boolean hasSaved(android.content.Context c) {
        return parse(c.getSharedPreferences(PREFS, MODE_PRIVATE).getString(KEY_STATE, null)) != null;
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        if (state != null && state.winner < 0) {
            out.putIntArray(KEY_STATE, state.toArray());
            out.putBoolean(KEY_ECHO, echoFired);
            out.putIntArray(KEY_SEATS, seats);
        }
    }

    @Override protected void onPause() {
        super.onPause();
        SharedPreferences.Editor e = getSharedPreferences(PREFS, MODE_PRIVATE).edit();
        if (state != null && state.winner < 0) {
            e.putString(KEY_STATE, join(state.toArray())).putBoolean(KEY_ECHO, echoFired).putString(KEY_SEATS, join(seats));
        } else e.remove(KEY_STATE);
        e.apply();
    }

    private void applySeats() {
        players = 0;
        List<Integer> active = new ArrayList<>();
        for (int i = 0; i < 4; i++) if (seats[i] >= 0) active.add(i);
        players = active.size();
        for (int i = 0; i < 4; i++) seatTypes[i] = 0;
        for (int i = 0; i < players; i++) seatTypes[i] = Math.max(0, seats[active.get(i)]);
    }

    private int pickTemplate() {
        int t = getIntent().getIntExtra(EXTRA_TEMPLATE, -1);
        if (t >= 0 && t < Game.TEMPLATES.length) return t;
        List<Integer> own = new ArrayList<>();
        for (int i = 0; i < Game.TEMPLATES.length; i++) if (Points.isUnlocked(this, i)) own.add(i);
        return own.get(rng.nextInt(own.size()));
    }

    private void resumeGame(Game.State s, boolean echoDone) {
        gameId++; busy = false; matchId = null; startedAt = System.currentTimeMillis();
        applySeats();
        state = s;
        players = s.players;
        board.setState(state);
        board.setSelectable(-1, null);
        hud.set(state, seatTypes);
        beginTurn(echoDone);
    }

    private long startedAt = System.currentTimeMillis();
    private String matchId;
    private String matchId() { if (matchId == null) matchId = java.util.UUID.randomUUID().toString(); return matchId; }
    private void newGame() {
        gameId++; busy = false; matchId = null; startedAt = System.currentTimeMillis();
        Overlay.dismiss(this);
        applySeats();
        state = Game.newGame(pickTemplate(), players, rng.nextInt(players));
        board.setState(state);
        board.setSelectable(-1, null);
        hud.set(state, seatTypes);
        beginTurn(false);
    }

    private boolean isHuman(int p) { return seatTypes[p] == 0; }

    private void beginTurn(boolean echoAlreadyFired) {
        final int id = gameId;
        busy = true;
        board.setSelectable(-1, null);
        List<Game.Event> evs = new ArrayList<>();
        Game.Event echo = echoAlreadyFired ? null : Game.startTurn(state);
        echoFired = true;
        if (echo != null) evs.add(echo);
        final int p = state.turn;
        hud.set(state, seatTypes);
        board.playEvents(evs, () -> {
            if (id != gameId) return;
            hud.set(state, seatTypes);
            if (isHuman(p)) {
                busy = false;
                board.setSelectable(p, Game.moves(state, p));
            } else computerMove(id, p);
        });
    }

    private void computerMove(final int id, final int p) {
        final Game.State snap = state.copy();
        final int level = seatTypes[p];
        new Thread(() -> {
            final Game.Move m = Game.choose(snap, level, rng);
            main.postDelayed(() -> { if (id == gameId) applyMove(m); }, 420);
        }).start();
    }

    @Override public void onMoveChosen(Game.Move move) {
        if (busy || Overlay.isShowing(this)) return;
        applyMove(move);
    }

    private void applyMove(Game.Move move) {
        Feedback.move(this, board);
        final int id = gameId;
        busy = true;
        final int p = state.turn;
        board.setSelectable(-1, null);
        List<Game.Event> evs = new ArrayList<>();
        Game.Event ev = Game.endTurn(state, p, move);
        evs.add(ev);
        echoFired = false;
        // the replacement beacon appears only after the animation, so the board never shows it early
        board.playEvents(evs, () -> {
            if (id != gameId) return;
            board.setState(state);
            hud.set(state, seatTypes);
            if (state.winner >= 0) showResult(); else beginTurn(false);
        });
    }

    private void showResult() {
        busy = true;
        AdPolicy.noteMatchFinished(this);
        String title, body = "";
        int humans = 0, computers = 0, topLevel = 0;
        for (int i = 0; i < state.players; i++) if (seatTypes[i] == 0) humans++; else { computers++; topLevel = Math.max(topLevel, seatTypes[i]); }
        if (humans == 1 && computers >= 1) {   // one person against computers: the only case where the result is that person's own
            int me = 0; for (int i = 0; i < state.players; i++) if (seatTypes[i] == 0) me = i;
            PlayerStats.record(this, "aftermove:" + matchId(), "aftermove", PlayerStats.LOCAL, PlayerStats.VS_AI, topLevel,
                state.winner == Game.DRAW ? PlayerStats.DRAW : state.winner == me ? PlayerStats.WIN : PlayerStats.LOSS, state.players, System.currentTimeMillis() - startedAt);
        }
        if (state.winner == Game.DRAW) title = getString(R.string.draw);
        else {
            title = getString(R.string.winner_is, getString(R.string.player_n, state.winner + 1));
            // points only for a single person beating computers (same-phone human matches could be farmed)
            if (humans == 1 && computers >= 1 && seatTypes[state.winner] == 0) {
                int add = Points.awardComputerWin(this, topLevel);
                
            } else if (humans == 1 && computers >= 1 && seatTypes[state.winner] != 0) {
                int pen = Points.loseToComputer(this, seatTypes[state.winner]);
                
            }
        }
        if (humans == 1 && computers >= 1) {
            int hs = 0; for (int i = 0; i < state.players; i++) if (seatTypes[i] == 0) hs = i;
            java.util.Map<String, Integer> f = new java.util.HashMap<>();
            f.put("complete", 1); f.put("beacon", state.score[hs]);
            if (state.winner == hs) { f.put("win", 1); if (Level.closeScore(state.score, state.winner)) f.put("close", 1); } else if (state.winner == Game.DRAW) f.put("draw", 1);
            if (topLevel >= 3) f.put("src", Level.SRC_HARD);
            int got = Wallet.awardMatch(this, "aftermove:" + matchId(), "aftermove", f, topLevel);
            if (got > 0) body = (body.isEmpty() ? "" : body + "\n") + getString(R.string.coins_earned, got);
        }
        StringBuilder sc = new StringBuilder();
        for (int i = 0; i < state.players; i++) sc.append(i == 0 ? "" : "  -  ").append(state.score[i]);
        Overlay.show(this, title, (body.isEmpty() ? "" : body + "\n") + sc, R.string.play_again, () -> Ads.afterMatch(this, this::newGame), R.string.menu, () -> Ads.afterMatch(this, this::finish));
    }

    private void showHelp() {
        if (Overlay.isShowing(this)) return;
        Overlay.showView(this, new LegendView(this), R.string.close, null);
    }

    Game.State stateForTest() { return state; }
    boolean isBusyForTest() { return busy; }
    BoardView boardForTest() { return board; }

    @Override protected void onDestroy() { gameId++; super.onDestroy(); }
}
