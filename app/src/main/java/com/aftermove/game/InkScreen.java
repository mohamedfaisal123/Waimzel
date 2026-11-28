package com.aftermove.game;

import android.app.Activity;
import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * The landscape WALL WAR screen shared by the phone match, the Bluetooth two-phone match and the room match:
 * blurred town backdrop, seats bar on top, the 2.5D board in the middle, and a right panel with Move, Wall, Confirm and Help.
 */
final class InkScreen {
    final FrameLayout root; final InkUi.Board board; final InkUi.Hud hud;
    final View moveBtn, wallBtn, okBtn, cancelBtn, homeBtn, helpBtn; final View restartBtn;
    private final Activity a;

    private static LinearLayout tool(Activity a, int icon, int label, int top, int bottom, String tag) {
        return Wz.iconButton(a, icon, label, top, bottom, tag, () -> { });
    }

    InkScreen(Activity a, boolean withRestart, InkUi.Listener l) {
        this.a = a;
        root = new FrameLayout(a); root.setLayoutDirection(View.LAYOUT_DIRECTION_LTR); root.setBackgroundColor(0xFF1C1747);
        ImageView bg = new ImageView(a); bg.setImageBitmap(Wz.asset(a, "home/bg2.webp", 1280)); bg.setScaleType(ImageView.ScaleType.CENTER_CROP);
        bg.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        root.addView(bg, new FrameLayout.LayoutParams(-1, -1));
        board = new InkUi.Board(a); board.setListener(l);
        root.addView(board, new FrameLayout.LayoutParams(-1, -1));
        hud = new InkUi.Hud(a);
        FrameLayout.LayoutParams hp = new FrameLayout.LayoutParams(Wz.dp(a, 124), -2, Gravity.TOP | Gravity.START); hp.setMargins(Wz.dp(a, 4), Wz.dp(a, 6), 0, 0);
        root.addView(hud, hp); hudLp = hp;
        LinearLayout panel = new LinearLayout(a); panel.setOrientation(LinearLayout.VERTICAL); panel.setGravity(Gravity.CENTER_HORIZONTAL);
        panel.setBackground(Wz.panel(a, 0x881C1747, 0x44FFFFFF, 18)); panel.setPadding(Wz.dp(a, 4), Wz.dp(a, 4), Wz.dp(a, 4), Wz.dp(a, 2));
        moveBtn = Wz.iconButton(a, R.drawable.ic_move, R.string.ink_move, 0xFF4DA3FF, 0xFF2A63C8, "mode_move", () -> { }, 30);
        wallBtn = Wz.iconButton(a, R.drawable.ic_wall, R.string.ink_wall, 0xFFFFB347, 0xFFE0701A, "mode_wall", () -> { }, 30);
        okBtn = Wz.iconButton(a, R.drawable.ic_check, R.string.ink_confirm, 0xFF5BD68C, 0xFF1C8A4C, "confirm", () -> { }, 30);
        cancelBtn = Wz.iconButton(a, R.drawable.ic_close, R.string.ink_cancel, 0xFFE58A8A, 0xFFB03A3A, "cancel", () -> { }, 30);
        View[] vs = {moveBtn, wallBtn, okBtn, cancelBtn};
        for (View v : vs) { LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Wz.dp(a, 50), -2); lp.bottomMargin = Wz.dp(a, 3); panel.addView(v, lp); }
        FrameLayout.LayoutParams pp = new FrameLayout.LayoutParams(-2, -2, Gravity.END | Gravity.CENTER_VERTICAL); pp.setMargins(0, 0, Wz.dp(a, 8), 0);
        root.addView(panel, pp); panelLp = pp; panelView = panel;
        // top right: back (leave the match), help and restart as small round buttons, so the match never depends on the phone's own buttons
        LinearLayout small = new LinearLayout(a); small.setOrientation(LinearLayout.HORIZONTAL);
        helpBtn = smallBtn(R.drawable.ic_help, R.string.ink_help, 0xFFB57BFF, 0xFF6B3FD4, "help");
        restartBtn = withRestart ? smallBtn(R.drawable.ic_restart, R.string.restart, 0xFF8E9AB5, 0xFF566082, "restart") : null;
        homeBtn = smallBtn(R.drawable.ic_back, R.string.ww_back, 0xFF8E9AB5, 0xFF566082, "home");
        if (restartBtn != null) small.addView(restartBtn, smallLp());
        small.addView(helpBtn, smallLp()); small.addView(homeBtn, smallLp());
        FrameLayout.LayoutParams sm = new FrameLayout.LayoutParams(-2, -2, Gravity.END | Gravity.TOP); sm.setMargins(0, Wz.dp(a, 6), Wz.dp(a, 8), 0);
        root.addView(small, sm); smallLpF = sm; smallView = small;
        timerTv = Wz.text(a, "0:00", 14, 0xFFFFE27A); timerTv.setTag("match_timer"); timerTv.setGravity(Gravity.CENTER); timerTv.setPadding(Wz.dp(a, 12), Wz.dp(a, 3), Wz.dp(a, 12), Wz.dp(a, 3));
        timerTv.setBackground(Wz.panel(a, 0xAA1C1747, 0x55FFFFFF, 14)); timerTv.setContentDescription(a.getString(R.string.match_time));
        FrameLayout.LayoutParams tp = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.CENTER_HORIZONTAL); tp.topMargin = Wz.dp(a, 6); root.addView(timerTv, tp); timerLp = tp;
        startMs = android.os.SystemClock.elapsedRealtime(); tick.run();
        board.setBuildListener(this::sync); sync();
    }

    private View smallBtn(int icon, int desc, int top, int bottom, String tag) {
        android.widget.ImageView iv = new android.widget.ImageView(a); iv.setImageResource(icon); iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        iv.setPadding(Wz.dp(a, 8), Wz.dp(a, 8), Wz.dp(a, 8), Wz.dp(a, 10)); iv.setBackground(Wz.button(a, top, bottom, 0xFF202020, 20));
        iv.setContentDescription(a.getString(desc)); iv.setTag(tag); iv.setClickable(true); return iv;
    }
    private LinearLayout.LayoutParams smallLp() { LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(Wz.dp(a, 38), Wz.dp(a, 38)); l.leftMargin = Wz.dp(a, 6); return l; }
    private FrameLayout.LayoutParams hudLp, panelLp, smallLpF;
    private LinearLayout smallView;
    /** Keeps the HUD and the tool column clear of the system bars; the arena itself still draws under them. */
    void applyBars(int[] b) {
        board.setBarInsets(b[0], b[1], b[2], b[3]);
        int d = Wz.dp(a, 8);
        if (timerLp != null) { timerLp.topMargin = Wz.dp(a, 6) + b[1]; timerTv.setLayoutParams(timerLp); }
        if (hudLp != null) { hudLp.setMargins(d + b[0], Wz.dp(a, 6) + b[1], 0, 0); hud.setLayoutParams(hudLp); }
        if (smallLpF != null) { smallLpF.setMargins(0, Wz.dp(a, 6) + b[1], d + b[2], 0); smallView.setLayoutParams(smallLpF); }
        if (panelLp != null) { panelLp.setMargins(0, b[1], d + b[2], b[3]); panelLp.gravity = Gravity.END | Gravity.CENTER_VERTICAL; panelView.setLayoutParams(panelLp); }
    }
    private LinearLayout panelView; private TextView timerTv; private FrameLayout.LayoutParams timerLp; private long startMs;
    private final Runnable tick = new Runnable() { public void run() {
        long sec = (android.os.SystemClock.elapsedRealtime() - startMs) / 1000; timerTv.setText(String.format(java.util.Locale.ENGLISH, "%d:%02d", sec / 60, sec % 60));
        timerTv.postDelayed(this, 1000); } };
    /** Elapsed match time (there is no turn limit in the rules, so this counts up). Stops when the screen goes away. */
    long elapsedSec() { return (android.os.SystemClock.elapsedRealtime() - startMs) / 1000; }
    void stopTimer() { timerTv.removeCallbacks(tick); }


    /** Highlights the active mode: Move is the default, Wall shows the wall spots. */
    void sync() {
        boolean sel = board.isSelecting(), b = board.isBuild(), pv = board.preview() != -1;
        state(moveBtn, sel, sel && !b); state(wallBtn, sel, sel && b); state(okBtn, sel && pv, false); state(cancelBtn, sel && pv, false);
    }

    /** Three clear states: selected (gold ring, gold label), normal, and disabled (faded, not clickable, announced as unavailable). */
    private void state(View btn, boolean enabled, boolean selected) {
        LinearLayout col = (LinearLayout) btn; View plate = col.getChildAt(0); TextView lab = (TextView) col.getChildAt(1);
        btn.setEnabled(enabled); btn.setClickable(enabled); btn.setSelected(selected);
        btn.setAlpha(!enabled ? .32f : 1f);
        lab.setTextColor(selected ? 0xFFFFE27A : Color.WHITE); lab.setTypeface(null, selected ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
        if (selected) { android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable(); g.setCornerRadius(Wz.dp(a, 14)); g.setStroke(Wz.dp(a, 3), 0xFFFFE27A); g.setColor(0); plate.setForeground(g); }
        else plate.setForeground(null);
        btn.setScaleX(selected ? 1.08f : 1f); btn.setScaleY(selected ? 1.08f : 1f);
        String base = a.getString(btn == moveBtn ? R.string.ink_move : btn == wallBtn ? R.string.ink_wall : btn == okBtn ? R.string.ink_confirm : R.string.ink_cancel);
        btn.setContentDescription(!enabled ? base + ", " + a.getString(R.string.btn_unavailable) : selected ? base + ", " + a.getString(R.string.btn_selected) : base);
    }

    /** Optional text for the leave dialog, read when it opens (so it can state the exact point cost). */
    java.util.function.Supplier<CharSequence> leaveBody;

    void wire(Runnable onConfirm, Runnable onHome, Runnable onRestart) {
        moveBtn.setOnClickListener(v -> { if (!Overlay.isShowing(a)) board.setBuild(false); });
        wallBtn.setOnClickListener(v -> { if (!Overlay.isShowing(a)) board.setBuild(true); });
        okBtn.setOnClickListener(v -> onConfirm.run());
        cancelBtn.setOnClickListener(v -> { if (!Overlay.isShowing(a)) board.clearPreview(); });
        homeBtn.setOnClickListener(v -> { if (!Overlay.isShowing(a)) Overlay.show(a, a.getString(R.string.ww_leave_title), leaveBody != null ? leaveBody.get() : a.getString(R.string.ww_leave_body), R.string.ww_leave, onHome, R.string.ww_stay, null); });
        helpBtn.setOnClickListener(v -> { if (!Overlay.isShowing(a)) Overlay.showView(a, new InkUi.Legend(a), R.string.close, null); });
        if (restartBtn != null && onRestart != null) restartBtn.setOnClickListener(v -> onRestart.run());
    }
}
