---
phase: 02-time-optimized-room-travel
plan: "01"
subsystem: travel-control
tags: [kotlin, fabric, fifo, map, evidence-gates]
requires:
  - phase: 01-live-map-and-safe-task-control
    provides: Noamm map rendering, FIFO coordinator, client lifecycle and resource leases
provides:
  - Known rendered room clicks enqueue retained travel inspection objectives through the existing FIFO
  - Typed operation-scoped evidence and separate exploration/onward/cached admission predicates
  - Read-only actual client observations and visible missing-prerequisite diagnostics
affects: [02-02, 02-03, 02-04, 02-05, 02-09, 02-10]
tech-stack:
  added: []
  patterns: [immutable evidence snapshots, operation-bound admission, production-backed reflective suite dispatch]
key-files:
  created:
    - src/main/kotlin/com/github/noamm9/untitled/crit/movement/TravelContracts.kt
    - src/main/kotlin/com/github/noamm9/untitled/crit/movement/TravelTask.kt
    - src/controlTest/kotlin/crit/TravelRequestTest.kt
    - src/main/resources/untitled.travel.mixins.json
    - src/main/resources/untitled.loadout.mixins.json
  modified:
    - docs/implementation-ownership.md
    - build.gradle.kts
    - src/controlTest/kotlin/crit/ControlTestMain.kt
    - src/main/kotlin/com/github/noamm9/untitled/features/impl/critaddons/MapContract.kt
    - src/main/kotlin/com/github/noamm9/untitled/features/impl/critaddons/NoammMapAdapter.kt
    - src/main/kotlin/com/github/noamm9/untitled/features/impl/critaddons/DungeonMapScreen.kt
    - src/main/kotlin/com/github/noamm9/untitled/crit/control/ClientControlAdapter.kt
    - src/controlTest/kotlin/crit/MapLayoutTest.kt
    - src/main/resources/fabric.mod.json
key-decisions:
  - Certificates must match the caller's current operation ID as well as run/generation/request/artifact/server context.
  - Pending positions exclude active work; an immediately active first request is labeled Active request instead of Position 0.
  - Technical evidence remains unknown until independently established; inspection does not actuate, complete travel or certify capabilities.
requirements-addressed: [MAP-03, TASK-01, NAV-08]
requirements-completed: []
duration: interrupted-session
completed: 2026-11-13
metrics:
  tasks: 3
  files: 14
---

# Phase 2 Plan 1: Retained map travel requests and prerequisite evidence

**Actual Noamm room geometry now dispatches FIFO travel objectives that retain their destination and expose genuine missing capability evidence without permitting movement.**

## Ownership

The five actual distinct implementation identities were recorded before production edits in `docs/implementation-ownership.md`: `/root/impl_coordinator` replaces `/root/impl_coordinator_sol`, `/root/impl_map` replaces `/root/impl_map_sol`, `/root/impl_movement` owns movement, `/root/impl_loadout` owns loadouts, and `/root/impl_progression` owns Clear/Rush progression. They differ from `/root/phase2_research` and the orchestrator. Each owner edited only its assigned files; Gradle and Git index operations were serialized. No historical custom project was inspected or reused. The unrelated untracked Phase 1 PATTERNS file was preserved.

## Task Commits

| Task | Commit | Evidence |
| --- | --- | --- |
| 1: Ownership and meaningful RED | `1de8480` | Actual dispatcher plus coordinator failed with `Plain room click must enqueue a real travel objective through the production map dispatcher`; suite was present and compiled |
| 2: Retained travel objective and tests | `144fe24` | Movement owner supplied actual TravelTask, pause/revalidate/cancel behavior and admission tests |
| 2: Actual map click integration | `6b55d79` | Map owner supplied observed RoomTile rectangles, actual rendering transform, stale-frame rejection and persistent popup feedback |
| 3: Evidence ports and client wiring | `00a69e2` | Coordinator supplied immutable contracts, current-operation admission checks, read-only live inspection and registered required empty client Mixin configs |

Task 1 introduced shared immutable declarations needed to compile the production-backed RED seam; Task 3 completed their operation-fencing behavior and runtime wiring. No fake production dispatcher or counterfeit readiness result was added. The RED seam preserved the preceding unavailable action behavior until GREEN.

