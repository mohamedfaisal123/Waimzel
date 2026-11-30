package com.emb.test;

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
import androidx.appcompat.app.AppCompatActivity;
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

/** Hosts an embedded Godot scene (dragon flying forward at constant speed) plus a Java virtual joystick that steers it. Back returns to the Java menu. */
public class GameActivity extends AppCompatActivity implements GodotHost {
    private GodotFragment fragment;
    private HostBridge bridge;
    private String packPath;
    private float dx = 0, dy = 0;
    private static final String TAG = "EmbTest";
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

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        try {
            packPath = copyPack();
            status("1. GameActivity started (Play worked). PCK copied: " + new File(packPath).length() + " bytes");
        } catch (Exception e) { Log.e(TAG, "PCK copy failed", e); throw new RuntimeException(e); }
        FrameLayout root = new FrameLayout(this);
        FragmentContainerView c = new FragmentContainerView(this); c.setId(View.generateViewId());
        root.addView(c, new FrameLayout.LayoutParams(-1, -1));
        setContentView(root);
        fragment = new GodotFragment();
        getSupportFragmentManager().beginTransaction().replace(c.getId(), fragment).commitNowAllowingStateLoss();
        JoystickView joy = new JoystickView(this);
        joy.setListener((x, y) -> { dx = x; dy = y; status(String.format("6. Joystick sent to Godot x=%.2f y=%.2f", x, y)); send(); });
        FrameLayout.LayoutParams jp = new FrameLayout.LayoutParams(420, 420, Gravity.BOTTOM | Gravity.START); jp.setMargins(60, 0, 0, 60);
        root.addView(joy, jp);
        statusView = new TextView(this);
        statusView.setTextColor(Color.WHITE); statusView.setBackgroundColor(0x99000000); statusView.setTextSize(12); statusView.setPadding(12, 8, 12, 8);
        statusView.setText("1. Starting...");
        FrameLayout.LayoutParams sp = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.START); sp.setMargins(20, 20, 0, 0);
        root.addView(statusView, sp);
        Button back = new Button(this); back.setText("Back");
        back.setOnClickListener(v -> finish());
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.END); lp.setMargins(20, 20, 20, 20);
        root.addView(back, lp);
    }

    private void send() { if (bridge != null) bridge.move(dx, dy); }

    private String copyPack() throws Exception {
        File out = new File(getFilesDir(), "game.pck");
        try (InputStream in = getAssets().open("game.pck"); FileOutputStream o = new FileOutputStream(out)) {
            byte[] buf = new byte[65536]; int n; while ((n = in.read(buf)) > 0) o.write(buf, 0, n);
        }
        return out.getAbsolutePath();
    }

    @Override public Activity getActivity() { return this; }
    @Override public Godot getGodot() { return fragment != null ? fragment.getGodot() : null; }
    @Override public List<String> getCommandLine() { return Arrays.asList("--main-pack", packPath); }
    @Override public Set<GodotPlugin> getHostPlugins(Godot godot) {
        bridge = new HostBridge(godot, this::status);
        return Collections.singleton(bridge);
    }
    @Override public void onGodotSetupCompleted() { status("2. Godot engine setup completed (pck: --main-pack)"); }
    @Override public void onGodotMainLoopStarted() { status("3. Godot main loop started (PCK loaded)"); }
    @Override public void onGodotForceQuit(Godot g) { finish(); }
    @Override public boolean onGodotForceQuit(int id) { finish(); return true; }
}
