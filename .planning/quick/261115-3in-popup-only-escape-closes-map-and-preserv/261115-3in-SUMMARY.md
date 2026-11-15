---
task: 261115-3in
status: incomplete
acceptance: human_needed
date: 2026-11-15
---

# Popup-only Escape amendment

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
verification and candidate source/hash pending. See sibling VERIFICATION.md.

The quick task's implementation delivery does not mark new in-game behavior,
loadout observation, Phase2 or any additional requirement complete. Summary
remains incomplete/human_needed until the user performs new-policy acceptance.
