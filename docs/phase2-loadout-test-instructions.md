# Manual 26.2 loadout observation test

This is an intermediate, read-only evidence build. It does not select loadouts,
move, attack, certify application, or complete Phase 2. The operator uses the
existing Noamm workflow. All movement/application gates remain closed. No live
case below is claimed passed by the build's automated tests.

Owner: `/root/impl_loadout_debug`, replacing `/root/impl_loadout` for this handoff,
separate from researcher `/root/phase2_research`. Source review: 2026-11-13.

## 1. Use a separate Prism instance

1. Close the original **26.2** instance before copying it. In Prism, right-click
   **26.2**, choose **Copy**, and name the copy **26.2-loadout-observation**. Copy
   its Minecraft configuration/mods so that existing Noamm loadouts/settings are
   available. Do not change or launch the original for these tests.
2. Select the copy and use **Folder** to locate its actual instance directory.
   Write that absolute path in the case notes. In these instructions,
   `<test-minecraft>` means its `minecraft` subdirectory; do not assume Prism
   used the display name as the folder name. Confirm that the copy targets
   **Minecraft 26.2**, Fabric, and **JDK 25** in its instance settings.
3. Open the prepared `build/loadout-observation/<source-commit>/` bundle. Its
   `manifest.json` identifies the exact source, artifact name, version and
   SHA256. The JAR name is
   `Crit Addons-0.1.1-dev.loadout-observation+g<12hash>-26.2-cheat.jar`.
   `source.zip` preserves that build's source and `MANUAL-TEST.md` is this guide.
4. In the **copy's** mods list, disable/remove the copied Crit Addons JAR, then
   add the bundle's JAR. Exactly one enabled addon with Fabric ID `untitled`
   must remain. Do not install the separate control fixture JAR. Keep the
   intended Noamm dependency and other required Fabric dependencies enabled.
5. Verify both JAR hashes before launching. Substitute the real test directory
   and bundle JAR path in this PowerShell example:

   ```powershell
   $testMinecraft = 'C:\absolute\copied-instance\minecraft'
   $testAddon = 'C:\absolute\bundle\Crit Addons-0.1.1-dev.loadout-observation+g<12hash>-26.2-cheat.jar'
   Get-FileHash -LiteralPath $testAddon -Algorithm SHA256
   Get-FileHash -LiteralPath (Join-Path $testMinecraft 'mods\NoammAddons-1.3.5-26.2-cheat.jar') -Algorithm SHA256
   ```

   The addon hash must equal `manifest.json`. The Noamm hash must be
   `6212888DDCE467FB0DA81BC3DF9E285C39867FC8AA9547BB4976EEC911F3F6FD`.
   If either differs, stop this version-specific capture and record the mismatch.
6. Launch **only the copy**, using your authenticated account. Use the intended
   Alpha/test server and record its actual address; an offline world, different
   Minecraft instance or development fixture cannot supply this evidence.

## 2. Configure and arm observation

1. In Noamm's menu, under **Crit Addons**, enable **Dungeon Map Popup** and
   **Travel Loadouts**. Set **LCM Loadout** and **RCM Loadout** to your actual
   existing Noamm slots, integers 1–9. These settings do not send a selection.
2. Enable Noamm **Dungeon Map**, **Map Enabled**, and **Cheater Map**. Any
   missing prerequisite should produce the existing Noamm toast naming it.
3. Use two existing configured loadouts, called **A** and **B** in the case
   sheet, whose hotbar/armor item identities differ visibly. Record their
   actual 1–9 numbers and relevant equipment/pet contents. Do not overwrite a
   loadout for this test. If you lack two distinguishable configured loadouts,
   record that success/change comparison as unavailable.
4. Enable Noamm's existing **Loadout Keybinds**, configure an unambiguous bind
   for A and B, and record the actual keys. For the baseline, disable its
   close-after-use option so the menu remains open after selection. The exact
   artifact calls this **Auto Close On Use** (shortened to Auto Close below).
   Avoid binds shared with Esc, map toggle,
   or other features. Disable unrelated automatic selectors/combat/movement in
   this copied profile so operator actions are attributable in the case sheet.
