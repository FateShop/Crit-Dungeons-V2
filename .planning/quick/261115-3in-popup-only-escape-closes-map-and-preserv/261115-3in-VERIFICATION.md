---
task: 261115-3in
status: superseded
date: 2026-11-15
---

# Popup-only Escape verification

Superseded by quick261115-4f7. This verifies only the historical popup-only
scope, not the requested any-GUI/active-route-only policy. No test pass for
that new behavior is claimed by this artifact.

The user explicitly passed the preceding M-close/reopen active-destination/FIFO,
old-policy Escape-stop and fresh-dungeon tests. Original room-selection behavioral
blocker is resolved on that user evidence; tested artifact version is not inferred.
No loadout application or whole Phase2 result follows from those checks.

New user policy is approved under Phase1 D-14 / Phase2 D-21 / TASK-02, but its
new in-game acceptance is **PENDING**. Only actual DungeonMapScreen is exempt
from emergency Escape. ClientControlAdapter samples its actual class on the
client thread before native dispatch; native Screen dismissal is retained.
SessionKeyboardInput returns popupClosePress instead of emergency escapePress,
so travel inspection is retained. Held-key tracking prevents repeat/duplicate
events after closure becoming a new emergency before release. Foreign-window
filter remains first. No GUI is closed early in the HEAD hook; no native input
is cancelled and no other GUI is exempted.

## Evidence

| Check | Observed result |
| --- | --- |
| Meaningful production input RED | Compiled then failed: popup Escape stopped epoch10 and cleared active/FIFO; 8s; commit ec8b0f3 |
| Expanded production input GREEN | PASS, 4s |
| Independent source/contract review | PASS with native/live limits, /root/map_debug_research |
| Packaged-source input / map-layout / travel-loadout / travel-request | PASS, 3s each |
| all regression + native26.2 build + fixture isolation | PASS, 7s combined |
| Archive version/26.2/1.3.5 metadata; JAR/source/manual hashes | PASS |

Tests use real keyboard policy, ManualInputState and SessionCoordinator. They
assert retained task IDs/order/cancellation counts; held repeats/duplicate press
and foreign release; fresh outside Escape and other-GUI emergency; prior stopped
and fatal non-rearm; death pause/revalidation; termination and fresh-run state.
These do not prove native visuals/dismissal or actual target networking.

## Manual gate / delivery

Guide: `docs/phase2-popup-escape-retest.md`. Fresh dungeon: queue two rooms,
Escape inside popup, reopen with M and check same active/FIFO. Hold Escape through
closure/release. New Escape outside must stop; Escape inside another GUI must
stop. Dismissing a popup in a stopped run never rearms it. Lifecycle clears old
work. Keep the new behavior pending until user reports these actual results.

Isolated source: `208fe65843a5535dc5d78bb311613b984e6e9fac`.
Bundle: `build/popup-escape/208fe65843a5/`, with source.zip, MANUAL-TEST.md,
manifest.json and
`Crit Addons-0.1.1-dev.popup-escape+g208fe65843a5-26.2-cheat.jar` (226546 bytes).
SHA256: `D30B2E79CCA55DE9BE251CEA2DAE086EF3DDFBB3031AF935DFD57EBD6F70D59C`.
JAR/source/manual hashes independently rechecked against manifest after packaging.
No installation/launch or JVM
attach/probe by this task. Immutable v0.1.0 and separate Phase2 movement/loadout
evidence gates remain unchanged. No release/tag or completed-feature claim while
this explicitly requested acceptance remains pending.
Remote v0.1.0 tag rechecked at unchanged source
`4a2692201cdf62be22b5f5f1ad93d3fcbb744a9d`; no remote mutation or source replacement.
