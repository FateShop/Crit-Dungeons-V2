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
    val tasks = mutableListOf<TravelTask>()
    val enqueue: (TravelRoom, Long, Long) -> TravelEnqueueResult = { room, epoch, generation ->
        check(epoch == coordinator.state.runEpoch && generation == coordinator.state.executionGeneration)
        val task = TravelTask(TravelRequest("travel-${++accepted}", room, epoch, generation))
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
    check(tasks.first().isRouteWork && coordinator.hasActiveRouteWork()) {
        "A real active TravelTask counts as route work while its GUI pause blocks effect tokens"
    }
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
    val observation = TravelObservation(12, coordinator.state.executionGeneration,
        TravelPose(1.0, 70.0, 2.0, 20f, 10f), "minecraft:overworld", "F3", first.identity,
        "alpha-context", "a".repeat(64))
    check(coordinator.revalidate(observation))
    val activeTask = tasks.first()
    check(activeTask.snapshot?.observation == observation)
    check(activeTask.snapshot!!.missingInputs.isNotEmpty())
    val token = coordinator.currentToken()!!
    val preserved = activeTask.snapshot
    coordinator.pause(12, PauseReason.MANUAL, true)
    coordinator.pause(12, PauseReason.DEATH, true)
    check(coordinator.state.activeTaskId == active && coordinator.state.pendingTaskIds.size == 1)
    check(!coordinator.complete(token) && coordinator.currentToken() == null)
    check(preserved != null && preserved == activeTask.snapshot)
    coordinator.pause(12, PauseReason.MANUAL, false)
    coordinator.pause(12, PauseReason.DEATH, false)
    val revived = observation.copy(generation = coordinator.state.executionGeneration,
        pose = TravelPose(32.0, 70.0, 4.0, 0f, 0f))
    check(coordinator.revalidate(revived))
    check(activeTask.snapshot?.observation?.pose == revived.pose)
    check(activeTask.inspect(observation, TravelGateSnapshot(null)) == null)
    coordinator.terminate(12) // Same lifecycle termination used for boss entry/run end.
    check(!coordinator.hasActiveRouteWork()) { "Terminated travel must not remain active route work" }
    check(tasks.all { it.snapshot == null })
    check(activeTask.inspect(revived, TravelGateSnapshot(null)) == null)
    check(click() == null && accepted == 2)
    check(coordinator.observeRun(13))
    coordinator.emergencyStop(13)
    check(click(snapshot = rendered.copy(epoch = 13, generation = coordinator.state.executionGeneration)) == null)
    testTravelEvidenceAdmission()
}

private fun testTravelEvidenceAdmission() {
    val coordinator = SessionCoordinator()
    coordinator.observeRun(42)
    val request = TravelRequest("evidence-request", TravelRoom("actual-room", "Actual Room"),
        42, coordinator.state.executionGeneration)
    val task = TravelTask(request)
    coordinator.enqueue(42, task)
    val token = coordinator.currentToken()!!
    val lease = coordinator.acquire(token, setOf(Resource.MOVEMENT))!!
    val observation = TravelObservation(42, token.generation, TravelPose(0.0, 70.5, 0.0, 0f, 0f),
        "minecraft:overworld", "M3", "actual-room", "alpha-test-context", "b".repeat(64))
    val context = EvidenceContext(42, token.generation, request.requestId, "observed-operation",
        observation.artifactSha256!!, observation.serverContext!!)
    val validated = CapabilityEvidence(EvidenceState.VALID, "attributable fixture observation", context)
    val knownSegment = TravelGateSnapshot(context, validated, validated, validated, validated, validated,
        roomCoverageComplete = false, knownSafeSegment = true, resourcesCurrent = true, routeModeled = true,
        transitionsPhysicallyVerified = false, cacheCurrent = true)
    val operation = context.operationId
    check(knownSegment.admitsExploration(request, observation, token, lease, operation))
    check(!TravelGateSnapshot(null).admitsExploration(request, observation, token, lease, operation))
    check(!knownSegment.admitsOnward(request, observation, token, lease, operation))
    check(!knownSegment.admitsCached(request, observation, token, lease, false, operation))
    check(!knownSegment.copy(networkSequencing = CapabilityEvidence.unknown("Missing actual network evidence"))
        .admitsExploration(request, observation, token, lease, operation))
    check(!knownSegment.admitsExploration(request, observation.copy(serverContext = "different"), token, lease, operation))
    check(!knownSegment.admitsExploration(request, observation.copy(generation = token.generation + 1), token, lease, operation))
    check(!knownSegment.admitsExploration(request, observation.copy(artifactSha256 = "c".repeat(64)), token, lease, operation))
    check(!knownSegment.admitsExploration(request, observation, token, lease, "stale-operation"))
    val complete = knownSegment.copy(roomCoverageComplete = true, transitionsPhysicallyVerified = true)
    check(complete.admitsOnward(request, observation, token, lease, operation))
    check(complete.admitsCached(request, observation, token, lease, true, operation))
    val unattributed = task.inspect(observation.copy(serverContext = null, artifactSha256 = null), complete)!!
    check("Server context has not been captured" in unattributed.missingInputs)
    check("Dependency artifact identity has not been captured" in unattributed.missingInputs)
    check(unattributed.gates.context == null)
    check(task.inspect(observation, knownSegment)!!.gates == knownSegment)
    check(task.inspect(observation, complete)!!.gates == complete)
    check(coordinator.state.activeTaskId == request.requestId) { "Evidence refresh cannot complete travel" }
    val stale = complete.copy(context = context.copy(operationId = "different"))
    check(!stale.admitsOnward(request, observation, token, lease, operation))
    task.inspect(observation.copy(epoch = 41), complete).let { check(it == null) }
    coordinator.release(lease)
}
