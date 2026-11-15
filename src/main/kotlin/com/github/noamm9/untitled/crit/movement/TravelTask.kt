package com.github.noamm9.untitled.crit.movement

import com.github.noamm9.untitled.crit.control.ActualState
import com.github.noamm9.untitled.crit.control.TaskContract

/** A retained FIFO objective. Inspection supplies evidence, never permission to actuate or arrive. */
class TravelTask(val request: TravelRequest) : TaskContract {
    override val taskId = request.requestId
    override val ownerId = "crit.movement"
    override val isRouteWork = true
    private var cancelled = false
    private var latestGeneration = request.generation
    var snapshot: TravelStatusSnapshot? = null
        private set

    fun inspect(observation: TravelObservation, gates: TravelGateSnapshot): TravelStatusSnapshot? {
        if (cancelled || observation.epoch != request.epoch || observation.generation < latestGeneration) return null
        latestGeneration = observation.generation
        // A stale certificate may be displayed only as missing evidence, never as readiness.
        val currentGates = if (gates.context?.matches(request, observation) == true) gates
            else TravelGateSnapshot(null)
        val missing = currentGates.missingInputs + listOfNotNull(
            "Server context has not been captured".takeIf { observation.serverContext.isNullOrBlank() },
            "Dependency artifact identity has not been captured".takeIf { observation.artifactSha256.isNullOrBlank() },
            "Actual player pose has not been captured".takeIf { observation.pose == null })
        return TravelStatusSnapshot(request, TravelActivity.LEARNING, currentGates, observation,
            missingInputs = missing).also { snapshot = it }
    }

    override fun preserve() {
        // Keep the destination and last substantive activity/counters during ordinary pauses.
    }

    override fun cancel() {
        cancelled = true
        snapshot = null
    }

    override fun revalidate(actual: ActualState): Boolean {
        val observation = actual as? TravelObservation ?: return false
        // Reinspect after manual movement/revival; certificates captured before the pause are stale.
        return inspect(observation, TravelGateSnapshot(null)) != null
    }
}
