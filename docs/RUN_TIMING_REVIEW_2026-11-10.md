# Blood Rush timing review — November 10, 2026

## Main finding

Room combat and movement execution dominate the observed runs. Pure Etherwarp path search is already measured in milliseconds in these samples. Packet-budget waits, landing confirmation, weapon changes, room traversal and retries are separate from search time. Faster search alone cannot remove most of the observed wall time.

Sources: the Prism 26.2 instance's `logs/latest.log`, `logs/2026-11-10-2.log.gz`, and timestamped `[Crits Incident]` records. These are observations of the pre-change builds below, not benchmarks of the new air-movement/heatmap build.

## Latest attempt: build 1.0+9d64d3d7f2f0

Window: 03:29:19–03:29:51 local log time. This attempt died in Layers; it did not complete a Blood rush.

| Stage | Observed time | Interpretation |
| --- | --- | --- |
| Start, entrance-door approach, loadout, travel to Chambers | about 4 s | Several actions and server waits, rather than one search |
| Chambers clear, including interruption/retry | about 15–16 s | Largest individual phase |
| Chambers → Multicolored, including door and loadout | about 4 s | Execution and room transition |
| Multicolored clear | about 2 s | Smaller/faster combat phase |
| Multicolored → Fairy → Layers, including door approach | about 6 s | Movement, doorway and loadout sequence |
| Layers health recovery → death | about 1–2 s | Killed by Crypt Dreadlord during retreat |

Chambers had a predicted-versus-actual Wither Impact landing mismatch at 03:29:25 and resumed after the parent's retry at 03:29:26. Expected position was approximately (-148.5, 69, -90.5), actual (-147.5, 70, -91.5). The displacement exceeded the existing confirmation tolerance. This is a prediction/execution issue, not slow route computation.

- 11 path searches: **69 ms total**, median **3 ms**, maximum **19 ms**.
- Four map-request-to-route-ready measurements: **100, 99, 98 and 97 ms**. Those include work beyond the solver itself.
- 29 rate-limited packet-budget waiting messages. That means budget contention occurred, not 29 seconds of waiting. The log does not provide an exact accumulated wait duration.
- Key acquisition happened in the same displayed seconds as room-clear confirmation in this sample, so key pickup was not an observed major delay here.

## Completed Blood arrival baseline: build 1.0+d3307a45d477

The archived run started at 02:31:24 and reached Blood at 02:32:12: **about 48 seconds**. This older build is a comparison, not the currently installed implementation.

| Stage | Observed time |
| --- | --- |
| Melon clear | about 12 s |
| Perch clear | about 3–4 s |
| Pedestal clear | about 14–15 s |
| Combined clearing phases | about 30–31 s, roughly two-thirds of the rush |
| Everything else, including start/travel/doors/loadouts | roughly 17–18 s |

Across that start-to-Blood window: 31 searches took **108 ms total**, median **3 ms**, maximum **14 ms**. There were 43 budget-wait messages, which again cannot be summed into seconds. Map route readiness took 98–153 ms for the five logged map requests.

Door approaches took roughly 2–3 seconds in several transitions. Loadout confirmations were generally within the same displayed second or the next. Some loadout work overlapped door opening, so adding those durations separately would double-count time.

## Blood Camp after arrival

The archived sample includes travel behind the pillar, LCM switching and camp preparation, but manual input interrupted it before the complete killing/portal sequence. It cannot establish complete camp runtime.

- The timer phase waited approximately **17 seconds** (02:32:14–31), intentionally tied to Watcher timing.
- Flux deployment confirmation was **107 ms**.
- Ragnarok server buff followed the request by approximately **3 seconds**, reflecting its channel.
- Gap travel took approximately one second at the log's resolution.
- Gyro uncertainty waited **1,314 ms** in that older build. Current source already replaced that older wait with shorter bounded ability settlement; this old measurement must not be attributed to the latest build.

## Current timing controls and useful targets to choose

| Operation | Current control / observation | What a new target would affect |
| --- | --- | --- |
| Ordinary stationary Wither Impact | 250 ms default attack interval | Combat cast frequency |
| Hyperion movement | New implementation removes added attack interval | Dispatch after confirmation, subject to budget |
| Mage beam | 250 ms default interval | LCM damage cadence |
| Weapon switch → click | One client tick when a change is needed | Approximately 50 ms nominal; budget can extend it |
| Path computation | 3 ms median in both samples | Already a small fraction of wall time |
| Map request → ready | Around 100 ms in latest sample | Capture, dispatch and publication overhead |
| Etherwarp/Hyperion landing confirmation | Server response required | No exact RTT distribution in these logs |
| Hidden-mob search | Coverage movement, rescan waits, candidate planning | Time until targets are rediscovered |
| Door approach | Roughly 2–3 s in archived transitions | Route execution and interaction preparation |
| Door opening / loadout | Server-authoritative; partially overlapped | Avoidable sequencing vs actual server wait |
| Recovery turn | Escape, bounded healing, recheck | Survival and return-to-combat delay |
| Camp Gyro → Ice → LCM | Ability settlement plus server feedback | Setup responsiveness and failure handling |

The best next performance comparison is the same room type with before/after combat duration, movement casts, stationary casts, budget wait time, and landing mismatches. Choose separate targets for ordinary-room clearing, miniboss clearing, door approach, weapon switching and room search; a single global delay cannot optimize all of them.

## Measurement limits

Human-readable log timestamps have one-second resolution, except explicit elapsed fields and incident timestamps. The current logs do not give an exact additive split of budget waiting versus RTT versus animation versus damage time. Background connectivity ray counts and saved-cache preloads are not direct foreground path-search durations and must not be added to route wall time. No claim of an exact per-operation breakdown or full completed camp profile is supported by these samples.
