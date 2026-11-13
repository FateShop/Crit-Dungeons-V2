# Phase 2: Time-Optimized Room Travel — Research

**Date:** 2026-11-13
**Status:** Planning research handoff; technical validation gates remain open
**Researchers:** `/root/phase2_research` performed dependency investigation; `/root` verified ABI/hash and consolidated this handoff after the researcher did not return a written artifact. Neither identity may serve as the movement or loadout implementation owner.

## Scope and authority

Read `AGENTS.md`, `.planning/PROJECT.md`, `.planning/REQUIREMENTS.md`, `.planning/ROADMAP.md`, `.planning/STATE.md`, and `02-CONTEXT.md` before downstream planning. All 53 project requirements remain binding. This phase owns MAP-03, TASK-01, NAV-01–08, LOAD-01–04 and DIAG-01. Phase 2 D-01–D-20 refine implementation; later secret proof, whole-room clearing, Blood timing and automatic-run policies remain in their assigned phases.

No historical custom project was inspected or reused. No build, dependency execution, installation or live dungeon validation occurred in this research step. Phase 1's release exists, but its authentic UI/dungeon acceptance remains human_needed.

## Evidence and reproducibility

- Exact installed artifact: `C:/Users/Michael/AppData/Roaming/PrismLauncher/instances/26.2/minecraft/mods/NoammAddons-1.3.5-26.2-cheat.jar`.
- SHA256 independently checked by coordinator: `6212888DDCE467FB0DA81BC3DF9E285C39867FC8AA9547BB4976EEC911F3F6FD`.
- Release source reference: [Noamm 1.3.5](https://github.com/Noamm9/NoammAddons/tree/460cfaf5d8760fa1146f5d2433715b7eca9bf319). Existing `.planning/research/STACK.md` and `FEATURES.md` establish pinned-source inventory. Do not substitute mutable HEAD. The researcher inspected dependency behavior; this consolidated handoff does not contain a fresh source checkout/diff certificate. Before coding each bridge, recheck its owning source and binary method body.
- Read-only inspection command: JDK 25 `javap -p -classpath <exact-jar> com.github.noamm9.utils.items.EtherwarpHelper com.github.noamm9.features.impl.general.LoadoutKeybinds com.github.noamm9.features.impl.misc.ZeroPingCamera`.
- Use `javap -p -c` for method-body checks; archive and bytecode inspection do not execute the dependency.

## Verified integration inventory

| Existing component | Evidence and consequence |
| --- | --- |
| `EtherwarpHelper` | Exact ABI exposes `getEtherwarpDistance(ItemStack)`, `getEtherPos(Vec3, Vec3, double)`; private `traverseVoxels(Vec3, Vec3)`, `isValidEtherwarpBlock(BlockPos, LevelChunk)`, and clearance/passability helpers exist. Prefer a narrow invoker over copying targeting geometry. |
| Hypothetical targeting | Researcher reports public `getEtherPos` incorporates live crouch and pending ZeroPingCamera state, which can contaminate hypothetical origins. Validate a `traverseVoxels` invoker with explicitly constructed crouched-eye departure/endpoints against the original method body. The invoker is a candidate, not proven sufficient snapshot-compatible targeting. |
| `LoadoutKeybinds` | Exact ABI has private `click(int)` and `isSlotEquipable(int)`, `slots`, `lastClick`, `inLoadoutMenu`, `pendingAutoClose`; existing selection must be reused. ABI supplies no explicit applied-loadout acknowledgement method. Researcher reports menu auto-close; closing is never success evidence. |
| `ZeroPingCamera` | Exact ABI exposes `getPendingTeleports()` and `isEnabled(int)` with private teleport/prediction methods. Researcher reports the first prediction is removed on position packets; this list must not become Crit's authoritative transition verification ledger. Recheck packet-handler body and prediction ownership before integration. |
| Existing map | `DungeonMapScreen.mouseClicked` currently consumes clicks without room commands and displays `Room actions are unavailable in this version.` Extend existing Noamm-renderer geometry for room hit-testing and queue travel; do not build another scanner. |
| Existing session | `TaskContract` has task/owner identity, preserve/cancel/revalidate and required-loadout marker. `SessionCoordinator` owns FIFO, generation/run fences, resource leases, pause/resume and the GUI exception. Extend through the coordinator owner rather than an independent scheduler. |
| Other reusable components | Existing research inventory names `TeleportUtils`, `PlayerUtils`, `DungeonTree.getBloodRush`, scanner/door/key state, `StarMobESP`, `DoorKeys`, item IDs, `NotificationManager`, and `PogObject`. Their precise action-level ABI must be checked before implementation; do not infer absent functionality from public-source omissions. |

## Recommended implementation shape

Deliver vertical player workflows: map-selected travel, learning/reuse, confirmed loadout/progression handling, failure recovery and verified delivery. Shared contracts may be an explicit prerequisite but must not become the entire phase deliverable.

Use immutable actual-state/world snapshots for worker calculations, cancellable graph construction, and client-thread world reads/network effects. Existing Noamm targeting that reads live chunks cannot simply be called on a worker. Either evaluate through responsive client-thread batches or demonstrate a safe immutable adapter that preserves the exact geometry rules without duplicating its algorithm. Fence every scheduled action/result by run identity and cancellation generation.

### Complete finite room connectivity (D-01–D-07)

The landing-position model is an open technical design item. Define finite room bounds, room-relative transforms, all permitted support surfaces including slabs, pose/eye origin, legal departure states, candidate destination coordinates and validity dependencies. Explain candidate completeness against the declared model. A block-center lattice or sampled point cloud cannot silently exclude relevant valid possibilities and call the room complete.

Persist actual directed adjacency, targeting/aim data, costs and validity context; connectivity score is outgoing degree only. Keep unknown, geometrically valid, physically verified and failed edge states distinct. Exhaust the defined room's candidate/edge domain before onward travel, gathering missing geometry through validated exploratory movement when required. Unknown unloaded geometry remains unknown. A complete finite model does not prove completeness over arbitrary continuous positions or exact secret optimality.

Do not impose a short total search deadline. Time-slice work, expose progress and cancellation, investigate newly discovered shortcuts immediately, and prioritize reusable coverage over first-trip speed. Reevaluate the actual starting state after exploration. Persist room-relative Alpha evidence with server/version context; Alpha observations do not certify other conditions. Phase 4 must be able to consume the geometry and validity records without a replacement cache.

### Time model and execution (D-08–D-10)

Compare walking, useful jumps, Etherwarp, ordinary AOTV and Wither Impact with aim, switch, interaction, cooldown, mana, door/key and encounter costs. State/resource-dependent costs require a stateful route model rather than shortest distance. Represent measured timing confidence and update costs from observations; do not hardcode user ping or claim actual-server optimality.

Instant aiming introduces no cosmetic smoothing delay. Noamm ZeroPingCamera provides the requested visual prediction, while a separate minimal Crit execution ledger correlates actions with actual server observations. First-use edges need attributable server-confirmed movement; camera prediction or local movement alone is insufficient. Cached verified sequences omit mandatory individual arrival waits but retain item/sneak/orientation sequencing, cooldown/resource validation, bounded outstanding actions and correction detection. No packet frequency is authorized merely because a cached sequence succeeded.

Etherwarp cap is 61 blocks and requires actual Etherwarp-capable item identity. Departure, intermediate and final targeting use crouched eyes and valid support surfaces. Validate supported 26.2 use/orientation/sneak/attack/swing interfaces against this target; no primary mouse simulation. Do not create speculative packet code before checking existing useful Noamm operations.

### Loadouts and progression combat (D-11–D-13)

Reuse `/loadout` and Noamm's existing selection via the smallest required bridge. Crit LCM/RCM settings accept only 1–9. Switch at the last safe point before the required encounter, confirm application before combat, and restore confirmed RCM afterward without redundant switches.

Authoritative success/rejection evidence is an unresolved technical validation gate. Inspect actual server/menu/inventory/chat observations; choose evidence attributable to the requested selection and current operation. Do not assume slot clicks, screen closure, local gear prediction, arbitrary delay or generic inventory updates prove success. If available observations cannot distinguish success, mark the dependent capability blocked rather than replacing this requirement with a heuristic.

Identify AOTV, all four Wither Blades, Dark Claymore and Gyro by reliable item identifiers, including Etherwarp upgrades and Gravity Storm capability. Reuse Noamm item helpers. Missing required items, essential mana, required ability or rejected loadout triggers fatal stop and existing explanatory Noamm notification; no weaker fallback.

Progression combat is needed in this phase: acquire keys by required encounters and open doors normally, including miniboss/designated LCM encounters and normal RCM enemies. Reuse existing enemy/key/door observations; do not implement whole-room-clear policy here. Model the cost and resulting state transition, and never continue into boss combat.

### Recovery and presentation (D-14–D-19)

Inspect actual state and replan before each retry. Stop after three failed recovery attempts without meaningful progress. Mapping/search time and recalculation alone do not count as either failure or progress. Define progress as objective-relevant state improvement, not unrelated successful actions; preserve no-progress accounting across incidental events so loops cannot reset forever.

Record every execution failure, including recovered failures, without mandatory per-failure toast. Terminal unreachable reports include floor, room identity/transform/coordinates, player pose, goal, attempted routes, targets/yaw/pitch, failed edges, collision/targeting evidence, server responses, loaded/unloaded geometry, cache state, recovery counts, reason and timestamps where observable. Label unavailable evidence explicitly. Reuse Noamm persistence where applicable; separate durable graph knowledge from per-run tasks.

Compact gameplay HUD: active destination, activity and queue count. Detailed map popup: learning/calculation, graph coverage and physical verification progress without false completeness/proof labels. Phase 2 requires its own UI-SPEC before plans under the enabled UI safety gate.

Map clicks queue FIFO without closing popup or replacing work. Popup is a GUI and preserves approved pause behavior. Carry Phase 1 emergency/death/manual-input/lifecycle rules forward: Esc/fatal clears work and inhibits same-run passive restart; death preserves until revival/revalidation; GUI/manual input pauses without cancellation; lifecycle clears run work. Only required-loadout ownership may close a conflicting screen. Whole automatic runs reserve one FIFO position; boss entry clears all tasks.

## Ownership (D-20)

Before implementation record actual distinct identities and owned files in `docs/implementation-ownership.md`:

- Existing coordinator owner `/root/impl_coordinator_sol`: shared session/contracts, diagnostics and integration; replace explicitly if unavailable.
- Existing map owner `/root/impl_map_sol`: room hit-testing, popup, HUD and presentation integration; replace explicitly if unavailable.
- Distinct movement implementation owner: movement graph/executor/cache and its tests; separate from movement researcher and all other feature implementers.
- Distinct loadout implementation owner: Noamm selection/acknowledgements/item adapters and tests; separate from loadout researcher and movement implementer.
- Distinct Clear/Rush implementation owner: shared progression combat policy/primitives; later phases reuse this owner and service.

Researchers are not interchangeable with feature implementation owners. Coordinate proposed shared-file changes rather than overwriting others. Record new owners before edits; this research does not assign implementation identities in advance.

## Validation Architecture

### Existing infrastructure

`build.gradle.kts` supplies `:26.2:controlTest`, a pure Kotlin executable harness in `src/controlTest/kotlin/crit`, and `:26.2:verifyControlFixtureIsolation`. Existing `scripts/Verify-Phase1.ps1` pins dependency hash/JDK, checks bridge/input invariants and runs target build/tests. It does not validate new travel behavior. No checks were run during this planning research.

- Quick existing regression command: `.\gradlew.bat :26.2:controlTest` with JDK 25.
- Full target command: `.\gradlew.bat :26.2:controlTest :26.2:build :26.2:verifyControlFixtureIsolation`.
- Existing ABI/integration script: `powershell -NoProfile -File scripts/Verify-Phase1.ps1`.
- Proposed Phase 2 verification wrapper and production-backed tests must be added during execution; do not present them as existing commands now.

### Meaningful automated coverage to plan

| Area | Requirements/decisions | Validation |
| --- | --- | --- |
| FIFO/hit-test/session | MAP-03, TASK-01, D-18–D-19 | Real map transforms/bounds and ordered travel dispatch; pause/resume revalidation; automatic-run reservation; stale-generation results cannot actuate. |
| Geometry/cache | NAV-03–04, NAV-06–07, D-01–D-07 | Complete declared finite candidate enumeration; directed edge retention/degree; missing geometry never complete; room transforms; slabs/crouched eyes/61-block boundary; cache context changes invalidate. |
| Timing/search | NAV-01, NAV-03, D-05–D-10 | Fixtures where fewer hops/distance lose on modeled time; all permitted methods participate; resource/key state changes route choice; cancellation while mapping. |
| Network execution | NAV-05–07, D-08–D-10 | Recorded action/response fixtures validate sequencing and corrections, first-use attribution, cached no-per-hop-wait policy, cancellation fences. Pure fixtures cannot certify live acceptance. |
| Loadout/resources | LOAD-01–04, D-11–D-13 | Selection bridge ABI checks; slots 1–9; rejected/stale/ambiguous acknowledgements cannot enable combat; mandatory-resource fatal stop; last-safe switch and RCM restoration. |
| Progression | NAV-02, LOAD-03–04 | Encounter/key/door state transitions use real adapters; unrelated enemies excluded; no boss actions. |
| Recovery/diagnostics | NAV-08, DIAG-01, D-14–D-17 | Three no-progress failed attempts stop; mapping and unrelated success cannot reset budget; recovered failures retained; terminal full schema; UI uses truthful states. |

Add production-backed fixtures to the existing test harness or a justified adjacent source set. Verify the tests import/execute production logic rather than a duplicate model. Keep development fixtures out of release archives.

### Manual/live-only validation

Record actual target runtime evidence for crouched/slab targeting, all five movement methods, different observed ping, predictive camera behavior, first-use confirmation and cached sequences, correction/recovery, actual loadout success/rejection, normal key/door progression, pause/death/revival, Esc and boss/run termination. Include all applicable F1–F7/M1–M7 scope, identifying unperformed cases rather than inferring universal support. Alpha learning remains empirical evidence with explicit context.

Validate actual HUD/popup layouts, GUI scale/small windows, queue display, learning/verification transitions and unchanged Noamm presentation. Phase 1 live acceptance is still pending and must not be silently marked passed by new fixtures.

## Planning readiness and gates

Research supports planning a technical validation-first execution path; it does not certify implementation feasibility or live mechanics. Required evidence tasks must precede dependent actuation: finite complete model/candidate coverage, safe hypothetical targeting bridge, authoritative loadout acknowledgement, and supported packet/camera sequencing. If they fail, preserve the hard requirement and stop dependent work for a concrete blocker report.

Before generating PLAN files, the enabled UI contract gate requires `02-UI-SPEC.md` because Phase 2 adds HUD/popup progress and map commands. Run `$gsd-ui-phase 2`, then resume `$gsd-plan-phase 2` using this research. No phase is marked planned and no release/tag is created by this handoff.
