---
phase: 02-time-optimized-room-travel
status: blocked
updated: "2026-11-15T08:29:09Z"
completed-plans: [02-01]
incomplete-plans: [02-02, 02-03, 02-04, 02-05, 02-06, 02-07, 02-08, 02-09, 02-10]
---

# Phase 2 execution checkpoint — technical evidence gates

## Current any-GUI / active-route amendment — 2026-11-15

Quick261115-4f7 supersedes popup-only policy: any actual GUI at Escape means
native normal dismissal preserving routes; no-GUI fresh Escape stops only an
actual active routing job, including calculation/temporary pause as explicitly
confirmed by user. Idle/enabled-only/unrelated active tasks with pending routes
do not trigger an Escape stop. Route identity comes from the actual coordinator
head's declaration, not settings/leases or queue names. D-15/D-22/TASK-02 updated.
Candidate source `a89554633f4b`, version `0.1.1-dev.gui-escape+ga89554633f4b`,
bundle `build/gui-escape/a89554633f4b/`, SHA256
`172AAA72418F63DE899A004404918D5BFACE721AE06A637763F7F2D68355F73B`.
Targeted/all/native26.2 build/isolation/integrity and independent review PASS.
Prepared only, not installed/launched/released; new in-game acceptance pending.
Exact manual guide `docs/phase2-gui-escape-retest.md`. The popup-only build below
is not a match for this request. No Phase2/loadout PASS or v0.1.0 mutation.

## Prior popup-only acceptance amendment — superseded 2026-11-15

User has passed prior M-close/reopen active destination/FIFO, old Escape-stop,
and fresh-dungeon queueing tests. Original room-selection behavioral blocker
is closed on that user evidence. No artifact/version or loadout result inferred.
New explicitly approved popup-only Escape close rule is tracked in quick task
`261115-3in`; it preserves work inside the actual popup and emergency Escape
elsewhere. New behavior is pending in-game acceptance. No Phase2 advance or
change to separate movement/application gates. Prior notes below are historical.
New-policy candidate `208fe65843a5` is prepared under
`build/popup-escape/208fe65843a5/`, SHA256
`D30B2E79CCA55DE9BE251CEA2DAE086EF3DDFBB3031AF935DFD57EBD6F70D59C`.
Targeted/all/native26.2 build/isolation/integrity and independent review PASS;
not installed/launched/released. New behavior human_needed in quick261115-3in
VERIFICATION.md; exact manual guide `docs/phase2-popup-escape-retest.md`.

## Prior verification regression — 2026-11-14 (user-accepted 2026-11-15)

**User clarification (2026-11-15):** Escape was pressed between accepted Dip
and first STOPPED_RUN. The observed retained latch follows approved emergency
policy; M reopen must not rearm it. The foreign-window admission fix below is a
separate proven defect, not the asserted cause of that retest. Fresh-run M-only
reopen acceptance remains pending; do not close blocker or pass loadout tests.

**2026-11-15 follow-up:** Diagnostic retest confirms same-epoch STOPPED_RUN
after initially accepted Dip, with native/screen delivery and matching generation.
FIX02 audits the M-close/stop chain and reproduces a missing native-window guard
letting foreign Escape stop Crit before vanilla discards it. That source bug is
fixed/tested, but actual user's callback origin remains unproven; real Escape and
STOPPED_RUN are enforced. Candidate `1287838a0fdd` is built/reviewed with all checks
passing, not installed while copied client runs. See `02-01-FIX-02-VERIFICATION.md`
and `docs/phase2-map-selection-retest.md`. Blocker remains open until actual
corrected in-game behavior is verified; no loadout acceptance or Phase2 advance.

