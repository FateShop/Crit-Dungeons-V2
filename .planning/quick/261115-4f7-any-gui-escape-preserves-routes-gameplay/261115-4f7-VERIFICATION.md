---
task: 261115-4f7
status: human_needed
date: 2026-11-15
---

# Any-GUI Escape verification gate

New request is **PENDING IN-GAME ACCEPTANCE**. Popup-only candidate208fe65843a5
is superseded and does not satisfy this policy. Prior M/FIFO/old-stop/fresh-run
acceptance is not acceptance of the new any-GUI or idle condition.

## Implemented boundary

Actual client-thread screen()!=null is captured before normal native Escape
handling. All GUIs preserve route work; there is no early close/forced dismissal
or input-cancellation change. With no GUI, only a fresh Escape and coordinator-
owned actual active route job can invoke emergencyStop and clear inspection.
TaskContract default-false marker and actual TravelTask true declaration separate
routing from idle, settings, unrelated tasks and queued-only routes. Calculating/
paused jobs count; effect token/readiness is deliberately not the predicate.

Foreign callbacks are rejected first. Held closing or idle Escape cannot become
a stop before release, including routing activated during hold. Existing stopped/
fatal state never rearms from GUI/idle Escape; fatal and lifecycle paths remain
independent of route-active Escape admission.

## Evidence

| Check | Result |
| --- | --- |
| Production input RED | Compiled then failed idle Escape: stopped epoch50 despite no active route, 5s; commit6fe3b3e |
| Expanded input GREEN | PASS4s before final inspection assertion |
| Independent source/contract review | PASS with native/live limits, /root/map_debug_research |
| Packaged-source input (including final inspection assertion) | PASS, 4s |
| map-layout / travel-loadout / travel-request | PASS, 3s each |
| all regression + native26.2 build + fixture isolation | PASS, 6s combined |
| Archive version/26.2/1.3.5 metadata; JAR/source/manual hashes | PASS |

Fixtures execute actual SessionKeyboardInput/ManualInputState/SessionCoordinator
and TravelTask, with real route marker/FIFO and inspection preservation. They
cover map/other-GUI presence, idle/enabled-only, unrelated active task with queued
route, paused/calculating route, GUI/idle held repeats and route activation during
hold, foreign release, real eligible emergency, existing stop/fatal non-rearm,
death/revalidation and terminal/fresh-run boundaries. Native GUI presentation and
actual normal dismissal remain manual checks, not fixture-proven game results.

## Candidate / manual gate

Separate source: `a89554633f4bb2434fd535aeee9ced0555e6ea3d`.
Bundle: `build/gui-escape/a89554633f4b/`, containing source.zip, MANUAL-TEST.md,
manifest.json and
`Crit Addons-0.1.1-dev.gui-escape+ga89554633f4b-26.2-cheat.jar` (226894 bytes).
SHA256: `172AAA72418F63DE899A004404918D5BFACE721AE06A637763F7F2D68355F73B`.
All bundle hashes rechecked after packaging. Prepared
only; no installation, launch, JVM attach, original-profile change or release/tag.
Immutable v0.1.0 remote tag rechecked unchanged at
`4a2692201cdf62be22b5f5f1ad93d3fcbb744a9d`. No Phase2 or loadout PASS.
Manual cases: docs/phase2-gui-escape-retest.md (idle gameplay, map/inventory/chat,
held closure, active-calculating/paused gameplay stop, stopped-GUI non-rearm,
fresh-run reset). Non-user-triggerable unrelated/queued-only fixtures must not be
claimed as live tests. All new behavior stays human_needed until user verifies.
