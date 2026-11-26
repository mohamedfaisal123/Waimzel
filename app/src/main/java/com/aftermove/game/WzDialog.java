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
        TextView b = text(label, 17, fg, true); b.setTag(tag); b.setClickable(true);
        Bitmap bm = Wz.asset(a, "ui/" + art + ".webp", 640);
        BitmapDrawable bd = new BitmapDrawable(a.getResources(), bm); bd.setFilterBitmap(true); b.setBackground(bd);
        b.setOnClickListener(v -> { dlg.dismiss(); if (r != null) r.run(); });
        return b;
    }

    Dialog show() {
        final Dialog dlg = new Dialog(a);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout box = new LinearLayout(a); box.setOrientation(LinearLayout.HORIZONTAL); box.setGravity(Gravity.CENTER_VERTICAL);
        box.setTag("wz_dialog");
        BitmapDrawable bg = new BitmapDrawable(a.getResources(), Wz.asset(a, "ui/panel.webp", 1280)); bg.setFilterBitmap(true);
        box.setBackground(bg); box.setPadding(px(30), px(24), px(30), px(24));
        if (boyOutfit >= 0) {
            BoyView bv = new BoyView(a); bv.setTag("dialog_boy"); bv.setOutfit(boyOutfit);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(px(130), px(190)); lp.rightMargin = px(14); box.addView(bv, lp);
        }
        LinearLayout col = new LinearLayout(a); col.setOrientation(LinearLayout.VERTICAL); col.setGravity(Gravity.CENTER_HORIZONTAL);
        col.addView(text(title, 22, Color.WHITE, true), new LinearLayout.LayoutParams(-1, -2));
        TextView m = text(msg, 16, 0xFFEAF0FF, false); m.setPadding(0, px(8), 0, px(14)); col.addView(m, new LinearLayout.LayoutParams(-1, -2));
        if (onInput != null) {
            field = new android.widget.EditText(a); field.setTag("dialog_input"); field.setHint(hint); field.setSingleLine(true); field.setTextColor(Color.WHITE); field.setHintTextColor(0x99FFFFFF);
            field.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS | android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
            field.setGravity(Gravity.CENTER); LinearLayout.LayoutParams fl = new LinearLayout.LayoutParams(-1, -2); fl.bottomMargin = px(10); col.addView(field, fl);
        }
        LinearLayout row = new LinearLayout(a); row.setOrientation(LinearLayout.HORIZONTAL); row.setGravity(Gravity.CENTER);
        if (no != null) { LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(px(120), px(44)); l.rightMargin = px(10); View nb = button(no, "tab_blue", Color.WHITE, dlg, onNo, "dialog_no"); if (noOff) { nb.setAlpha(0.45f); nb.setOnClickListener(null); nb.setClickable(false); nb.setTag("dialog_unavailable"); } row.addView(nb, l); }
        if (extra != null) { LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(px(120), px(44)); l.rightMargin = px(10); row.addView(button(extra, "tab_blue", Color.WHITE, dlg, onExtra, "dialog_extra"), l); }
        if (yes != null) {
            Runnable go = onInput == null ? onYes : () -> onInput.accept(field.getText().toString().trim());
            row.addView(button(yes, "tab_gold", 0xFF4A2400, dlg, go, "dialog_yes"), new LinearLayout.LayoutParams(px(120), px(44)));
        }
        col.addView(row, new LinearLayout.LayoutParams(-2, -2));
        box.addView(col, new LinearLayout.LayoutParams(0, -2, 1f));
        int w = Math.min(px(boyOutfit >= 0 ? 520 : 400), Math.round(a.getResources().getDisplayMetrics().widthPixels * 0.92f));
        dlg.setContentView(box, new ViewGroup.LayoutParams(w, -2));
        if (dlg.getWindow() != null) { dlg.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT)); dlg.getWindow().setLayout(w, -2); }
        if (modal) dlg.setCancelable(false);
        dlg.show();
        return dlg;
    }
}