**FAIL / BLOCKED (user-reported target-runtime verification).** The isolated
26.2 observation build initially queued one room, then plain room clicks stopped
responding after popup close/reopen; restart and fresh F7 on alpha.hypixel.net
also fail across multiple rooms. The user verified both artifact hashes and
enabled settings. No destination, acceptance response or error is visible.
This reopens Plan 02-01's native click-to-request path and prevents Plan 02-03
manual capture. It is not a passed loadout test or permission to advance Phase 2.
Investigation/fix plan/evidence: `.planning/debug/map-room-selection.md`.
Immutable v0.1.0 remains at `4a2692201cdf62be22b5f5f1ad93d3fcbb744a9d`;
no replacement/force-tag/re-upload is authorized or needed.

Diagnostic candidate `858a639eb49c` is now built/tested/reviewed and installed
in copied `26.2-loadout-observation` only, prior JAR disabled/preserved. Exact
version/source/hash/check evidence: `02-01-FIX-01-VERIFICATION.md`; manual next
trace: `docs/phase2-map-selection-retest.md`. Actual cause/restored selection
remain unverified. No phase advancement, passed observation, new release/tag
or original-profile changes. A JDK attach diagnostic crashed the old test JVM;
probe removed, no retry. Candidate has not been launched by this agent.

Phase 2 has **1/10 plans complete**. Plan 02-01 request/inspection behavior is
verified; it does not establish complete travel. Plan 02-02 task 1 is blocked
before finite-domain certification. Independent Plan 02-03 has a tested native
settings/read-only observation slice, but **both of its tasks remain incomplete**.
Plans 02-04 onward depend on the unfinished Wave 2 gates and were not dispatched.
No requirement was silently weakened or marked complete to bypass these gates.

## Source and ownership

Original execution source branch: `main`; blocker debug now uses
`codex/phase2-blockers` (see appended handoff). Distinct map,
movement, loadout, Clear/Rush and shared-coordinator identities/file ownership
remain recorded in `docs/implementation-ownership.md`. All work was confined to
this repository and intended dependencies. The pre-existing untracked Phase 1
`01-PATTERNS.md` remains untouched.

| Slice | Commits | Actual outcome |
| --- | --- | --- |
| Completed 02-01 | `1de8480`, `144fe24`, `6b55d79`, `00a69e2`; summary `7dfd049`; tracker `6aa318c` | Real map-selected FIFO objectives, read-only inspection and strict evidence admission |
| Blocked 02-02 | `325aca6` | Dependency/source findings and concrete finite-domain/targeting blockers documented; 0/2 tasks complete |
| Partial 02-03 RED | `c74a6a0` | Real production observation journal failed a stale-generation test before GREEN |
| Partial 02-03 implementation | `bff1697`, shared support `5f23c3c` | Native integer settings and fenced read-only existing-Noamm loadout observer; no automatic selection/application service |
| Partial 02-03 evidence | `944ece3` | Exact ABI/source, collector limitations, tests and capture handoff documented; 0/2 tasks complete |

There is deliberately no `02-02-SUMMARY.md` or `02-03-SUMMARY.md`: neither plan
met its full acceptance criteria. On resumption, read this checkpoint before
applying the generic missing-summary recovery gate. These known partial commits
must be inspected and continued, not blindly re-executed or reverted. Existing
meaningful RED/GREEN evidence for the partial collector must not be fabricated
again or interpreted as completion of authoritative application handling.

## Gate 1 — complete finite movement model and hypothetical targeting

Read `docs/phase2-movement-model.md` and `docs/phase2-targeting-evidence.md`.
One center ray per target block is not a completeness argument: the documented
off-center visibility counterexample shows how another ray can reach a target
whose center ray is obstructed. Walking, jumping, ordinary AOTV, Wither Impact,
surface settling and manual movement introduce noncanonical departures whose
validity and modeled-time possibilities also require preservation.

The missing artifact is a complete finite representative reduction or equivalent
exact method, with a proof covering the approved five-method domain, crouched
origins, support heights/slabs, all relevant rays and validity/timing boundaries.
No such proof was established here; this is not a proof of impossibility.
No sampled room graph, fake completeness certificate, duplicate targeting
algorithm or physical probe was substituted.

