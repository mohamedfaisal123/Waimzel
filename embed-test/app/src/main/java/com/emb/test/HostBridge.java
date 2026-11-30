package com.emb.test;

import org.godotengine.godot.Godot;
import org.godotengine.godot.plugin.GodotPlugin;
import org.godotengine.godot.plugin.SignalInfo;
import java.util.Collections;
import java.util.Set;

/** Java -> Godot bridge: the on-screen buttons call move(x, y), Godot receives signal move_dir(x, y). */
public class HostBridge extends GodotPlugin {
    public HostBridge(Godot godot) { super(godot); }
    @Override public String getPluginName() { return "HostBridge"; }
    @Override public Set<SignalInfo> getPluginSignals() {
        return Collections.singleton(new SignalInfo("move_dir", Float.class, Float.class));
    }
    public void move(float x, float y) { emitSignal("move_dir", x, y); }
}
