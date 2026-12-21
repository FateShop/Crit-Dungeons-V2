# Automatic room loadouts

Configure `/crit` → Auto Clear → **LCM / RCM slots** (or Modules → Crit Loadouts). **Auto LCM** and **Auto RCM** are separate saved toggles, enabled by default at the user's request. Their slot numbers remain the existing actual SkyBlock `/loadout` slots 1–9. These shared setting values do not depend on the settings-holder feature's toggle.

- An uncleared Noamm `CHAMPION` room or a destination with an already-loaded living detected miniboss selects LCM.
- Other normal/rare/champion clear-room destinations select RCM.
- Entrance, Fairy, Blood, puzzle and trap destinations do not trigger this door-switch rule. Existing Blood Camp's later LCM preparation remains separate.
- A normal room may contain a miniboss that has not spawned/loaded yet. Noamm's pinned room data does not reliably predict that unseen entity; this feature does not claim to know it. Loaded miniboss classification reuses Auto Clear's Noamm Star Mob ESP path.

**Clear to Blood:** a closed Wither/Blood door is right-clicked first. The loadout request begins afterward while waiting for physical opening, so switching and opening overlap. Entry waits for both actual open geometry and loadout confirmation. Already-open doorways never receive another opening click; if a different loadout is needed, the routine tries to approach the current-room side before switching. If no near-door landing is available it can switch from the current safe location instead. Parent automation permits only the loadout service's expected menu and retains manual movement/attack/use cancellation.

**Map travel:** the selected destination's loadout is prepared before travel begins. This is destination-based preparation, not a per-intermediate-room switch along a long map route. New gear/selected slot and the Etherwarp item are reread after confirmation. Map travel and clear cannot start competing actions during an active room loadout transaction.

The shared service sends one `/loadout` request, recognizes the pinned real menu title and slot mapping, clicks one equipable/already-equipped slot and closes immediately. Both click and close are budgeted. It requires fresh full server inventory, all four armor updates, or the exact requested-slot already-equipped acknowledgement before entry. A four-second timeout, unexpected screen, world/death or parent cancellation closes only the owned loadout menu and clears the transaction. There is no repeated-click loop. The current confirmed slot/armor identities are cached; manually reopening Loadouts or changing armor invalidates reuse. The opener and Blood Camp report their confirmed changes into the same cache. Pet/equipment/power identities are not independently verified.

New files: `autoclear/DungeonRoomLoadouts.kt`, `RoomLoadoutPolicy.java` and its executable tests. Existing CritLoadouts settings, Clear to Blood door handling, map travel, combat/planner ownership guards, opener and Camp confirmation hooks were updated. No upstream files were changed.

Verification: JDK 25 full Gradle build and all existing suites passed. New policy checks cover miniboss/normal selection, independent toggle behavior, skipped special rooms and slot bounds. The development-client menu/HUD/map smoke test passed and exited normally; this is not a Hypixel test. Live door-click/loadout overlap, already-open transitions, correct saved sets, server inventory coverage and unknown-room behavior still need testing.

The bundled packet-budget correction also gates Auto Clear weapon switches before changing/synchronizing the slot, allows room search to wait when selection is denied, avoids unbudgeted optional cleanup restoration, and adds a 200-ms pause between failed local approach searches. Shared one-second/100-ms limits are unchanged. In the 05:23:49 kick log, the new timeout-detour recovery never executed and failed searches sent no teleport-use packets. Exact kick causation remains unproven; mandatory protocol and other-mod traffic can continue independently of Crits' action budget.

## Minibosses revealed after entry (November 8, 2026)

Doorway checks cannot see all entities before they load. Auto Clear now also checks for a Champion room or a living detected miniboss during active room combat. With Auto LCM enabled, a missing LCM confirmation starts one shared LCM transaction before further pursuit/attacks. An in-range available Ice Spray can be used first. A pending Etherwarp or Wither Impact must finish before changing weapons/armor; unsent planning can be paused safely. Clear to Blood permits only this owned combat-loadout menu while its child clear controller switches. New inventory and hotbar state are reread afterward; normal combat resumes after confirmation. This avoids repeatedly relying on the earlier doorway classification in an ordinary room that reveals a Shadow Assassin later.

The confirmed loadout cache now waits for 100 ms of stable armor identity after a server acknowledgement, reducing duplicate requests when armor updates trail chat. It still cannot independently establish pet/power/equipment state.

The Quartz Knight log acquired Shadow Assassin entity 782326 through Noamm Star Mob ESP at 05:49:02, but the previous version did not request LCM inside the room. New policy checks cover revealed-miniboss switching, disabled Auto LCM, already-confirmed LCM and pending-teleport exclusion. Full JDK 25 build and development startup smoke passed; actual in-room LCM timing and survival need live verification.

### Already-selected loadouts

The server omits `Left-click to equip!` when the loadout is already selected. The switcher recognizes this only in the requested Loadout N slot with the populated armor, pet, power, tuning and bait fields and `Right-click to edit` footer. It closes the menu without an equip click or waiting for equip chat. Empty, locked and incomplete tooltips are not confirmation. Normal switches still wait for server acknowledgement/inventory updates; Blood Camp additionally requires its saved armor identity proof. A short 100 ms settlement window allows refreshed menus to close. Tooltip variants from the supplied screenshots are covered by executable regression checks; live dungeon behavior still needs verification.
