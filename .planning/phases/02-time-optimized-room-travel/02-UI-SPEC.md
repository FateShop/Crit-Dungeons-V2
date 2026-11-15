---
phase: 02
slug: time-optimized-room-travel
status: approved
reviewed_at: "2026-11-13T20:49:59Z"
shadcn_initialized: false
preset: none
created: 2026-11-13
---

# Phase 2 — UI Design Contract

> Native Minecraft 26.2 / NoammAddons 1.3.5 cheat contract, prepared by `/root/ui_research_phase2` under `$gsd-ui-phase 2`. Specifies intended behavior; contract approval is not implementation or live verification.

## Design System

| Property | Value |
|----------|-------|
| Tool | Existing Noamm Feature/settings/HUD helpers and native Minecraft Screen; no web UI tool |
| Preset | Not applicable |
| Component library | Existing Noamm map renderer, configuration controls, text/render helpers and NotificationManager |
| Icon library | Existing Noamm map assets only; no new decorative icons |
| Font | Existing repository/Noamm font treatment; preserve map-owned typography |

**Authority:** `02-CONTEXT.md` D-01–20, its delegated HUD dimensions and routine diagnostic presentation; `02-RESEARCH.md`; `.planning/REQUIREMENTS.md` MAP-03, TASK-01, NAV-01–08, LOAD-01–04, DIAG-01; Phase 1 `01-CONTEXT.md` D-01–13 and approved `01-UI-SPEC.md`. Layout/token defaults below inherit Phase 1 unless identified as new delegated defaults. No new product answers were solicited or invented.

**Detected state:** `DungeonMapScreen.kt` already draws the centered panel with 35% black backdrop, dark surfaces, 20-unit title and 12-unit hints. `MapContractLayout.kt` supplies `MapPanel` and uniform `MapFit`. `MapContract.kt` and `DungeonMapPopup.kt` implement existing availability, binding and prerequisite behavior. Current mouse handling consumes clicks and displays unavailable-action copy; Phase 2 replaces that boundary for travel only. `SessionState.kt` exposes active and pending task identities, pause reasons and revalidation state; presentation must consume coordinator-owned state rather than create another queue. No existing Phase 2 HUD or travel UI was found. Root `.codex/skills/` and `.agents/skills/` are absent. No `components.json`, web package manifest or Tailwind configuration was found: this Kotlin/Fabric/Stonecutter project does not meet the shadcn initialization condition. No registry/package/font installation is required.

Use the intended pinned dependency from research: source `460cfaf5d8760fa1146f5d2433715b7eca9bf319`, artifact SHA256 `6212888DDCE467FB0DA81BC3DF9E285C39867FC8AA9547BB4976EEC911F3F6FD`. This UI research inspected current repository artifacts only and adds no claim of new binary inspection, bridge feasibility or live acceptance. No historical custom project was inspected.

## Layout and Component Inventory

