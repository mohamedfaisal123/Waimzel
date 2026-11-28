package com.aftermove.game;

import android.app.Activity;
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
        FrameLayout.LayoutParams hp = new FrameLayout.LayoutParams(Wz.dp(a, 84), -2, Gravity.TOP | Gravity.START); hp.setMargins(Wz.dp(a, 4), Wz.dp(a, 6), 0, 0);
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
        if (hudLp != null) { hudLp.setMargins(d + b[0], Wz.dp(a, 6) + b[1], 0, 0); hud.setLayoutParams(hudLp); }
        if (smallLpF != null) { smallLpF.setMargins(0, Wz.dp(a, 6) + b[1], d + b[2], 0); smallView.setLayoutParams(smallLpF); }
        if (panelLp != null) { panelLp.setMargins(0, b[1], d + b[2], b[3]); panelLp.gravity = Gravity.END | Gravity.CENTER_VERTICAL; panelView.setLayoutParams(panelLp); }
    }
    private LinearLayout panelView;

    /** Highlights the active mode: Move is the default, Wall shows the wall spots. */
    void sync() { boolean b = board.isBuild(); moveBtn.setAlpha(b ? .55f : 1f); wallBtn.setAlpha(b ? 1f : .55f); }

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
