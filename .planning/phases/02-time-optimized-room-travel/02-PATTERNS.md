# Phase 2: Time-Optimized Room Travel - Pattern Map

**Mapped:** 2026-11-13
**Files classified:** 34 proposed new/modified files
**Analog coverage:** 25 files have an exact or partial structural match; 9 have no domain analog.

## Scope and naming

Read against `02-CONTEXT.md`, `02-RESEARCH.md`, current session/map implementation and the approved `02-UI-SPEC.md`. Context/research specify integration points and responsibilities rather than a complete filename list. New filenames below are **proposed planning names**, not existing implementations or mandated architecture. The planner may split/rename them while preserving coverage. Paths use these explicit prefixes:

- **K:** `src/main/kotlin/com/github/noamm9/untitled/`
- **C:** `K/crit/control/`
- **M:** `K/crit/movement/`
- **L:** `K/crit/loadout/`
- **P:** `K/crit/progression/`
- **D:** `K/crit/diagnostics/`
- **U:** `K/features/impl/critaddons/`
- **J:** `src/main/java/com/github/noamm9/untitled/mixins/`
- **T:** `src/controlTest/kotlin/crit/`

All 53 requirements remain binding. This map covers Phase 2 MAP-03, TASK-01, NAV-01–08, LOAD-01–04 and DIAG-01, not later whole-room clearing, secrets or Blood Camp policy. Historical custom projects were not inspected. This task ran no build, dependency, game or release operation.

## File Classification

“Exact” below means the current file is the direct extension point; it does not mean it already implements Phase 2. “Partial” means a reusable boundary or structure exists but the new domain algorithm does not.

| New/Modified File | Role | Data Flow | Closest Analog | Match Quality |
|---|---|---|---|---|
| `C/TaskContract.kt` | model | event-driven | same file, lines 3–16 | exact |
| `C/SessionCoordinator.kt` | service | event-driven | same file, lines 26–31, 60–117 | exact |
| `C/ClientControlAdapter.kt` | middleware | event-driven | same file, lines 19–22, 43–87 | exact |
| `C/SessionState.kt` | model | transform | coordinator state publication, lines 142–144 | partial |
| `M/MovementModel.kt` (new) | model | transform | `ClientActualState`, client adapter lines 78–87 | partial |
| `M/GeometrySnapshot.kt` (new) | provider | batch | client adapter snapshot boundary, lines 78–87 | partial |
| `M/RoomConnectivity.kt` (new) | service | batch | none | none |
| `M/TimedRoutePlanner.kt` (new) | service | transform | none | none |
| `M/MovementExecutor.kt` (new) | controller | event-driven | session task/effect lifecycle | partial |
| `M/ServerTransitionLedger.kt` (new) | store | event-driven | none | none |
| `M/RoomGraphCache.kt` (new) | store | file-I/O | none in Crit implementation | none |
| `M/RecoveryPolicy.kt` (new) | service | event-driven | session fatal-stop boundary | partial |
| `L/LoadoutService.kt` (new) | service | event-driven | required-loadout coordinator exception | partial |
| `L/ItemCapabilities.kt` (new) | provider | transform | none in Crit implementation | none |
| `P/ProgressionService.kt` (new) | service | event-driven | session effect/lease boundary | partial |
| `D/FailureRecorder.kt` (new) | service | file-I/O | none in Crit implementation | none |
| `U/DungeonMapPopup.kt` | component | event-driven | same file, lines 3–39 | exact |
| `U/DungeonMapScreen.kt` | component | request-response | same file, lines 17–18, 42–85 | exact |
| `U/NoammMapAdapter.kt` | provider | transform | same file, lines 15–33 | exact |
| `U/MapContractLayout.kt` | utility | transform | same file, lines 17–37 | exact |
| `U/TravelHud.kt` (new) | component | event-driven | map screen render/text structure | role-match |
| `U/TravelPresentation.kt` (new) | model | transform | coordinator publication plus map layout | partial |
| `J/EtherwarpHelperInvoker.java` (candidate) | middleware | request-response | `ActionUtilsAccessor.java`, lines 3–14 | role-match |
| `J/LoadoutKeybindsInvoker.java` (candidate) | middleware | request-response | `ActionUtilsAccessor.java`, lines 3–14 | role-match |
| `src/main/resources/untitled.mixins.json` | config | transform | same file, lines 9–18 | exact |
| `T/MovementTest.kt` (new) | test | batch | `SessionControlTest.kt`, lines 17–51 | role-match |
| `T/LoadoutTest.kt` (new) | test | batch | `SessionControlTest.kt`, lines 17–51 | role-match |
| `T/ProgressionTest.kt` (new) | test | batch | `SessionControlTest.kt`, lines 17–51 | role-match |
| `T/DiagnosticsTest.kt` (new) | test | file-I/O | none for durable reports | none |
| `T/MapLayoutTest.kt` | test | transform | `SessionControlTest.kt` assertion style; `MapFit` production math | role-match |
| `T/ControlTestMain.kt` | config | batch | same file, lines 3–13 | exact |
| `build.gradle.kts` | config | batch | existing harness include at line 110 | exact |
| `scripts/Verify-Phase2.ps1` (new) | test | batch | Phase 1 wrapper identified by research; not read as an analog | none |
| `docs/implementation-ownership.md` | config | transform | ownership requirements in `02-RESEARCH.md` | none |