| Component | Contract | Source |
|-----------|----------|--------|
| Existing popup | Preserve centered 360 × 360 logical-unit target, each dimension capped at 75% of viewport and rounded down to a multiple of 4. Gameplay remains visible around it. Retain title **Dungeon Map**, backdrop, live Noamm rendering and actual keybinding hints. | Phase 1 approved contract/current MapPanel |
| Travel affordance | Footer action text **Left click: Queue travel**. Show hovered actual room identity as text in details. Do not recolor room fills or replace Noamm markers. Derive hit-testing from the exact map fit and current Noamm room geometry, including multi-tile rooms. | MAP-03, D-19; delegated presentation |
| Detailed popup body | Header → map → diagnostic viewport → fixed action/exit footer. After header/footer/padding, reserve at most 72 units and at most one third of the remaining body height for diagnostics; give the rest to the uniformly fitted map, with the normal gap between. Diagnostics scroll independently; no full-panel growth. | D-16; delegated dimensions |
| Diagnostic viewport | Read-only text, 12-unit label role. First lines show active destination/activity/queue, current learning room, geometric coverage and physical verification. Remaining rows contain missing data, modeled timing, cache validity, recovery and latest failure/report evidence. Scroll only when pointer is inside this region; clip to its rectangle. Display **Scroll for details** when overflow exists. | D-01–07, D-14–17; delegated presentation |
| Compact gameplay HUD | Three rows: **Destination: {room}**, **Activity: {activity}**, **Queued: {pending count}**. Default top-left anchor at (8, 8), 280-unit target width, 72-unit baseline height, 8-unit padding. Use existing Noamm HUD placement integration where available. Width caps at viewport minus 16 units; wrap actual room names and increase height by 18-unit lines when needed. No additional HUD settings engine. | D-16; dimensions delegated |
| HUD visibility | Render while an active task or pending work exists in the current run; hide when no work remains. Hide the duplicate HUD while the map popup is open because its details include the same information. Do not overlay unrelated GUI controls. Death/manual/GUI pauses preserve task presentation without transient pause messages. | D-16–18; routine presentation default |
| Loadout settings | **LCM Loadout**, **RCM Loadout** under **Crit Addons**, native Noamm integer control with step 1 and range 1–9. Delegated control defaults: 1 for each; these numbers are configuration, never evidence of available or applied equipment. Persist through existing settings. | LOAD-01, D-13; default values chosen as ordinary UI defaults |
| Notifications | Reuse NotificationManager for missing dependencies, essential resources, rejected/unconfirmed required loadout application and fatal failures. Do not add a new toast system or per-hop/per-recovery toast. | CORE-04, LOAD-04, D-15–18 |

Keep the existing map availability/empty states. Partial known information remains rendered; a learning job must not replace an available map with a whole-map spinner. Map hit targets must follow resize, GUI scale, actual returned extra-info bounds and current transform, never a stale independent grid. Blank regions, doors without a room hit and unknown omitted rooms do not enqueue a guessed room. Consume popup clicks so they cannot use items, attack, or invoke Noamm teammate-leap actions.

For compact panels (either dimension below 300), use existing 8-unit padding and 4-unit gaps. Footer instructions wrap, with exit/emergency wording always visible. When body space cannot fit one 18-unit diagnostic line and a positive map rectangle, use **Increase the window size or lower GUI Scale to view the map.** rather than clipping or inventing a full-screen layout; disable map dispatch in this fallback, preserve keyboard exit and cancellation. Scrolling details must not dispatch travel. No animations, pulsing activity colors, skeleton map tiles or decorative art.

## Spacing Scale

All values are logical Minecraft GUI units after GUI scaling, inherited from Phase 1; not physical display pixels or CSS pixels.

| Token | Value | Usage |
|-------|-------|-------|
| xs | 4 | Compact gaps and wrapped hint separation |
| sm | 8 | HUD inset, regular component gaps, compact popup padding |
| md | 16 | Normal popup padding and total HUD viewport margin |
| lg | 24 | Header line box; empty-state separation where space permits |
| xl | 32 | Outer breathing-room target |
| 2xl | 48 | Reserved token; no invented section |
| 3xl | 64 | Reserved token; no invented section |

Exceptions: renderer-owned room geometry, native Noamm controls/notifications, measured glyph widths, uniform map fit and centering may be fractional or outside the wrapper scale. Text line boxes are typography, not spacing tokens. HUD baseline height 72 and target width 280 are multiples of 4. Do not snap room geometry to wrapper spacing.

## Typography

Exactly three sizes and two semantic weights, inherited from Phase 1. Current popup uses Minecraft `font` with measured scaling and native bold; use that existing route for popup additions. Use supported Noamm HUD text helpers for HUD integration, matching these logical sizes. No font asset or numerical-weight implementation is added.

