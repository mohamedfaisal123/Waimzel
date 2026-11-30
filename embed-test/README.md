# Embed test: Java host app + embedded Godot 4.7.2

Test only. Not Waimzel. Package `com.emb.test`, min Android 13 (API 33), arm64-v8a only.

A Java screen with a **Play** button opens a Java `GameActivity` that hosts a Godot scene
(rigged CC0 Quaternius dragon). The dragon always flies forward at a fixed speed. A Java
virtual joystick steers it (left/right turns, up/down climbs and dives). **Back** returns to the Java screen.

How it is wired: `GodotFragment` from `org.godotengine:godot:4.7.2.stable` (Maven, downloaded by Gradle).
`HostBridge` (a `GodotPlugin`) sends the signal `move_dir(x, y)` to `godot/main.gd`.
The Godot project is packed as `app/src/main/assets/game.pck` (already included).

## Run from Android Studio
1. Android Studio Koala (2024.1.1) or newer. JDK 17 (the bundled one is fine).
2. File > Open > select the `embed-test` folder. Click **Trust Project**.
3. Wait for **Gradle Sync** (it downloads Gradle 8.7, Android SDK 35 if missing, and the Godot library, about 100 MB once).
4. Pick your phone in the device list, click **Run**.

## Rebuild the .pck after editing `godot/` (optional)
`godot --headless --path godot --import`
`godot --headless --path godot --export-pack Android ../app/src/main/assets/game.pck`
(Godot 4.7.2, Android export templates installed.)

Status: built with Gradle on a Linux box. Not yet run on a device.