## Pattern Assignments

Five primary anchors suffice: `SessionCoordinator.kt`, `ClientControlAdapter.kt`, `DungeonMapScreen.kt`, `DungeonMapPopup.kt`, and `SessionControlTest.kt`. The small layout, task and accessor files below are supporting contracts rather than additional exploratory searches.

### Session tasks and actuation

**Apply to:** `C/TaskContract.kt`, `C/SessionCoordinator.kt`, `M/MovementExecutor.kt`, `M/RecoveryPolicy.kt`, `L/LoadoutService.kt`, `P/ProgressionService.kt`.

**Task contract:** `src/main/kotlin/com/github/noamm9/untitled/crit/control/TaskContract.kt:9–16`:

```kotlin
interface TaskContract {
    val taskId: String
    val ownerId: String
    val requiresLoadout: Boolean get() = false
    fun preserve()
    fun cancel()
    fun revalidate(actual: ActualState): Boolean
}
```

Travel is one queued task with preserved objective state and actual-state revalidation. Progression and loadout operations cooperate inside its ownership rather than competing FIFO schedulers. A later whole automatic run may keep one FIFO slot until explicitly completed.

**FIFO and validation:** `src/main/kotlin/com/github/noamm9/untitled/crit/control/SessionCoordinator.kt:26–31`:

```kotlin
fun enqueue(epoch: Long, task: TaskContract): Boolean {
    if (state.runEpoch != epoch || state.stoppedRunEpoch == epoch || tasks.any { it.taskId == task.taskId }) return false
    tasks.addLast(task)
    publishTasks()
    if (tasks.size == 1 && state.pauseReasons.isNotEmpty()) state = state.copy(requiresRevalidation = true)
    return true
}
```

**Effect guard:** same file, lines 95–99:

```kotlin
fun effect(lease: ResourceLease, resource: Resource, perform: () -> Unit): Boolean {
    if (currentToken() != lease.token || !leases.owns(lease, resource)) return false
    perform()
    return true
}
```

**GUI exception and cleanup:** same file, lines 108–118:

```kotlin
/** Only this narrow operation may close a conflicting GUI while the objective stays paused. */
fun closeForRequiredLoadout(token: CancellationToken, close: () -> Unit): Boolean {
    if (requiredLoadoutToken() != token) return false
    val lease = leases.acquire(token, setOf(Resource.GUI)) ?: return false
    try {
        close()
    } finally {
        leases.release(lease)
    }
    return true
}
```

Reuse this narrow exception through the coordinator owner. It does not implement selecting or confirming a loadout. Do not bypass ordinary GUI pauses for travel, physical exploration or the HUD. `revalidate` at lines 60–65 requires all pause reasons to clear and checks the generation again after the hook. `currentToken` at lines 68–72 rejects paused/stopped/unvalidated state. Complete only the actual finished task using lines 120–125; failures use fatal stop, never completion. Recovery must add objective-relevant progress accounting and the three-failed-attempt limit; no existing generic retry counter establishes that policy.