| Role | Size | Weight | Line Height |
|------|------|--------|-------------|
| Body | 16 | regular (400 semantic) | 1.5 / 24 units |
| Label / compact body / HUD | 12 | regular (400 semantic) | 1.5 / 18 units |
| Heading | 20 | bold (700 semantic) | 1.2 / 24 units |

Use heading for popup/empty headings, body for empty explanations, label for diagnostics, HUD and key hints. No display size. Existing Noamm map labels, menu controls and notifications retain native typography. Wrap measured text; do not truncate unknown-data qualifiers, corrective actions or key names. Diagnostic viewport scrolls long report locations rather than omitting them. Use actual localized key display names, including the unbound representation.

## Color

Inherited Phase 1 chrome hierarchy; 60/30/10 is an intended balance for new chrome, not a pixel quota and not a rule for Noamm's map.

| Role | Value | Usage |
|------|-------|-------|
| Dominant (60%) | `#18181B` | Opaque popup and HUD text backgrounds |
| Secondary (30%) | `#27272A` | Header, footer and diagnostic support surface |
| Accent (10% maximum) | `#A78BFA` | Actual popup-key token and native keyboard-focus indication |
| Destructive | `#F87171` | Immediate Esc cancellation wording only |
| Primary text | `#FAFAFA` | Titles, destination, activity and core progress |
| Secondary text | `#D4D4D8` | Supporting details and instructions |

Accent reserved for: actual popup binding and keyboard focus only. Do not introduce colored room overlays, heat-map fills, status badges or progress pulses. The required persisted connectivity score is data; present **Outgoing connections: {count}** in details if a relevant position is already selected by the active job. It does not justify changing Noamm room colors or adding a new position-selection UI. Unknown/geometric/verified/failed states use explicit text. Preserve Noamm's own map colors and existing notification severity styling. Check actual text contrast over opaque surfaces at supported GUI scales.

## Copywriting Contract

| Element | Copy / behavior |
|---------|-----------------|
| Primary CTA | **Queue travel**; footer **Left click: Queue travel**. No new Start button. |
| Exit hint | **{Popup Key} / Esc: Close map (keep routes) · Gameplay Esc: Stop active route** (D-22 amendment; new acceptance pending) |
| Phase boundary hint | **Room clearing and secrets are unavailable in this version.** Ctrl-left/Shift-right do not fall through to plain travel. |
| Accepted queue feedback | **Queued travel: {room} · Position: {pending position}** in popup details after successful coordinator enqueue; pending positions are one-based and exclude the active task. Persistent queue count updates immediately; no toast or popup closure. |
| Destination label | **Destination: {room}**; when only queued work exists use **Destination: None active**. |
| No active work heading | **No travel queued** |
| No active work body | **Left click a known room to queue travel. Close the map with {Popup Key} to allow travel to continue.** |
| Outside dungeon heading/body | **No dungeon map** / **Enter a dungeon to view Noamm's available map information.** |
| No map data heading/body | **No map information yet** / **Noamm has not supplied map information for this run. The map updates as information becomes available.** |
| Unknown room identity | **Unidentified room at {known map coordinates}** only if Noamm supplies that room geometry; never invent an identity or destination for an omitted room. |
| LCM setting help | **Noamm /loadout slot for minibosses and designated LCM encounters (1–9). Application must be confirmed before combat.** |
| RCM setting help | **Noamm /loadout slot for normal enemies and between encounters (1–9). Application must be confirmed before continuing.** |
| Dependency toast | Preserve existing **Dungeon Map Popup** prerequisite messages naming actual disabled **Dungeon Map**, **Map Enabled** and **Cheater Map** settings. Other mandatory features use their actual checked names: **Enable {feature/setting} in Noamm, then try again.** Never enable dependencies automatically. |
| Missing-item fatal example | **Crit Addons stopped** / **Required Dark Claymore was not found. Equip it in your configured LCM loadout. Current work was cleared.** Name the actual missing item/ability/resource and corrective action. |
| Loadout fatal example | **Crit Addons stopped** / **RCM loadout {slot} could not be confirmed. Check that slot in Noamm's /loadout menu. Current work was cleared.** Use **was rejected** only with actual rejection evidence. |
| Terminal unreachable | **Crit Addons stopped** / **Could not reach {room} after 3 failed recovery attempts without progress. Current work was cleared. Check the blocked route and required movement resources before queuing another travel request. Report saved: {actual location}.** Corrective guidance remains visible if report saving fails; the report clause appears only after a successful write. |
| Report-write failure | **The diagnostic report could not be saved: {concrete reason}.** Append to the fatal explanation; do not claim a report exists. |
| Destructive confirmation | **Stop active route and clear queued routes**: fresh Esc with no GUI and an actual active route job only; includes calculation/pause. Any GUI uses normal dismissal preserving routes; idle/unrelated active work does not trigger an automation stop. Preserve settings. No delete-cache/history/reorder control is introduced. |
| Size fallback | **Increase the window size or lower GUI Scale to view the map.** |

