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
| Independent source/contract review | Pending |
| Packaged-source input/map/request/loadout/all/native26.2 build/isolation/metadata | Pending |

Fixtures execute actual SessionKeyboardInput/ManualInputState/SessionCoordinator
and TravelTask, with real route marker/FIFO and inspection preservation. They
cover map/other-GUI presence, idle/enabled-only, unrelated active task with queued
route, paused/calculating route, GUI/idle held repeats and route activation during
hold, foreign release, real eligible emergency, existing stop/fatal non-rearm,
death/revalidation and terminal/fresh-run boundaries. Native GUI presentation and
actual normal dismissal remain manual checks, not fixture-proven game results.

## Candidate / manual gate

Separate gui-escape candidate and source/hash manifest pending packaging. Prepare
only; no installation, launch, JVM attach, original-profile change or release/tag.
Immutable v0.1.0 remote source must remain unchanged. No Phase2 or loadout PASS.
Manual cases: docs/phase2-gui-escape-retest.md (idle gameplay, map/inventory/chat,
held closure, active-calculating/paused gameplay stop, stopped-GUI non-rearm,
fresh-run reset). Non-user-triggerable unrelated/queued-only fixtures must not be
claimed as live tests. All new behavior stays human_needed until user verifies.