### Client boundary, snapshots and errors

**Apply to:** `C/ClientControlAdapter.kt`, `M/MovementModel.kt`, `M/GeometrySnapshot.kt`, `M/MovementExecutor.kt`, `P/ProgressionService.kt`, `L/LoadoutService.kt`, `D/FailureRecorder.kt` integration.

**Imports:** `src/main/kotlin/com/github/noamm9/untitled/crit/control/ClientControlAdapter.kt:3–9`:

```kotlin
import net.minecraft.client.Minecraft
import com.github.noamm9.utils.location.LocationUtils
import com.github.noamm9.utils.dungeons.DungeonListener
import com.github.noamm9.ui.notification.NotificationManager
import com.github.noamm9.untitled.mixins.ActionUtilsAccessor
import com.github.noamm9.utils.dungeons.map.utils.ScanUtils
import com.github.noamm9.untitled.features.impl.critaddons.DungeonMapScreen
```

Use explicit existing dependency packages and narrow addon bridges. Pure domain code need not import Minecraft or Noamm classes.

**Thread dispatch:** same file, lines 19–22:

```kotlin
private fun observe(action: () -> Unit) {
    val mc = Minecraft.getInstance()
    if (mc.isSameThread) action() else mc.execute(action)
}
```

**Production effect boundary:** same file, lines 62–70:

```kotlin
/** Every side effect refreshes actual terminal/pause facts and the supported Noamm queue boundary. */
fun effect(lease: ResourceLease, resource: Resource, perform: () -> Unit): Boolean {
    check(Minecraft.getInstance().isSameThread)
    refreshFacts()
    return synchronized(ActionUtilsAccessor.critLock()) {
        coordinator.externalBusy(if (externalBusy()) Resource.entries.toSet() else emptySet())
        coordinator.effect(lease, resource, perform)
    }
}
```

Network, rotation, hotbar, movement and combat effects must use this client-level check, not call the lower-level coordinator alone. Scheduled work retains its original token. Heavy calculations use immutable snapshots; calling a chunk-reading Noamm targeting method from a worker is not made safe by wrapping its result in a data class.

**Snapshot structure:** same file, lines 78–87:

```kotlin
fun captureActual(): ClientActualState? {
    val mc = Minecraft.getInstance()
    val p = mc.player ?: return null
    return ClientActualState(p.x, p.y, p.z, p.yRot, p.xRot, mc.level?.dimension()?.identifier().toString(),
        LocationUtils.dungeonFloor, ScanUtils.currentRoom?.let { "${it.name}@${it.centerPos}/rotation=${it.rotation}" }, coordinator.state.runEpoch ?: return null)
}
}

data class ClientActualState(val x: Double, val y: Double, val z: Double, val yaw: Float, val pitch: Float,
    val dimension: String, val floor: String?, val room: String?, val epoch: Long): ActualState
```

The first closing brace after the function closes the existing object. Copy the data/snapshot idiom, not that brace into a new class. Current snapshot lacks collision, mana, equipment, observed responses and graph context; add typed evidence without treating its room description string as a sufficient durable cache key.

**Fatal policy:** same file, lines 43–46:

```kotlin
fun fatal(reason: String, correction: String) {
    coordinator.state.runEpoch?.let(coordinator::fatalStop)
    NotificationManager.push("Crit Addons stopped", "$reason. $correction. Current work was cleared.", 5000)
}
```

Log every failed execution, including recovered attempts, separately from notification policy. Durable report writes need explicit errors and a successfully written path before UI claims “Report saved”; do not silently catch and pretend success. The current adapter contains no durable logging implementation.

### Map geometry, room clicks and progress presentation

**Apply to:** `U/DungeonMapScreen.kt`, `U/NoammMapAdapter.kt`, `U/MapContractLayout.kt`, `U/TravelHud.kt`, `U/TravelPresentation.kt`, `C/SessionState.kt` integration.

**Event boundary to replace:** `src/main/kotlin/com/github/noamm9/untitled/features/impl/critaddons/DungeonMapScreen.kt:17–18`:

