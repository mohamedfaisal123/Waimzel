# AFTERMOVE + INK WAR (Android, Java + XML)

Status: partial review build v0.6. Never run on a real phone or emulator. Rules, screens and the Bluetooth protocol are tested on a JVM with software renders (35 tests).

## What is in it
- Game hub (AFTERMOVE, INK WAR, 10 locked placeholders). English and Arabic by phone language. Wordless 2D icon UI.
- AFTERMOVE: 9x9 board, 2 to 4 runners, 10 board layouts, echo rule (a move repeats two own turns later), first to 4 beacons.
- INK WAR: 7x7, 2 to 4 players. Each round everyone draws one wall (visible, in turn), then all runners auto-run 3 steps to the nearest star. First to 3. This differs from the original secret simultaneous concept.
- Seats: any mix of people and computers (Easy, Medium, Hard) on one phone. Computer strength is measured by simulation only.
- Local points (provisional, editable on the phone, no server): beat Easy/Medium/Hard alone +1/+4/+10 (30 a day), lose to Medium/Hard -1/-2, phone vs phone +5 (30 a day) / -3, boards 40 points (first 3 free), colour skins 60 (6 skins).
- Bluetooth (RFCOMM): 2 phones only, host and join. Tested only with an in-memory fake link. Unverified on devices.

## Not built
Online play, ads and ad rewards, Bluetooth for 3 to 4 phones or computer seats over Bluetooth, INK WAR board variants, 10 skins.

## Layout
`Game.java` AFTERMOVE rules and AI. `InkGame.java` INK WAR rules and AI. `BoardView`, `InkUi`, `HudView`, `LegendView`: drawing. `HubActivity`, `SetupActivity`, `GameActivity`, `InkActivity`: screens. `net/`: Transport, BluetoothTransport, FakeTransport, MatchLink, InkLink. `Points.java`: local points and shop. `Engine.java` is the old 7x7 engine kept only for the Python cross-check test.
Design for online play was written separately and is not in this repo.

## Build
See RUN_AR.md. This GitHub copy has no `gradle-wrapper.jar`, `gradlew` or `gradlew.bat` (binary files could not be uploaded through the web editor). Run `gradle wrapper --gradle-version 8.7` once, or use the source zip sent separately.