No toast, banner or transient status text for ordinary GUI/manual pause/resume. Retain the last substantive activity and its counters while paused; do not label it **Paused** or **Resuming**. Static footer guidance explains the map's GUI pause rule. On normal completion advance the queue; hide idle HUD rather than announce generic success. Never say a click reached/completed a room before actual execution evidence.

## Activity and Evidence Contract

| Activity text | Detailed evidence required |
|---------------|---------------------------|
| **Learning room** | Room identity/transform, model identifier, missing geometry reason/region, observed landing candidates and current discovery counts. This may include validated physical exploration; no claim that onward travel has begun. |
| **Calculating connectivity** | **Candidates: {evaluated}/{total or unknown}**, **Directed pairs checked: {checked}/{total or unknown}**, valid directed connections, unknown and failed counts. Geometric evaluation is separate from server-confirmed movement. |
| **Calculating route** | Evaluated search states, permitted movement methods, cost-model/version and missing inputs. Display **Predicted time: {seconds} s (model estimate)** only when available, with timing evidence/confidence summary; otherwise **Predicted time: unavailable**. No search-deadline countdown. |
| **Verifying movement** | **Route transitions confirmed: {confirmed}/{current route total}** and current movement method/transition. Confirmation requires attributable server observations, not camera prediction, local movement, slot clicks or menu closure. |
| **Traveling** | Current method and destination; **Cache: valid for current context** only after validity checks. Cached verified sequences do not add mandatory per-hop waits for the sake of the progress display. |
| **Switching to LCM** / **Switching to RCM** | Requested slot and **Application: awaiting confirmation** until authoritative evidence exists. Show **Application: confirmed** only for the current attributable operation. Last-safe-point switching and confirmed RCM restoration remain execution rules. |
| **Acquiring key** / **Opening door** | Actual required progression objective, observed key/door state and required encounter; do not imply whole-room clearing or Blood Camp. |
| **Recalculating route** | Failure reason, actual-state reinspection and **Failed recovery attempts without progress: {count}/3**. Mapping time/recalculation is not a failed attempt. Log every actual failure even if recovered. |

These are substantive work labels, not a new state machine: publish coordinator/worker-owned snapshots. On concurrent search and exploration show the primary physical activity plus a secondary calculation row; do not collapse verification into learning. Counters must stay responsive and represent completed work; refresh visible text from snapshots at least every 250 ms while changing, without recomputing graphs in rendering. No fabricated percentages: unknown denominator is explicitly **unknown**. When discovering additional candidates or invalidating cache changes totals, update them and explain **Coverage changed: {reason}**, not a smooth progress animation.

