package com.aftermove.game;

import android.app.Activity;
import android.content.res.AssetManager;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.util.Log;
import java.util.LinkedHashMap;
import java.util.Map;
import androidx.fragment.app.FragmentActivity;
import androidx.fragment.app.FragmentContainerView;
import org.godotengine.godot.Godot;
import org.godotengine.godot.GodotFragment;
import org.godotengine.godot.GodotHost;
import org.godotengine.godot.plugin.GodotPlugin;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Waimzel Play screen: hosts an embedded Godot scene (dragon flying forward at constant speed) plus a Java virtual joystick that steers it. Back returns to the Java menu. */
public class DragonGameActivity extends FragmentActivity implements GodotHost {
    private GodotFragment fragment;
    private HostBridge bridge;
        private float dx = 0, dy = 0;
    private static final String TAG = "WaimzelDragon";
    private TextView statusView;
    private final Map<Character, String> lines = new LinkedHashMap<>();

    /** Shows the newest line for each numbered step (keyed by its first character) and logs it. */
    private void status(String line) {
        Log.i(TAG, line);
        runOnUiThread(() -> {
            lines.put(line.charAt(0), line);
            StringBuilder sb = new StringBuilder();
            for (String l : lines.values()) sb.append(l).append('\n');
            if (statusView != null) statusView.setText(sb.toString());
        });
    }

    /** Godot supports one engine per process. If this process already started one (for example Android Studio "Apply Changes" kept the old process), end it so the next Play gets a clean process. */
    private static boolean engineStarted = false;
    private TextView loading;
    private void hideLoading() { runOnUiThread(() -> { if (loading != null) { loading.animate().alpha(0f).setDuration(250).withEndAction(() -> loading.setVisibility(View.GONE)).start(); } }); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (engineStarted) {
            Log.e(TAG, "Godot already started in this process; closing it. Press Play again.");
            android.widget.Toast.makeText(this, "Old Godot process closed. Press Play again.", android.widget.Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        engineStarted = true;
        status("1. DragonGameActivity started (Play worked). ABI: " + android.os.Build.SUPPORTED_ABIS[0] + ", GLES: 0x" + Integer.toHexString(
            ((android.app.ActivityManager) getSystemService(ACTIVITY_SERVICE)).getDeviceConfigurationInfo().reqGlEsVersion));
        watchdog();
        new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(this::hideLoading, 12000);
        FrameLayout root = new FrameLayout(this);
        FragmentContainerView c = new FragmentContainerView(this); c.setId(View.generateViewId());
        root.addView(c, new FrameLayout.LayoutParams(-1, -1));
        setContentView(root);
        fragment = new GodotFragment();
        getSupportFragmentManager().beginTransaction().replace(c.getId(), fragment).commitNowAllowingStateLoss();
        // Waimzel loading screen above the Godot view (the Godot boot logo is turned off in project.godot); removed when the Godot main loop starts
        loading = new TextView(this); loading.setText(R.string.app_name); loading.setGravity(Gravity.CENTER); loading.setTextColor(0xFFFFE27A); loading.setTextSize(40);
        loading.setTypeface(android.graphics.Typeface.DEFAULT_BOLD); loading.setBackgroundColor(0xFF170D29);
        root.addView(loading, new FrameLayout.LayoutParams(-1, -1));
        JoystickView joy = new JoystickView(this);
        joy.setListener((x, y) -> { dx = x; dy = y; status(String.format("6. Joystick sent to Godot x=%.2f y=%.2f", x, y)); send(); });
        FrameLayout.LayoutParams jp = new FrameLayout.LayoutParams(Wz.dp(this, 150), Wz.dp(this, 150), Gravity.BOTTOM | Gravity.START); jp.setMargins(Wz.dp(this, 24), 0, 0, Wz.dp(this, 24));
        root.addView(joy, jp);
        statusView = new TextView(this);
        statusView.setTextColor(Color.WHITE); statusView.setBackgroundColor(0x99000000); statusView.setTextSize(12); statusView.setPadding(12, 8, 12, 8);
        statusView.setText("1. Starting...");
        FrameLayout.LayoutParams sp = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.START); sp.setMargins(20, 20, 0, 0);
        root.addView(statusView, sp);
        Button back = new Button(this); back.setText(R.string.dragon_back);
        back.setOnClickListener(v -> finish());
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.END); lp.setMargins(20, 20, 20, 20);
        root.addView(back, lp);
    }

    private void send() { if (bridge != null) bridge.move(dx, dy); }

    @Override public Activity getActivity() { return this; }
    @Override public Godot getGodot() { return fragment != null ? fragment.getGodot() : null; }
    /** The Godot project is loose files in assets/ (like a Godot-exported APK), so no arguments are needed. */
    @Override public List<String> getCommandLine() { return Collections.emptyList(); }

    /** If Godot setup (step 2) has not reported within 5 s, show the native Godot log lines so the reason is visible. */
    private void watchdog() {
        new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> {
            if (lines.containsKey('2')) return;
            status("X. Godot setup did not finish in 5 s. First errors of this process:");
            new Thread(() -> {
                StringBuilder sb = new StringBuilder();
                try {
                    Process pr = Runtime.getRuntime().exec(new String[]{"logcat", "-d", "--pid=" + android.os.Process.myPid(), "-t", "4000"});
                    java.io.BufferedReader r = new java.io.BufferedReader(new java.io.InputStreamReader(pr.getInputStream()));
                    String l; java.util.LinkedHashSet<String> first = new java.util.LinkedHashSet<>();
                    // first distinct warning/error lines of this process (the first error is the cause; later ones repeat)
                    while ((l = r.readLine()) != null && first.size() < 12) {
                        String lc = l.toLowerCase();
                        boolean bad = l.contains(" E ") || l.contains(" W ") || l.contains(" F ") || lc.contains("fatal");
                        if (!bad) continue;
                        int i = l.indexOf(": "); String msg = i > 0 ? l.substring(i + 2) : l;
                        if (msg.length() > 140) msg = msg.substring(0, 140);
                        first.add(msg);
                    }
                    for (String k : first) { sb.append(k).append('\n'); Log.e(TAG, "native: " + k); }
                } catch (Exception e) { sb.append("logcat read failed: ").append(e); }
                final String out = sb.toString();
                runOnUiThread(() -> { if (statusView != null) statusView.append("\n" + out); });
            }).start();
        }, 5000);
    }
    @Override public Set<GodotPlugin> getHostPlugins(Godot godot) {
        bridge = new HostBridge(godot, this::status);
        return Collections.singleton(bridge);
    }
    @Override public void onGodotSetupCompleted() { status("2. Godot engine setup completed (project: loose assets, no command line)"); }
    @Override public void onGodotMainLoopStarted() { status("3. Godot main loop started (PCK loaded)"); hideLoading(); }
    /** Only one Godot engine per process is supported, so end this process when the screen closes: the next Play starts a clean engine. */
    @Override protected void onDestroy() { super.onDestroy(); if (isFinishing()) android.os.Process.killProcess(android.os.Process.myPid()); }
    @Override public void onGodotForceQuit(Godot g) { finish(); }
    @Override public boolean onGodotForceQuit(int id) { finish(); return true; }
}
