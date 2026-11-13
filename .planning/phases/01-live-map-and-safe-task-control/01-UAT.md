---
status: complete
phase: 01-live-map-and-safe-task-control
source: [01-01-SUMMARY.md, 01-02-SUMMARY.md, 01-03-SUMMARY.md, 01-04-SUMMARY.md, 01-05-SUMMARY.md, 01-06-SUMMARY.md]
started: 2026-11-13
updated: 2026-11-13
---

## Current Test

[testing complete]

User confirmed tests 3–15 together: "pass to everything in uat".

## Tests

### 1. Find controls
expected: Crit Addons lists Dungeon Map Popup and Popup Key.
result: pass
reported: "yes it both works"

### 2. Open the dungeon map
expected: In a dungeon with Dungeon Map Popup and its Noamm prerequisites enabled, close the menu and press your Popup Key (default M) once. A centered dungeon map popup opens.
result: pass

### 3. Inspect discovery
expected: The popup matches Noamm’s discovered layout and updates as rooms become known.
result: pass

### 4. Click a room
expected: The popup stays open and consumes the click without starting a room action.
result: pass

### 5. Close the popup
expected: Pressing the popup key again closes the map.
result: pass

### 6. Missing prerequisites
expected: The Noamm toast names the disabled map prerequisite.
result: pass

### 7. Rebind the key
expected: The rebound key opens the popup after relaunch. Held, unbound and chat inputs do not toggle it unexpectedly.
result: pass

### 8. Map layout
expected: The map fits at different GUI scales and window sizes with extra information on or off.
result: pass

### 9. Empty map
expected: Outside a dungeon or before discovery, the popup shows no fabricated or stale rooms.
result: pass

### 10. Pause and resume
expected: In the development fixture, manual input, loss of focus and GUI pauses preserve the objective until all pause reasons clear.
result: pass

### 11. Death and revival
expected: The fixture pauses during death and revalidates actual state on revival.
result: pass

### 12. Stop and rearm
expected: Esc and fatal stop clear queued work until explicit rearm or a fresh run.
result: pass

### 13. Lifecycle transitions
expected: Boss entry, run end, exit and disconnect clear work and prevent stale effects in a later run.
result: pass

### 14. Shared Noamm actions
expected: The unrelated Noamm sentinel completes despite Crit cancellation.
result: pass

### 15. Release isolation
expected: The production release loads without the development fixture command.
result: pass

## Summary

total: 15
passed: 15
issues: 0
pending: 0
skipped: 0
blocked: 0

## Gaps

None reported.
