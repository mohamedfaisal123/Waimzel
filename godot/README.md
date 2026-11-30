# Godot part of Play (dragon scene)
Godot 4.7.2 project. The Android app ships it as loose files in app/src/main/assets/ (project.binary, .godot/, remaps), the same layout a Godot-exported APK uses.
To refresh after editing: export an APK from the Godot 4.7.2 editor (Project > Export > Android), copy the assets/ folder from inside that APK into app/src/main/assets/ (not dexopt/ and not _cl_).
Java side: DragonGameActivity (own process :godot), JoystickView, HostBridge. Switch: GodotPlay.ENABLED.
