# Clear All mode

Clear All clears every normal, rare, and miniboss room on Noamm's dungeon map. Puzzle, Trap, Fairy, Entrance, and Blood/Watcher rooms are not clear targets. Fairy and Entrance can be used as transit rooms. It does not collect secrets or solve puzzles.

## Controls

- In Crit GUI → Auto Clear, enable **Clear All mode**, then press **Clear All**.
- The M map has a **Clear All** button.
- `/crit clear all` or `/crit clear all start` selects and starts the mode.
- `/crit clear all stop` stops its active run; `/crit clear all status` reports progress.
- Existing `/crit clear stop` and Stop all also cancel it.
- **Auto-start dungeon clear** uses the existing saved automatic-start setting. With Clear All selected, dungeon start equips RCM and starts Clear All. Otherwise it starts Clear to Blood.

Clear All and Blood Camp are mutually exclusive saved feature toggles. Enabling Clear All disables/stops Blood Camp; enabling Blood Camp disables/stops Clear All. Starting ordinary Clear to Blood selects that mode instead of Clear All. Enabling a mode alone does not start a live run unless automatic-start is enabled and a dungeon starts.

## Behavior

The existing room-by-room runner handles confirmed travel, full multi-section room combat, server clear checkmarks, gear changes, health recovery, key pickup and doorway opening. Clear All supplies a new topology policy: breadth-first travel toward the nearest mapped uncleared combat room, backtracking through cleared rooms to visit branches. Already visited does not mean cleared. It prefers open/key-free branches before a Wither door that currently needs an unavailable key. Doors already opened by teammates remain usable. Automatic leap-to-door-opener is suppressed in this mode so it cannot skip outstanding branches.

After known goals, the policy explores discovered unresolved doorways/unidentified connected rooms. Unknown or disconnected combat rooms keep the task waiting rather than declaring success. Completion requires every identified combat room to have its server map clear mark, no remaining unexplored mapped frontier/unknown room, and Noamm's complete scan flag. The HUD/menu show provisional cleared/identified counts; that denominator may grow as mapping proceeds. No Blood Camp handoff or Watcher routine is invoked.

A single existing controller owns movement and attacks. Stop, mode switching, feature disable, death/world-change handling and child cleanup reuse its lifecycle. A failed route or interrupted room clear follows existing bounded retry/backoff and cannot mark a room cleared locally.

## Verification

Build/check runs deterministic topology tests for room-type eligibility, separate branches, backtracking, Fairy transit, unknown frontiers, disconnected targets, keyless-door alternatives, graph cycles and no premature completion, plus existing combat, map, packet and lifecycle-policy regressions. Mutual exclusivity is enforced in both features' enable paths and reconciled after configuration loading. Live full-map completion, GUI layout, and server acceptance still require a dungeon run; no live run is started by the implementation task.
