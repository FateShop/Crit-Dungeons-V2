---
phase: 02-time-optimized-room-travel
plan: 02-01-FIX-02
status: human_needed
date: 2026-11-15
---

# STOPPED_RUN source and native-window regression

## Result

**Not resolved in-game.** New user evidence identifies an actual stop latch,
not a stale frame or lost mouse callback. First Dip click succeeds; after M
close/reopen, epoch1 remains stopped with matching frame/current generation.

**Subsequent user clarification:** Asked specifically whether Escape occurred
between the successful Dip click and the first STOPPED_RUN, the user answered
"Escape was also pressed". That explains the observed latch through the intended
emergency path. M-close/reopen is not an authorized rearm and is not evidenced
as the stop trigger. The remaining acceptance is a fresh-run **M-only** reopen
test, with Escape deliberately last. Per user instruction, blocker remains open.

Source audit proves lifecycle termination cannot produce that same-epoch
retained stop. M-close's audited native/Noamm path does not synthesize Escape.
The only current production stop caller is fresh Escape through raw keyboard
observation; fatal API exists but has no current production caller.

## Proven defect and fix

Native26.2 KeyboardHandler.keyPress checks the callback window at offsets0-19
and returns19 for a mismatch. Crit's higher-priority HEAD hook previously ran
before that guard and discarded window identity. A foreign-window Escape could
therefore stop Crit even when vanilla ignored it. That defect is reproduced,
then repaired by admitting the original window before held-key/stop mutation.

The foreign-window defect is separate from the confirmed intervening Escape;
it is not claimed as the actual cause of this user's retest. The candidate
adds bounded Escape-only input provenance, actual RAW_ESCAPE/FATAL transition
records and matching M-popup before/after records to determine the real source
without guessing or suppressing genuine Escape. No stop clearing/rearming policy
changes, no new actuators, no capability/unknown-room/GUI/lifecycle bypass.

## Automated evidence

| Check | Result |
| --- | --- |
| Real production keyboard seam + coordinator RED | Compiled then failed: foreign-window Escape accepted=true, stoppedTransition=true, stopped=1; 15s; commit5033ec2 |
| Expanded input GREEN | PASS, 4s |
| Independent researcher review | PASS with actual native/user provenance limits |
| Packaged-source input | PASS, 4s |
| map-layout / travel-loadout / travel-request | PASS, 3s each |
| all regression + native26.2 build + fixture isolation | PASS, 8s combined |
| Metadata and JAR/source/manual integrity hashes | PASS |

Regression coverage includes foreign press/release without held-key poisoning,
actual Minecraft-window Escape while GUI open clearing active/pending work,
repeat suppression, M-style GUI reopen retaining FIFO, stopped same-run rejection,
fresh-run reset and unchanged fatal stop. Native method signature forwards
window/key/action; actual event delivery still requires target verification.

## Delivery and acceptance

Source: `1287838a0fdd748a4166c218ad86e673b5ba9adc`.
Bundle: `build/map-selection/1287838a0fdd/`, containing source.zip,
MANUAL-TEST.md, manifest.json and
`Crit Addons-0.1.1-dev.map-selection+g1287838a0fdd-26.2-cheat.jar` (226130 bytes).
JAR SHA256: `3C71B38278A0BC18DEF6A6D80DD20629E453D8850EE7CEEDF59A6A276462585C`.

The copied target instance was still running after the build. The new candidate
is prepared, **not installed or launched**; its loaded old JAR was not replaced.
No JVM attach/probe or game control is attempted. Immutable v0.1.0 untouched.
No completed-fix release/tag until the remaining acceptance gate is satisfied.
Remote v0.1.0 tag rechecked unchanged at
`4a2692201cdf62be22b5f5f1ad93d3fcbb744a9d`. Existing unrelated config/PATTERNS
edits preserved. No new requirement completion or Phase2 advancement.

Manual guide: `docs/phase2-map-selection-retest.md`. In a fresh F7 run, queue a
known room and M-close/reopen repeatedly, queue another without losing the first.
Do not press Escape anywhere between the initial queue and those M-only checks.
If stopped, retain Crit map toggle / Crit escape input / Crit run stop records
and click outcome. Test genuine Esc last; it must stop and refuse same-run passive
rearm. A fresh dungeon must not inherit work. The blocker remains open until
corrected behavior is actually verified in-game. Phase2/loadout tests unpassed.
