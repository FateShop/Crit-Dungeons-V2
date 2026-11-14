package crit

import com.github.noamm9.untitled.features.impl.critaddons.MapFit
import com.github.noamm9.untitled.features.impl.critaddons.MapPanel
import com.github.noamm9.untitled.features.impl.critaddons.withMapStack
import com.github.noamm9.untitled.features.impl.critaddons.MapContract
import com.github.noamm9.untitled.features.impl.critaddons.MapHitSnapshot
import com.github.noamm9.untitled.features.impl.critaddons.MapClickReason
import com.github.noamm9.untitled.crit.control.SessionState
import com.github.noamm9.untitled.crit.control.SessionCoordinator
import com.github.noamm9.untitled.crit.control.PauseReason
import com.github.noamm9.untitled.crit.movement.TravelRoom
import com.github.noamm9.untitled.crit.movement.TravelEnqueueResult
import com.github.noamm9.untitled.crit.movement.TravelTask
import com.github.noamm9.untitled.crit.movement.TravelRequest
import kotlin.math.abs

fun runMapLayout() {
    testClickRejectionDiagnostics()
    testPopupReopenDecisions()
    for ((width, height) in listOf(1920 to 1080, 960 to 540, 640 to 360, 427 to 240, 320 to 180, 160 to 90)) {
        val panel = MapPanel(width, height)
        check(panel.width % 4 == 0 && panel.height % 4 == 0)
        check(panel.width <= 360 && panel.width <= width * .75)
        check(panel.height <= 360 && panel.height <= height * .75)
        check(abs(panel.x - (width - panel.width) / 2f) <= .5f)
        check(abs(panel.y - (height - panel.height) / 2f) <= .5f)
        check(panel.x > 0 && panel.y > 0)
        val bodyHeight = panel.contentHeight(3)
        if (bodyHeight <= 0) continue // Production uses the size correction and native keyboard exits.
        for (bounds in listOf(128f to 128f, 128f to 140f, 200f to 100f)) {
            val fit = MapFit.inside(panel.x + panel.padding, panel.contentY, panel.innerWidth, bodyHeight, bounds)
            val usedWidth = bounds.first * fit.scale
            val usedHeight = bounds.second * fit.scale
            check(usedWidth <= panel.innerWidth + .001f && usedHeight <= bodyHeight + .001f)
            check(abs((fit.x - panel.x - panel.padding) * 2 + usedWidth - panel.innerWidth) < .001f)
            check(abs((fit.y - panel.contentY) * 2 + usedHeight - bodyHeight) < .001f)
        }
    }
    check(MapPanel(960, 540).width == 360)
    check(MapPanel(160, 90).contentHeight(3) <= 0)
    val events = mutableListOf<String>()
    val failure = runCatching {
        withMapStack({ events += "resolution+" }, { events += "resolution-" }) {
            withMapStack({ events += "pose+" }, { events += "pose-" }) { error("renderer failure") }
        }
    }
    check(failure.isFailure)
    check(events == listOf("resolution+", "pose+", "pose-", "resolution-"))
    check(runCatching { MapFit.inside(0, 0, 100, 100, Float.NaN to 128f) }.isFailure)

    // A two-cell room's actual connector is clickable; the absent lower-right tile is not.
    val room = TravelRoom("observed-L", "Observed L room")
    val areas = listOf(
        MapContract.roomArea(room, 0, 0, 16, 4, 6f, 6f),
        MapContract.roomArea(room, 1, 0, 16, 4, 6f, 6f),
        MapContract.roomArea(room, 2, 0, 16, 4, 6f, 6f),
        MapContract.roomArea(room, 0, 1, 16, 4, 6f, 6f),
        MapContract.roomArea(room, 0, 2, 16, 4, 6f, 6f))
    val state = SessionState(runEpoch = 7, executionGeneration = 3)
    for (bounds in listOf(128f to 128f, 128f to 140f)) {
        for ((w, h) in listOf(960 to 540, 427 to 240)) {
            val fit = MapFit.inside(10, 20, w / 2, h / 2, bounds)
            val snapshot = MapHitSnapshot(7, 3, w, h, bounds.second == 140f, fit, areas)
            fun hit(localX: Double, localY: Double) = MapContract.dispatchTravel(snapshot,
                fit.x + localX * fit.scale, fit.y + localY * fit.scale, 0, false, false,
                state, w, h, bounds.second == 140f) { selected, epoch, generation ->
                    check(selected == room && epoch == 7L && generation == 3L)
                    TravelEnqueueResult(true, 1, "observed-request")
                }
            check(hit(24.0, 10.0)?.accepted == true) { "Actual horizontal separator must select the same room" }
            check(hit(10.0, 24.0)?.accepted == true)
            check(hit(30.0, 30.0) == null) { "L-room bounding-box hole cannot enqueue guessed geometry" }
            check(hit(5.0, 10.0) == null) { "Noamm start-corner margin is not a room" }
        }
    }
}

