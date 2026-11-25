package com.aftermove.game;

import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import com.aftermove.game.party.casezero.CaseZeroActions;
import com.aftermove.game.party.casezero.CaseZeroEngine;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** CASE ZERO screen: you are seat 0 against computer seats. All rules live in CaseZeroEngine; this class only shows state and forwards taps. */
public class CaseZeroActivity extends BaseActivity {
    static final String EXTRA_PLAYERS = "players";
    final CaseZeroEngine e = new CaseZeroEngine();
    private final Handler h = new Handler(Looper.getMainLooper());
    private LinearLayout content;
    private android.widget.GridLayout avatars;
    private final java.util.Map<Integer, android.graphics.Bitmap> sprites = new java.util.HashMap<>();
    private TextView head;
    private boolean on;
    private int players = 6;
    private final List<Integer> myOrder = new ArrayList<>();
    private int builtPhase = -1;
    private long lastSig = -1;
    private boolean ar;

    private final Runnable loop = new Runnable() {
        @Override public void run() {
            if (!on) return;
            e.tick(500);
            for (int s = 1; s < e.players(); s++) if (!e.isHuman(s)) e.aiStep(s);
            refresh(false);
            h.postDelayed(this, 500);
        }
    };

    private int dp(float v) { return Ui.dp(this, v); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Look.apply(Points.skin(this));
        ar = Locale.getDefault().getLanguage().equals("ar");
        players = Math.max(CaseZeroEngine.MIN_PLAYERS, Math.min(CaseZeroEngine.MAX_PLAYERS, getIntent().getIntExtra(EXTRA_PLAYERS, 6)));
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0xFF14122A);
        head = new TextView(this);
        head.setTextColor(Color.WHITE); head.setTextSize(18); head.setTypeface(Typeface.create("sans-serif-rounded", Typeface.BOLD)); head.setTag("head");
        head.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams hl = new FrameLayout.LayoutParams(-1, dp(44), Gravity.TOP); hl.setMargins(dp(112), dp(10), dp(112), 0);
        root.addView(head, hl);
        TextView back = new TextView(this);
        back.setText("<"); back.setTextColor(Color.WHITE); back.setTextSize(18); back.setGravity(Gravity.CENTER); back.setTag("back");
        back.setBackground(Ui.shape(this, 0xFF3A3F55, 0x88FFFFFF, 1.5f, 18)); back.setOnClickListener(v -> GameChrome.confirmLeave(this));
        FrameLayout.LayoutParams bl = new FrameLayout.LayoutParams(dp(48), dp(40), Gravity.TOP | Gravity.START); bl.setMargins(dp(10), dp(10), 0, 0);
        root.addView(back, bl);
        GameChrome.addHelp(this, root, R.array.help_casezero);
        LinearLayout body = new LinearLayout(this); body.setOrientation(LinearLayout.HORIZONTAL);
        avatars = new android.widget.GridLayout(this); avatars.setColumnCount(2); avatars.setTag("avatars"); avatars.setPadding(dp(8), 0, dp(4), 0);
        ScrollView av = new ScrollView(this); av.addView(avatars, new FrameLayout.LayoutParams(-1, -2));
        body.addView(av, new LinearLayout.LayoutParams(0, -1, 0.34f));
        ScrollView sv = new ScrollView(this);
        content = new LinearLayout(this); content.setOrientation(LinearLayout.VERTICAL); content.setPadding(dp(12), dp(4), dp(16), dp(10));
        sv.addView(content, new FrameLayout.LayoutParams(-1, -2));
        body.addView(sv, new LinearLayout.LayoutParams(0, -1, 0.66f));
        FrameLayout.LayoutParams sl = new FrameLayout.LayoutParams(-1, -1); sl.topMargin = dp(58);
        root.addView(body, sl);
        setContentView(root);
        newCase();
    }

    private boolean paid;
    private int earned;
    private String matchKey = "0";
    void newCase() {
        boolean[] human = new boolean[players]; human[0] = true;
        long seed = System.nanoTime(); matchKey = Long.toString(seed);
        e.start(players, human, seed);
        paid = false; earned = 0;
        myOrder.clear(); builtPhase = -1; lastSig = -1;
        refresh(true);
    }

    @Override protected void onPause() { super.onPause(); on = false; h.removeCallbacks(loop); }
    @Override protected void onResume() { super.onResume(); on = true; h.removeCallbacks(loop); h.postDelayed(loop, 500); }

    private String ev(int label) { return ar ? e.eventAr(label) : e.eventEn(label); }
    private String clueText(int[] c) {
        if (ar) return e.describeClueAr(c);
        switch (c[0]) {
            case CaseZeroEngine.CLUE_POS: return "\"" + e.eventEn(c[1]) + "\" happened at step " + (c[2] + 1);
            case CaseZeroEngine.CLUE_LINK: return "\"" + e.eventEn(c[1]) + "\" happened right before \"" + e.eventEn(c[2]) + "\"";
            default: return "Sequence: \"" + e.eventEn(c[1]) + "\" then \"" + e.eventEn(c[2]) + "\" then \"" + e.eventEn(c[3]) + "\"";
        }
    }
    private String seatName(int s) { return s == 0 ? getString(R.string.bt_you) : "CPU " + s; }

    private TextView text(String t, float size, int color) {
        TextView v = new TextView(this); v.setText(t); v.setTextSize(size); v.setTextColor(color);
        v.setPadding(0, dp(3), 0, dp(3)); return v;
    }
    private TextView pill(String t, int fill, String tag, Runnable r) {
        TextView v = new TextView(this);
        v.setText(t); v.setTextColor(Color.WHITE); v.setTextSize(14); v.setGravity(Gravity.CENTER);
        v.setTypeface(Typeface.create("sans-serif-rounded", Typeface.BOLD)); v.setTag(tag);
        v.setBackground(Ui.shape(this, fill, 0x88FFFFFF, 1.5f, 18)); v.setPadding(dp(14), dp(10), dp(14), dp(10));
        v.setOnClickListener(x -> { r.run(); refresh(true); });
        return v;
    }
    private LinearLayout row() {
        LinearLayout r = new LinearLayout(this); r.setOrientation(LinearLayout.HORIZONTAL); r.setGravity(Gravity.CENTER_VERTICAL);
        return r;
    }
    private void add(LinearLayout r, View v) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2); lp.setMargins(dp(4), dp(4), dp(4), dp(4)); r.addView(v, lp);
    }

    private long signature() {
        long s = e.phase() * 1000003L + e.correctCount();
        for (int i = 0; i < e.players(); i++) s = s * 31 + (e.isRevealed(i) ? 1 : 0) + (e.isReady(i) ? 2 : 0) + (e.pendingAsker(i) + 1) * 4 + e.asksUsed(i) * 16;
        return s * 7 + myOrder.size();
    }

    void refresh(boolean force) {
        int ph = e.phase();
        String title = ar ? e.titleAr() : e.titleEn();
        int sec = e.phaseRemainingMs() / 1000;
        String[] names = {getString(R.string.cz_p1), getString(R.string.cz_p2), getString(R.string.cz_p3), getString(R.string.cz_p4), getString(R.string.cz_done)};
        head.setText(title + "  |  " + names[Math.min(ph, 4)] + (e.isOver() ? "" : "  " + sec + "s"));
        long sig = signature();
        if (!force && sig == lastSig) return;
        lastSig = sig;
        content.removeAllViews();
        drawAvatars();
        int role = e.roleOf(0);
        String roleName = role == CaseZeroEngine.ROLE_DETECTIVE ? getString(R.string.cz_detective) : role == CaseZeroEngine.ROLE_FORGER ? getString(R.string.cz_forger) : getString(R.string.cz_witness);
        content.addView(text(getString(R.string.cz_you_are, roleName) + ": " + clueText(e.clueOf(0)), 16, 0xFFFFC84A));
        if (ph == CaseZeroEngine.PH_INVESTIGATION) {
            content.addView(text(getString(R.string.cz_p1_hint), 14, Color.WHITE));
            LinearLayout r = row();
            if (!e.isReady(0)) {
                add(r, pill(getString(R.string.cz_share), 0xFF2A9D5C, "share", () -> e.act(0, CaseZeroActions.REVEAL, 0)));
                add(r, pill(getString(R.string.cz_keep), 0xFF3A3F55, "keep", () -> e.act(0, CaseZeroActions.READY, 0)));
            } else content.addView(text(getString(R.string.cz_waiting), 14, 0xFF7CE0A0));
            content.addView(r);
            shared();
        } else if (ph == CaseZeroEngine.PH_CONFRONTATION) {
            content.addView(text(getString(R.string.cz_p2_hint, CaseZeroEngine.MAX_ASKS - e.asksUsed(0)), 14, Color.WHITE));
            if (e.pendingAsker(0) >= 0) {
                content.addView(text(getString(R.string.cz_asked_you, seatName(e.pendingAsker(0))), 15, 0xFFFF9A9A));
                LinearLayout r = row();
                add(r, pill(getString(R.string.cz_share), 0xFF2A9D5C, "answer_show", () -> e.act(0, CaseZeroActions.ANSWER, 0)));
                add(r, pill(getString(R.string.cz_silent), 0xFF3A3F55, "answer_silent", () -> e.act(0, CaseZeroActions.ANSWER, 1)));
                content.addView(r);
            }
            LinearLayout r = row();
            for (int s = 1; s < e.players(); s++) {
                final int t = s;
                if (e.isRevealed(s) || e.pendingAsker(s) >= 0 || e.asksUsed(0) >= CaseZeroEngine.MAX_ASKS) continue;
                add(r, pill(getString(R.string.cz_ask, seatName(s)), 0xFF2F6FD6, "ask" + s, () -> e.act(0, CaseZeroActions.ASK, t)));
            }
            content.addView(r);
            if (!e.isReady(0)) { LinearLayout d = row(); add(d, pill(getString(R.string.cz_done_talking), 0xFF3A3F55, "ready", () -> e.act(0, CaseZeroActions.READY, 0))); content.addView(d); }
            shared();
        } else if (ph == CaseZeroEngine.PH_ASSEMBLY) {
            content.addView(text(getString(R.string.cz_p3_hint), 14, Color.WHITE));
            shared();
            if (e.hasSubmittedOrder(0)) content.addView(text(getString(R.string.cz_waiting), 14, 0xFF7CE0A0));
            else {
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < myOrder.size(); i++) sb.append(i + 1).append(". ").append(ev(myOrder.get(i))).append("   ");
                content.addView(text(sb.length() == 0 ? getString(R.string.cz_tap_events) : sb.toString(), 15, 0xFFFFC84A));
                LinearLayout r = row();
                for (int l = 0; l < CaseZeroEngine.EVENTS; l++) {
                    final int lab = l;
                    if (myOrder.contains(l)) continue;
                    add(r, pill(ev(l), 0xFF2F6FD6, "event" + l, () -> myOrder.add(lab)));
                }
                content.addView(r);
                LinearLayout r2 = row();
                add(r2, pill(getString(R.string.cz_reset), 0xFF3A3F55, "reset", () -> myOrder.clear()));
                if (myOrder.size() == CaseZeroEngine.EVENTS) {
                    int[] o = new int[CaseZeroEngine.EVENTS]; for (int i = 0; i < o.length; i++) o[i] = myOrder.get(i);
                    final int idx = CaseZeroEngine.permutationIndex(o);
                    add(r2, pill(getString(R.string.cz_submit), 0xFF2A9D5C, "submit", () -> e.act(0, CaseZeroActions.SUBMIT_ORDER, idx)));
                }
                content.addView(r2);
            }
        } else if (ph == CaseZeroEngine.PH_ACCUSATION) {
            content.addView(text(getString(R.string.cz_p4_hint), 14, Color.WHITE));
            if (e.hasVoted(0)) content.addView(text(getString(R.string.cz_waiting), 14, 0xFF7CE0A0));
            else {
                LinearLayout r = row();
                for (int s = 1; s < e.players(); s++) { final int t = s; add(r, pill(seatName(s), 0xFFB5338A, "vote" + s, () -> e.act(0, CaseZeroActions.VOTE, t))); }
                content.addView(r);
            }
            shared();
        } else {
            int[] out = e.outcome();
            if (!paid) {
                paid = true;
                java.util.Map<String, Integer> f = new java.util.HashMap<>();
                boolean iAmForger = e.forgerSeat() == 0;
                if (out[0] == 1 && !iAmForger) f.put("teamsolve", 1);
                if (out[0] != 1 && iAmForger) f.put("forgerwin", 1);
                int[] vc = e.votesCast();
                if (!iAmForger && vc != null && vc[0] == e.forgerSeat()) f.put("rightvote", 1);
                earned = PartyRewards.pay(this, "casezero", matchKey, f);
            }
            if (earned > 0) content.addView(text(getString(R.string.coins_earned, earned), 16, 0xFFFFC84A));
            content.addView(text(out[0] == 1 ? getString(R.string.cz_team_won) : getString(R.string.cz_forger_won), 22, 0xFFFFC84A));
            content.addView(text(getString(R.string.cz_forger_was, seatName(e.forgerSeat())) + "   " + getString(R.string.cz_correct, e.correctCount(), CaseZeroEngine.EVENTS), 15, Color.WHITE));
            int[] t = e.truthOrder(); StringBuilder sb = new StringBuilder();
            for (int i = 0; i < t.length; i++) sb.append(i + 1).append(". ").append(ev(t[i])).append("   ");
            content.addView(text(getString(R.string.cz_truth) + " " + sb, 14, 0xFF7CE0A0));
            LinearLayout r = row();
            add(r, pill(getString(R.string.bt_new), 0xFF2A9D5C, "new", this::newCase));
            content.addView(r);
        }
    }

    private android.graphics.Bitmap sprite(int outfit) {
        android.graphics.Bitmap b = sprites.get(outfit);
        if (b == null) {
            try (java.io.InputStream in = getAssets().open("boy/" + (outfit > 0 ? "o" + outfit + "/" : "") + "front.webp")) { b = android.graphics.BitmapFactory.decodeStream(in); }
            catch (Exception ex) { return null; }
            sprites.put(outfit, b);
        }
        return b;
    }

    /** One avatar per seat: the hero in a different outfit, name, and a badge for "clue shown" / "done". */
    private void drawAvatars() {
        avatars.removeAllViews();
        int cur = Outfits.current(this), n = e.players();
        int hgt = n > 6 ? dp(92) : dp(118);
        for (int s = 0; s < n; s++) {
            LinearLayout cell = new LinearLayout(this); cell.setOrientation(LinearLayout.VERTICAL); cell.setGravity(Gravity.CENTER_HORIZONTAL);
            cell.setBackground(Ui.shape(this, 0x33FFFFFF, s == 0 ? 0xFFFFC84A : 0x44FFFFFF, s == 0 ? 3f : 1.5f, 14));
            cell.setPadding(dp(4), dp(4), dp(4), dp(4)); cell.setTag("seat" + s);
            android.widget.ImageView iv = new android.widget.ImageView(this);
            iv.setImageBitmap(sprite(s == 0 ? cur : (cur + s) % (Outfits.COUNT + 1))); iv.setAdjustViewBounds(true);
            cell.addView(iv, new LinearLayout.LayoutParams((int) (hgt * 352f / 520f), hgt));
            String st = e.isRevealed(s) ? getString(R.string.cz_clue_shown) : e.isReady(s) ? getString(R.string.cz_ready) : "";
            TextView t = text(seatName(s) + (st.isEmpty() ? "" : "\n" + st), 12, e.isRevealed(s) ? 0xFF7CE0A0 : Color.WHITE);
            t.setGravity(Gravity.CENTER); cell.addView(t);
            android.widget.GridLayout.LayoutParams lp = new android.widget.GridLayout.LayoutParams(); lp.setMargins(dp(3), dp(3), dp(3), dp(3));
            avatars.addView(cell, lp);
        }
    }

    /** Clues that players chose to show. */
    private void shared() {
        for (int s = 0; s < e.players(); s++) {
            if (!e.isRevealed(s)) continue;
            content.addView(text(seatName(s) + ": " + clueText(e.revealedClue(s)), 13, 0xFFBFD7FF));
        }
    }
}
