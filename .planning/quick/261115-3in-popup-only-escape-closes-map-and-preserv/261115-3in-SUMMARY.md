---
task: 261115-3in
status: incomplete
acceptance: superseded
date: 2026-11-15
---

# Popup-only Escape amendment

Superseded by explicit any-GUI/active-route-only amendment quick261115-4f7.
This popup-only implementation/build is not a match or passing evidence for
the new request. Historical test/build results below remain accurate for its
older scope; no new in-game acceptance is inferred.

User-approved policy captured in Phase1 D-14, Phase2 D-21, TASK-02 and current
project/roadmap/UI contracts. Prior M/FIFO/old-Escape/fresh-run test user-passed;
original behavioral debug blocker closed independently of this new acceptance.

Actual popup Escape now preserves active/FIFO/run and travel inspection, reusing
native dismissal. Other surfaces retain emergency Escape. Existing held-key
tracking, native-window guard, stop/fatal non-rearm, independent pauses,
revalidation, leases and lifecycle remain authoritative. Popup hint updated by
distinct map owner; root owns shared input/tests/docs/build. Planner/reviewer
identities and file boundaries are in docs/implementation-ownership.md.

Meaningful RED ec8b0f3 (8s), GREEN (4s), independent review PASS. Packaged-source
input/map-layout/loadout/travel-request each PASS (3s); all regression/native26.2
build/fixture isolation PASS (7s); metadata and archive integrity PASS.
Source `208fe65843a5535dc5d78bb311613b984e6e9fac`; development version
`0.1.1-dev.popup-escape+g208fe65843a5`. Bundle `build/popup-escape/208fe65843a5/`.
JAR226546 bytes; SHA256
`D30B2E79CCA55DE9BE251CEA2DAE086EF3DDFBB3031AF935DFD57EBD6F70D59C`.
Source.zip/manifest/manual included; not installed or launched. No new release/tag;
immutable v0.1.0 remote source rechecked unchanged. See sibling VERIFICATION.md.

The quick task's implementation delivery does not mark new in-game behavior,
loadout observation, Phase2 or any additional requirement complete. Summary
remains incomplete/human_needed until the user performs new-policy acceptance.