Detailed geometric summary uses **Geometry: incomplete — {missing information}**, **Geometry: checking defined model**, or **Geometry: complete for model {id}**. Complete is permitted only after the declared finite candidate/edge domain is exhausted and relevant missing data resolved. Keep **Physical verification: {confirmed count} transitions confirmed; remaining untested: {count or unknown}** distinct. A geometrically complete room may still contain untested edges. A cache label records context/server/version and revalidation status; Alpha success is labeled empirical Alpha evidence and never a universal guarantee. Do not label the room **fully verified**, **all possible routes**, **globally optimal**, **zero latency** or **server guaranteed**. Phase 4 secret proof/doorway-pair status is not implemented by these progress rows.

## Interaction and Lifecycle Contract

| Trigger / state | Required outcome |
|-----------------|------------------|
| Plain left click on actual known room geometry | Enqueue travel exactly once through the coordinator, to the fastest safely reachable interior destination selected by the time model. Do not force room center/entrance. Keep popup open, active task unchanged and queued count/feedback accurate. Repeated genuine clicks remain ordered distinct requests. |
| Ctrl-left / Shift-right | No clear/secret action or travel fallback in Phase 2. Keep popup open and static unavailable-action explanation visible. |
| Queue during active work | FIFO, never replacement; queue count excludes active work. Entire later automatic runs reserve one position before manual work; do not advertise those modes as Phase 2 features. |
| Popup remains open | It remains a GUI: automated movement/combat preserve work and pause. Background safe calculation may continue; no physical exploration bypasses GUI/manual/death pauses. Show observed progress only. No special travel exception to GUI pause. |
| Popup binding closes screen | Remove that GUI pause reason only. Resume silently when all conditions clear, inspecting actual state and revalidating/replanning first. Binding must not hijack unrelated screen typing. |
| Required loadout operation | Only the existing authorized coordinator exception may close a conflicting GUI to perform Noamm /loadout switching. Do not automatically reopen/close screens for ordinary travel or diagnostics. No generic GUI bypass. |
| Manual input / death | Preserve work and queue. Do not block player input. Revival/input completion reevaluates actual state before resuming. No ordinary pause/resume messages. |
| Failed transition | Record actual failure, invalidate/update relevant graph evidence, inspect current state and recalculate before retry; preserve queued work during nonterminal recovery. Newly discovered shortcuts trigger renewed investigation as required by D-06. |
| Three failed recovery attempts without meaningful progress | Fatal stop, clear work, write complete investigation evidence, existing explanatory notification. Incidental actions or recalculation do not reset no-progress accounting. Never skip an unreachable objective or call it complete. |
| Esc with any GUI open | Native normal dismissal preserves active/FIFO route work and inspection; held repeats remain non-emergency until release. No stop/fatal rearm or pause/revalidation/capability/lifecycle bypass. |
| Esc with no GUI and actual active route | Fresh press stops route execution/calculation and clears queue/owned controls; calculating/temporarily paused routes count. No confirmation, setting change or passive same-run restart. |
| Esc with no GUI and no active route | No automation stop or route clearing, including enabled-only or unrelated active work with queued routes. Native pause-menu behavior remains. |
| Boss entry / disconnect / exit / run end | Terminate and clear all run tasks/references, including waiting manual work. No boss combat or carryover. Durable room knowledge remains separate from ephemeral tasks. |

Existing Phase 1 stop/rearm behavior remains binding: enabled settings persist; only deliberate mode off/on or a genuinely new valid run rearms a stopped mode. This contract introduces no extra restart mechanism or manual-task stop-latch policy. Preserve existing task authorization semantics through the coordinator owner. Live map discovery continues during GUI pauses; do not freeze the world or render example data.

## Diagnostics Contract

Every execution failure, including recovered failures, must be durably recorded. Terminal report schema includes floor, room identity/orientation/coordinates, player pose, goal, attempted routes, Etherwarp target/aim/yaw/pitch, failed edges, collision/targeting evidence, server responses, loaded/unloaded geometry, cache validity, recovery counts, reason and available timestamps. Use **unavailable — {reason}** for absent evidence rather than empty values suggesting success. Persist through applicable Noamm facilities; log location/format remain implementation discretion under D-15. The UI displays only successfully written actual paths or IDs. It does not create a second logging system or promise that a location is clickable without supported native behavior.

