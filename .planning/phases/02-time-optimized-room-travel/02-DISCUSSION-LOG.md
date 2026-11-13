# Phase 2: Time-Optimized Room Travel - Discussion Log

> Audit trail only. Planning, research and execution agents use 02-CONTEXT.md instead.

**Date:** 2026-11-13
**Phase:** 02-time-optimized-room-travel
**Areas discussed:** Travel through uncertain rooms; speed and movement feel; loadouts during travel; recovery and travel feedback.

The user requested area 1 first and the remaining areas afterward. All questions used the configured text mode. Initial shortcut-cost questioning was interrupted by the connectivity-cache discussion; the later explicit first-trip learning preference resolved it. The user requested more depth in area 1, then explicitly moved through areas 2, 3 and 4 and approved writing context.

## Travel through uncertain rooms

### How should travel handle unavailable intervening geometry?

| Option | Description | Selected |
| --- | --- | --- |
| Explore as needed | Alternative presented in the discussion | Yes |
| Wait for a fully known route | Alternative presented in the discussion |  |
| Other | Alternative presented in the discussion |  |

**User choice and notes:** Explore as needed using validated movement to gather geometry and update the route.

### What does the requested per-position connectivity score mean?

| Option | Description | Selected |
| --- | --- | --- |
| Number of directly reachable teleportable blocks | Alternative presented in the discussion | Yes |
| A different measure | Alternative presented in the discussion |  |

**User choice and notes:** The number of other teleportable positions directly reachable by Etherwarp. Cache the actual connections as well as this summary score, room-relative for reuse. Distinguish unknown, geometrically valid and physically verified connections.

### How should the room connectivity cache be populated?

| Option | Description | Selected |
| --- | --- | --- |
| Build progressively | Alternative presented in the discussion |  |
| Map the entire room first | Alternative presented in the discussion | Yes |

**User choice and notes:** Map the entire room first: calculate every teleportable position's connections before onward travel. The user plans thorough Alpha server testing to gather data for required rooms. First-trip speed is unimportant compared with faster future trips.

### What should happen on encountering an incomplete room cache?

| Option | Description | Selected |
| --- | --- | --- |
| Map it automatically | Alternative presented in the discussion | Yes |
| Stop and notify the player | Alternative presented in the discussion |  |

**User choice and notes:** Automatically gather missing geometry and complete the room connectivity map, then continue. Persist the results.

### Does complete mapping require physically testing every connection first?

| Option | Description | Selected |
| --- | --- | --- |
| Calculate all, verify as used | Alternative presented in the discussion | Yes |
| Physically verify every connection first | Alternative presented in the discussion |  |

**User choice and notes:** Calculate all geometric connections first; physically verify connections as routes first use them. Mapping completeness and empirical verification are separate states. Failed verification updates the graph and requires replanning under the existing requirements.

### Prefer a fully mapped route or investigate a potentially faster alternative?

| Option | Description | Selected |
| --- | --- | --- |
| Compare predicted total time including mapping | Alternative presented in the discussion |  |
| Use the fully mapped route | Alternative presented in the discussion |  |
| Resolve every potentially faster alternative first | Alternative presented in the discussion | Yes |

**User choice and notes:** Prioritize thorough first-time learning and persistent reuse. Investigate potentially faster alternatives rather than avoid them because mapping costs time. User: 'i dont really care how fast the first time arround is if it ultimately makes it faster moving forward'. This supersedes the earlier unanswered proposal to favor alternatives only when current-trip mapping cost is justified.

### When a new shortcut becomes discoverable on a later trip, when should it be investigated?

| Option | Description | Selected |
| --- | --- | --- |
| Investigate it immediately | Alternative presented in the discussion | Yes |
| Finish the current trip first | Alternative presented in the discussion |  |

**User choice and notes:** Immediately, accepting a slower current trip to improve future routes. Persist resulting connectivity and timing evidence.

### Continue this area or move to speed and movement feel?

| Option | Description | Selected |
| --- | --- | --- |
| Move to area 2 | Alternative presented in the discussion | Yes |
| Continue discussing room mapping and caching | Alternative presented in the discussion |  |

**User choice and notes:** Move to speed and movement feel; discuss loadouts and recovery afterward.

## Speed and movement feel

### How should aiming behave between movement actions?