5. Enter a dungeon before boss entry/run end. Wait for Noamm to supply a known
   room. Stand safely; this build will not travel for you. Press the popup key
   (default **M**), left-click one known room without Ctrl/Shift, and confirm
   **Queued travel**, **Active request**, and its destination in the popup.
   Close the popup with **M**, not Esc. The request remains active even while
   its missing movement/loadout prerequisites prevent execution.
6. Wait for normal client initialization, then manually type `/loadout` and
   press Enter. Only a genuinely received menu titled `(n/n) Loadouts` starts
   capture. A client-rendered substitute, another menu, no queued request,
   missing loaded Noamm JAR identity, or missing server address cannot arm it.
7. Do not press Esc in normal cases. Esc clears the request and stops capture
   for this run. A normal GUI/manual pause preserves work, but the first new
   pause after an unpaused interval changes the execution generation; a trace
   crossing that fence intentionally ends `STALE_CONTEXT`. Keep the loadout
   menu open, use one selection, and leave controls untouched while responses
   arrive. Do not inspect other menus until the trace has been copied.

## 3. Run the cases

For each case: record local start/end time, server, floor, A/B numbers, prior
actual loadout, chosen key/slot, Auto Close state, exact visible response text,
and what equipment/pet actually changed. Capture screenshots or video only of
relevant UI; the journal saves message hashes, so it cannot recover wording.
Use **one selection per received menu** except the explicit ambiguity case.
Reopen `/loadout` for the next case. Run normal cases first, before Esc/death/
disconnect tests. Wait until the journal file is stable across two reads about
one second apart, then copy it using section 4. This wait is for file IO, not
an application-success timeout.

| Case | Exact operator action | Required observation / interpretation |
| --- | --- | --- |
| Changed successful selection | With A actually active, open `/loadout`, use Noamm's configured B bind once, release it and leave the menu open. | Record received menu/slot and selection, ordered incoming equipment updates and exact visible server response; verify actual hotbar/armor and later equipment/pet state. A visible change is evidence to analyze, not an automatic `APPLIED` certificate. |
| Return selection | Open a fresh `/loadout` and use A's Noamm bind once. | Collect the reverse change independently; do not reuse the previous selection's evidence. |
| Already applied / no change | With A active, reopen `/loadout` and select A once. | Record exact response and unchanged items. Unchanged equipment alone cannot distinguish successful reuse from rejection. |
| Rejected selection | Open a fresh menu in a real server-disallowed condition that you can establish, then try one existing slot with the normal Noamm bind. Record the actual condition/menu lore. | Record whether an outgoing `SELECTION_SENT` exists and the exact response. If Noamm blocks the action locally, label **local eligibility rejection; no server rejection trace**. If no reproducible rejection condition exists, mark **not obtained**. Do not manufacture a server response or bypass Noamm's checks. |
| Menu closed / ambiguous no outcome | Open fresh `/loadout`, make no selection, then close with the inventory key rather than Esc. | There must be no selected slot or certified application; record any close packets. This is not a rejected loadout. |
| Duplicate selection ambiguity | With Auto Close off, open fresh `/loadout`, select A then B in the same menu, respecting Noamm's own input/cooldown acceptance. | If two actual outgoing selection packets occur, the trace ends `AMBIGUOUS_SELECTION`; it must never certify either. If the server reopens/replaces the menu or Noamm suppresses the second operation, record what occurred instead. |
| Auto Close response boundary | Enable Noamm Auto Close only for this case. Open fresh `/loadout`, select B once, release input and do nothing else. | Record close/reopen ordering, journal end reason and actual result. Local closure is not success. Late facts lost to a generation fence are an explicit capture limitation, not proof of failure or application. Restore Auto Close off afterward. |
| Manual interruption | Open fresh `/loadout`, select once, close using inventory key if needed, then manually move after controls were idle. | Record whether a new generation ends the trace `STALE_CONTEXT`. Remaining travel request is preserved by ordinary input; no automatic motion/combat is allowed. Copy before reopening a menu. |
| Esc / late response | Last in that dungeon run: open fresh `/loadout`, select once, then press Esc immediately. | Capture ends stale/cancelled, queued work clears, and late events must not attach to a new operation. Reopening `/loadout` in the stopped run must not create another attributable travel capture. A fresh dungeon run is needed to rearm. |
| Lifecycle boundary | In a separate run with a fresh queued request, open `/loadout`, then leave/disconnect normally; optionally observe death/revival in a separate safe run. | Boss entry/run end/exit/disconnect clear work. Death preserves work but changes/fences capture context. Do not require artificial late packets; record absent responses as absent. A later run must not inherit old request/session identity. |

