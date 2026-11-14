---
phase: 02-time-optimized-room-travel
plan: 02-01-FIX-01
status: human_needed
date: 2026-11-14
---

# Room-selection failure verification

## Result

**Original live verification: FAIL / BLOCKED. Persistent root cause unresolved.**
User's authenticated F7 Alpha observation build accepted a room initially,
then silently rejected clicks after reopen and after restart/fresh run. Exact
artifact/dependency and required profile settings were confirmed. Plan 02-03
manual loadout observation cannot pass or resume acceptance yet. Phase 2 is not
advanced; no new completed plan or completed movement/application claim.

## Confirmed change

Silent rejection was reproduced in the real production decision seam and
repaired as a diagnostic stage: typed unchanged guard outcomes, pinned
corrective rejection feedback, bounded callback logs correlated with native
left-button serials. No geometry, run/generation, ambiguity, emergency/lifecycle,
GUI or capability gate is relaxed. No new gameplay actuator or loadout service.

This change makes the next actual failure attributable; it is not evidence
that room selection was restored. Full native render/event/server validation
is still required. Guide: `docs/phase2-map-selection-retest.md`.

## Automated evidence

| Check | Observed result |
| --- | --- |
| Production diagnostic RED | FAIL as expected, MapLayoutTest.kt:82 expected RUN_CHANGED got IGNORED, 8s |
| Expanded map-layout GREEN | PASS, 19s including daemon start |
| travel-request / travel-loadout / all regression | Pending packaged-source run |
| Native 26.2 compile/build + fixture isolation + metadata | Pending packaged-source run |
| Independent source review | Pending |

The map suite covers unchanged rejection admission, zero enqueue on invalid
states, lazy observed-geometry reads, popup reopen with fresh/stale frames,
FIFO preservation, fresh-run reset, GUI effect blocking and Esc stopping.
These are deterministic production-backed tests, not live F7 success evidence.

## Runtime investigation limits

Windows screenshot capture timed out twice. A developer-only read-only attach
probe failed before producing a state report; the target JVM crashed in
`jvm.dll` on `Attach Listener` (EXCEPTION_ACCESS_VIOLATION). Its source was
removed and no retry is planned. This new diagnostic failure is separate from
the original popup failure. No successful UI capture, new client launch or
server room-click retest was performed by this agent.

## Delivery / remaining work

Diagnostic development bundle/source/hash and installation result pending.
No new release/tag is justified as a completed persistent-click fix. Existing
v0.1.0 tag remains `4a2692201cdf62be22b5f5f1ad93d3fcbb744a9d`; immutable release
evidence and source are unchanged.

Obtain the first `Selection blocked [REASON]` and matching `Crit map input` /
`Crit map click` lines in the copied profile. If the screen is silent, bounded
native-only lines distinguish missing native callback delivery from rejected
screen decisions. Implement the evidenced mechanism after that trace, then
repeat initial/reopened/fresh-run room acceptance. Loadout cases remain separate.