Popup diagnostics retain the current run's latest failure/report reference while relevant, including recovered failures. No mandatory per-failure toast. Terminal cancellation clears task state; diagnostics may display the last report identified as **Last failure report**, never as an active or completed task. Run changes remove stale run presentation; durable files and room-cache knowledge are not treated as a pending queue.

## Registry Safety

| Registry | Blocks Used | Safety Gate |
|----------|-------------|-------------|
| None | None | Not applicable — native Minecraft/Noamm UI; repository scan on 2026-11-13 found no web/shadcn configuration and this contract adds no registry blocks |

No third-party registry declared; vetting has no applicable block. Existing intended dependency reuse is governed by pinned research/source/ABI checks, not web registry installation.

## Implementation and Visual Acceptance

1. Capture actual target-runtime HUD and popup at normal/small windows and multiple GUI scales. Confirm centered capped bounds, visible game perimeter, inherited colors/type, readable wrapped instructions, scrolling diagnostics, size fallback and no duplicate HUD over popup/other GUI controls. Contract text alone is not screenshot evidence.
2. Compare Noamm's actual map and popup with extra-map-info modes on/off. Verify accurate room hit-testing at every fit/scale, including multi-tile rooms, partial discovery and unknown regions; room clicks cannot leak gameplay/leap behavior. Verify FIFO queue feedback, excluding active work, while popup stays open.
3. Observe mapping with incomplete/unknown and complete finite-model coverage, first-use verification, cached execution, cache invalidation and immediate shortcut investigation. Verify truthful changing denominators and separate geometric/physical evidence, responsive rendering and Esc during heavy calculation. No new per-hop confirmation waits solely to animate UI.
4. Verify every activity label against actual state, predicted-time qualifiers, current server/cache context and Alpha evidence. Exercise loadout request/confirmation/rejection and fatal missing-resource copy. Closing a loadout screen cannot produce **confirmed** by itself.
5. Exercise GUI/manual/death pauses, actual-state reevaluation, required-loadout exception, Esc/fatal stop latch and boss/run lifecycle. Ensure no ordinary pause/resume messages and no cleared task reappears in HUD/queue. Preserve Phase 1 controls and unrelated Noamm work.
6. Inspect durable logs for recovered failures and terminal report fields. Simulate report-write failure and unavailable evidence. Three failed recoveries without objective-relevant progress stop safely; mapping time or unrelated successes cannot hide an infinite retry loop.
7. Validate native settings under Crit Addons, integer range 1–9 and persistence. Perform applicable F1–F7/M1–M7 acceptance with explicit unperformed cases, including true runtime movement, loadout acknowledgement and target geometry; automated presentation fixtures cannot certify server acceptance.

UI-SPEC approval covers the design contract only. Technical gates in `02-RESEARCH.md` (finite model completeness, hypothetical-origin targeting, authoritative loadout evidence and supported networking/camera sequencing) remain required before dependent actuation. Phase 1 authentic acceptance remains pending. Later secret proof, Blood GUI/deadline/no-LOS/impossible-timing and Auto Clear post-camp policy are not resolved here. No build, install, release, phase completion or live dungeon verification occurs in this document task.

## Checker Sign-Off

- [x] Dimension 1 Copywriting: PASS
- [x] Dimension 2 Visuals: PASS
- [x] Dimension 3 Color: PASS
- [x] Dimension 4 Typography: PASS
- [x] Dimension 5 Spacing: PASS
- [x] Dimension 6 Registry Safety: PASS

**Approval:** `/root/ui_check_phase2` verified all six dimensions after one copywriting revision. No outstanding recommendations. Design approval does not certify implementation or live acceptance.
