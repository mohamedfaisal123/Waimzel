# TRACE v2 assumptions and tuning (rules only from the user's TRACE text)
## About "traps"
The only mention is the last line of the user's TRACE text: "صعوبة الكمبيوتر تتحدد بمدى قدرته على تتبع الآثار واستخدام الفخاخ" (computer difficulty = how well it tracks prints and uses traps). No hunter trap is defined anywhere in the text, so I did NOT invent one. The only trap-like item the text defines is the runner's fake-footprint device ("جهاز يعمل آثار أقدام وهمية"), so "uses traps" is read as: the computer uses that device. aiLevel 0 never uses it; level 1 uses it sometimes when the hunter is within 5 path steps; level 2 whenever it is that close. If the user meant a separate hunter trap, that is an open question for the user, not implemented.
## Tuning choices (my numbers, not user rules; all constants at the top of TraceEngine)
- Walk 300 ms/cell (was 450), run 200 (was 250), hunter 300 (was 230). Hunter head start 8 s (was 4). Time limit stays 180 s.
- Reason: with the old numbers a 1v1 runner was caught on average about 11-14 s after the game start.
- Computer runner: walks quietly (no prints) unless the hunter is within 3 path steps (level 0: runs loudly when the hunter is within 9, flees from 6); hides in a locker within 3 steps when the hunter is within 5; leaves cover when the hunter is more than 7 steps away.
- Everything else as in v1 (vision 2 cells, flashlight 5, blackout 1, prints 2 s, 4 shifting doors, etc.).
## Measured seeded outcomes (all seats computer, 300 seeds each, runners win count; balance-300-seeds.txt)
players:        2    3    4    6    8
aiLevel 0:     18%  32%  39%  34%  49%
aiLevel 1:     28%  48%  58%  51%  63%
aiLevel 2:     29%  44%  59%  45%  63%
(v1 level 1 at 2p was 2-3%.) 1v1 is still hunter-favoured by design of the maze size, but a human runner can hide and use the decoy better than the AI; a regression test requires 15-60% at 2p, 30-75% at 4p, 30-80% at 8p (AI level 1, 200 seeds).
- The sim steps 50 ms and calls every seat's AI every step; with a slower UI AI cadence results shift.
- The 1v1 number with a human runner or hunter is not measured.
