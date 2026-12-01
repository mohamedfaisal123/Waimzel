# Hybrid playground v0.2 (test build)

Java lobby (`app/`) plus Godot gameplay (`godot/`). The lobby button "PLAYGROUND" opens `godot/playground.gd`: man and woman in the test area, one stick each (walk/turn/run) and 11 buttons each (Wave, Cheer, Victory, Silly, Dance, Angry, Hit, Dig, Gather, Sit, Jump).

Status: checked in the Godot engine with injected touch events. Not run on a real phone yet. Simulation renders only.

Not in this branch (on purpose):
- The Mixamo rigs with animation clips (`rig_M.glb`, `rig_W.glb`), shoes, decal and eye textures. Mixamo animations are not redistributed in source form.
- `game.pck` itself. Build it with the Godot export preset "pck" and copy to `app/src/main/assets/game.pck`.

`godot/characters/Man_final.glb` and `Woman_final.glb`: base body, Mixamo skeleton (no animation clips), eye decals and the approved hair. Hair: Quaternius Universal Base Characters Standard, CC0.

Test mode only: no payments, no real ads.
