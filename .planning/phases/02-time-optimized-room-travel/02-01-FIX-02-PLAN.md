---
phase: 02-time-optimized-room-travel
plan: 02-01-FIX-02
type: bugfix
status: executing
requirements: [TASK-02, TASK-03, TASK-05, TASK-07, MAP-02, MAP-03]
verification: human_needed
---

# Attribute STOPPED_RUN and respect native keyboard window identity

## Evidence and scope

User's corrected diagnostic retest accepts Dip, then rejects after M reopen
with STOPPED_RUN, epoch1 and matching rendered/current generations. Native
and screen callbacks arrive. Actual log confirms transition between 00:10:35
and 00:10:38. Prior geometry/delivery hypotheses no longer explain the stop.

Researcher `/root/map_debug_research` audited exact intended Noamm and native
26.2 bytecode. M close -> Gui.setScreen(null) does not emit Escape or stop.
Lifecycle terminate clears epoch/stopped, unlike same-epoch stopped latch.
Current production stop writers reduce to fresh raw Escape, with no current
production fatal caller. The observed Escape's origin is not yet proven.

Concrete defect: native KeyboardHandler.keyPress offsets0-19 compares incoming
window with Minecraft.getWindow().handle() and returns19 on mismatch. Crit's
HEAD hook executes before this guard and ignores incoming window. An ignored
foreign-window Escape can therefore stop Crit. This defect is independently
reproducible, but it is not proof of the actual user's callback provenance.

## Ownership

- `/root/map_debug_research`: independent read-only research and final review.
- `/root`: coordinator/input integration, SessionKeyboardInput, keyboard mixin,
  ClientControlAdapter, regression tests, packaging and state/evidence.
- `/root/impl_map_regression_finish`: matching popup-binding open/close logs
  in DungeonMapPopup.kt only. Distinct from researcher and coordinator.
- Preserve existing config/untracked Phase1 patterns, other owners' changes,
  immutable v0.1.0 and all movement/loadout/stop admission gates.

## Task 1 — meaningful RED

Extract the actual production keyboard-to-input/stop path into a pure shared
SessionKeyboardInput seam, initially retaining the faulty source admission.
Test foreign-window Escape with real ManualInputState and SessionCoordinator:
it must not stop, clear work, or mark a key held. Demonstrate compiled RED on
that behavior, not a missing suite/type. Test matched-window real Escape,
M open/close with GUI/manual pause, repeats/releases, same-run non-rearm,
fresh-run reset, and unchanged fatal/lifecycle controls.

## Task 2 — minimal boundary fix and provenance

Forward the original window long through the native hook. On client thread,
validate it against the actual Minecraft window before mutating input/stop.
Keep raw observation ahead of Noamm cancellation for valid native input. Do
not use focus or a GUI exception to swallow genuine Minecraft-window Escape.
Do not clear stoppedRunEpoch on M close/open or ordinary input.

Record bounded Escape-only evidence: callback windowMatch/action, epoch/gen,
screen class/focus, accepted/transition outcome and a bounded class/method
call path at the original callback. No broad keylogging, text/chat, inventories,
credentials or stack arguments. Log fatal-stop transitions separately by code,
and actual matching popup OPEN/CLOSE before/after state. Native lifecycle flags
must remain distinct from a retained stop. No JVM attach/redefinition/probe.

## Task 3 — verification and isolated candidate

Run production-backed input regression RED -> GREEN, existing map/travel/loadout
and all regression, native26.2 build/isolation/metadata on JDK25/exact Noamm.
Independent review verifies real Escape is retained and no STOPPED_RUN bypass.
Package uniquely attributed development candidate with source/hash/manual guide.
Install only in copied profile if stopped; otherwise prepare bundle without
replacing loaded JARs. Preserve earlier test JAR disabled, no original changes.

Manual acceptance: fresh F7, queue Dip/known room, M-close/reopen repeatedly,
queue another FIFO request. Collect Crit run stop / Crit escape input / Crit
map toggle only if rejected. Test real Esc last: it must clear work and refuse
same-run passive rearm. A fresh dungeon must reset without old work. Only user
in-game results may resolve this blocker. Loadout tests and Phase2 remain
unpassed/blocked; no completed-feature release/tag while acceptance is pending.