| Option | Description | Selected |
| --- | --- | --- |
| Fast, smooth turns | Alternative presented in the discussion |  |
| Instant aim changes | Alternative presented in the discussion | Yes |
| More gradual turns | Alternative presented in the discussion |  |

**User choice and notes:** Instant aim changes to minimize aiming time; no added smoothing delay. This refines the earlier natural-movement wording for this behavior.

### How should the camera behave during verified cached Etherwarp sequences?

| Option | Description | Selected |
| --- | --- | --- |
| Follow each hop immediately | Alternative presented in the discussion | Yes |
| Follow confirmed movement | Alternative presented in the discussion |  |

**User choice and notes:** Follow each hop immediately using Noamm's compatible ZeroPingCamera behavior, while monitoring actual server state for corrections. Compatibility and hypothetical-origin targeting still require exact-dependency and live validation.

### How should walking and jumping sections behave?

| Option | Description | Selected |
| --- | --- | --- |
| Direct and time-efficient | Alternative presented in the discussion | Yes |
| Favor smoother paths | Alternative presented in the discussion |  |

**User choice and notes:** Direct and time-efficient: follow the fastest valid path, jump when useful, and add no decorative movement or pauses. Valid sequencing, cooldowns, safety and failure detection remain binding.

### Continue movement-feel discussion or move to loadouts?

| Option | Description | Selected |
| --- | --- | --- |
| Move to area 3 | Alternative presented in the discussion | Yes |
| Discuss movement feel further | Alternative presented in the discussion |  |

**User choice and notes:** Move to loadouts during travel.

## Loadouts during travel

### When should a required encounter loadout switch occur?

| Option | Description | Selected |
| --- | --- | --- |
| At the last safe point before combat | Alternative presented in the discussion | Yes |
| As soon as the encounter is identified | Alternative presented in the discussion |  |

**User choice and notes:** At the last safe point before combat. Keep the current loadout during approach, then switch and confirm actual application before engaging. Existing LCM/miniboss and RCM/normal-mob assignments remain binding.

### Which loadout should remain equipped after an encounter?

| Option | Description | Selected |
| --- | --- | --- |
| Keep it until another activity needs a different one | Alternative presented in the discussion |  |
| Return to RCM | Alternative presented in the discussion | Yes |

**User choice and notes:** Return to RCM as the default between encounters. Confirm application before continuing. Later required switches occur at the last safe point before the next encounter.

### Continue loadout discussion or move to recovery and feedback?

| Option | Description | Selected |
| --- | --- | --- |
| Move to area 4 | Alternative presented in the discussion | Yes |
| Discuss loadout behavior further | Alternative presented in the discussion |  |

**User choice and notes:** Move to recovery and travel feedback.

## Recovery and travel feedback

### How persistent should recovery be after repeated attempts make no progress?

| Option | Description | Selected |
| --- | --- | --- |
| Moderate: three failed recovery attempts | Alternative presented in the discussion | Yes |
| Persistent: five failed recovery attempts | Alternative presented in the discussion |  |
| Very persistent: ten failed recovery attempts | Alternative presented in the discussion |  |

**User choice and notes:** Stop after three failed recovery attempts without progress. Count actual execution failures, not mapping or calculation time. Log every execution failure, including recovered failures, with state/route evidence for later fixes. Terminal unreachable objectives still stop automation and generate the detailed required report.

### How much travel progress should be visible?

| Option | Description | Selected |
| --- | --- | --- |
| Compact HUD plus map details | Alternative presented in the discussion | Yes |
| Detailed HUD | Alternative presented in the discussion |  |
| Popup details only | Alternative presented in the discussion |  |

**User choice and notes:** Compact HUD plus map details: show active destination, current activity and queue count in the HUD; show detailed mapping and verification progress in the popup. Preserve Phase 1 silent ordinary manual-input/GUI pause and resume behavior; dependency/fatal notifications remain Noamm notifications.

## Final Context Gate

Options: Ready to write Phase 2 context; Explore more gray areas. User selected ready to write context (1).

## Agent's Discretion

Routine implementation methods, storage, progress accounting, HUD styling and logging format remain for research/planning within the locked requirements. No extra dependency or undocumented reduction in graph completeness was approved. Exact dependency bridges and live mechanics remain unverified.

## Deferred Ideas

None newly introduced. Existing later-phase gates remain assigned to their owning phases.