```kotlin
override fun isPauseScreen() = false
override fun mouseClicked(event: MouseButtonEvent, doubleClick: Boolean) = true
```

`isPauseScreen=false` prevents pausing the game; the client adapter still pauses automation for every GUI. Replace consume-only click behavior with hit-testing against the same fitted map rectangle used for drawing, then enqueue a travel task using the current run epoch. Keep the screen open; do not dispatch from diagnostics, scroll areas or the size fallback. Later clear/secret click actions remain unavailable. Use native Noamm room identity/geometry rather than inventing a scanner.

**Draw integration:** `src/main/kotlin/com/github/noamm9/untitled/features/impl/critaddons/NoammMapAdapter.kt:23–32`:

```kotlin
val extra = MapConfig.mapExtraInfo.value
val fit = MapFit.inside(x, y, width, height, bounds.getValue(extra))
withMapStack({ Resolution.push(ctx) }, { Resolution.pop(ctx) }) {
    val pose = ctx.pose()
    withMapStack({ pose.pushMatrix() }, { pose.popMatrix() }) {
        pose.scale(1f / Resolution.scale)
        pose.translate(fit.x, fit.y)
        pose.scale(fit.scale)
        bounds[extra] = MapContract.drawLive { example, extraInfo -> MapRenderer.draw(ctx, example, extraInfo) }
    }
}
```

Keep a single draw and the returned bounds per extra-info mode. Expose/reuse the actual transform for inverse mouse mapping; this draw-only adapter does not yet supply room hit-testing.

**Math/validation:** `src/main/kotlin/com/github/noamm9/untitled/features/impl/critaddons/MapContractLayout.kt:20–25`:

```kotlin
fun inside(x: Int, y: Int, width: Int, height: Int, bounds: Pair<Float, Float>): MapFit {
    require(width > 0 && height > 0)
    val (mapWidth, mapHeight) = bounds
    require(mapWidth.isFinite() && mapHeight.isFinite() && mapWidth > 0 && mapHeight > 0)
    val scale = minOf(width / mapWidth, height / mapHeight)
    return MapFit(x + (width - mapWidth * scale) / 2f, y + (height - mapHeight * scale) / 2f, scale)
}
```

Pure layout functions are directly testable. Extend them for the UI-SPEC diagnostic viewport and hit-test exclusions. Preserve the try/finally stack restoration helper at lines 30–37. The screen already wraps text and handles undersized windows at lines 20–39 and 49–56; keep those behaviors while replacing the unavailable-action footer for travel.

**Coordinator publication:** `src/main/kotlin/com/github/noamm9/untitled/crit/control/SessionCoordinator.kt:142–144`:

```kotlin
private fun publishTasks() {
    state = state.copy(activeTaskId = tasks.firstOrNull()?.taskId, pendingTaskIds = tasks.drop(1).map { it.taskId })
}
```

Presentation consumes this queue ownership plus a typed movement status snapshot. It must not reconstruct a second task queue or infer verification from a scalar percent. `TravelHud` can copy text rendering/pose restoration from screen lines 23–32, but its native Noamm HUD registration needs dependency validation; no current Crit HUD hook is established here. Use the approved UI-SPEC for exact placement, suppression, strings and state distinctions.

### Feature/settings entry point

**Apply to:** `U/DungeonMapPopup.kt`, `L/LoadoutService.kt` settings integration (or a separate native Feature chosen by the planner).

**Imports and declaration:** `src/main/kotlin/com/github/noamm9/untitled/features/impl/critaddons/DungeonMapPopup.kt:3–10`:

```kotlin
import com.github.noamm9.config.types.KeybindSetting
import com.github.noamm9.features.Feature
import com.github.noamm9.event.impl.KeyboardEvent
import com.github.noamm9.event.impl.MouseClickEvent
import com.mojang.blaze3d.platform.InputConstants

object DungeonMapPopup : Feature("View Noamm's current dungeon map.", toggled = true) {
    internal val popupKey by KeybindSetting("Popup Key", InputConstants.KEY_M)
```

