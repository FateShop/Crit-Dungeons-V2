package crit

import com.github.noamm9.untitled.crit.control.*
import com.github.noamm9.untitled.crit.movement.*
import com.github.noamm9.untitled.features.impl.critaddons.*

/** Uses the exact click dispatcher consumed by the native screen and the production FIFO. */
fun runTravelRequest() {
    val coordinator = SessionCoordinator()
    check(coordinator.observeRun(12))
    coordinator.pause(12, PauseReason.GUI, true)
    val first = TravelRoom("room-a@0,0/rotation=0", "Room A")
    val second = TravelRoom("room-b@32,0/rotation=90", "Room B")
    val rendered = MapHitSnapshot(12, coordinator.state.executionGeneration, 800, 600, false,
        MapFit(100f, 80f, 2f), listOf(
            MapRoomArea(first, 0f, 0f, 16f, 16f),
            MapRoomArea(second, 20f, 0f, 16f, 16f)))
    var accepted = 0
    val tasks = mutableListOf<ProbeTask>()
    val enqueue: (TravelRoom, Long, Long) -> TravelEnqueueResult = { room, epoch, generation ->
        check(epoch == coordinator.state.runEpoch && generation == coordinator.state.executionGeneration)
        val task = ProbeTask("travel-${++accepted}-${room.identity}")
        tasks.add(task)
        val result = coordinator.enqueue(epoch, task)
        TravelEnqueueResult(result, coordinator.state.pendingTaskIds.size, task.taskId)
    }
    fun click(x: Double = 110.0, control: Boolean = false, shift: Boolean = false, button: Int = 0,
              snapshot: MapHitSnapshot? = rendered) = MapContract.dispatchTravel(snapshot,
        x, 90.0, button, control, shift, coordinator.state, 800, 600, false, enqueue)

    check(click()?.accepted == true && coordinator.state.activeTaskId != null) {
        "Plain room click must enqueue a real travel objective through the production map dispatcher"
    }
    val active = coordinator.state.activeTaskId
    check(click(150.0)?.pendingPosition == 1)
    check(coordinator.state.activeTaskId == active && coordinator.state.pendingTaskIds == listOf(tasks[1].taskId))
    check(coordinator.currentToken() == null) { "Open popup must preserve the normal GUI pause" }
    check(MapContract.press(PopupSurface.MAP, false) == PopupRequest.NONE)

    check(click(control = true) == null)
    check(click(shift = true, button = 1) == null)
    check(click(button = 1) == null)
    check(click(138.0) == null) { "Blank space between observed room tiles is not a target" }
    check(click(500.0) == null)
    check(click(snapshot = null) == null)
    check(click(snapshot = rendered.copy(epoch = 11)) == null)
    check(click(snapshot = rendered.copy(generation = rendered.generation - 1)) == null)
    check(click(snapshot = rendered.copy(viewWidth = 801)) == null)
    check(click(snapshot = rendered.copy(extraInfo = true)) == null)
    check(accepted == 2)

    coordinator.pause(12, PauseReason.GUI, false)
    check(coordinator.currentToken() == null)
    check(coordinator.revalidate(ObservedState))
    val token = coordinator.currentToken()!!
    coordinator.pause(12, PauseReason.MANUAL, true)
    coordinator.pause(12, PauseReason.DEATH, true)
    check(coordinator.state.activeTaskId == active && coordinator.state.pendingTaskIds.size == 1)
    check(!coordinator.complete(token) && coordinator.currentToken() == null)
    coordinator.terminate(12)
    check(tasks.all { it.cancelled == 1 })
    check(click() == null && accepted == 2)
    check(coordinator.observeRun(13))
    coordinator.emergencyStop(13)
    check(click(snapshot = rendered.copy(epoch = 13, generation = coordinator.state.executionGeneration)) == null)
}
