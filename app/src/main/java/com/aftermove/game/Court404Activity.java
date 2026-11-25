package com.aftermove.game;

import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import com.aftermove.game.party.court404.Court404Actions;
import com.aftermove.game.party.court404.Court404Engine;
import java.util.HashMap;
import java.util.Map;

/** COURT 404 screen: you are seat 0, computer seats fill the court. Rules live in Court404Engine. Card and charge texts are Arabic only (engine library). */
public class Court404Activity extends BaseActivity {
    static final String EXTRA_PLAYERS = "players";
    final Court404Engine e = new Court404Engine();
    private final Handler h = new Handler(Looper.getMainLooper());
    private LinearLayout content;
    private GridLayout avatars;
    private TextView head;
    private boolean on;
    private int players = 5;
    private long lastSig = -1;
    private boolean paid;
    private int earned;
    private String matchKey = "0";
    private final java.util.Set<Integer> roleRounds = new java.util.HashSet<>();
    private final java.util.Map<Integer, Integer> myVotes = new java.util.HashMap<>();
    private final Map<Integer, android.graphics.Bitmap> sprites = new HashMap<>();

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
        players = Math.max(Court404Engine.MIN_PLAYERS, Math.min(Court404Engine.MAX_PLAYERS, getIntent().getIntExtra(EXTRA_PLAYERS, 5)));
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0xFF14122A);
        head = new TextView(this);
        head.setTextColor(Color.WHITE); head.setTextSize(18); head.setTypeface(Typeface.create("sans-serif-rounded", Typeface.BOLD)); head.setTag("head"); head.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams hl = new FrameLayout.LayoutParams(-1, dp(44), Gravity.TOP); hl.setMargins(dp(112), dp(10), dp(112), 0);
        root.addView(head, hl);
        TextView back = new TextView(this);
        back.setText("<"); back.setTextColor(Color.WHITE); back.setTextSize(18); back.setGravity(Gravity.CENTER); back.setTag("back");
        back.setBackground(Ui.shape(this, 0xFF3A3F55, 0x88FFFFFF, 1.5f, 18)); back.setOnClickListener(v -> GameChrome.confirmLeave(this));
        FrameLayout.LayoutParams bl = new FrameLayout.LayoutParams(dp(48), dp(40), Gravity.TOP | Gravity.START); bl.setMargins(dp(10), dp(10), 0, 0);
        root.addView(back, bl);
        GameChrome.addHelp(this, root, R.array.help_court404);
        LinearLayout body = new LinearLayout(this); body.setOrientation(LinearLayout.HORIZONTAL);
        avatars = new GridLayout(this); avatars.setColumnCount(2); avatars.setPadding(dp(8), 0, dp(4), 0); avatars.setTag("avatars");
        ScrollView av = new ScrollView(this); av.addView(avatars, new FrameLayout.LayoutParams(-1, -2));
        body.addView(av, new LinearLayout.LayoutParams(0, -1, 0.34f));
        ScrollView sv = new ScrollView(this);
        content = new LinearLayout(this); content.setOrientation(LinearLayout.VERTICAL); content.setPadding(dp(12), dp(4), dp(16), dp(10));
        sv.addView(content, new FrameLayout.LayoutParams(-1, -2));
        body.addView(sv, new LinearLayout.LayoutParams(0, -1, 0.66f));
        FrameLayout.LayoutParams sl = new FrameLayout.LayoutParams(-1, -1); sl.topMargin = dp(58);
        root.addView(body, sl);
        setContentView(root);
        newCourt();
    }

    void newCourt() {
        boolean[] human = new boolean[players]; human[0] = true;
        long seed = System.nanoTime(); matchKey = Long.toString(seed);
        e.start(players, human, seed);
        paid = false; earned = 0; roleRounds.clear(); myVotes.clear();
        lastSig = -1; refresh(true);
    }
    @Override protected void onPause() { super.onPause(); on = false; h.removeCallbacks(loop); }
    @Override protected void onResume() { super.onResume(); on = true; h.removeCallbacks(loop); h.postDelayed(loop, 500); }

    private String seatName(int s) { return s == 0 ? getString(R.string.bt_you) : "CPU " + s; }
    private TextView text(String t, float size, int color) {
        TextView v = new TextView(this); v.setText(t); v.setTextSize(size); v.setTextColor(color); v.setPadding(0, dp(3), 0, dp(3)); return v;
    }
    private TextView pill(String t, int fill, String tag, Runnable r) {
        TextView v = new TextView(this);
        v.setText(t); v.setTextColor(Color.WHITE); v.setTextSize(14); v.setGravity(Gravity.CENTER); v.setTag(tag);
        v.setTypeface(Typeface.create("sans-serif-rounded", Typeface.BOLD));
        v.setBackground(Ui.shape(this, fill, 0x88FFFFFF, 1.5f, 18)); v.setPadding(dp(14), dp(10), dp(14), dp(10));
        v.setOnClickListener(x -> { r.run(); refresh(true); });
        return v;
    }
    private LinearLayout row() { LinearLayout r = new LinearLayout(this); r.setOrientation(LinearLayout.VERTICAL); return r; }
    private void add(LinearLayout r, View v) { LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2); lp.setMargins(dp(4), dp(4), dp(4), dp(4)); r.addView(v, lp); }

    private long signature() {
        long s = e.phase() * 1000003L + e.round() * 131 + e.accusedPlayedSlot() * 7 + e.prosecutorPlayedSlot() * 11 + e.testimonySide() * 13;
        s = s * 31 + (e.hasVoted(0) ? 1 : 0) + (e.hasBonusDecision(0) ? 2 : 0) + (e.hasContinued(0) ? 4 : 0);
        return s * 7 + (e.isOver() ? 1 : 0) + e.points(0) * 3;
    }

    private String roleName(int seat) {
        switch (e.roleOf(seat)) {
            case Court404Engine.ROLE_ACCUSED: return getString(R.string.c4_accused);
            case Court404Engine.ROLE_PROSECUTOR: return getString(R.string.c4_prosecutor);
            case Court404Engine.ROLE_WITNESS: return getString(R.string.c4_witness);
            default: return getString(R.string.c4_jury);
        }
    }
    private String verdictName(int v) { return getString(v == Court404Engine.V_INNOCENT ? R.string.c4_innocent : v == Court404Engine.V_GUILTY ? R.string.c4_guilty : R.string.c4_unconvinced); }

    void refresh(boolean force) {
        int ph = e.phase();
        String[] names = {getString(R.string.c4_p1), getString(R.string.c4_p2), getString(R.string.c4_p3), getString(R.string.c4_p4), getString(R.string.cz_done)};
        head.setText(getString(R.string.c4_round, Math.min(e.round() + 1, e.rounds()), e.rounds()) + "  |  " + names[Math.min(ph, 4)] + (e.isOver() ? "" : "  " + e.phaseRemainingMs() / 1000 + "s"));
        long sig = signature();
        if (!force && sig == lastSig) return;
        lastSig = sig;
        content.removeAllViews();
        drawAvatars();
        if (e.isOver()) {
            int[] o = e.outcome();
            if (!paid) {
                paid = true;
                java.util.Map<String, Integer> f = new java.util.HashMap<>();
                if (o[0] == 1) f.put("win", 1);
                if (!roleRounds.isEmpty()) f.put("role", roleRounds.size());   // one case = one round (game text: every round has one accused and one charge), counted once per case
                int right = 0; for (java.util.Map.Entry<Integer, Integer> m : myVotes.entrySet()) if (m.getValue() == e.verdictOfRound(m.getKey())) right++;
                if (right > 0) f.put("rightvote", right);
                earned = PartyRewards.pay(this, "court404", matchKey, f);
            }
            content.addView(text(o[0] == 1 ? getString(R.string.bt_win) : o[0] == 2 ? getString(R.string.bt_draw) : getString(R.string.bt_lose), 24, 0xFFFFC84A));
            StringBuilder sb = new StringBuilder();
            for (int s = 0; s < e.players(); s++) sb.append(seatName(s)).append(": ").append(e.points(s)).append("    ");
            content.addView(text(getString(R.string.c4_points) + " " + sb, 15, Color.WHITE));
            if (earned > 0) content.addView(text(getString(R.string.coins_earned, earned), 16, 0xFFFFC84A));
            LinearLayout r = row(); add(r, pill(getString(R.string.bt_new), 0xFF2A9D5C, "new", this::newCourt)); content.addView(r);
            return;
        }
        content.addView(text(getString(R.string.c4_you_are, roleName(0)), 16, 0xFFFFC84A));
        content.addView(text(getString(R.string.c4_charge) + " " + e.chargeAr(), 16, Color.WHITE));
        content.addView(text(getString(R.string.c4_accused) + ": " + seatName(e.accusedSeat()) + "   " + getString(R.string.c4_prosecutor) + ": " + seatName(e.prosecutorSeat()), 14, 0xFFBFD7FF));
        int tw = e.twist();
        if ((tw & Court404Engine.TWIST_WORD) != 0) content.addView(text(getString(R.string.c4_word, e.forcedWordAr()), 14, 0xFFFF9A9A));
        if ((tw & Court404Engine.TWIST_LETTER) != 0) content.addView(text(getString(R.string.c4_letter, e.bannedLetterAr()), 14, 0xFFFF9A9A));
        int role = e.roleOf(0);
        if (ph == Court404Engine.PH_PROSECUTION || ph == Court404Engine.PH_DEFENSE) {
            boolean pros = ph == Court404Engine.PH_PROSECUTION;
            int speaker = pros ? e.prosecutorSeat() : e.accusedSeat();
            content.addView(text(speaker == 0 ? getString(R.string.c4_you_speaking) : getString(R.string.c4_speaking, seatName(speaker)), 15, Color.WHITE));
            int played = pros ? e.prosecutorPlayedSlot() : e.accusedPlayedSlot();
            if (played >= 0) content.addView(text(getString(R.string.c4_card_on_table) + " " + (pros ? e.prosecutorCardAr(played) : e.accusedCardAr(played)), 15, 0xFF7CE0A0));
            if (speaker == 0) {
                content.addView(text(getString(R.string.c4_your_cards), 14, Color.WHITE));
                LinearLayout r = row();
                if (played < 0) for (int k = 0; k < 2; k++) { final int slot = k; add(r, pill(pros ? e.prosecutorCardAr(k) : e.accusedCardAr(k), 0xFF2F6FD6, "card" + k, () -> { if (e.act(0, Court404Actions.PLAY_CARD, slot)) roleRounds.add(e.round()); })); }
                add(r, pill(getString(R.string.c4_end_speech), 0xFF3A3F55, "end", () -> e.act(0, Court404Actions.END_SPEECH, 0)));
                content.addView(r);
            } else if (role == Court404Engine.ROLE_WITNESS && e.testimonySide() < 0) {
                LinearLayout r = row();
                add(r, pill(getString(R.string.c4_testify_acc), 0xFF2A9D5C, "t0", () -> { if (e.act(0, Court404Actions.TESTIFY, 0)) roleRounds.add(e.round()); }));
                add(r, pill(getString(R.string.c4_testify_pro), 0xFFB5338A, "t1", () -> { if (e.act(0, Court404Actions.TESTIFY, 1)) roleRounds.add(e.round()); }));
                content.addView(r);
            } else content.addView(text(getString(R.string.c4_listen), 14, 0xFFBFD7FF));
        } else if (ph == Court404Engine.PH_VOTE) {
            if (e.accusedPlayedSlot() >= 0) content.addView(text(getString(R.string.c4_excuse) + " " + e.accusedCardAr(e.accusedPlayedSlot()), 14, 0xFF7CE0A0));
            if (e.prosecutorPlayedSlot() >= 0) content.addView(text(getString(R.string.c4_evidence) + " " + e.prosecutorCardAr(e.prosecutorPlayedSlot()), 14, 0xFFFF9A9A));
            if (role != Court404Engine.ROLE_JURY) content.addView(text(getString(R.string.c4_jury_votes), 14, 0xFFBFD7FF));
            else {
                if (!e.hasVoted(0)) {
                    LinearLayout r = row();
                    add(r, pill(getString(R.string.c4_innocent), 0xFF2A9D5C, "v0", () -> { if (e.act(0, Court404Actions.VOTE, 0)) { myVotes.put(e.round(), 0); roleRounds.add(e.round()); } }));
                    add(r, pill(getString(R.string.c4_guilty), 0xFFB5338A, "v1", () -> { if (e.act(0, Court404Actions.VOTE, 1)) { myVotes.put(e.round(), 1); roleRounds.add(e.round()); } }));
                    add(r, pill(getString(R.string.c4_unconvinced), 0xFF3A3F55, "v2", () -> { if (e.act(0, Court404Actions.VOTE, 2)) { myVotes.put(e.round(), 2); roleRounds.add(e.round()); } }));
                    content.addView(r);
                } else if (tw != Court404Engine.TWIST_NONE && !e.hasBonusDecision(0)) {
                    content.addView(text(getString(R.string.c4_bonus_q), 14, Color.WHITE));
                    LinearLayout r = row();
                    if ((tw & Court404Engine.TWIST_WORD) != 0) add(r, pill(getString(R.string.c4_bonus_to, seatName(e.accusedSeat())), 0xFF2F6FD6, "b_acc", () -> e.act(0, Court404Actions.BONUS, e.accusedSeat())));
                    if ((tw & Court404Engine.TWIST_LETTER) != 0) add(r, pill(getString(R.string.c4_bonus_to, seatName(e.prosecutorSeat())), 0xFF2F6FD6, "b_pro", () -> e.act(0, Court404Actions.BONUS, e.prosecutorSeat())));
                    add(r, pill(getString(R.string.c4_bonus_none), 0xFF3A3F55, "b_none", () -> e.act(0, Court404Actions.BONUS, -1)));
                    content.addView(r);
                } else content.addView(text(getString(R.string.cz_waiting), 14, 0xFF7CE0A0));
            }
        } else if (ph == Court404Engine.PH_RESULT) {
            content.addView(text(getString(R.string.c4_verdict) + " " + verdictName(e.lastVerdict()), 22, 0xFFFFC84A));
            if (e.lastBonusToAccused() + e.lastBonusToProsecutor() > 0) content.addView(text(getString(R.string.c4_bonus_given, e.lastBonusToAccused(), e.lastBonusToProsecutor()), 14, Color.WHITE));
            if (!e.hasContinued(0)) { LinearLayout r = row(); add(r, pill(getString(R.string.c4_next), 0xFF2A9D5C, "continue", () -> e.act(0, Court404Actions.CONTINUE, 0))); content.addView(r); }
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
    private void drawAvatars() {
        avatars.removeAllViews();
        int cur = Outfits.current(this), n = e.players();
        int hgt = n > 6 ? dp(84) : dp(104);
        for (int s = 0; s < n; s++) {
            LinearLayout cell = new LinearLayout(this); cell.setOrientation(LinearLayout.VERTICAL); cell.setGravity(Gravity.CENTER_HORIZONTAL);
            cell.setBackground(Ui.shape(this, 0x33FFFFFF, s == 0 ? 0xFFFFC84A : 0x44FFFFFF, s == 0 ? 3f : 1.5f, 14));
            cell.setPadding(dp(4), dp(4), dp(4), dp(4)); cell.setTag("seat" + s);
            android.widget.ImageView iv = new android.widget.ImageView(this);
            iv.setImageBitmap(sprite(s == 0 ? cur : (cur + s) % (Outfits.COUNT + 1))); iv.setAdjustViewBounds(true);
            cell.addView(iv, new LinearLayout.LayoutParams((int) (hgt * 352f / 520f), hgt));
            TextView t = text(seatName(s) + "\n" + roleName(s) + "  " + e.points(s), 11, Color.WHITE); t.setGravity(Gravity.CENTER); cell.addView(t);
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams(); lp.setMargins(dp(3), dp(3), dp(3), dp(3));
            avatars.addView(cell, lp);
        }
    }
}
