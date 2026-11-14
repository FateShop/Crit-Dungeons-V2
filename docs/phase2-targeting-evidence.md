# Phase 2 hypothetical targeting evidence

Status: **PENDING runtime validation; dependent physical movement blocked.**

Owner: `/root/impl_movement`, Plan 02-02, 2026-11-13 (America/New_York).
The finite movement-domain gate is separately blocked as documented in
`phase2-movement-model.md`. No targeting invoker was implemented or registered.

## Exact dependency and source

Installed artifact:
`C:/Users/Michael/AppData/Roaming/PrismLauncher/instances/26.2/minecraft/mods/NoammAddons-1.3.5-26.2-cheat.jar`.

Recomputed SHA256:
`6212888DDCE467FB0DA81BC3DF9E285C39867FC8AA9547BB4976EEC911F3F6FD`.

Pinned source:
[EtherwarpHelper.kt at 460cfaf5](https://github.com/Noamm9/NoammAddons/blob/460cfaf5d8760fa1146f5d2433715b7eca9bf319/src/main/kotlin/com/github/noamm9/utils/items/EtherwarpHelper.kt).
Both source and the installed method bodies were inspected read-only with
PrismLauncher's JDK 25 `javap -p -c`. Public source and bytecode agree on the
following specific behaviors; this does not certify all dependency behavior.

## Confirmed static findings

| Boundary | Source / exact bytecode evidence | Consequence |
| --- | --- | --- |
| Public hypothetical helper | `getEtherPos`, source lines 37–41; bytecode calls `getZeroPingCameraPos` at offset 37 and live `isCrouching` at 46 | An explicit input position alone does not isolate hypothetical evaluation. |
| Eye origin | Source constants `1.62` and `0.35`; bytecode offsets 41–59 | Crouched origin uses the helper's `1.27` vertical offset. Do not silently use live standing eye height. Departure/intermediate/final origins require the same treatment. |
| Prediction substitution | `getZeroPingCameraPos`, source lines 43–49; bytecode offsets 13–54 reads last pending prediction and enabled teleport type | A pending camera prediction can replace the supplied fallback origin. Prediction is not authoritative movement evidence. |
| Narrow candidate bridge | Private `traverseVoxels(Vec3,Vec3):EtherPos`, source lines 54–113; matching installed descriptor | An invoker could supply explicit crouched start/end vectors without the public helper's substitution, while retaining Noamm's algorithm. ABI compatibility alone does not validate it. |
| World access | Source lines 86–94; traversal bytecode offsets 357–455 reads current client level/chunks and calls Noamm validity/passability helpers | This operation belongs in guarded client-thread batches, with loaded-geometry checks. It is not safe to move directly onto a worker or treat a missing chunk as proven empty. |
| Surface clearance | `isValidEtherwarpBlock`, source lines 115–126; bytecode offsets 39–164 uses collision-shape height, ceiling and feet/head checks | Slab/non-full-block rules must remain Noamm-owned. The overlay validity helper does not supply a server landing acknowledgement. |
| Range | `getEtherwarpDistance`, source lines 28–35; bytecode offsets 105–140 returns `57 + tuned_transmission` | Crit must additionally enforce the approved maximum of 61; item capability and boundary semantics still need validation. |
| Camera landing prediction | Installed `ZeroPingCamera.doZeroPingEtherwarp`, offsets 286–320 | Adds `(0.5,2.05,0.5)` for fences/walls/fence gates, otherwise `(0.5,1.05,0.5)`. This is predicted camera geometry, not a proven canonical five-method state space. |

Source line references are one-based; method names and bytecode offsets identify
the inspected contracts independently.

## Required runtime evidence — all unperformed

- Verify the exact target-version Mixin actually applies and invokes Noamm's
  original traversal, without copied raycasting or mutation of its private state.
- Compare attributable target-runtime Noamm behavior with explicit hypothetical
  origins while the live player is uncrouched and while pending ZeroPingCamera
  predictions exist. Include departure, intermediate and final rays.
- Cover slabs, full and other relevant support surfaces, obstructions, unloaded
  chunks and the approved 61-block boundary. Distinguish the helper's endpoint
  voxel traversal rule from a measured server-accepted range.
- Observe actual server-confirmed landing/settling and subsequent departure
  coordinates. Keep camera prediction/local movement separate from authoritative
  observations, recording the operation/run/generation and server context.
- Issue capability evidence only for the actual validated artifact/model/server
  context. Runtime fixtures and successful compilation cannot replace this.

No applicable Minecraft 26.2 target runtime was established during this task.
There is no live PASS, physical movement verification or cached admission
certificate. The already-created empty travel Mixin configuration remains empty.
There was no dependency execution, new JAR installation or release for this
documentation-only investigation.