The object closes later in the source; this is its opening excerpt. Reuse native Feature/delegated setting registration under `features.impl.critaddons`. This excerpt does **not** prove the signature for Noamm integer controls. Check exact 1.3.5 native numeric setting ABI before implementing LCM/RCM integer slots 1–9. Settings store configuration, not application evidence. Popup code lines 22–34 already restricts toggling to game/map surfaces and uses `mapReadyToOpen`; preserve that contract.

### Narrow dependency bridges and mixin registration

**Apply to:** candidate `J/EtherwarpHelperInvoker.java`, `J/LoadoutKeybindsInvoker.java`, `src/main/resources/untitled.mixins.json`.

**Existing bridge:** `src/main/java/com/github/noamm9/untitled/mixins/ActionUtilsAccessor.java:3–14`:

```java
import com.github.noamm9.utils.ActionUtils;
import java.util.concurrent.PriorityBlockingQueue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = ActionUtils.class, remap = false)
public interface ActionUtilsAccessor {
    @Accessor("actionQueue") static PriorityBlockingQueue<?> critQueue() { throw new AssertionError(); }
    @Accessor("running") static boolean critRunning() { throw new AssertionError(); }
    @Accessor("lock") static Object critLock() { throw new AssertionError(); }
    @Accessor("isBlocked") static boolean critBlocked() { throw new AssertionError(); }
}
```

Copy the Java interface, explicit target and `remap=false` structure. Private **methods** require the correct `@Invoker` pattern rather than these field accessors; static/instance signatures must match the exact target bytecode. Register validated bridges in the existing JSON client array (lines 9–16), retaining `defaultRequire: 1` at lines 17–18. Do not paste speculative signatures from this map.

Research identifies `EtherwarpHelper.traverseVoxels` and `LoadoutKeybinds.click` as candidates. Recheck pinned source and exact installed JAR method bodies before implementation. Hypothetical targeting must retain crouched-eye/slab/61-block semantics without unsafe live-world worker access. Selection/menu closure is not applied-loadout acknowledgement. ZeroPingCamera predictions are not the authoritative transition ledger. These feasibility gates remain open.

### Production-backed test harness

**Apply to:** `T/MovementTest.kt`, `T/LoadoutTest.kt`, `T/ProgressionTest.kt`, `T/DiagnosticsTest.kt`, `T/MapLayoutTest.kt`, `T/ControlTestMain.kt`, `build.gradle.kts`.

**Test structure:** `src/controlTest/kotlin/crit/SessionControlTest.kt:17–26`:

```kotlin
fun runSessionControl() {
    val session = SessionCoordinator()
    session.select("rush")
    check(session.observeRun(1))
    val active = ProbeTask("whole run")
    val pending = ProbeTask("manual")
    check(session.enqueue(1, active) && session.enqueue(1, pending))
    val original = session.currentToken()!!
    for (reason in PauseReason.entries) session.pause(1, reason, true)
    check(active.preserved == 1 && session.state.pendingTaskIds == listOf("manual"))
```

The function continues with resume, stale-token, fatal-stop and lifecycle assertions. Copy production imports (`SessionControlTest.kt:3`), test doubles implementing real interfaces (lines 5–15), and scenario assertions rather than a duplicated movement model. Test timing choices, complete candidate enumeration, graph invalidation, directed adjacency, cancellation, authoritative acknowledgement rejection and progress budgets with meaningful fixtures.

**Registration:** `src/controlTest/kotlin/crit/ControlTestMain.kt:8–13`:

```kotlin
if (suite == "all" || suite == "session") runSessionControl()
if (suite == "all" || suite == "leases") runResourceLeases()
if (suite == "all" || suite == "input") runInputLifecycle()
if (suite == "all" || suite == "client-adapters") runClientAdapters()
if (suite == "all" || suite == "dev-fixture") runDevFixture()
println("Passed $suite")
```

Update both dispatch and allowed-suite validation at line 5. `build.gradle.kts:110` currently includes `crit/**`, `MapContract*.kt`, selected `crit/control` sources and `FixtureSession.kt`; new production movement/loadout/progression source packages are **not automatically included** by that list. Add the appropriate pure production files to the harness or justify another source set. Keep dependency-backed client code behind testable boundaries. Diagnostics file-I/O test setup has no existing strong analog in this inspected harness.

