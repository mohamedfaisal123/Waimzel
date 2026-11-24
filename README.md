# AFTERMOVE (Android, Java + XML)

Two-runner puzzle duel on a tilted neon 7x7 board. Every move you make echoes: it repeats by itself at the start of your turn two turns later, and can shove your opponent.

Status: playable prototype v0.1. Rules engine and screens are tested on a JVM (see Tests). It has not been run on a real phone or emulator yet.

## Rules (as implemented)
- 7x7 board, 5 gold beacons at (1,1) (5,1) (1,5) (5,5) (3,3). Runner H (cyan) starts at (3,6), C (red) at (3,0). First to 3 beacons wins.
- On your turn choose a direction (up, down, left, right) and a distance 1 to 3 whose end tile is on the board, or pass.
- The move happens immediately. It also goes into your echo queue: it replays automatically at the start of your turn two turns later (slot 1 = next turn, slot 2 = the turn after). The dashed circles on the board show where each echo will land if nothing changes.
- A slide stops at the board edge or in front of the other runner. An echo that stops against the other runner shoves them one tile in the same direction (if that tile is on the board). A normal move never shoves.
- A beacon is collected when your own turn ends on it (so an echo that lands on a beacon counts at the end of that same turn).
- Added rule, not in the original concept: after 60 turns in total the higher score wins, equal score is a draw.
- Moves are limited to ones that end on the board (a small simplification versus the concept video).

## Project layout
- `Engine.java`: all rules and the computer player (pure Java, no Android classes).
- `GameView.java`: draws the tilted neon board, ghosts, animation and tap input.
- `GameActivity.java` / `MenuActivity.java`: flow, HUD, dialogs. Layouts are in `res/layout/*.xml`, texts in `res/values/strings.xml` (Arabic).
- `app/src/test`: JUnit tests. `tools/gen_trace.py` makes the Python reference trace they replay.

## Build and run
See RUN_AR.md (step by step, Arabic).

Note: this GitHub copy has no `gradle-wrapper.jar`, `gradlew` or `gradlew.bat` (binary and executable files could not be uploaded through the web editor). Opening it in Android Studio without the wrapper has not been tested. Run `gradle wrapper --gradle-version 8.7` once with Gradle 8.7 installed, or use the complete source zip that was sent separately.