Next movement work must establish that argument, implement and independently
check its enumerator, then compare the minimal existing-Noamm hypothetical
targeting bridge in the actual 26.2 runtime, including pending ZeroPingCamera,
uncrouched live pose, slabs and the 61-block boundary. Actual room coverage and
first-use server confirmation remain separate after domain validation.

## Gate 2 — authoritative current-operation loadout application

Read `docs/phase2-loadout-evidence.md`. Exact source/body inspection establishes
Noamm selection and eligibility behavior, not a semantic applied-loadout
acknowledgement. No attributable authenticated target-runtime success/rejection
trace was observed. Menu closure, sending a selection, generic inventory updates,
local prediction, arbitrary delays and message fingerprints cannot certify it.

The partial collector now provides a safe way to acquire evidence:

1. Use an authenticated **Minecraft 26.2** client with the intended Noamm
   **1.3.5 cheat** dependency. The intermediate addon below has **not** been
   installed; installation/target launch and real capture are still outstanding.
2. In Noamm's existing Crit Addons tab, enable **Travel Loadouts** and queue a
   known room in the map. Close the map normally. The active request supplies
   read-only capture identity; missing runtime dependency/server identity blocks
   capture. All movement gates still remain unsatisfied.
3. Use Noamm's existing `/loadout` manually. A genuine received loadout menu
   begins observation; use the existing selection control while retaining
   attributable pre-state, slot/container identity and ordered responses.
   The observer sends no commands/clicks, closes no screens, and never issues
   APPLIED/VALID. It cannot infer whether an outgoing click was human-generated.
4. Inspect the actual on-screen response and equipment state alongside the
   bounded journal. Existing `PogObject` writes to
   `config/NoammAddons/crit-loadout-observations.json` under that target
   Minecraft directory **only if capture and persistence actually succeed**.
   No trace file is claimed to exist yet. Raw private/player chat is not saved;
   response fingerprints alone cannot establish message semantics.
5. Establish a success/rejection predicate that distinguishes the **current**
   selection and relevant loadout components. Then complete the existing-Noamm
   bridge, operation-attributable application service, item/resource audit and
   recorded success/rejection/ambiguity tests. A prior bootstrap success never
   substitutes for later selections' own application evidence.

The collector is bounded to 256 events per session and eight process sessions;
capacity, duplicate selections, off-thread gaps or stale/cancelled context are
explicitly incomplete/ambiguous. GUI/manual observation is not an action lease.

## Actual automated verification

JDK 25 is Prism's `java-runtime-epsilon`. Intended installed dependency SHA256:
`6212888DDCE467FB0DA81BC3DF9E285C39867FC8AA9547BB4976EEC911F3F6FD`.

| Check | Actual result |
| --- | --- |
| 02-01 production-backed travel-request | GREEN, 5 seconds; final rerun 4 seconds |
| 02-01 map-layout | PASS, 16 seconds |
| 02-01 all/build/fixture isolation | PASS, 10 seconds |
| 02-03 production collector RED | Expected stale-generation assertion failure, 10 seconds |
| 02-03 travel-loadout | GREEN, 5 seconds; final focused rerun 4 seconds |
| 02-03 existing all + native Kotlin/Java compile | PASS, 7 seconds |
| 02-03 build + fixture isolation | PASS, 5 seconds; final exact-source rerun 4 seconds |

Loadout tests execute the actual pure collector and check current operation,
run/request/generation/hash/server/menu/slot fencing, cancellation, ambiguity,
bounded storage, defensive snapshots and absence of inferred application.
Inputs are deterministic fixtures, not successful live server traces. Native
settings presentation/persistence and packet event integration compile but
remain untested in the actual target client. Phase 1 authentic UI/dungeon
acceptance also remains pending.

## Intermediate artifact, not a release