`scripts/Verify-Phase2.ps1` must be planned as new work. Research identifies `Verify-Phase1.ps1` as a wrapper to inspect during execution; this map does not certify its internals or invent existing Phase 2 verification commands.

## Shared Patterns

- **Authorization/guard equivalent:** This client addon has no web auth middleware. Use task/run/generation tokens and resource leases from the coordinator, with actual-state checks in the client adapter. Do not add an unrelated auth abstraction.
- **Errors:** Existing fatal stop clears work and latches same-run restart inhibition before a Noamm notification. Preserve silent GUI/manual pauses. New recovery and file-I/O errors need recorded evidence; recovered execution failures remain recorded.
- **Validation:** Pure layout uses `require`; session admission/effects return `false` for stale or invalid operations. Domain inputs must explicitly validate model bounds, finite costs, item capabilities, loaded/unknown geometry, cache context and slot range. Rejected/ambiguous acknowledgements cannot enable combat.
- **Threading:** Only immutable data goes to workers. Client/world/network access remains client-thread controlled. Results retain original cancellation identity; lifecycle changes invalidate them.
- **Persistence:** No existing Crit durable graph/report store was found in the inspected source inventory. Reuse Noamm `PogObject` where applicable after exact API verification. Durable room knowledge and execution evidence are separate from run-scoped queues and status.
- **Logging:** `Untitled.kt:10` uses `NoammAddons.logger.info` for bootstrap logging; it is not a full failure-report schema. Use existing Noamm logging facilities, plus actual durable report evidence required by DIAG-01.
- **Ownership:** Only the coordinator owner changes shared contracts, adapters and integration; map owner handles map/UI. Movement, loadouts and Clear/Rush progression require distinct implementers separate from researchers. Record actual identities and files in `docs/implementation-ownership.md` before source edits. This mapper is not assigning implementation owners.

## No Analog Found

These are gaps in the **current Crit source**, not claims that Noamm lacks functionality. Existing dependency candidates named by research must be checked in pinned source and the exact installed 1.3.5 cheat artifact before implementing replacements.

| File | Role | Data Flow | Reason / next source |
|---|---|---|---|
| `M/RoomConnectivity.kt` | service | batch | No finite room graph builder; define completeness and reuse validated Noamm geometry. |
| `M/TimedRoutePlanner.kt` | service | transform | No state/resource-dependent five-method timed search; use research and explicit model. |
| `M/ServerTransitionLedger.kt` | store | event-driven | No attributable server-confirmation ledger; camera predictions cannot substitute. |
| `M/RoomGraphCache.kt` | store | file-I/O | No durable graph adjacency/evidence serializer; inspect PogObject and transforms. |
| `L/ItemCapabilities.kt` | provider | transform | No Crit reliable-item capability adapter; inspect Noamm item helpers first. |
| `D/FailureRecorder.kt` | service | file-I/O | No durable full failure-report schema or write-success contract. |
| `T/DiagnosticsTest.kt` | test | file-I/O | No inspected report persistence/error fixture. |
| `scripts/Verify-Phase2.ps1` | test | batch | New Phase 2 bridge/geometry/execution validation; inspect Phase 1 wrapper later. |
| `docs/implementation-ownership.md` | config | transform | Existing artifact is a governance target; no source-code analog is appropriate. |

Partial matches still require domain design: existing guards do not supply authoritative loadout acknowledgement, progression policy or bounded-recovery semantics. A structural match never closes the finite-model, hypothetical-origin, loadout-acknowledgement or packet/camera technical gates.

## Metadata

**Analog search scope:** current `src/main`, `src/controlTest`, `src/devControl` inventory; `build.gradle.kts`; planning research/context/UI references; no historical custom projects.
**Primary analogs:** 5; supporting contracts inspected as quoted above.
**Source files read:** 13 (six initial production files, seven supporting source/config/test files); build harness line located by targeted search.
**Project skills:** `.codex/skills/` and `.agents/skills/` absent.
**Pattern extraction date:** 2026-11-13.
**Validation limits:** read-only mapping only; no dependency-body revalidation, build, installation, live movement, loadout acknowledgement or authentic UI acceptance in this task.
