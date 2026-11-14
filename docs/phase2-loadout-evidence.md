# Phase 2 loadout evidence — blocked before application certification

Owner: `/root/impl_loadout`. Inspection date: 2026-11-13 (America/New_York).
Plan: `02-03`; both implementation tasks remain incomplete. A native settings
and read-only bootstrap-capture slice is implemented and compile/test verified.
This is not a completed loadout feature, runtime certificate or release.

## Inspected dependency

- Installed target: `C:\Users\Michael\AppData\Roaming\PrismLauncher\instances\26.2\minecraft\mods\NoammAddons-1.3.5-26.2-cheat.jar`.
- Fresh SHA256: `6212888DDCE467FB0DA81BC3DF9E285C39867FC8AA9547BB4976EEC911F3F6FD`.
- Microsoft JDK `25.0.1+8-LTS`, Prism `java-runtime-epsilon`.
- Pinned public source: commit `460cfaf5d8760fa1146f5d2433715b7eca9bf319`;
  mutable HEAD was not used.
- Inspection used `javap -p` and `javap -p -c`; it did not execute Noamm or Minecraft.

Owning source:
[LoadoutKeybinds.kt](https://github.com/Noamm9/NoammAddons/blob/460cfaf5d8760fa1146f5d2433715b7eca9bf319/src/main/kotlin/com/github/noamm9/features/impl/general/LoadoutKeybinds.kt)
and [ItemUtils.kt](https://github.com/Noamm9/NoammAddons/blob/460cfaf5d8760fa1146f5d2433715b7eca9bf319/src/main/kotlin/com/github/noamm9/utils/items/ItemUtils.kt).

## Existing behavior that must be reused

Pinned source and exact installed method bodies agree on the selection boundary:
`LoadoutKeybinds.click(int)` is private, accepts a zero-based loadout index,
checks the mapped menu slot with private `isSlotEquipable(int)`, and delegates
selection to `GuiUtils.clickSlot`. The eligibility check inspects current menu
item lore. The click method returns `void`; its optional auto-close path can
close the local container after dispatching selection. None of those facts
establishes that the server applied a loadout.

The first nine loadout indexes map to menu slots `14,15,16,23,24,25,32,33,34`.
The native feature supports additional indexes, but Crit's approved settings and
service boundary remain restricted to integers 1–9. A future minimal invoker
should expose the existing operation, not duplicate its slot-click machinery.

The feature observes loadout menu open/close packets and may close a subsequently
opened loadout screen while an auto-close flag is pending. Its menu bookkeeping
and pending flag are not application acknowledgement. Neither the inspected
operation nor its event handlers maintain an authoritative applied-loadout state.
This is a statement about those inspected methods, not a claim that the whole
dependency has no other useful acknowledgement source.

## Verified reusable ABI

| Existing class | Exact artifact observation | Consequence |
| --- | --- | --- |
| `SliderSetting<T extends Number>` | Constructor accepts name, value, min, max, step and suffix; implements Noamm `Savable`; exposes `read`, `write` and `snapToStep` | Native integer settings are available; use `Int` value/default 1, min 1, max 9, step 1, and validate again at service admission. Persistence/GUI behavior has not been tested live. |
| `ItemUtils` | `getSkyblockId(ItemStack)`, `getCustomData(ItemStack)`, `getLore(ItemStack)`, `getItemUUID(ItemStack)` | Reuse actual item identity and attributes. Display names and fixed hotbar positions must not replace identity checks. |
| `ContainerEvent.SlotClick` | Carries slot ID, button and `ContainerInput` | Potential record of a manual menu action; it does not prove the action reached or succeeded on the server. |
| `MainThreadPacketReceivedEvent.Pre/Post` | Both expose the received packet | Potential client-thread pre/post observation boundary; semantic success still needs attributable runtime evidence. |
| `PacketEvent.Sent` | Carries the sent packet | Potential selection correlation boundary; sending alone is not success. Capture must respect its actual thread rather than assume client-thread delivery. |
| `ChatMessageEvent` | Exposes component and formatted/unformatted text | Potential server-message observation; no success/rejection text or attribution rule has been validated. Unrelated chat must not be retained. |

These ABIs justify evaluating a read-only collector. They do not justify
inventing a success predicate, issuing a capability certificate, or authorizing
automated loadout selection/combat. The precise item attributes proving
Etherwarp upgrades, Gravity Storm selection, mana and cooldown requirements still
need the Task 2 audit; their existence was not inferred from method names.

## Hard gate and current result

Task 1 requires controlled existing-Noamm/manual `/loadout` observations before
choosing an authoritative success/rejection predicate and issuing its capability
certificate. No attributable target-runtime loadout traces are present in the
current repository's planning, docs or build evidence. No authenticated 26.2
manual loadout operation was observed in this work. The orchestrator separately
reported that the running process belongs to a different instance; it is not
substitute evidence for this target.

Therefore the result is **BLOCKED: authoritative current-operation loadout
application evidence unavailable**, not evidence that application confirmation
is impossible. The automatic bridge/service, full two-task acceptance checks,
recorded success/rejection fixture coverage and live native-setting persistence
remain incomplete. No `APPLIED` state or valid certificate was fabricated from
menu closure, packet sending, elapsed time, generic inventory updates, local
gear prediction, or an unvalidated chat string. No Mixin invoker or registry
entry was added; the dedicated loadout Mixin configuration remains empty.

## Implemented partial slice

- `TravelLoadouts.kt` supplies native integer `LCM Loadout` and `RCM Loadout`
  settings, defaults 1, range 1–9, step 1, using the exact UI-SPEC help text and
  existing Noamm persistence. `configuredSlot` validates its service boundary.
  Live menu presentation, discovery and persistence have not been observed.
- `LoadoutBootstrapCapture.kt` observes Noamm's existing received-packet Post
  and sent-packet events. A received menu title matching Noamm's own loadout
  regex begins a journal only while an actual current travel request and actual
  runtime artifact/server context are available. Opening a different GUI does
  not start one. The menu's Post event binds to the generation after the GUI
  pause fence; there is no independent command, button, click or close action.
- Existing zero-based Noamm slots are converted to observed 1–9 selection only
  for a matching container's left PICKUP packet. The journal records the
  outgoing operation, not server receipt or application. A later menu-open
  packet is recorded on the prior trace before replacing that observation
  session; automatic reopen and deliberate manual reopen are not assumed
  distinguishable. Multiple selections in one session mark it ambiguous.
  An observed outgoing click also cannot distinguish a human action from other
  existing-Noamm automation; the collector does not certify operator origin.
- `LoadoutObservationSession.kt` is the shared production collector used by the
  native adapter and `LoadoutTest.kt`. Every event requires exact current
  epoch/generation/request/operation/hash/server identity. A changed context,
  cancellation, duplicate selection or capacity limit prevents further ordinary
  recording; no context can resurrect a cancelled session. Returned collections
  are defensive copies. Status remains `OBSERVING`/`UNAVAILABLE` with UNKNOWN
  application evidence; there is no automatic application certificate path.
- Responses are scoped to the observed menu and selected operation: menu slot
  identities for the nine supported entries, hotbar/armor identity updates,
  container-close facts, and SHA256/length fingerprints of received system
  messages mentioning loadouts after a selection. Raw chat/private-message
  text, item display names, full item NBT and full inventories are not saved.
  Fingerprints cannot establish message semantics; relevant on-screen text must
  still be inspected during real acceptance before defining an acknowledgement.
  This limited identity capture also does not establish equipment-menu or pet
  application; unobserved loadout components remain unknown.
- Capture has a 256-event limit and explicitly records `CAPACITY` plus the
  rejected event count instead of claiming a complete trace. At most eight
  sessions from the current process are retained; this is a bounded bootstrap
  evidence buffer, not a permanent history. Off-thread outgoing container events
  are not assigned a later client context: the session is marked incomplete on
  the next client tick. No client/world access occurs on that callback.
- Coordinator-owned `bootstrapContext()` supplies the current actual request,
  server address and asynchronously measured loaded Noamm code-source JAR hash.
  A development directory or unavailable identity cannot be replaced with the
  expected installed hash. Shared publication adds only a request-bound UNKNOWN
  acknowledgement reason to the same queued request's existing presentation.
  GUI/manual pause observation grants no action token or effect permission.
- Immutable trace snapshots are coalesced off the client thread through existing
  Noamm `PogObject` into `config/NoammAddons/crit-loadout-observations.json` under
  the target instance's Minecraft directory. Disk writes occur at most once per
  changed snapshot per second, plus replacement/cancellation saves. The buffer
  can lose its last unsaved second on a process crash. IO errors are logged via
  Noamm's logger and do not establish that a file was written. Persisted records
  are never loaded as application evidence or instructions for execution.

The native adapter compiles against Minecraft 26.2 and the exact dependency ABI.
It has not run in a real target client, and no trace file or server success is
claimed to exist. Both Plan 02-03 tasks remain incomplete; this useful partial
slice receives no completed-feature tag or release.

## Automated evidence

Meaningful RED commit `c74a6a0` introduced the journal data model and testable
unactivated observation prototype plus tests. The registered `travel-loadout`
suite compiled and failed on stale-generation admission at `LoadoutTest.kt:22`
in 10 seconds. It did not fail because a suite/type was absent or syntax was
invalid. GREEN adds the exact-context, cancellation, slot/menu attribution,
capacity, ambiguity and no-success-inference constraints before native wiring.

- `:26.2:controlTest --args=travel-loadout`: PASS, 5 seconds after GREEN.
- `:26.2:controlTest :26.2:compileKotlin :26.2:compileJava`: PASS, 7 seconds.
- Repeated final `travel-loadout`: PASS, 4 seconds; native 26.2 build and
  development-fixture isolation: PASS, 5 seconds. The local archive still has
  development version 0.1.0; it is not the published immutable v0.1.0 artifact
  and was not installed or uploaded.
- The collector suite executes the actual pure production collector, including
  stale run/request/operation/hash/server rejection, cancellation, out-of-range
  slots, mismatched menus, bounded storage, defensive copies and lack of
  application inference. Its events are deterministic test inputs, not recorded
  successful server operations. No live/native-setting persistence claim follows.

The final owner handoff records archive/isolation and repeated focused results.

## Required bootstrap capture and acceptance handoff

1. In an authenticated Minecraft 26.2 session with the inspected Noamm artifact,
   enable the native `Travel Loadouts` feature and queue one known room through
   the map. Close the map normally and use Noamm's existing `/loadout` manually.
   The actual received loadout menu begins the read-only capture scoped to that
   queued request. Its artifact/server identity must be available; missing
   context prevents observation rather than using guessed values. Movement and
   automatic selection remain disabled by their unsatisfied gates.
2. Record pre-selection equipment/item identities and relevant menu/container
   identity/state, then let the operator use Noamm's existing `/loadout`
   selection. Observe the selected index/menu slot and outgoing operation without
   clicking, closing screens, sending commands or obtaining an actuator bypass.
3. Capture ordered, attributable incoming server menu/inventory responses and
   only relevant loadout messages. Keep local prediction separate from received
   server facts. Marshal immutable observations to the client thread where
   necessary and reject queued callbacks after run/generation/cancellation
   changes. A GUI pause does not authorize movement/combat.
4. Collect actual success, rejection, ambiguous/no-change, manual interruption
   and stale/late-response cases. Retain the bounded JSON file after each case,
   noting its real outcome separately; its existence alone is not success.
   Include selecting an already-applied loadout;
   an unchanged equipment snapshot cannot itself distinguish successful reuse
   from a rejected operation. Do not manufacture negative or success traces.
5. Identify an observable server-derived predicate that distinguishes the
   requested current operation from unrelated changes and rejected selections.
   Document exact fields/order/provenance and ambiguity handling. If the
   observations do not establish such a predicate, keep the gate blocked.
6. Only after the predicate is justified, implement the narrow Noamm invoker and
   sound service behind coordinator-owned required-loadout tokens/refreshed
   resource admission. Add meaningful RED/GREEN tests against the real service
   with the recorded traces. A bootstrap capability certificate admits the
   validated mechanism; every subsequent selection still needs its own current
   operation application evidence. Revalidation must cover changed items,
   inventory/server context, revival and pause/resume.

No generic screenshot, arbitrary timeout, menu-close event or prior successful
manual selection satisfies step 5 for a later operation. Combat and required
travel remain disabled until their own current prerequisites pass. This gate
does not authorize changing the project's movement-model or loadout requirements.

## Reproduction commands

Run from this repository with the exact paths above; these commands read the
artifact and do not load its classes for execution:

```powershell
$loadoutJdk = "$env:APPDATA\PrismLauncher\java\java-runtime-epsilon"
$loadoutJar = "$env:APPDATA\PrismLauncher\instances\26.2\minecraft\mods\NoammAddons-1.3.5-26.2-cheat.jar"
Get-FileHash -LiteralPath $loadoutJar -Algorithm SHA256
& "$loadoutJdk\bin\java.exe" -version
& "$loadoutJdk\bin\javap.exe" -p -c -classpath $loadoutJar com.github.noamm9.features.impl.general.LoadoutKeybinds
& "$loadoutJdk\bin\javap.exe" -p -classpath $loadoutJar com.github.noamm9.config.types.SliderSetting com.github.noamm9.utils.items.ItemUtils
& "$loadoutJdk\bin\javap.exe" -p -classpath $loadoutJar 'com.github.noamm9.event.impl.ContainerEvent$SlotClick' 'com.github.noamm9.event.impl.MainThreadPacketReceivedEvent$Pre' 'com.github.noamm9.event.impl.MainThreadPacketReceivedEvent$Post' 'com.github.noamm9.event.impl.PacketEvent$Sent' com.github.noamm9.event.impl.ChatMessageEvent
```

No new package dependency, game launch, installation, tag or release was made.
This document and the partial capture code do not mark Plan 02-03 complete.
