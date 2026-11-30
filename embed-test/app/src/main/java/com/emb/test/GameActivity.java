package com.emb.test;

import android.app.Activity;
import android.content.res.AssetManager;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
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

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        try { packPath = copyPack(); } catch (Exception e) { throw new RuntimeException(e); }
        FrameLayout root = new FrameLayout(this);
        FragmentContainerView c = new FragmentContainerView(this); c.setId(View.generateViewId());
        root.addView(c, new FrameLayout.LayoutParams(-1, -1));
        setContentView(root);
        fragment = new GodotFragment();
        getSupportFragmentManager().beginTransaction().replace(c.getId(), fragment).commitNowAllowingStateLoss();
        JoystickView joy = new JoystickView(this);
        joy.setListener((x, y) -> { dx = x; dy = y; send(); });
        FrameLayout.LayoutParams jp = new FrameLayout.LayoutParams(420, 420, Gravity.BOTTOM | Gravity.START); jp.setMargins(60, 0, 0, 60);
        root.addView(joy, jp);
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
        bridge = new HostBridge(godot);
        return Collections.singleton(bridge);
    }
    @Override public void onGodotForceQuit(Godot g) { finish(); }
    @Override public boolean onGodotForceQuit(int id) { finish(); return true; }
}
