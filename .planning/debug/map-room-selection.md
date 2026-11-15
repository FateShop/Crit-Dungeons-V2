---
status: resolved
trigger: "Phase 2 map room-selection regression: clicking rooms stops working after reopening the popup and remains broken after restart in fresh F7 on Alpha. Blocks Plan 02-03 loadout observation. Record verification failure, diagnose, create the fix plan, implement and verify. Preserve all safety gates and immutable v0.1.0; do not advance Phase 2 or mark observation passed."
created: 2026-11-14
updated: 2026-11-15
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

**Closed by user acceptance, 2026-11-15:** Manual M-close/reopen retained active
destination/FIFO; old-policy Escape cleared work and set STOPPED_RUN; fresh
dungeon allowed queueing again. This is user-observed behavior, not an asserted
artifact version or independent live test. It does not pass loadout application
or movement gates. The user's subsequent popup-only Escape amendment is separate
quick task `261115-3in`, with new behavior pending in-game acceptance.

hypothesis: User's intervening real Escape caused the intended same-run emergency stop. M does not rearm that stop. Separate foreign-window admission defect is fixed but was not established as this retest's cause.
test: Fresh dungeon, queue a known room, use only M to close/reopen and queue another FIFO request; test Escape only last. New candidate optionally adds source provenance and unrelated input-source correction.
expecting: Verify ordinary M-only reopen works without a prior emergency stop; retain real Escape and all same-run stop protections.
next_action: Original M/FIFO/old-Escape/fresh-run behavior user-accepted. Track the new popup-close Escape policy and pending acceptance in quick261115-3in, independently of loadout/Phase2 gates.

## Evidence

- User clarified via the exact between-success-and-first-STOPPED_RUN question: "Escape was also pressed". This supplies the missing actual input and explains the retained epoch1 stopped latch through the audited emergency path. M-close is not evidenced as causing a stop. Foreign-window input defect remains independently valid but is not claimed as the actual cause of this user's retest.

- 2026-11-15 user target retest: first click accepted "Queued travel: Dip · Active request"; M close/reopen then STOPPED_RUN. Native and screen callbacks delivered; earlier NO_ROOM had stopped=false; later STOPPED_RUN stopped=true, same epoch1, matching frame/current generations; GUI/MANUAL pauses present. Live blocker remains FAILED, not resolved.
- Read-only actual latest.log confirms ACCEPTED at 00:10:26 generation11; NO_ROOM at 00:10:33/35 generation11, then STOPPED_RUN at 00:10:38 generation16, epoch1 throughout. Later generation17/21/22 remain stopped. No raw keys/stop source were logged in that candidate.
- Current source has one stoppedRunEpoch assignment in SessionCoordinator.stop, called by emergencyStop/fatalStop. Only production invocation of emergencyStop is ClientControlAdapter.key for fresh Escape press; production fatal() currently has no caller outside the excluded development fixture. Lifecycle terminate clears epoch/stopped; GUI/manual pause fences generation without stopping. Source audit narrows writer, not yet provenance of actual Escape/synthetic input.
- Exact native26.2 KeyboardHandler.keyPress offsets0-19 compares callback window with Minecraft.getWindow().handle(); mismatch returns19. Crit HEAD hook previously ran before that and discarded window identity, allowing an ignored foreign-window Escape to stop/clear work. This source-admission defect is proven; actual user's callback window remains unobserved.
- Exact intended Noamm KeyboardMixin forwards original immutable KeyEvent/action. Audited M close -> Gui.setScreen(null), Screen.onClose, restoreToggleStates/resume/grabMouse paths do not synthesize Escape. Intended Noamm archive had no direct keyPress caller beyond Mixin target metadata. Other installed components/user key sources are not inferred absent.
- Plan02-01-FIX-02 records native window-boundary fix and source attribution. Root owns shared input/coordinator code/tests; distinct map owner adds matching-popup before/after logs. No attach/probe permitted.
- Meaningful RED committed 5033ec2: actual extracted production keyboard seam + coordinator fails foreign-window Escape regression, accepted=true / stoppedTransition=true / stopped=1 (15s). GREEN rejects before held-key/stop mutation and passes expanded input tests (4s); real Escape/release/dedupe/M-GUI/fatal/fresh-run behavior retained.
- Independent reviewer /root/map_debug_research PASS with limits: window guard matches vanilla, native signature forwards window/key/action correctly; bounded Escape-only/class-method logs, actual stop source and matching popup transition evidence added without broader keylogging or gate weakening. User's in-game root cause and correction still require verification.
- Packaged source1287838a0fdd748a4166c218ad86e673b5ba9adc: input PASS4s; map-layout/travel-loadout/travel-request PASS3s each; all/native26.2 build/fixture isolation PASS8s; archive metadata and JAR/source/manual hashes PASS. JAR226130 bytes, SHA2563C71B38278A0BC18DEF6A6D80DD20629E453D8850EE7CEEDF59A6A276462585C.
- Bundle build/map-selection/1287838a0fdd/ prepared, not installed/launched because copied client still running. Current loaded diagnostic JAR untouched. v0.1.0 remote tag rechecked unchanged. No attach, no release/tag, no blocker resolution or phase advancement.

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
- Generated probe class/JAR/manifest removed from build output too; original target crash report retained. No attach retry.
- Independent review /root/map_debug_research PASS with limits: no original guard/admission changes; bounded privacy-preserving logs; native delivery and persistent cause remain unverified.
- Packaged committed source 858a639eb49c20feb387d563b7a6769753df2f91: map-layout PASS5s, travel-loadout PASS4s, travel-request PASS4s, all regression/native26.2 build/fixture isolation PASS13s; metadata and JAR/source/manual hashes PASS.
- Diagnostic bundle build/map-selection/858a639eb49c/; candidate SHA256 EE1D93911A39E03990B3FF944DA6275953E615B918B7140DF977FCC22A6FE1C2, size220237. Installed in copied 26.2-loadout-observation mods only; exact old observation JAR retained disabled. No client launch/retest, no original-instance changes, no release/tag.
- Remote immutable v0.1.0 tag rechecked unchanged at 4a2692201cdf62be22b5f5f1ad93d3fcbb744a9d. Unrelated config/PATTERNS preserved.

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

root_cause: User confirms Escape between successful click and first STOPPED_RUN. That invokes the approved emergency stop, clears work and retains the stopped same-run latch. M-close/reopen does not rearm it. No actual M-induced false stop is established.
fix: Preserve emergency policy and retest fresh run using only M. Independent FIX02 input-source bug corrected by validating original native window before held-key/stop mutation, with bounded provenance. No STOPPED_RUN bypass or M rearm added.
verification: User explicitly passed prior M/FIFO, old Escape-stop and fresh-dungeon retest on 2026-11-15. Original behavioral blocker resolved; separate new popup-Escape policy acceptance pending quick261115-3in. No loadout/Phase2 PASS.
