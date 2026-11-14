---
status: investigating
trigger: "Phase 2 map room-selection regression: clicking rooms stops working after reopening the popup and remains broken after restart in fresh F7 on Alpha. Blocks Plan 02-03 loadout observation. Record verification failure, diagnose, create the fix plan, implement and verify. Preserve all safety gates and immutable v0.1.0; do not advance Phase 2 or mark observation passed."
created: 2026-11-14
updated: 2026-11-14
phase: 02-time-optimized-room-travel
plan: 02-01
blocks: 02-03 manual loadout observation
---

## Symptoms

- Expected: Plain left-click on an actual known room queues a retained FIFO travel request and displays acceptance/destination, including after closing and reopening the popup.
- Actual: Initially worked once; after closing/reopening, clicks silently do nothing. Restart and fresh F7 on alpha.hypixel.net reproduce across multiple rooms, with no active destination or visible error.
- Error: No visible error reported.
- Timeline: Discovered during manual verification of source e46309f24ba9 observation build; artifact and Noamm 1.3.5 hashes match manifest; relevant settings enabled.
- Reproduction: Launch observation build, enter F7 on Alpha, enable map/Travel Loadouts, open popup, click rooms; also close/reopen and repeat.
- Verification result: FAILED / BLOCKED, reported by user. No loadout observation case passed; no Phase 2 advancement.

## Current Focus

hypothesis: Native rendered hit snapshots or their input/lifecycle/geometry validation reject legitimate clicks; current isolated tests omit runtime adapter boundaries.
test: Trace exact native render/input coordinate and room-snapshot rules against pinned Noamm and installed artifact, then reproduce using production-backed regression tests.
expecting: Identify a specific falsifiable rejection mechanism without weakening run/generation, ambiguity, GUI, or capability gates.
next_action: Finish automated/independent verification of the diagnostic candidate, then obtain the target popup's exact rejection/delivery trace before implementing the actual persistent-click repair.

## Evidence

- Existing branch codex/phase2-blockers; unrelated modified .planning/config.json and untracked Phase 1 01-PATTERNS.md must be preserved.
- Prior phase2-blockers debug session remains open for separate movement/application evidence gaps.
- User report establishes failed live verification, not a diagnosed root cause.
- Diagnosis-only investigator `/root/map_debug_research/map_investigator` inspected current native adapters, exact installed Noamm 1.3.5 bytecode and cached Minecraft 26.2 bytecode without executing the dependency or changing production.
- Exact Noamm MouseHandler mixin posts MouseClickEvent using actual button/action/modifiers and cancels vanilla only if that event is cancelled. Vanilla 26.2 onButton scales cursor coordinates and invokes Screen.mouseClicked; the modifier bit tests are Control=2 and Shift=1. No blanket Noamm popup mouse cancellation was established.
- Relevant inspected Noamm mouse subscribers Etherwarp and Debuff return while a GUI is open; InventorySearch requires AbstractContainerScreen. Other uninspected subscribers/installed addons remain possible, not ruled out globally.
- Exact MapRenderer odd/odd geometry matches roomSize+quarterRoom at the prior even tile origin. DungeonScanner adds separator RoomTiles to UniqueRoom, so oversized separator geometry alone does not prove differing-identity ambiguity.
- Confirmed source defect: NoammMapAdapter.current=false, MapContract.dispatchTravel=null and rejected enqueue all produce silent consumed clicks. Existing tests do not execute native draw/current or explain target-runtime rejection. The reported persistent rejection's exact branch remains undetermined.
- Recommended next step is typed selection rejection diagnostics and bounded native-button/screen-callback evidence, not relaxing any input/room/run/generation/ambiguity/capability gate. A target-runtime retest must identify the specific failed boundary before claiming room selection repaired.
- Fix plan recorded in 02-01-FIX-01-PLAN.md. Distinct map implementer /root/impl_map_regression reached usage limit; /root/impl_map_regression_finish inherited map-only edits and tests. Root owns shared raw-boundary observation/build/tracking.
- Meaningful map-layout RED: compiled, failed MapLayoutTest.kt:82 with expected RUN_CHANGED vs IGNORED (8s). GREEN same production decision plus expanded currentness/reopen/FIFO/fresh-run/safety tests PASS (19s).
- Native selection outcomes now use the same guarded typed production path. Rejection code is pinned above scrollable corrective text; bounded screen logs correlate with root-owned raw native left-press serials. No guard is weakened and no movement/loadout admission granted.
- Windows game capture failed with FrameArrived timeout, then window-capture timeout. An isolated read-only client-thread probe was attempted through JDK attach against verified copied-instance process 37172; loadAgent failed Premature EOF and no runtime report was obtained.
- The target JVM exited during that attempt. Its hs_err_pid37172.log records EXCEPTION_ACCESS_VIOLATION in jvm.dll on Attach Listener at 01:08:02 Eastern. This is a new probe-related JVM crash, separate from the original room-selection failure. Probe source removed; no further attach/retry permitted in this session. The user was informed; no game mod or class redefinition occurred via the failed probe.

## Eliminated

- hypothesis: Relevant map feature settings were simply disabled in the copied test profile.
  evidence: Read-only investigator inspection of the copied instance's relevant configuration found Dungeon Map enabled, Map Enabled=true, Cheater Map=true, Dungeon Map Popup enabled with keyboard M, and Travel Loadouts=true. This does not prove runtime event delivery.
- hypothesis: DungeonListener start-time getter creates a changing run identity every tick.
  evidence: Exact dependency bytecode inspection found DualTime.real is a stored final field, rather than an elapsed-time getter. Other lifecycle changes remain possible.
- hypothesis: Room identity getters return fresh random objects/string data each observation.
  evidence: Exact RoomTile.uniqueRoom and UniqueRoom name/center/rotation getters read stored fields. Scanner mutation remains separately possible.
- hypothesis: Resolution.push alone causes an uncancelled simple GUI-scale multiplier in this adapter.
  evidence: Exact Resolution.push multiplies the GUI pose by scale, and adapter's immediate reciprocal multiplication cancels that simple factor. Full renderer geometry remains under investigation.
- hypothesis: Odd/odd hit-area projection is plainly different from Noamm's renderer or every separator necessarily has a distinct missing UniqueRoom.
  evidence: Inspected renderer uses the same rectangle construction; scanner attaches separators through addToUnique. Actual runtime overlap remains observable evidence to acquire, rather than a proven static defect.
- hypothesis: A one-time MANUAL-before-GUI generation increment alone explains permanently rejected later clicks.
  evidence: Subsequent draw/tick publishes the current generation and an existing GUI pause prevents repeated first-pause fencing. Actual event ordering or missing callbacks must still be measured.

## Resolution

root_cause: Persistent click failure unknown. Confirmed diagnostic defect is silent consumption of adapter/dispatcher/enqueue rejections.
fix: Diagnostic stage of 02-01-FIX-01 implemented; actual persistent-click repair remains pending target evidence. No completed fix claim.
verification: Focused diagnostic regression RED then GREEN; native build/review pending. Live room selection failed; loadout observation remains blocked.