Local build output: `build/libs/Crit Addons-0.1.0-26.2-cheat.jar`, 210680 bytes.
SHA256 after the final partial-collector build:
`0B4F5413E45A6D56BD4A9ECC3707D4BF13AC09B2D58CD1C71DAD1E60A165BEB6`.
It was built from the source now committed through `5f23c3c` and is an
**intermediate development artifact**, not the immutable previously published
v0.1.0 release asset. It was not installed, uploaded, tagged or released.
No new completed-feature release is justified while the phase's hard behavior
remains incomplete. Do not overwrite or describe the published v0.1.0 asset as
this intermediate JAR.

## Resume order

Resolve the finite representative/proof and live hypothetical-targeting gates
for 02-02; collect authenticated existing-Noamm loadout traces and finish 02-03.
Continue each from its current source/evidence rather than restarting completed
partial work. Only then dispatch 02-04 and later dependent plans. Update this
checkpoint and STATE with actual outcomes; no generic approval may stand in for
mathematical or attributable runtime evidence.

## Blocker debug handoff — 2026-11-13

GSD session: `.planning/debug/phase2-blockers.md`. The user requested resolution
of movement completeness and an isolated 26.2 loadout observation test build.
The observation build is prepared; **movement completeness is not resolved**.
Neither plan's completion count changes. Requirements, production behavior,
pre-existing config edits and the untracked Phase 1 patterns are preserved.

Distinct researcher `/root/movement_research` and movement implementation owner
`/root/impl_movement_debug` independently investigated the model. Exact Noamm
`InstantTransmissionHelper` canonicalizes predicted ordinary AOTV/Wither Impact
landing coordinates; this corrects an overly broad possible interpretation of
the earlier report. It does not justify canonicalizing arbitrary actual
departures, walking/jumping, velocity or server settling. Visibility equivalence
alone cannot preserve future travel time. The missing deliverable is a complete
five-method state/transition/timing specification and a practical exact
representation with a coverage/termination argument. The symbolic alternative
in `docs/phase2-movement-model-analysis.md` has unresolved premises; it is not a
certificate or implemented solver. No sampled graph or completeness flag added.

Loadout replacement owner `/root/impl_loadout_debug` found no confirmed collector
bug requiring production changes. The new guide documents a copied Prism
instance, exact dependency/hash checks, Noamm **Auto Close On Use** behavior,
ten manual cases, journal preservation and rollback. A retained GUI baseline
avoids truncating responses at a new manual/GUI generation fence; truncated
cases remain explicitly incomplete. Actual success/rejection traces are still
required before selecting a current-operation acknowledgement predicate.

Source commit: `e46309f24ba94d9d0e9d84e764a21884ab5b2d16`.
Bundle: `build/loadout-observation/e46309f24ba9/`.
Artifact: `Crit Addons-0.1.1-dev.loadout-observation+ge46309f24ba9-26.2-cheat.jar`
(210706 bytes).
SHA256: `DFD7478865B0B8FDD66F4D31E70BFFE5318D3E70830D6E9EF91E173954DC6EC2`.
`manifest.json` also records dependency, source-archive and instruction hashes;
`source.zip` and `MANUAL-TEST.md` accompany the JAR. This distinct development
version does not overwrite or represent the published v0.1.0 artifact.

`scripts/Build-LoadoutObservation.ps1` reproduces the bundle from committed
executable source, verifies the exact dependency and JDK 25, and refuses dirty
source packaging. It does not install, launch, tag or publish anything.
Observed checks: dirty-source refusal PASS; focused `travel-loadout` PASS (3s),
`travel-request` PASS (3s); Phase 1 `all` regression, native 26.2 build and fixture
isolation PASS (4s combined); archive Fabric version/26.2/1.3.5 metadata PASS.
Configuring the registered 26.3 Gradle project is not a 26.3 build or support claim.
No target client, live test or loadout trace was observed. No completed feature
or bug fix was implemented, so this incomplete test artifact has no release/tag.