If any case moves/attacks/selects without your operation, stop and preserve the
trace and relevant settings; that is a failure. The passive observer cannot
distinguish human-origin packets from another Noamm feature's packets, so the
operator record and isolated configuration matter.

## 4. Preserve each case before the next one

Expected output, only if capture and persistence succeed:

`<test-minecraft>\config\NoammAddons\crit-loadout-observations.json`

Keep the first eight received menus or fewer per process before archiving;
only the latest eight sessions are retained and each is bounded to 256 events.
A reopened menu may replace a trace. Copy after **every** case, not only at the
end. Do not edit/reload the journal as application evidence. Example:

```powershell
$testMinecraft = 'C:\absolute\copied-instance\minecraft'
$caseId = '01-A-to-B'
$captureFile = Join-Path $testMinecraft 'config\NoammAddons\crit-loadout-observations.json'
$caseDirectory = Join-Path $testMinecraft ('loadout-test-evidence\' + $caseId)
New-Item -ItemType Directory -Force -Path $caseDirectory | Out-Null
Get-Item -LiteralPath $captureFile | Select-Object FullName,Length,LastWriteTime
Get-Content -LiteralPath $captureFile -Raw | ConvertFrom-Json | Out-Null
Copy-Item -LiteralPath $captureFile -Destination (Join-Path $caseDirectory 'observations.json')
Get-FileHash -LiteralPath (Join-Path $caseDirectory 'observations.json') -Algorithm SHA256
```

Save `case-notes.md` beside the copy with the fields above, actual result,
screenshots/video references, addon/dependency hashes and bundle source commit.
Keep journal operation/request/epoch/generation/container IDs intact. Share
only relevant records; the journal includes server address and item UUIDs.

Inspect the matching session for `MENU_OPEN`, menu contents, at most one
`SELECTION_SENT` and subsequent ordered events. Check `context` matches the
actual server/artifact/request, `selectedSlot` is correct, and `end` is explained.
`CAPACITY`, `MISSED_OFF_THREAD_SELECTION`, `STALE_CONTEXT`, replacement or
duplicate selection make capture incomplete/ambiguous. An event's timestamp
records local observation time, not server execution time.

## 5. If capture is missing or truncated

- No file: confirm the copied instance's real directory, addon/dependency
  hashes, Travel Loadouts enabled, actual dungeon/request and genuine menu.
  Look for Noamm's `Could not persist read-only loadout observations` error in
  that copy's log. Do not call absence a server rejection.
- No `SELECTION_SENT`: verify matching container and Noamm bind, 1–9 slot,
  input acceptance and current context. A locally blocked barrier click may
  legitimately send nothing. Off-thread delivery intentionally marks a gap.
- `STALE_CONTEXT`: preserve it, note intervening key/mouse/GUI/lifecycle
  events, and retry a fresh menu while retaining the GUI pause. Never remove
  the fence or reinterpret later events as belonging to the earlier selection.
- Message/equipment missing: the observer fingerprints only received system
  messages containing “loadout”, saves selected hotbar/armor identities and no
  raw chat, equipment-menu contents or pet state. Save the exact relevant UI
  separately; a missing record is unknown, not successful application.

Return the case folders and manifest with observed outcomes. A sound current-
operation application predicate must still be derived and independently tested
from these real traces. Generic inventory updates, a message hash, menu closure,
a successful earlier case or elapsed time alone cannot close that gate.

## 6. Roll back the test setup

Exit the copied client. Keep its evidence folders. Launch the original **26.2**
instance for normal use; its addon/mods/config were not changed by this manual
procedure. Do not move the observation JAR into the original instance or publish
it as the immutable v0.1.0 release.
