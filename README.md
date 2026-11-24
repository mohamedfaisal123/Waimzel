# AFTERMOVE + WALL WAR / حرب الحيط (Android, Java + XML)

Status: partial review build v0.8. Never run on a real phone or emulator. Rules, screens and the Bluetooth protocol are tested on a JVM with software renders (46 tests).

## What is in it
- Game hub (AFTERMOVE, WALL WAR, 10 locked placeholders). English and Arabic by phone language. Wordless 2D icon UI.
- AFTERMOVE: 9x9 board, 2 to 4 runners, 10 board layouts, echo rule (a move repeats two own turns later), first to 4 beacons.
- WALL WAR (Arabic name حرب الحيط; class names in the code still say Ink): 7x7, 2 to 4 players, race to the centre tile. 2 players start top-middle and bottom-middle, 3 to 4 in corners. Each turn: one step up/down/left/right, or place one wall (2 tile edges) from a budget of 6 walls. Move priority, (jump only when no ordinary move exists): a plain step if any is possible; only if none, a straight jump over the runner(s) in front; only if none, a diagonal step. Two runners never share a tile. A wall may not cut anyone off from the centre, may not reuse an edge, and (provisional reading of the user's "interlocking places") may not cross another wall at its middle point. Walls are placed in build mode: the wall button shows a dot in the mover's colour at every legal spot, tap a dot, then the check button. Wall length 2, budget 6 and the 120-turn limit (nearest to the centre wins) are provisional defaults.
- Seats: any mix of people and computers (Easy, Medium, Hard) on one phone. Computer strength is measured by simulation only.
- Local points (provisional, editable on the phone, no server): beat Easy/Medium/Hard alone +1/+4/+10 (30 a day), lose to Medium/Hard -1/-2, phone vs phone +5 (30 a day) / -3, boards 40 points (first 3 free), colour skins 60 (10 skins).
- Bluetooth (RFCOMM): 2 phones only, host and join. Tested only with an in-memory fake link. Unverified on devices.

## Not built
Online play, ads and ad rewards, room screen (names, chat, mic-target and sound buttons; Bluetooth screen has a mic toggle for room mode) exists but no game starts from it and no audio is captured or played; the host-side lobby, name chat and voice routing logic exists in net/RoomHub and is tested with fake links only; real microphone audio is not built), Bluetooth for 3 to 4 phones or computer seats over Bluetooth, WALL WAR templates (10 layouts). All runners are balls told apart by colour.

## Layout
`Game.java` AFTERMOVE rules and AI. `InkGame.java` INK WAR rules and AI. `BoardView`, `InkUi`, `HudView`, `LegendView`: drawing. `HubActivity`, `SetupActivity`, `GameActivity`, `InkActivity`: screens. `net/`: Transport, BluetoothTransport, FakeTransport, MatchLink, InkLink. `Points.java`: local points and shop. `Engine.java` is the old 7x7 engine kept only for the Python cross-check test.
Design for online play was written separately and is not in this repo.

## Build
See RUN_AR.md. This GitHub copy has no `gradle-wrapper.jar`, `gradlew` or `gradlew.bat` (binary files could not be uploaded through the web editor). Run `gradle wrapper --gradle-version 8.7` once, or use the source zip sent separately.

## Rooms (v0.12, UNVERIFIED on real devices)
Bluetooth screen, "room mode" (mic icon): the host accepts up to 2 more phones into a lobby with names, text chat, a mic button (target: all or one player), and a sound button.
The host picks the game (INK or AFTER), computer players (count and level, fills seats up to 4) and presses the check mark to start. Guests open the game automatically.
The host is the referee: guests send moves, the host checks them and broadcasts, every phone compares a state hash (a mismatch is flagged, not repaired yet).
A phone that leaves mid-game is played on by the host as a level-2 computer. A phone whose state hash mismatches asks the host to replay the move log and repairs itself (tested with fake links only). If the host leaves, guests get a "connection lost" screen and return to the menu..
Not done: real microphone audio, online rooms. No points are awarded in room games. Wall budget, wall length and the 120-turn rule are provisional defaults.

## WALL WAR board templates (v0.16)
The game ships several ready templates, each with a few preplaced walls spread over the board. v0.16 has 10 templates, all 7x7: template 0 is empty, templates 1 to 9 have a few neutral walls placed symmetrically (rotated four ways so every seat sees the same board). The rules are identical on every template. Templates 0 to 2 are free, the rest cost points like AFTERMOVE templates. Turn limit is 120 (provisional). Room games use the host's template. The setup screen shows the WALL WAR boards in the template row when it is selected. Exact wall counts and shapes are a provisional choice and replaceable.

## v0.17 additions
- Settings screen (gear on the hub): language (Arabic, English, Chinese, German, Spanish, Italian, each written in its own language), player name, points (rewarded ad, wall boost, rules). Game names are translated. The app is named Waimzel (وايمزيل in Arabic, Latin spelling in the other languages); AFTERMOVE is now the name of the first game.
- Rewarded ad: Google Mobile Ads SDK 23.6.0 with Google's official TEST app id and TEST rewarded unit id only. Points (+10, max 5 a day) are added only when the SDK reports the reward. Before release: AdMob account, real app id (manifest APPLICATION_ID) and rewarded unit id (RewardedAds.TEST_UNIT_ID), and a consent (UMP) flow for regions that need it.
- Wall boost (points): built but switched OFF (Points.BOOST_ENABLED = false) and hidden in Settings until a rule choice is made.
- Voice (rooms): mu-law 8 kHz frames, AudioRecord/AudioTrack, RECORD_AUDIO permission requested when the mic is switched on. Tested with fake frames only.
- Wall mode: dots smaller; taps on illegal tiles or spots change nothing.
- Play settings: sound tick and vibration on each move (both on or off), default computer level (1 to 3) and default number of players (2 to 4) for new matches.
