package com.aftermove.game;

import android.graphics.Color;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

/**
 * Profile page. A guest sees Sign in, Create account (email + password) and Continue with Google; a signed-in player sees the account ID and is
 * never asked again. Google is drawn unavailable until a Google client id is configured. The email is not verified and there is no password reset.
 */
public class ProfileActivity extends BaseActivity implements WzDialog.OverPage {
    private static final int MENU = 0, SIGN_IN = 1, CREATE = 2, FORGOT = 3, RESET = 4;
    private Boolean mailOk = null;       // null until the server says whether it can send mail
    private Boolean verified = null;     // null until the server says
    private String verifyEmail = null;
    private boolean codeSent = false;
    private EditText codeEt;
    private LinearLayout box;
    private int mode = MENU;
    private boolean busy;
    private int busyLabel = R.string.busy_server;
    /** Loading state: the screen darkens, every button stops, a spinner with a short message shows. Hidden again when the answer is in. */
    private void busy(boolean on) { busy = on; if (on) Busy.show(this, busyLabel); else Busy.hide(this); }
    /** After a sign-in: wait for the account's balance and progress, then show the profile with the right numbers from the first frame. */
    private void signedIn() {
        Session.setWelcomed(this); busyLabel = R.string.busy_load; busy(true);
        CloudAuth.drainThen(this, () -> { busy(false); mode = MENU; render(); });
    }
    private EditText emailEt, passEt;
    private TextView errTv, submitTv;
    private int dp(float v) { return Ui.dp(this, v); }

