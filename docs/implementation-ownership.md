# Phase 1 implementation ownership

| Owner | Responsibility |
| --- | --- |
| `/root/impl_coordinator` then `/root/impl_coordinator_sol` | Gradle harness and dispatcher, shared task/resource contracts; replacement owner handles bootstrap/input/lifecycle and isolated development fixture |
| `/root/impl_map` then `/root/impl_map_sol` | Map feature, settings, screen, renderer adapter, map contracts and tests |
| `/root/impl_map_sol` | Replacement map owner for Plan 01-03 after `/root/impl_map` reached its usage limit; inherits its map edits and exclusively completes map layout, adapter and map tests |
| `/root` | Phase orchestration, verification and release coordination |

The Phase 1 researcher was `/root/phase1_research`. Movement, secrets, loadouts, Clear/Rush and Blood Camp receive separate implementation owners during their assigned phases.

## Phase 2 execution ownership

Recorded before Phase 2 production edits on 2026-11-13. The following actual agents
were dispatched by `/root`; all are distinct from `/root/phase2_research`, `/root`
and each other. The previous coordinator/map sessions are unavailable; replacements
inherit only the files in this repository. Historical custom projects remain prohibited.

| Actual owner | Exclusive files and responsibility |
| --- | --- |
| `/root/impl_coordinator` (replaces `/root/impl_coordinator_sol`) | `crit/control/**`, `crit/movement/TravelContracts.kt`, `crit/diagnostics/**`, `build.gradle.kts`, `ControlTestMain.kt`, Fabric metadata and shared Mixin registration, ownership record, integration/release scripts/evidence and Phase 2 summaries/tracking |
| `/root/impl_map` (replaces `/root/impl_map_sol`) | `features/impl/critaddons/DungeonMapScreen.kt`, `NoammMapAdapter.kt`, `MapContract*.kt`, `TravelPresentation.kt`, `TravelHud.kt` and map/presentation tests |
| `/root/impl_movement` | `crit/movement/**` except `TravelContracts.kt`; `TravelRequestTest.kt` and movement/connectivity/cache/network/executor/timing/learning/recovery tests; movement-model/targeting/network/timing documentation; `EtherwarpHelperInvoker.java` and dedicated travel Mixin config after coordinator creates it |
| `/root/impl_loadout` | `crit/loadout/**`, `features/impl/critaddons/TravelLoadouts.kt`, `LoadoutKeybindsInvoker.java`, loadout/item-capability tests and evidence; dedicated loadout Mixin config after coordinator creates it |
| `/root/impl_progression` | Clear/Rush implementation owner: `crit/progression/**` and progression tests; Phase 2 scope is required key/door encounters only, later phases retain whole-room/automatic-run policies |
| `/root` | Phase orchestration, independent verification dispatch and release coordination; no feature-domain implementation |

### Plan 02-01 task handoffs

1. Coordinator records this matrix and changes `ControlTestMain.kt`/Gradle harness;
   movement owner supplies meaningful RED `TravelRequestTest.kt` exercising the
   map owner's pure production dispatch boundary and actual `SessionCoordinator`.
2. Map owner changes actual room hit testing and `DungeonMapScreen.kt` enqueue
   integration; movement owner supplies `TravelTask.kt` and its request tests.
   Coordinator supplies shared types and client lifecycle wiring only.
3. Coordinator supplies `TravelContracts.kt`, `ClientControlAdapter.kt`, metadata
   and initially empty required client Mixin configs. Map/movement owners consume
   snapshots through agreed APIs and extend only their owned production/tests.

Each owner stages only their own files. Shared contract changes require a
coordinator handoff; Gradle runs and Git index/commit operations are serialized.
No owner may absorb another feature's implementation. Unrelated edits and the
untracked Phase 1 `01-PATTERNS.md` are preserved. Secrets and Blood Camp receive
their separate implementation agents before their later-phase production edits.

## Phase 2 blocker debug ownership — 2026-11-13

GSD session: `.planning/debug/phase2-blockers.md`; branch
`codex/phase2-blockers`. Existing domain agents are unavailable in this chat.

| Actual owner | Exclusive responsibility |
| --- | --- |
| `/root/movement_research` | Independent movement model analysis in `docs/phase2-movement-model-analysis.md`; no production implementation |
| `/root/impl_movement_debug` | Replacement movement implementation owner; `docs/phase2-movement-model.md` and movement-only source/tests if justified; distinct from both movement researchers |
| `/root/impl_loadout_debug` | Replacement loadout implementation owner; existing `crit/loadout/**`, `TravelLoadouts.kt`, loadout tests and `docs/phase2-loadout-test-instructions.md`; distinct from `/root/phase2_research` |
| `/root` | Shared coordinator/build packaging owner for this debug session, integration verification, source manifest, tracker/checkpoint/session updates; no feature-domain implementation |

Git index/commit and Gradle operations remain serialized through `/root`.
Existing `.planning/config.json` and untracked Phase 1 patterns remain untouched.

## Room-selection verification regression — 2026-11-14

GSD session `.planning/debug/map-room-selection.md`; plan `02-01-FIX-01`.
Read-only researchers `/root/map_debug_research` and its delegated investigator
diagnose native/dependency behavior; distinct replacement `/root/impl_map_regression`
owns map screen/adapter/contracts and map regression tests. `/root` retains shared
control/build/harness/integration scripts, diagnostic developer probes, release
evidence and tracker ownership. No loadout/movement implementation is transferred.
Production edits follow the recorded fix plan; Git/Gradle operations stay serialized.
After `/root/impl_map_regression` reached its usage limit mid-task,
`/root/impl_map_regression_finish` inherited that same exclusive map ownership
and existing edits; it remains distinct from researchers and other feature owners.

## STOPPED_RUN follow-up — 2026-11-15

Plan `02-01-FIX-02`: `/root/map_debug_research` researches/reviews native window
admission and the M-close chain. `/root` retains coordinator/input ownership
including SessionKeyboardInput, keyboard Mixin, adapter and input tests, plus
packaging/tracking. `/root/impl_map_regression_finish` owns popup binding transition
diagnostics in DungeonMapPopup.kt. No stop-gate policy or feature ownership transfer.

## Popup-only Escape policy — 2026-11-15

Quick task `261115-3in`: `/root/popup_escape_planner` plans the explicit user
amendment. `/root` retains shared input/coordinator, tests, current contracts,
packaging and tracking. Distinct `/root/impl_map_regression_finish` owns popup
screen hint updates; native dismissal remains unchanged. Independent review
uses a separate research/review identity. No other feature ownership changes.

## Any-GUI / active-route Escape policy — 2026-11-15

Quick task `261115-4f7` supersedes popup-only quick261115-3in. Planner
`/root/gui_escape_planner` owns only its plan. `/root` retains shared
TaskContract/SessionCoordinator/input, regression fixtures, policy docs and
build/tracking. Distinct movement implementation owner `/root/impl_route_marker`
owns only TravelTask's route-work declaration and its existing request test
assertion; distinct map owner `/root/impl_map_regression_finish` owns popup
footer copy. Neither implementation owner is its researcher. A separate
research/review identity reviews the final policy. Git/Gradle stay serialized.
