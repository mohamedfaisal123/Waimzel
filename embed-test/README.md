# Embed test: Java host app + embedded Godot 4.7.2

Test only. Not Waimzel. Package `com.emb.test`, min Android 13 (API 33), arm64-v8a only.

A Java screen with a **Play** button opens a Java `GameActivity` that hosts a Godot scene
(rigged CC0 Quaternius dragon). The dragon always flies forward at a fixed speed. A Java
virtual joystick steers it (left/right turns, up/down climbs and dives). **Back** returns to the Java screen.

How it is wired: `GodotFragment` from `org.godotengine:godot:4.7.2.stable` (Maven, downloaded by Gradle).
`HostBridge` (a `GodotPlugin`) sends the signal `move_dir(x, y)` to `godot/main.gd`.
The Godot project is included as loose files in `app/src/main/assets/` (the same layout a Godot-exported APK uses; already included).

## Run from Android Studio
1. Android Studio Koala (2024.1.1) or newer. JDK 17 (the bundled one is fine).
2. File > Open > select the `embed-test` folder. Click **Trust Project**.
3. Wait for **Gradle Sync** (it downloads Gradle 8.7, Android SDK 35 if missing, and the Godot library, about 100 MB once).
4. Pick your phone in the device list, click **Run**.

## Refresh the Godot files after editing `godot/` (optional)
Export an APK from the Godot 4.7.2 editor (Project > Export > Android), then copy the `assets/` folder from inside that APK (zip) into `app/src/main/assets/`, but not `dexopt/` and not `_cl_`.

ABIs in the debug build: arm64-v8a, armeabi-v7a, x86_64 (the Godot library also has x86). Renderer: OpenGL ES 3 (Compatibility), which any Android 7+ phone supports.

Status: built with Gradle on a Linux box. Not yet run on a device.