private fun testClickRejectionDiagnostics() {
    val room = TravelRoom("diagnostic-room", "Observed room")
    val state = SessionState(runEpoch = 9, executionGeneration = 4)
    val snapshot = MapHitSnapshot(8, 4, 800, 600, false, MapFit(0f, 0f, 1f),
        listOf(MapContract.roomArea(room, 0, 0, 16, 4, 0f, 0f)))
    var enqueued = 0
    val decision = MapContract.decideTravel(snapshot, 8.0, 8.0, 0, false, false, state,
        800, 600, false) { _, _, _ -> enqueued++; TravelEnqueueResult(true, 0, "unexpected") }
    check(decision.reason == MapClickReason.RUN_CHANGED) {
        "A rejected rendered room click must expose RUN_CHANGED rather than silently consume it: ${decision.reason}"
    }
    check(enqueued == 0) { "Diagnostic rejection must retain the stale-run safety fence" }

    val current = snapshot.copy(epoch = 9)
    fun reason(frame: MapHitSnapshot? = current, currentState: SessionState = state,
               x: Double = 8.0, y: Double = 8.0, button: Int = 0, control: Boolean = false,
               shift: Boolean = false, width: Int = 800, extra: Boolean = false,
               accepted: Boolean = true): MapClickReason = MapContract.decideTravel(frame, x, y, button,
        control, shift, currentState, width, 600, extra) { _, _, _ ->
            enqueued++; TravelEnqueueResult(accepted, 0, "diagnostic-request")
        }.reason
    check(reason(frame = null) == MapClickReason.NO_FRAME)
    check(reason(currentState = state.copy(executionGeneration = 5)) == MapClickReason.GENERATION_CHANGED)
    check(reason(currentState = state.copy(stoppedRunEpoch = 9)) == MapClickReason.STOPPED_RUN)
    check(reason(width = 801) == MapClickReason.VIEW_CHANGED)
    check(reason(extra = true) == MapClickReason.MAP_SETTINGS_CHANGED)
    check(reason(frame = current.copy(fit = MapFit(0f, 0f, 0f))) == MapClickReason.INVALID_TRANSFORM)
    check(reason(x = Double.NaN) == MapClickReason.INVALID_INPUT)
    check(reason(x = 50.0) == MapClickReason.NO_ROOM)
    val overlap = current.copy(areas = current.areas + current.areas.single().copy(room = TravelRoom("other", "Other room")))
    check(reason(frame = overlap) == MapClickReason.AMBIGUOUS_ROOM)
    check(reason(button = 1) == MapClickReason.IGNORED)
    check(reason(control = true) == MapClickReason.IGNORED)
    check(reason(shift = true) == MapClickReason.IGNORED)
    check(enqueued == 0) { "Every pre-admission diagnostic must preserve zero enqueue effects" }
    check(reason(accepted = false) == MapClickReason.ENQUEUE_REJECTED)
    check(reason() == MapClickReason.ACCEPTED)
    check(enqueued == 2)

    var geometryReads = 0
    fun observation(frame: MapHitSnapshot? = current, live: Boolean = true,
                    enabled: Boolean = true, extra: Boolean = false,
                    areas: List<com.github.noamm9.untitled.features.impl.critaddons.MapRoomArea> = current.areas) =
        MapContract.observationRejection(frame, live, enabled, extra) { geometryReads++; areas }
    check(observation(frame = null) == MapClickReason.NO_FRAME)
    check(observation(live = false) == MapClickReason.MAP_UNAVAILABLE)
    check(observation(enabled = false) == MapClickReason.PREREQUISITES_DISABLED)
    check(observation(extra = true) == MapClickReason.MAP_SETTINGS_CHANGED)
    check(geometryReads == 0) { "Unavailable or invalid frames must not require native room capture" }
    check(observation(areas = emptyList()) == MapClickReason.ROOM_DATA_CHANGED)
    check(observation() == null)
    check(geometryReads == 2)
    check(MapClickReason.entries.filterNot { it in setOf(MapClickReason.ACCEPTED, MapClickReason.IGNORED) }
        .all { !it.message.isNullOrBlank() }) { "Every actionable rejection needs corrective feedback" }
}

private fun testPopupReopenDecisions() {
    val coordinator = SessionCoordinator()
    val room = TravelRoom("reopen-room", "Observed room")
    var sequence = 0
    fun frame() = MapHitSnapshot(coordinator.state.runEpoch!!, coordinator.state.executionGeneration,
        800, 600, false, MapFit(100f, 80f, 2f),
        listOf(MapContract.roomArea(room, 0, 0, 16, 4, 0f, 0f)))
    fun click(snapshot: MapHitSnapshot) = MapContract.decideTravel(snapshot, 116.0, 96.0, 0,
        false, false, coordinator.state, 800, 600, false) { selected, epoch, generation ->
            val task = TravelTask(TravelRequest("reopen-${++sequence}", selected, epoch, generation))
            TravelEnqueueResult(coordinator.enqueue(epoch, task), coordinator.state.pendingTaskIds.size, task.taskId)
        }
    coordinator.observeRun(30)
    coordinator.pause(30, PauseReason.GUI, true)
    val beforeClose = frame()
    check(click(beforeClose).reason == MapClickReason.ACCEPTED)
    val active = coordinator.state.activeTaskId
    coordinator.pause(30, PauseReason.GUI, false)
    coordinator.pause(30, PauseReason.GUI, true)
    check(click(beforeClose).reason == MapClickReason.GENERATION_CHANGED)
    check(click(frame()).reason == MapClickReason.ACCEPTED)
    check(coordinator.state.activeTaskId == active && coordinator.state.pendingTaskIds == listOf("reopen-2"))
    check(coordinator.currentToken() == null) { "Popup reopen diagnostics must not bypass GUI pause" }
    coordinator.terminate(30)
    check(click(beforeClose).reason == MapClickReason.RUN_CHANGED)
    coordinator.observeRun(31)
    coordinator.pause(31, PauseReason.GUI, true)
    check(click(frame()).reason == MapClickReason.ACCEPTED)
    check(coordinator.state.activeTaskId == "reopen-3" && coordinator.state.pendingTaskIds.isEmpty())
    coordinator.emergencyStop(31)
    check(click(frame()).reason == MapClickReason.STOPPED_RUN)
    check(coordinator.state.activeTaskId == null && coordinator.currentToken() == null)
}
