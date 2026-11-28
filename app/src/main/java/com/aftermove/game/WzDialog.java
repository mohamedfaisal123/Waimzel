package com.aftermove.game;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.ColorDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.LinearLayout;
import android.widget.TextView;

/** One app-styled dialog used for every confirmation: panel art, rounded title, optional hero preview, gold/blue buttons. */
final class WzDialog {
    /** Marker for full pages (Settings, Profile, Rewards...). A dialog shown over one of these is solid; over the home scene or a game it is translucent glass. */
    interface OverPage { }
    private final Activity a; private final float d;
    private String title = "", msg = ""; private int boyOutfit = -1;
    private String yes, no, extra, hint; private Runnable onYes, onNo, onExtra; private boolean noOff, modal;
    private java.util.function.Consumer<String> onInput; private android.widget.EditText field;

    WzDialog(Activity a) { this.a = a; d = a.getResources().getDisplayMetrics().density; }
    WzDialog title(String s) { title = s; return this; }
    WzDialog message(String s) { msg = s; return this; }
    WzDialog boy(int outfit) { boyOutfit = outfit; return this; }
    WzDialog yes(String label, Runnable r) { yes = label; onYes = r; return this; }
    WzDialog no(String label) { no = label; return this; }
    WzDialog no(String label, Runnable r) { no = label; onNo = r; return this; }
    /** A third button for a second choice. */
    WzDialog extra(String label, Runnable r) { extra = label; onExtra = r; return this; }
    /** A one-line text field; the typed text goes to the callback when the main button is tapped. */
    WzDialog input(String hintText, java.util.function.Consumer<String> cb) { hint = hintText; onInput = cb; return this; }
    /** A visibly unavailable button: dimmed, does nothing. */
    WzDialog unavailable(String label) { no = label; noOff = true; return this; }
    WzDialog modal() { modal = true; return this; }

    private int px(float v) { return Math.round(v * d); }

    private TextView text(String s, float sp, int color, boolean bold) {
        TextView t = new TextView(a); t.setText(s); t.setTextColor(color); t.setGravity(Gravity.CENTER);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp); t.setTypeface(Typeface.create("sans-serif-rounded", bold ? Typeface.BOLD : Typeface.NORMAL)); return t;
    }

    private View button(String label, String art, int fg, Dialog dlg, Runnable r, String tag) {
        TextView b = text(label, 16, fg, true); b.setTag(tag); b.setClickable(true); b.setSingleLine(true);
        if (art.equals("tab_gold")) b.setBackground(Wz.button(a, 0xFFFFD34D, 0xFFE59A12, 0xFF7A4A00, 22));
        else { android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable(); g.setColor(0x33FFFFFF); g.setCornerRadius(px(22)); g.setStroke(px(1.5f), 0x99FFFFFF); b.setBackground(g); }
        b.setOnClickListener(v -> { dlg.dismiss(); if (r != null) r.run(); });
        return b;
    }

    Dialog show() {
        final Dialog dlg = new Dialog(a);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout box = new LinearLayout(a); box.setOrientation(LinearLayout.HORIZONTAL); box.setGravity(Gravity.CENTER_VERTICAL);
        box.setTag("wz_dialog");
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM, a instanceof OverPage ? new int[]{0xFF2C1D70, 0xFF170F42} : new int[]{0xB02A1B6B, 0xA6160F40});
        bg.setCornerRadius(px(22)); bg.setStroke(px(1.5f), 0xAAFFFFFF);
        box.setBackground(bg); box.setPadding(px(26), px(34), px(26), px(20));
        if (boyOutfit >= 0) {
            BoyView bv = new BoyView(a); bv.setTag("dialog_boy"); bv.setOutfit(boyOutfit);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(px(130), px(190)); lp.rightMargin = px(14); box.addView(bv, lp);
        }
        LinearLayout col = new LinearLayout(a); col.setOrientation(LinearLayout.VERTICAL); col.setGravity(Gravity.CENTER_HORIZONTAL);
        col.addView(text(title, 22, 0xFFFFE27A, true), new LinearLayout.LayoutParams(-1, -2));
        TextView m = text(msg, 16, Color.WHITE, false); m.setTag("dialog_msg"); m.setShadowLayer(px(2), 0, px(1), 0xCC000000); m.setPadding(0, px(8), 0, px(14)); col.addView(m, new LinearLayout.LayoutParams(-1, -2));
        if (onInput != null) {
            field = new android.widget.EditText(a); field.setTag("dialog_input"); field.setHint(hint); field.setSingleLine(true); field.setTextColor(Color.WHITE); field.setHintTextColor(0x99FFFFFF);
            field.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS | android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
            field.setGravity(Gravity.CENTER); LinearLayout.LayoutParams fl = new LinearLayout.LayoutParams(-1, -2); fl.bottomMargin = px(10); col.addView(field, fl);
        }
        LinearLayout row = new LinearLayout(a); row.setOrientation(LinearLayout.HORIZONTAL); row.setGravity(Gravity.CENTER);
        if (no != null) { LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(0, px(44), 1f); l.rightMargin = px(10); View nb = button(no, "tab_blue", Color.WHITE, dlg, onNo, "dialog_no"); if (noOff) { nb.setAlpha(0.45f); nb.setOnClickListener(null); nb.setClickable(false); nb.setTag("dialog_unavailable"); } row.addView(nb, l); }
        if (extra != null) { LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(0, px(44), 1f); l.rightMargin = px(10); row.addView(button(extra, "tab_blue", Color.WHITE, dlg, onExtra, "dialog_extra"), l); }
        if (yes != null) {
            Runnable go = onInput == null ? onYes : () -> onInput.accept(field.getText().toString().trim());
            row.addView(button(yes, "tab_gold", 0xFF4A2400, dlg, go, "dialog_yes"), new LinearLayout.LayoutParams(0, px(44), 1f));
        }
        col.addView(row, new LinearLayout.LayoutParams(-1, -2));
        box.addView(col, new LinearLayout.LayoutParams(0, -2, 1f));
        int w = Math.min(px(boyOutfit >= 0 ? 520 : 400), Math.round(a.getResources().getDisplayMetrics().widthPixels * 0.92f));
        TextView badge = text("!", 24, 0xFF4A2400, true); badge.setTag("dialog_badge"); badge.setBackground(Wz.panel(a, 0xFFFFC234, 0xFFFFFFFF, 22));
        android.widget.FrameLayout frame = new android.widget.FrameLayout(a); frame.setClipChildren(false); frame.setClipToPadding(false);
        android.widget.FrameLayout.LayoutParams bx = new android.widget.FrameLayout.LayoutParams(-1, -2); bx.topMargin = px(22); frame.addView(box, bx);
        frame.addView(badge, new android.widget.FrameLayout.LayoutParams(px(44), px(44), Gravity.TOP | Gravity.CENTER_HORIZONTAL));
        dlg.setContentView(frame, new ViewGroup.LayoutParams(w, -2));
        if (dlg.getWindow() != null) { dlg.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT)); dlg.getWindow().setLayout(w, -2); }
        if (!(a instanceof OverPage) && dlg.getWindow() != null && android.os.Build.VERSION.SDK_INT >= 31) {
            try { dlg.getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_BLUR_BEHIND); dlg.getWindow().getAttributes().setBlurBehindRadius(px(18)); dlg.getWindow().setBackgroundBlurRadius(px(24)); } catch (Throwable ignored) { }
        }
        if (modal) dlg.setCancelable(false);
        dlg.show();
        return dlg;
    }
}
