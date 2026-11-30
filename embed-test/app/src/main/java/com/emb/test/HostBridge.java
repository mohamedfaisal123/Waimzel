package com.emb.test;

import org.godotengine.godot.Godot;
import org.godotengine.godot.plugin.GodotPlugin;
import org.godotengine.godot.plugin.SignalInfo;
import org.godotengine.godot.plugin.UsedByGodot;
import java.util.Collections;
import java.util.Set;

/** Java <-> Godot bridge. Java -> Godot: move(x, y) emits signal move_dir(x, y).
 *  Godot -> Java: sceneReady() and signalAck(x, y) are called by main.gd so the screen can show each step worked. */
public class HostBridge extends GodotPlugin {
    public interface StatusSink { void status(String line); }
    private final StatusSink sink;

    public HostBridge(Godot godot, StatusSink sink) { super(godot); this.sink = sink; }
    @Override public String getPluginName() { return "HostBridge"; }
    @Override public Set<SignalInfo> getPluginSignals() {
        return Collections.singleton(new SignalInfo("move_dir", Float.class, Float.class));
    }
    public void move(float x, float y) { emitSignal("move_dir", x, y); }

    @UsedByGodot public void sceneReady() { sink.status("4. Godot scene script started and found HostBridge"); }
    @UsedByGodot public void signalAck(float x, float y) { sink.status(String.format("5. Godot received joystick signal x=%.2f y=%.2f", x, y)); }
}
