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
    final View moveBtn, wallBtn, okBtn, homeBtn, helpBtn; final View restartBtn;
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
        moveBtn = tool(a, R.drawable.ic_move, R.string.ink_move, 0xFF4DA3FF, 0xFF2A63C8, "mode_move");
        wallBtn = tool(a, R.drawable.ic_wall, R.string.ink_wall, 0xFFFFB347, 0xFFE0701A, "mode_wall");
        okBtn = tool(a, R.drawable.ic_check, R.string.ink_confirm, 0xFF5BD68C, 0xFF1C8A4C, "confirm");
        helpBtn = tool(a, R.drawable.ic_help, R.string.ink_help, 0xFFB57BFF, 0xFF6B3FD4, "help");
        homeBtn = tool(a, R.drawable.ic_home, R.string.menu, 0xFF8E9AB5, 0xFF566082, "home");
        restartBtn = withRestart ? tool(a, R.drawable.ic_restart, R.string.restart, 0xFF8E9AB5, 0xFF566082, "restart") : null;
        View[] vs = restartBtn != null ? new View[]{moveBtn, wallBtn, okBtn, helpBtn, restartBtn, homeBtn} : new View[]{moveBtn, wallBtn, okBtn, helpBtn, homeBtn};
        for (View v : vs) { LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Wz.dp(a, 52), Wz.dp(a, 40)); lp.bottomMargin = Wz.dp(a, 2); panel.addView(v, lp); }
        FrameLayout.LayoutParams pp = new FrameLayout.LayoutParams(-2, -2, Gravity.END | Gravity.CENTER_VERTICAL); pp.setMargins(0, 0, Wz.dp(a, 8), 0);
        root.addView(panel, pp); panelLp = pp; panelView = panel;
        board.setBuildListener(this::sync); sync();
    }

    private FrameLayout.LayoutParams hudLp, panelLp;
    /** Keeps the HUD and the tool column clear of the system bars; the arena itself still draws under them. */
    void applyBars(int[] b) {
        board.setBarInsets(b[0], b[1], b[2], b[3]);
        int d = Wz.dp(a, 8);
        if (hudLp != null) { hudLp.setMargins(d + b[0], Wz.dp(a, 6) + b[1], 0, 0); hud.setLayoutParams(hudLp); }
        if (panelLp != null) { panelLp.setMargins(0, b[1], d + b[2], b[3]); panelLp.gravity = Gravity.END | Gravity.CENTER_VERTICAL; panelView.setLayoutParams(panelLp); }
    }
    private LinearLayout panelView;

    /** Highlights the active mode: Move is the default, Wall shows the wall spots. */
    void sync() { boolean b = board.isBuild(); moveBtn.setAlpha(b ? .55f : 1f); wallBtn.setAlpha(b ? 1f : .55f); }

    void wire(Runnable onConfirm, Runnable onHome, Runnable onRestart) {
        moveBtn.setOnClickListener(v -> { if (!Overlay.isShowing(a)) board.setBuild(false); });
        wallBtn.setOnClickListener(v -> { if (!Overlay.isShowing(a)) board.setBuild(true); });
        okBtn.setOnClickListener(v -> onConfirm.run());
        homeBtn.setOnClickListener(v -> onHome.run());
        helpBtn.setOnClickListener(v -> { if (!Overlay.isShowing(a)) Overlay.showView(a, new InkUi.Legend(a), R.string.close, null); });
        if (restartBtn != null && onRestart != null) restartBtn.setOnClickListener(v -> onRestart.run());
    }
}
