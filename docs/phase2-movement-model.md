# Phase 2 movement model — blocked validation gate

Status: **BLOCKED; no finite-domain-rules certificate issued.**

Owner: `/root/impl_movement`, Plan 02-02 task 1, 2026-11-13 (America/New_York).

This is a technical gate report, not a completed movement implementation. Plan
02-02 task 1 explicitly requires stopping/reporting if the defined domain cannot
satisfy D-03 without sampled completeness. No candidate enumerator, complete
room graph, cache, movement action or optimality claim was added by this work.

## Evidence inspected

- Pinned public source commit `460cfaf5d8760fa1146f5d2433715b7eca9bf319`:
  [EtherwarpHelper.kt](https://github.com/Noamm9/NoammAddons/blob/460cfaf5d8760fa1146f5d2433715b7eca9bf319/src/main/kotlin/com/github/noamm9/utils/items/EtherwarpHelper.kt),
  [TeleportUtils.kt](https://github.com/Noamm9/NoammAddons/blob/460cfaf5d8760fa1146f5d2433715b7eca9bf319/src/main/kotlin/com/github/noamm9/utils/items/TeleportUtils.kt),
  [ScanUtils.kt](https://github.com/Noamm9/NoammAddons/blob/460cfaf5d8760fa1146f5d2433715b7eca9bf319/src/main/kotlin/com/github/noamm9/utils/dungeons/map/utils/ScanUtils.kt),
  and `RoomTile.kt` at the same commit.
- Exact installed intended dependency:
  `C:/Users/Michael/AppData/Roaming/PrismLauncher/instances/26.2/minecraft/mods/NoammAddons-1.3.5-26.2-cheat.jar`.
- Independently recomputed SHA256:
  `6212888DDCE467FB0DA81BC3DF9E285C39867FC8AA9547BB4976EEC911F3F6FD`.
- JDK 25 `javap -p -c` inspected `EtherwarpHelper` and
  `ZeroPingCamera.doZeroPingEtherwarp`; `javap -p` inspected `TeleportUtils`,
  `UniqueRoom`, `RoomTile` and `com.github.noamm9.config.PogObject`.
  Archive/bytecode inspection did not execute the dependency.

## What is established

Noamm's ray traversal returns a block identity for a particular start/end ray.
Its hypothetical input position is a vector, and its traversal decision depends
on that position and direction. Enumerating possible target blocks therefore
does not, by itself, enumerate the rays that can reach each target.

The installed camera predicts a normal Etherwarp result at target block plus
`(0.5, 1.05, 0.5)`, with a vertical `2.05` offset for fences, walls and fence
gates. This establishes a client prediction rule, not a server acknowledgement
or a proof that every admissible later departure has those coordinates.
Surface settling, manual movement, walking/jumping, ordinary teleportation and
Wither Impact require explicit treatment in the shared five-method model.

Noamm supplies actual room tiles/identity, rotation, coordinate transforms and
world geometry. Those existing systems can be reused once the model boundary
and complete representative rules are established; a replacement scanner is
unnecessary.

## Why a center-only or sampled graph is insufficient

One ray to a block center cannot establish that no other ray reaches that
block. A simple horizontal voxel projection illustrates the distinction:
from `(x,z)=(0,0)`, put a blocking voxel at `[6,7) x [0,1)` and a target voxel
at `[10,11) x [1,2)`. The ray to target center `(10.5,1.5)` crosses the
blocker at `x=6`, where `z` is approximately `0.857`. A ray toward
`(10.01,1.99)` passes above that blocker (`z` approximately `1.193` at
`x=6`) and enters the target voxel. This is a geometric counterexample to
center-ray completeness, not a recorded Minecraft/server test.

Adding a fixed set of corners or sub-block samples does not prove that narrow
visibility intervals, boundary/tie cases, all support surfaces and all relevant
departure positions are represented. Nor does target reachability alone show
that representatives preserve the time/resource possibilities of walking,
jumping and the other teleport methods.

No complete finite representative partition with that preservation argument has
been established in this execution. This is a missing proof/design artifact;
it is not a proof that such a model is impossible. Exhausting a sampled graph
would certify only that sample and would fail the approved D-03/model gate.

## Required gate-closing work

1. Define complete room boundaries and all legal departure/landing/pose states,
   including support heights, non-center states and every permitted movement
   method. Treat unloaded or unmodeled relevant regions as unknown.
2. Establish a finite reduction or equivalent exact method that preserves
   relevant ray validity and modeled timing possibilities. Explain all ray
   direction classes, occlusion/boundary cases and state transitions. Merely
   choosing a coordinate resolution or relying on finite machine precision is
   not a practical completeness argument.
3. Implement the proven enumeration with cancellable bounded batches and
   immutable calculation inputs; test slab/non-center/rotation/boundary cases
   against independently enumerated small-domain oracles. Unknowns must prevent
   complete-room status. Do not introduce a fixed total search deadline.
4. Validate the narrow Noamm targeting bridge independently, as specified in
   `phase2-targeting-evidence.md`; establish attributable target-runtime landing
   and subsequent-departure evidence before physical movement admission.

Until this gate passes, the existing request remains truthful prerequisite
inspection. No finite-domain certificate or complete-room status is issued,
and dependent Crit movement stays blocked. Plan 02-02 task 1 is incomplete;
task 2 and its persistence/bridge implementation were not started. Independent
loadout Plan 02-03 can proceed because its dependency is Plan 02-01.

## Validation performed and limits

Read-only source, hash, ABI and method-body inspection only. No new production
code or test suite was created, so no RED/GREEN result is claimed for Plan
02-02. No target client launch, installation, server movement, runtime
comparison, model completeness proof or full-floor validation occurred here.
This documentation-only gate report requires no feature release or tag.
