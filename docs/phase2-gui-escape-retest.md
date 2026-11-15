# Any-GUI / active-route-only Escape: isolated acceptance

**Status: PENDING IN-GAME ACCEPTANCE.** This implements the superseding user
decision D-15/D-22/TASK-02, not the old popup-only policy. Build208fe65843a5
(`dev.popup-escape`) does not match this request and is not passing evidence.

The user explicitly confirmed an active map-selected route counts while it is
calculating or temporarily paused. An enabled setting, unrelated active task,
or a route queued behind unrelated work is not an active routing job. The
coordinator classifies its actual head task; it does not use settings, names
or currentToken/effect readiness. Current travel jobs still inspect missing
capabilities: no real movement/combat/loadout actuation is admitted by this build.

## 1. Install the separate candidate in the copy

1. Exit **26.2-loadout-observation**. Keep original **26.2** and immutable
   v0.1.0 unchanged. Use Prism **Folder** for the copy's real Minecraft directory.
2. Open `build/gui-escape/<12-character-source-commit>/manifest.json`. Check its
   source, version and SHA256. Keep source.zip and MANUAL-TEST.md with the JAR.
3. Disable the current Crit test JAR in the copy, preserving it as backup. Add
   only `Crit Addons-0.1.1-dev.gui-escape+g<12hash>-26.2-cheat.jar` from this
   bundle. Exactly one enabled addon ID `untitled` should remain. Do not use
   the old popup-escape JAR or install a development control fixture.
4. Retain Minecraft26.2, JDK25, the intended Noamm1.3.5 cheat dependency and the
   existing Dungeon Map Popup/Travel Loadouts settings. Noamm Dungeon Map,
   Map Enabled and Cheater Map remain required. Noamm SHA256 must be
   `6212888DDCE467FB0DA81BC3DF9E285C39867FC8AA9547BB4976EEC911F3F6FD`.
5. Launch the copy authenticated on Alpha/test server. Enter fresh F7 before
   boss entry/run end. Release Escape fully between distinct cases unless a
   case explicitly asks you to hold it.

## 2. Idle gameplay: no automation stop

Before queuing any route, with no GUI open, press/release Escape once. Native
Minecraft may open its normal pause menu; that is allowed. Press/release Escape
to close that GUI. Open the map with M and queue a known room A, then another
known room B. The idle Escape must not have latched STOPPED_RUN or prevented
same-run queueing. Record the active destination and pending count/order where
visible. Existing settings alone must not count as an active route.

## 3. All ordinary GUIs preserve routing

With A active and B queued, repeat these cases without a gameplay Escape:

| GUI | Exact actions | Expected |
| --- | --- | --- |
| Dungeon Map Popup | While open, press/release Escape; reopen with M. | Popup closes normally. Same active destination and pending routes retained; no STOPPED_RUN or same-event pause-menu fallthrough. |
| Inventory | Close map with M, release it, open inventory with E, then press/release Escape. Reopen map with M. | Inventory closes; active route/queue retained. This specifically distinguishes the new candidate from popup-only build208fe65843a5. |
| Chat | Close map with M, release it, press T to open chat, type/send nothing, press/release Escape, reopen map. | Chat closes; routes retained. |
| Noamm menu (optional extra GUI) | Use your existing configured menu binding, press/release Escape, inspect routes in map. | Ordinary menu dismissal preserves routes; record exact screen/outcome. |

Queue a third room C after these checks. It must join behind existing work,
not replace active A. Actual future travel execution order is not claimed by
this inspection-only build; automated production tests check retained FIFO IDs.

The handler reuses each GUI's normal Escape dismissal. It does not force-close
non-dismissible loading/death/lifecycle screens or override their safety rules.
Independent fatal or terminal events can still clear work and must be recorded
as those events, not mislabelled as an Escape stop.

## 4. Held Escape across closure

With routes retained, open inventory (or repeat with map), hold Escape about
one second through GUI closure, then release. Reopen map with M. Held repeats
must not become a gameplay emergency before release. Active/queued work remains.
Ordinary held-input/GUI pauses and subsequent actual-state revalidation remain
in force; closing a GUI does not grant a new action token or capability.

## 5. Active route in gameplay: new press must stop

Close map with M and release controls. The current active routing job may still
show Learning/missing prerequisites; per the user's confirmed definition it
counts as active. With **no GUI open**, press a fresh Escape. Expected: active
and queued route work clear, enabled settings persist, STOPPED_RUN latches for
this run. A native pause menu may also appear. Close it with Escape, reopen map
with M and verify work stayed cleared; trying to queue must not passively rearm.

An additional Escape with no active route must not create another automation
stop or clear unrelated work; an existing legitimate stopped latch remains.
Opening/closing any GUI never clears that latch. In a separate fresh run you
can repeat the gameplay press while holding a safe manual modifier (e.g. Shift)
to confirm a temporarily paused active route still counts. No movement executor
or successful server movement is inferred from this control check.

## 6. Fresh run / independent gates

Leave/disconnect/end the run normally and enter a fresh dungeon. There must be
no old route work. Idle Escape must not stop automation; new room queueing must
work. Existing death/revival revalidation, fatal, boss/exit/run-end/disconnect,
native-window filtering, leases and missing-capability gates are unchanged.

Unrelated active tasks with queued-only routes, and routes activating during
an Escape hold, are covered by production-backed automated fixtures. They may
not be user-triggerable in this partial release; mark those live cases unavailable
rather than installing test fixtures or claiming a fabricated manual pass.

## 7. Report the result

Return candidate version/hash and actual PASS/FAIL for idle, map, inventory,
chat, held-close, fresh gameplay stop, stopped-GUI non-rearm and fresh-run reset.
If a case fails, preserve its first outcome before further trials. Use only
relevant bounded log lines from the copy, not the full log or unrelated chat:

```powershell
$testMinecraft = 'C:\absolute\copied-instance\minecraft'
Select-String -LiteralPath (Join-Path $testMinecraft 'logs\latest.log') -Pattern 'Crit escape input','Crit run stop','Crit map toggle','Crit map click' |
    Select-Object -Last 80 -ExpandProperty Line
```

Expected Escape facts:

- Any GUI: `guiOpen=true`, `guiClosePress=true` for a fresh press,
  `emergencyPress=false`; no new stop transition.
- Idle/unrelated/no-active-route gameplay: `guiOpen=false`, `routeRunning=false`,
  `emergencyPress=false`; no new stopped latch.
- Active routing gameplay: `guiOpen=false`, `routeRunning=true`,
  `emergencyPress=true`, with RAW_ESCAPE transition if not already stopped.

Logs are bounded and do not record chat, typed text, inventory or call arguments.
Reproduce packaging with `scripts/Build-LoadoutObservation.ps1 -Purpose gui-escape`.
No build check is an in-game pass; new acceptance, loadout application and Phase2
remain pending. No v0.1.0 tag/asset is replaced or republished.
