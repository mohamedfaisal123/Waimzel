package com.aftermove.game;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Owns one match: wires Engine, computer player and GameView together. */
public class GameActivity extends Activity implements GameView.Listener {
    public static final String EXTRA_TWO_PLAYERS = "two_players";
    public static final String EXTRA_RESUME = "resume";
    static final String PREFS = "aftermove_saved";
    public static final String EXTRA_LEVEL = "level";       // 1 easy, 2 normal (3 exists in code but is not offered: not measurably stronger than 2)

    private static final int[] DEPTH = {0, 1, 3, 4};
    private static final double[] NOISE = {0, 14, 6, 0};

    private GameView board;
    private TextView cardP1, cardP2, status;
    private View passBtn;
    private Engine.State state;
    private boolean twoPlayers;
    private int level;
    private final Random rng = new Random();
    private final Handler main = new Handler(Looper.getMainLooper());
    private int gameId;     // invalidates callbacks from an abandoned match
    private boolean busy;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_game);
        twoPlayers = getIntent().getBooleanExtra(EXTRA_TWO_PLAYERS, false);
        level = getIntent().getIntExtra(EXTRA_LEVEL, 2);
        board = findViewById(R.id.board);
        cardP1 = findViewById(R.id.card_p1);
        cardP2 = findViewById(R.id.card_p2);
        status = findViewById(R.id.status);
        passBtn = findViewById(R.id.btn_pass);
        board.setListener(this);
        passBtn.setOnClickListener(v -> { if (!busy) onMoveChosen(null); });
        findViewById(R.id.btn_rules).setOnClickListener(v -> MenuActivity.showRules(this));
        findViewById(R.id.btn_restart).setOnClickListener(v -> newGame());
        findViewById(R.id.btn_menu).setOnClickListener(v -> finish());
        Engine.State saved = b == null ? null : Engine.State.fromArray(b.getIntArray(KEY_STATE));
        boolean echoDone = b != null && b.getBoolean(KEY_ECHO_DONE);
        if (saved == null && getIntent().getBooleanExtra(EXTRA_RESUME, false)) {
            SharedPreferences sp = getSharedPreferences(PREFS, MODE_PRIVATE);
            saved = parse(sp.getString("state", null));
            if (saved != null) {
                echoDone = sp.getBoolean("echo", false);
                twoPlayers = sp.getBoolean("two", false);
                level = sp.getInt("level", 2);
            }
        }
        if (saved != null && saved.winner < 0) resumeGame(saved, echoDone); else newGame();
    }

    static Engine.State parse(String csv) {
        if (csv == null || csv.isEmpty()) return null;
        try {
            String[] p = csv.split(",");
            int[] a = new int[p.length];
            for (int i = 0; i < p.length; i++) a[i] = Integer.parseInt(p[i].trim());
            Engine.State st = Engine.State.fromArray(a);
            return st != null && st.winner < 0 ? st : null;
        } catch (RuntimeException e) { return null; }
    }

    static boolean hasSaved(android.content.Context c) {
        return parse(c.getSharedPreferences(PREFS, MODE_PRIVATE).getString("state", null)) != null;
    }

    @Override protected void onPause() {
        super.onPause();
        SharedPreferences.Editor e = getSharedPreferences(PREFS, MODE_PRIVATE).edit();
        if (state != null && state.winner < 0) {
            int[] a = state.toArray();
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < a.length; i++) sb.append(i == 0 ? "" : ",").append(a[i]);
            e.putString("state", sb.toString()).putBoolean("echo", echoFired)
                    .putBoolean("two", twoPlayers).putInt("level", level);
        } else {
            e.remove("state");
        }
        e.apply();
    }

    private static final String KEY_STATE = "state", KEY_ECHO_DONE = "echo_done";
    private boolean echoFired;   // true between the echo of this turn and the player's move

    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        if (state != null && state.winner < 0) {
            out.putIntArray(KEY_STATE, state.toArray());
            out.putBoolean(KEY_ECHO_DONE, echoFired);
        }
    }

    private void resumeGame(Engine.State s, boolean echoDone) {
        gameId++;
        busy = false;
        state = s;
        board.setState(state);
        board.setSelectable(0, null);
        updateHud();
        beginTurn(echoDone);
    }

    private String name(int p) {
        if (twoPlayers) return getString(p == 0 ? R.string.player1 : R.string.player2);
        return getString(p == 0 ? R.string.you : R.string.computer);
    }

    private boolean isHuman(int p) { return twoPlayers || p == 0; }

    private void newGame() {
        gameId++;
        busy = false;
        state = Engine.newGame();
        board.setState(state);
        board.setSelectable(0, null);
        updateHud();
        beginTurn(false);
    }

    private void updateHud() {
        cardP1.setText(name(0) + "   " + stars(state.score[0]));
        cardP2.setText(name(1) + "   " + stars(state.score[1]));
    }

    private String stars(int n) {
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < Engine.WIN_SCORE; i++) s.append(i < n ? "★" : "☆");
        return s.toString();
    }

    /** Fire the echo (if any), then hand the turn to a human or the computer. */
    private void beginTurn(boolean echoAlreadyFired) {
        final int id = gameId;
        busy = true;
        board.setSelectable(0, null);
        List<Engine.Event> evs = new ArrayList<>();
        Engine.Event echo = echoAlreadyFired ? null : Engine.startTurn(state);
        echoFired = true;
        if (echo != null) evs.add(echo);
        final int p = state.turn;
        status.setText(getString(R.string.turn_of, name(p)));
        board.playEvents(evs, () -> {
            if (id != gameId) return;
            updateHud();
            if (isHuman(p)) {
                busy = false;
                board.setSelectable(p, Engine.moves(state, p));
                passBtn.setEnabled(true);
            } else {
                computerMove(id, p);
            }
        });
    }

    private void computerMove(final int id, final int p) {
        status.setText(getString(R.string.thinking, name(p)));
        passBtn.setEnabled(false);
        final Engine.State snap = state.copy();
        new Thread(() -> {
            final Engine.Move m = Engine.chooseAfterEcho(snap, DEPTH[level], rng, NOISE[level]);
            main.postDelayed(() -> { if (id == gameId) applyMove(m); }, 450);
        }).start();
    }

    @Override public void onMoveChosen(Engine.Move move) {
        if (busy) return;
        applyMove(move);
    }

    private void applyMove(Engine.Move move) {
        final int id = gameId;
        busy = true;
        final int p = state.turn;
        board.setSelectable(p, null);
        List<Engine.Event> evs = new ArrayList<>();
        evs.add(Engine.endTurn(state, p, move));
        echoFired = false;
        board.playEvents(evs, () -> {
            if (id != gameId) return;
            updateHud();
            if (state.winner >= 0) showResult(); else beginTurn(false);
        });
    }

    private void showResult() {
        busy = true;
        String msg;
        if (state.winner == 2) msg = getString(R.string.draw) + "\n" + getString(R.string.turn_limit_note);
        else msg = getString(R.string.winner_is, name(state.winner));
        status.setText(msg.split("\n")[0]);
        String body = state.winner == 2 ? getString(R.string.turn_limit_note)
                : getString(R.string.final_score, state.score[0], state.score[1]);
        Overlay.show(this, msg.split("\n")[0], body, R.string.play_again, this::newGame, R.string.menu, this::finish);
    }

    Engine.State stateForTest() { return state; }
    boolean isBusyForTest() { return busy; }
    GameView boardForTest() { return board; }

    @Override protected void onDestroy() { gameId++; super.onDestroy(); }
}