## Verification

Executed with Prism's JDK 25 at `%APPDATA%/PrismLauncher/java/java-runtime-epsilon`. The orchestrator freshly verified the installed intended Noamm 1.3.5 cheat artifact SHA256 as `6212888DDCE467FB0DA81BC3DF9E285C39867FC8AA9547BB4976EEC911F3F6FD`.

| Command | Actual result |
| --- | --- |
| `.\gradlew.bat :26.2:controlTest --args=travel-request` before GREEN | Expected meaningful RED; compiled then failed the missing enqueue assertion; 22 seconds |
| `.\gradlew.bat :26.2:controlTest` after RED | Passed existing Phase 1 all suite; 4 seconds |
| `.\gradlew.bat :26.2:controlTest --args=travel-request` after GREEN | Passed; 5 seconds; final rerun after all edits passed in 4 seconds |
| `.\gradlew.bat :26.2:controlTest --args=map-layout` | Passed actual fit/room geometry tests; 16 seconds including daemon start |
| `.\gradlew.bat :26.2:controlTest :26.2:build :26.2:verifyControlFixtureIsolation` | Passed all existing suites, production Kotlin/Java compilation, 26.2 archive build and fixture isolation; 10 seconds |

Coverage exercises the same production dispatcher used by DungeonMapScreen, actual TravelTask/SessionCoordinator FIFO, independent pause reasons, stale run/generation/frame/configuration, no modifier fallback, no arrival/completion while inspecting, state revalidation and cancellation. Admission tests separate safe exploration from complete-room onward travel, reject stale operation/artifact/generation/network evidence and require physical/cache/camera validity for cached admission. These pure tests do not certify server mechanics.

## Runtime Limits and Next Gates

- This plan deliberately delivers requests and read-only inspection. It does not implement movement, complete room graphs, confirmed loadouts or progression; MAP-03/TASK-01/NAV-08 remain pending until their full cross-plan behavior is verified. Recording addressed IDs is not full requirement completion.
- Actual player pose, dimension, floor, current room and run/generation are captured on the client thread. Current runtime server attribution and artifact attribution remain unavailable and are named as missing inputs. No certificates are fabricated from the static development hash.
- Finite-domain completeness/hypothetical crouched targeting (02-02), authoritative attributable loadout acknowledgement (02-03), and supported networking/camera sequencing (02-04) remain technical gates. Missing evidence blocks dependent actuation. Controlled existing-Noamm/manual read-only bootstrap observations remain the approved way to establish initial capabilities.
- First-use physical verification, geometric room completeness, route timing and cached admission remain distinct. Resource leases and actual coordinator effect checks are still required even after a pure admission predicate passes.
- Empty required travel/loadout Mixin configs are intentional registries for their respective later owners; no targeting or selection bridge is claimed implemented by an empty config.
- No Minecraft launch, JAR install, live dungeon/UI acceptance or publication was performed for this plan. The built intermediate archive still has the existing version 0.1.0 and is not a new release. Plan 02-10 owns compiled semantic-release delivery after the feature is complete; incomplete work receives no automatic tag/release.

## Deviations from Plan

- [Rule 2 — correctness] Added explicit expected operation identity to pure admission predicates and tested stale-operation rejection; run/request identity alone would allow an old operation's certificate to be reused.
- [Rule 2 — lifecycle] The read-only task registry is pruned/cleared on selection, Esc, fatal stop and terminal lifecycle changes so canceled task references cannot remain presented or leak into later runs.
- Task 3 uses the meaningful Task 1 RED plus expanded production-backed admission tests in the GREEN commit rather than a second standalone RED commit; no missing behavior was silently accepted.
- Full requirement completion flags are intentionally withheld because this prerequisite slice does not yet satisfy complete room travel/recovery behavior.

## Self-Check: PASSED

All fourteen planned created/modified files exist, the four task commits exist, focused suites and the target build/isolation checks passed. No tracked files were deleted. No stubs prevent this plan's explicit request/inspection goal; later movement and capability work is listed above and remains blocked until its own evidence gates pass.