    private boolean accountView;
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        accountView = getIntent() != null && getIntent().getBooleanExtra("account", false);
        if (Session.hasAccount(this) && !accountView) { startActivity(new android.content.Intent(this, StatsActivity.class)); finish(); return; }
        Look.apply(Points.skin(this));
        FrameLayout root = new FrameLayout(this); root.setBackgroundColor(0xFF14122A);
        android.graphics.Bitmap bg = Wz.asset(this, "home/bg_blur.webp", 1400);
        if (bg != null) { android.widget.ImageView iv = new android.widget.ImageView(this); iv.setImageBitmap(bg); iv.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP); root.addView(iv, new FrameLayout.LayoutParams(-1, -1)); }
        TextView title = Wz.text(this, getString(R.string.profile_title), 26, 0xFFFFE27A);
        Wz.toolbar(this, root, title, Wz.back(this));
        box = new LinearLayout(this); box.setOrientation(LinearLayout.VERTICAL); box.setGravity(Gravity.CENTER_HORIZONTAL); box.setTag("profile_box");
        android.graphics.Bitmap card = Wz.asset(this, "ui/card_purple.webp", 1000);
        if (false && card != null) { android.graphics.drawable.BitmapDrawable bd = new android.graphics.drawable.BitmapDrawable(getResources(), card); bd.setFilterBitmap(true); bd.setAlpha(230); box.setBackground(bd); }
        box.setPadding(dp(26), dp(18), dp(26), dp(18)); box.setBackground(null);
        root.addView(box, new FrameLayout.LayoutParams(dp(340), -2, Gravity.CENTER));
        setContentView(root);
        render();
    }

    private TextView glossy(String label, boolean on, int tagRes, String tag) {
        TextView v = Wz.text(this, label, 17, on ? 0xFF3A2200 : 0xFF5A4A2A); v.setTag(tag); v.setGravity(Gravity.CENTER); v.setShadowLayer(0, 0, 0, 0);
        v.setBackground(on ? Wz.button(this, 0xFFFFD34D, 0xFFF2A81D, 0xFFB86A0A, 16) : Wz.button(this, 0xFFB7A66E, 0xFF8C7A48, 0xFF5E5030, 16));
        v.setAlpha(on ? 1f : 0.75f); v.setPadding(dp(12), dp(8), dp(12), dp(10)); return v;
    }
    private TextView purple(String label, String tag, Runnable r) {
        TextView v = Wz.text(this, label, 17, Color.WHITE); v.setTag(tag); v.setGravity(Gravity.CENTER); v.setShadowLayer(0, 0, 0, 0);
        v.setBackground(Wz.button(this, Wz.PURPLE, Wz.PURPLE_D, 0xFF241060, 16)); v.setPadding(dp(12), dp(8), dp(12), dp(10));
        v.setClickable(true); v.setOnClickListener(x -> r.run()); return v;
    }
    private LinearLayout.LayoutParams gap(int topDp, int heightDp) { LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-1, heightDp == 0 ? -2 : dp(heightDp)); l.topMargin = dp(topDp); return l; }
    /** Full-width pill: gold for the main action, purple for the second one. Same height and corner radius for both. */
    private TextView cta(String label, String tag, boolean gold, Runnable r) {
        TextView v = Wz.text(this, label, 17, gold ? 0xFF3A2200 : Color.WHITE); v.setTag(tag); v.setGravity(Gravity.CENTER); v.setShadowLayer(0, 0, 0, 0); v.setSingleLine(true);
        v.setBackground(gold ? Wz.button(this, 0xFFFFD34D, 0xFFF2A81D, 0xFFB86A0A, 24) : Wz.button(this, Wz.PURPLE, Wz.PURPLE_D, 0xFF241060, 24));
        v.setPadding(dp(12), 0, dp(12), dp(3)); v.setClickable(true); v.setOnClickListener(x -> r.run()); return v;
    }
    private LinearLayout.LayoutParams row() { LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-1, -2); l.topMargin = dp(10); return l; }
    private EditText field(String hint, String tag, boolean pw) {
        EditText e = new EditText(this); e.setHint(hint); e.setTag(tag); e.setSingleLine(true); e.setTextColor(Color.WHITE); e.setHintTextColor(0xFFB9B2E0); e.setTextSize(16);
        e.setInputType(pw ? (InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD) : (InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS));
        e.setBackground(Wz.panel(this, 0xCC0C1446, 0xFF6A5BD8, 12)); e.setPadding(dp(12), dp(8), dp(12), dp(8)); e.setLayoutDirection(View.LAYOUT_DIRECTION_LTR); e.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
        e.setOnFocusChangeListener((v, f) -> { if (v.getTag(R.id.profile_bad) == null) v.setBackground(Wz.panel(this, 0xCC0C1446, f ? 0xFFFFD34D : 0xFF6A5BD8, 12)); });   // focus: gold edge
        e.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence a, int b, int c, int d) {}
            public void onTextChanged(CharSequence a, int b, int c, int d) {}
            public void afterTextChanged(android.text.Editable a) { if (e.getTag(R.id.profile_bad) != null) { e.setTag(R.id.profile_bad, null); e.setBackground(Wz.panel(ProfileActivity.this, 0xCC0C1446, 0xFFFFD34D, 12)); } }   // typing clears the error edge
        });
        return e;
    }

    private void render() {
        box.removeAllViews(); busy(false);
        if (Session.hasAccount(this) && !accountView) { startActivity(new android.content.Intent(this, StatsActivity.class)); finish(); return; }
        if (Session.hasAccount(this)) {
            TextView h = Wz.text(this, getString(R.string.profile_signed_in), 22, 0xFFFFE27A); h.setTag("profile_state"); h.setGravity(Gravity.CENTER); box.addView(h);
            TextView id = Wz.text(this, getString(R.string.profile_id, Session.accountId(this)), 14, Color.WHITE); id.setTag("profile_id"); id.setGravity(Gravity.CENTER); id.setSingleLine(false);
            box.addView(id, row());
            addVerifyBlock();
            addDeleteButton();
            return;
        }
        if (mode == MENU) {
            box.setPadding(dp(8), dp(8), dp(8), dp(8));
            TextView h = Wz.text(this, getString(R.string.profile_guest), 26, 0xFFFFE27A); h.setTag("profile_state"); h.setGravity(Gravity.CENTER); box.addView(h);
            TextView n = Wz.text(this, getString(R.string.profile_guest_note), 14, 0xFFEAE6FF); n.setGravity(Gravity.CENTER); n.setSingleLine(false); box.addView(n, gap(6, 0));
            TextView si = cta(getString(R.string.profile_sign_in), "profile_signin", true, () -> { mode = SIGN_IN; render(); }); box.addView(si, gap(22, 48));
            TextView cr = cta(getString(R.string.profile_create), "profile_create", false, () -> { mode = CREATE; render(); }); box.addView(cr, gap(12, 48));
            LinearLayout or = new LinearLayout(this); or.setGravity(Gravity.CENTER_VERTICAL);
            View l1 = new View(this), l2 = new View(this); l1.setBackgroundColor(0x66FFFFFF); l2.setBackgroundColor(0x66FFFFFF);
            TextView ot = Wz.text(this, getString(R.string.profile_or), 13, 0xFFD6CCFF); ot.setShadowLayer(0, 0, 0, 0);
            or.addView(l1, new LinearLayout.LayoutParams(0, Math.max(1, dp(1)), 1f)); or.addView(ot, new LinearLayout.LayoutParams(-2, -2)); ((LinearLayout.LayoutParams) ot.getLayoutParams()).setMargins(dp(12), 0, dp(12), 0);
            or.addView(l2, new LinearLayout.LayoutParams(0, Math.max(1, dp(1)), 1f)); box.addView(or, gap(14, 0));
            boolean g = CloudConfig.googleConfigured();
            TextView gb = Wz.text(this, getString(R.string.profile_google), 16, 0xFF3C4043); gb.setTag("profile_google"); gb.setGravity(Gravity.CENTER_VERTICAL | Gravity.CENTER_HORIZONTAL); gb.setShadowLayer(0, 0, 0, 0); gb.setSingleLine(true);
            android.graphics.drawable.GradientDrawable gbg = new android.graphics.drawable.GradientDrawable(); gbg.setColor(0xFFFFFFFF); gbg.setCornerRadius(dp(24)); gbg.setStroke(dp(1), 0xFFDADCE0); gb.setBackground(gbg);
            gb.setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ic_google_g, 0, 0, 0); gb.setCompoundDrawablePadding(dp(10)); gb.setPadding(dp(18), 0, dp(18), 0);
            gb.setAlpha(g ? 1f : 0.7f); gb.setClickable(true);
            gb.setOnClickListener(x -> { if (g) startGoogle(); else Toast.makeText(this, getString(R.string.profile_google_na), Toast.LENGTH_SHORT).show(); });
            if (!g) { box.removeView(or); return; }   // Google sign-in stays hidden until the Android client is registered (see CloudConfig)
            box.addView(gb, gap(14, 48));
            if (!g) { TextView na = Wz.text(this, getString(R.string.profile_google_na), 12, 0xFFD6CCFF); na.setGravity(Gravity.CENTER); na.setTag("profile_google_na"); box.addView(na, gap(6, 0)); }
            return;
        }
        if (mode == FORGOT || mode == RESET) { renderReset(); return; }
        boolean create = mode == CREATE;
        TextView h = Wz.text(this, getString(create ? R.string.profile_create : R.string.profile_sign_in), 20, 0xFFFFE27A); h.setGravity(Gravity.CENTER); box.addView(h);
        emailEt = field(getString(R.string.profile_email), "profile_email", false); box.addView(emailEt, row());
        passEt = field(getString(R.string.profile_password), "profile_password", true); box.addView(passEt, row());
        TextView showPw = Wz.text(this, getString(R.string.profile_show_pw), 12, 0xFFD6CCFF); showPw.setTag("profile_show_pw"); showPw.setShadowLayer(0, 0, 0, 0); showPw.setPadding(dp(6), dp(6), dp(6), dp(2)); showPw.setClickable(true);
        showPw.setOnClickListener(x -> { boolean hid = passEt.getTransformationMethod() instanceof android.text.method.PasswordTransformationMethod; passEt.setTransformationMethod(hid ? null : android.text.method.PasswordTransformationMethod.getInstance()); passEt.setSelection(passEt.length()); showPw.setText(getString(hid ? R.string.profile_hide_pw : R.string.profile_show_pw)); showPw.announceForAccessibility(getString(hid ? R.string.profile_pw_shown : R.string.profile_pw_hidden)); });
        showPw.setContentDescription(getString(R.string.profile_show_pw)); showPw.setAccessibilityDelegate(new View.AccessibilityDelegate() { @Override public void onInitializeAccessibilityNodeInfo(View h, android.view.accessibility.AccessibilityNodeInfo i) { super.onInitializeAccessibilityNodeInfo(h, i); i.setClassName("android.widget.Button"); i.setContentDescription(((TextView) h).getText()); } });
        box.addView(showPw, gap(2, 0));
        errTv = Wz.text(this, "", 13, 0xFFFFB3B3); errTv.setTag("profile_error"); errTv.setGravity(Gravity.CENTER); box.addView(errTv, row());
        submitTv = glossy(getString(create ? R.string.profile_submit_create : R.string.profile_submit_in), true, 0, "profile_submit"); submitTv.setClickable(true);
        submitTv.setOnClickListener(x -> submit(create)); box.addView(submitTv, row());
        if (!create) addMailButton(getString(R.string.profile_forgot), "profile_forgot", () -> { mode = FORGOT; codeSent = false; render(); });
        if (create) { TextView u = Wz.text(this, getString(R.string.profile_unverified), 11, 0xFFD6CCFF); u.setGravity(Gravity.CENTER); u.setTag("profile_unverified"); box.addView(u, row()); }
        box.addView(purple(getString(R.string.profile_cancel), "profile_back_menu", () -> { mode = MENU; render(); }), row());
    }

    /** A mail button: drawn faded and not clickable-through until the server reports that it can send mail. */
    private void addMailButton(String label, String tag, Runnable r) {
        fetchMailStatus();
        boolean on = Boolean.TRUE.equals(mailOk);
        TextView b = glossy(label, on, 0, tag); b.setClickable(true);
        b.setOnClickListener(x -> { if (Boolean.TRUE.equals(mailOk)) r.run(); else Toast.makeText(this, getString(R.string.profile_mail_na), Toast.LENGTH_SHORT).show(); });
        box.addView(b, row());
        if (!on) { TextView na = Wz.text(this, getString(R.string.profile_mail_na), 11, 0xFFD6CCFF); na.setGravity(Gravity.CENTER); na.setTag(tag + "_na"); box.addView(na); }
    }
    private boolean mailAsked = false;
    private void fetchMailStatus() {
        if (mailAsked) return; mailAsked = true;
        CloudAuth.call(this, "GET", "/acct/mail/status", null, false, false, (ok, err, r) -> {
            boolean was = Boolean.TRUE.equals(mailOk); mailOk = ok && r != null && r.optBoolean("available"); if (mailOk != was) render();
        });
    }
    private int mailErrRes(String err) {
        return ("no_account".equals(err) ? R.string.profile_err_noacct : "bad_code".equals(err) ? R.string.profile_err_code : "rate_limited".equals(err) ? R.string.profile_err_rate : "bad_password".equals(err) ? R.string.profile_err_pw
            : "bad_email".equals(err) ? R.string.profile_err_email : "mail_unavailable".equals(err) ? R.string.profile_mail_na : "mail_failed".equals(err) ? R.string.profile_err_mailfail : R.string.profile_err_net);
    }
    private void renderReset() {
        TextView h = Wz.text(this, getString(R.string.profile_forgot_title), 20, 0xFFFFE27A); h.setGravity(Gravity.CENTER); box.addView(h);
        emailEt = field(getString(R.string.profile_email), "profile_email", false); box.addView(emailEt, row());
        errTv = Wz.text(this, "", 13, 0xFFFFB3B3); errTv.setTag("profile_error"); errTv.setGravity(Gravity.CENTER);
        if (codeSent) {
            codeEt = field(getString(R.string.profile_code), "profile_code", false); box.addView(codeEt, row());
            passEt = field(getString(R.string.profile_new_password), "profile_password", true); box.addView(passEt, row());
            box.addView(errTv, row());
            TextView ok = glossy(getString(R.string.profile_reset_do), true, 0, "profile_reset_do"); ok.setClickable(true);
            ok.setOnClickListener(x -> {
                if (busy) return;
                String e = emailEt.getText().toString().trim(), c = codeEt.getText().toString().trim(), p = passEt.getText().toString();
                if (!c.matches("\\d{6}")) { fail(getString(R.string.profile_err_code), codeEt); return; }
                if (p.length() < 8 || p.length() > 128) { fail(getString(R.string.profile_err_pw), passEt); return; }
                busy(true); errTv.setTextColor(0xFFFFE27A); errTv.setText("");
                try {
                    org.json.JSONObject o = new org.json.JSONObject(); o.put("email", e); o.put("code", c); o.put("password", p);
                    CloudAuth.call(this, "POST", "/acct/email/reset", o, false, true, (done, err, r) -> {
                        busy(false);
                        if (done) { signedIn(); } else fail(getString(mailErrRes(err)), "bad_code".equals(err) ? codeEt : "bad_password".equals(err) ? passEt : null);
                    });
                } catch (org.json.JSONException ex) { busy(false); }
            });
            box.addView(ok, row());
        } else {
            box.addView(errTv, row());
            TextView send = glossy(getString(R.string.profile_send_code), Boolean.TRUE.equals(mailOk), 0, "profile_send_code"); send.setClickable(true);
            send.setOnClickListener(x -> {
                if (busy) return;
                if (!Boolean.TRUE.equals(mailOk)) { fail(getString(R.string.profile_mail_na), null); return; }
                String e = emailEt.getText().toString().trim();
                if (!e.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]{2,}$")) { fail(getString(R.string.profile_err_email), emailEt); return; }
                busy(true); errTv.setTextColor(0xFFFFE27A); errTv.setText("");
                try {
                    org.json.JSONObject o = new org.json.JSONObject(); o.put("email", e);
                    CloudAuth.call(this, "POST", "/acct/email/reset/send", o, false, false, (done, err, r) -> {
                        busy(false);
                        if (done) { codeSent = true; String keep = e; render(); emailEt.setText(keep); errTv.setTextColor(0xFFFFE27A); errTv.setText(R.string.profile_code_sent); } else fail(getString(mailErrRes(err)), ("bad_email".equals(err) || "no_account".equals(err)) ? emailEt : null);
                    });
                } catch (org.json.JSONException ex) { busy(false); }
            });
            box.addView(send, row());
            fetchMailStatus();
        }
        box.addView(purple(getString(R.string.profile_cancel), "profile_back_menu", () -> { mode = SIGN_IN; codeSent = false; render(); }), row());
    }
    /** Account deletion (store policy). A confirm dialog first; the server removes the account and its data, then this phone forgets the sign-in. */
    private void addDeleteButton() {
        TextView d = Wz.text(this, getString(R.string.profile_delete), 15, Color.WHITE); d.setTag("profile_delete"); d.setGravity(Gravity.CENTER); d.setShadowLayer(0, 0, 0, 0); d.setSingleLine(true);
        d.setBackground(Wz.button(this, 0xFFE05A5A, 0xFFB3262F, 0xFF4A0A12, 22)); d.setPadding(dp(12), 0, dp(12), dp(3)); d.setClickable(true);
        d.setOnClickListener(x -> Overlay.show(this, getString(R.string.profile_delete_title), getString(R.string.profile_delete_body), R.string.profile_delete_do, this::deleteAccountNow, R.string.not_now, null));
        box.addView(d, gap(26, 44));
    }
    private void deleteAccountNow() {
        if (busy) return; busy(true);
        try {
            org.json.JSONObject o = new org.json.JSONObject(); o.put("confirm", "DELETE");
            CloudAuth.call(this, "POST", "/acct/delete", o, true, false, (ok, err, r) -> {
                busy(false);
                if (ok) { Session.logout(this); Toast.makeText(this, R.string.profile_delete_done, Toast.LENGTH_LONG).show(); finish(); }
                else Toast.makeText(this, R.string.profile_delete_failed, Toast.LENGTH_LONG).show();
            });
        } catch (org.json.JSONException ex) { busy(false); }
    }

    /** Signed-in: email state, and a Verify email step for accounts that registered with an email. */
    private void addVerifyBlock() {
        if (verified == null) {
            CloudAuth.call(this, "GET", "/acct/email/status", null, true, false, (ok, err, r) -> {
                if (!ok || r == null) { verified = Boolean.FALSE; verifyEmail = ""; }
                else { verified = r.optBoolean("verified"); verifyEmail = r.optString("email", ""); if ("null".equals(verifyEmail)) verifyEmail = ""; }
                render();
            });
            return;
        }
        if (verifyEmail == null || verifyEmail.isEmpty()) return;   // Google or recovery-code account: no email to verify here
        TextView st = Wz.text(this, getString(verified ? R.string.profile_verified : R.string.profile_not_verified, verifyEmail), 13, Color.WHITE); st.setTag("profile_verify_state"); st.setGravity(Gravity.CENTER); st.setSingleLine(false); box.addView(st, row());
        if (verified) return;
        fetchMailStatus();
        errTv = Wz.text(this, "", 13, 0xFFFFB3B3); errTv.setTag("profile_error"); errTv.setGravity(Gravity.CENTER);
        if (codeSent) {
            codeEt = field(getString(R.string.profile_code), "profile_code", false); box.addView(codeEt, row()); box.addView(errTv, row());
            TextView ok = glossy(getString(R.string.profile_verify_do), true, 0, "profile_verify_do"); ok.setClickable(true);
            ok.setOnClickListener(x -> {
                if (busy) return;
                String c = codeEt.getText().toString().trim();
                if (!c.matches("\\d{6}")) { errTv.setText(R.string.profile_err_code); return; }
                busy(true); errTv.setText("");
                try {
                    org.json.JSONObject o = new org.json.JSONObject(); o.put("code", c);
                    CloudAuth.call(this, "POST", "/acct/email/verify", o, true, false, (done, err, r) -> {
                        busy(false);
                        if (done) { verified = Boolean.TRUE; codeSent = false; render(); } else errTv.setText(getString(mailErrRes(err)));
                    });
                } catch (org.json.JSONException ex) { busy(false); }
            });
            box.addView(ok, row());
        } else {
            addMailButton(getString(R.string.profile_verify_send), "profile_verify_send", () -> {
                if (busy) return; busy(true);
                CloudAuth.call(this, "POST", "/acct/email/verify/send", null, true, false, (done, err, r) -> {
                    busy(false);
                    if (done) { codeSent = true; render(); if (errTv != null) errTv.setText(R.string.profile_code_sent); } else Toast.makeText(this, getString(mailErrRes(err)), Toast.LENGTH_LONG).show();
                });
            });
        }
    }

    private static final int RC_GOOGLE = 4711;
    private void startGoogle() {
        if (busy) return;
        try {
            com.google.android.gms.auth.api.signin.GoogleSignInOptions gso = new com.google.android.gms.auth.api.signin.GoogleSignInOptions.Builder(com.google.android.gms.auth.api.signin.GoogleSignInOptions.DEFAULT_SIGN_IN)
                .requestIdToken(CloudConfig.GOOGLE_WEB_CLIENT_ID).requestEmail().build();
            com.google.android.gms.auth.api.signin.GoogleSignInClient c = com.google.android.gms.auth.api.signin.GoogleSignIn.getClient(this, gso);
            busyLabel = R.string.busy_signin; busy(true);
            c.signOut().addOnCompleteListener(t -> startActivityForResult(c.getSignInIntent(), RC_GOOGLE));   // always shows the account picker
        } catch (RuntimeException e) { busy(false); Toast.makeText(this, getString(R.string.profile_google_fail, "x"), Toast.LENGTH_LONG).show(); }
    }

    @Override protected void onActivityResult(int req, int res, android.content.Intent data) {
        super.onActivityResult(req, res, data);
        if (req != RC_GOOGLE) return;
        busy(false);
        try {
            com.google.android.gms.auth.api.signin.GoogleSignInAccount acc = com.google.android.gms.auth.api.signin.GoogleSignIn.getSignedInAccountFromIntent(data).getResult(com.google.android.gms.common.api.ApiException.class);
            String tok = acc.getIdToken();
            if (tok == null) { Toast.makeText(this, getString(R.string.profile_google_fail, "no token"), Toast.LENGTH_LONG).show(); return; }
            busyLabel = R.string.busy_signin; busy(true);
            CloudAuth.google(this, tok, (ok, err) -> {
                busy(false);
                if (ok) { signedIn(); }
                else Toast.makeText(this, getString(R.string.profile_google_fail, String.valueOf(err)), Toast.LENGTH_LONG).show();
            });
        } catch (com.google.android.gms.common.api.ApiException e) {
            if (e.getStatusCode() != 12501) Toast.makeText(this, getString(R.string.profile_google_fail, "code " + e.getStatusCode()), Toast.LENGTH_LONG).show();   // 12501 = the player closed the picker
        } catch (RuntimeException e) { Toast.makeText(this, getString(R.string.profile_google_fail, "error"), Toast.LENGTH_LONG).show(); }
    }

    /** Shows an error tied to a field: red edge, live-region text a screen reader announces, and the field's description carries the message. */
    private void fail(CharSequence msg, EditText f) {
        errTv.setTextColor(0xFFFFB3B3); errTv.setText("⚠ " + msg); errTv.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_ASSERTIVE);
        if (f != null) { markBad(f); f.setContentDescription(f.getHint() + ", " + msg); f.setError(null); f.announceForAccessibility(msg); }
    }
    /** Error state on one field: red edge until the player types again. */
    private void markBad(EditText e) { e.setTag(R.id.profile_bad, Boolean.TRUE); e.setBackground(Wz.panel(this, 0xCC3A0C1E, 0xFFFF6B6B, 12)); e.requestFocus(); }

    private void submit(boolean create) {
        if (busy) return;
        String e = emailEt.getText().toString().trim(), p = passEt.getText().toString();
        if (!e.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]{2,}$")) { fail(getString(R.string.profile_err_email), emailEt); return; }
        if (p.length() < 8 || p.length() > 128) { fail(getString(R.string.profile_err_pw), passEt); return; }
        busyLabel = create ? R.string.busy_create : R.string.busy_signin; busy(true); errTv.setTextColor(0xFFFFE27A); errTv.setText(""); if (submitTv != null) { submitTv.setAlpha(.5f); submitTv.setEnabled(false); }   // loading state: dimmed, not tappable, message in gold
        CloudAuth.email(this, create, e, p, (ok, err) -> {
            busy(false); errTv.setTextColor(0xFFFF9A9A); if (submitTv != null) { submitTv.setAlpha(1f); submitTv.setEnabled(true); }
            if (ok) { signedIn(); return; }
            int m = "bad_login".equals(err) ? R.string.profile_err_login : "email_taken".equals(err) ? R.string.profile_err_taken : "bad_email".equals(err) ? R.string.profile_err_email
                : "bad_password".equals(err) ? R.string.profile_err_pw : "rate_limited".equals(err) ? R.string.profile_err_rate : R.string.profile_err_net;
            fail(getString(m), m == R.string.profile_err_login ? passEt : (m == R.string.profile_err_taken || m == R.string.profile_err_email) ? emailEt : null);
        });
    }

    @Override public void finish() { super.finish(); overridePendingTransition(R.anim.page_back_in, R.anim.page_out); }
}
