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
| Packaged-source map-layout | PASS, 5s |
| travel-loadout | PASS, 4s |
| travel-request | PASS, 4s |
| all regression + native 26.2 compile/build + fixture isolation | PASS, 13s combined |
| Archive version/26.2/1.3.5 metadata and JAR/source/manual hashes | PASS |
| Independent source review | PASS with native/live limitations; /root/map_debug_research |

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

Diagnostic source: `858a639eb49c20feb387d563b7a6769753df2f91`.
Bundle: `build/map-selection/858a639eb49c/` with JAR, source.zip,
MANUAL-TEST.md, manifest.json and installation.json.
JAR: `Crit Addons-0.1.1-dev.map-selection+g858a639eb49c-26.2-cheat.jar`
(220237 bytes).
SHA256: `EE1D93911A39E03990B3FF944DA6275953E615B918B7140DF977FCC22A6FE1C2`.
Installed into the **26.2-loadout-observation** copied profile only, after
confirming its client was stopped, exact dependency/previous JAR hashes, and
all resolved file paths inside that copy's mods directory. Prior observation
JAR retained as `.jar.disabled`. Candidate copied hash rechecked; only one
enabled Crit JAR remains. No new client launch or live retest was performed.
Original **26.2** profile untouched. The packaging script itself never installs.

No new release/tag is justified as a completed persistent-click fix. Existing
v0.1.0 tag remains `4a2692201cdf62be22b5f5f1ad93d3fcbb744a9d`; immutable release
evidence and source are unchanged; remote tag rechecked after installation.

Obtain the first `Selection blocked [REASON]` and matching `Crit map input` /
`Crit map click` lines in the copied profile. If the screen is silent, bounded
native-only lines distinguish missing native callback delivery from rejected
screen decisions. Implement the evidenced mechanism after that trace, then
repeat initial/reopened/fresh-run room acceptance. Loadout cases remain separate.
