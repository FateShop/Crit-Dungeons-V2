package com.github.noamm9.untitled.crit.movement

import com.github.noamm9.untitled.crit.control.ActualState
import com.github.noamm9.untitled.crit.control.CancellationToken
import com.github.noamm9.untitled.crit.control.ResourceLease

/** Client-captured immutable identifiers, never a substitute scanner or room geometry. */
data class TravelRoom(val identity: String, val displayName: String) {
    init { require(identity.isNotBlank() && displayName.isNotBlank()) }
}
data class TravelRequest(val requestId: String, val room: TravelRoom, val epoch: Long, val generation: Long) {
    init { require(requestId.isNotBlank() && generation >= 0) }
}
data class TravelPose(val x: Double, val y: Double, val z: Double, val yaw: Float, val pitch: Float) {
    init { require(listOf(x, y, z, yaw.toDouble(), pitch.toDouble()).all(Double::isFinite)) }
}
data class TravelObservation(
    val epoch: Long, val generation: Long, val pose: TravelPose?, val dimension: String?,
    val floor: String?, val currentRoom: String?, val serverContext: String?, val artifactSha256: String?
) : ActualState

/** Identity for manual/existing-Noamm read-only bootstrap; it grants no action lease. */
data class BootstrapContext(val epoch: Long, val generation: Long, val requestId: String,
                            val artifactSha256: String, val serverContext: String) {
    init {
        require(generation >= 0 && requestId.isNotBlank() && serverContext.isNotBlank())
        require(artifactSha256.matches(Regex("[0-9a-fA-F]{64}")))
    }
}

/** Every certificate/result belongs to one attributable operation, not merely a room or UI. */
data class EvidenceContext(
    val epoch: Long, val generation: Long, val requestId: String, val operationId: String,
    val artifactSha256: String, val serverContext: String
) {
    init {
        require(generation >= 0 && requestId.isNotBlank() && operationId.isNotBlank())
        require(artifactSha256.matches(Regex("[0-9a-fA-F]{64}")) && serverContext.isNotBlank())
    }
    fun matches(request: TravelRequest, observation: TravelObservation): Boolean =
        epoch == request.epoch && requestId == request.requestId && epoch == observation.epoch &&
            generation == observation.generation && artifactSha256.equals(observation.artifactSha256, true) &&
            serverContext == observation.serverContext
    fun matches(token: CancellationToken): Boolean =
        epoch == token.epoch && generation == token.generation && requestId == token.taskId
}
enum class EvidenceState { UNKNOWN, UNAVAILABLE, VALID }
data class CapabilityEvidence(val state: EvidenceState, val reason: String, val context: EvidenceContext? = null) {
    init { require(reason.isNotBlank()); require(state != EvidenceState.VALID || context != null) }
    fun validFor(context: EvidenceContext) = state == EvidenceState.VALID && this.context == context
    companion object {
        fun unknown(reason: String) = CapabilityEvidence(EvidenceState.UNKNOWN, reason)
        fun unavailable(reason: String) = CapabilityEvidence(EvidenceState.UNAVAILABLE, reason)
    }
}
data class TravelGateSnapshot(
    val context: EvidenceContext?,
    val domainRules: CapabilityEvidence = CapabilityEvidence.unknown("Finite movement domain has not been validated"),
    val hypotheticalTargeting: CapabilityEvidence = CapabilityEvidence.unknown("Hypothetical crouched targeting has not been validated"),
    val loadoutAcknowledgement: CapabilityEvidence = CapabilityEvidence.unknown("Authoritative loadout application has not been observed"),
    val networkSequencing: CapabilityEvidence = CapabilityEvidence.unknown("Supported networking sequencing has not been observed"),
    val predictiveCamera: CapabilityEvidence = CapabilityEvidence.unknown("Predictive camera sequencing has not been observed"),
    val roomCoverageComplete: Boolean = false,
    val knownSafeSegment: Boolean = false,
    val resourcesCurrent: Boolean = false,
    val routeModeled: Boolean = false,
    val transitionsPhysicallyVerified: Boolean = false,
    val cacheCurrent: Boolean = false
) {
    val missingInputs: List<String> get() = listOf(domainRules, hypotheticalTargeting,
        loadoutAcknowledgement, networkSequencing).filter { context == null || !it.validFor(context) }.map { it.reason } +
        listOfNotNull("Room geometry/connectivity is incomplete".takeUnless { roomCoverageComplete })

    /** Read-only bootstrap observation cannot authorize an actuator. */
    fun canObserve(request: TravelRequest, observation: TravelObservation) =
        request.epoch == observation.epoch && observation.generation >= request.generation

    private fun capabilities(request: TravelRequest, observation: TravelObservation, token: CancellationToken,
                             lease: ResourceLease, operationId: String): Boolean {
        val c = context ?: return false
        return c.operationId == operationId && c.matches(request, observation) && c.matches(token) && lease.token == token &&
            listOf(domainRules, hypotheticalTargeting, loadoutAcknowledgement, networkSequencing).all { it.validFor(c) }
    }
    fun admitsExploration(request: TravelRequest, observation: TravelObservation, token: CancellationToken,
                          lease: ResourceLease, operationId: String): Boolean =
        capabilities(request, observation, token, lease, operationId) && knownSafeSegment && resourcesCurrent

    fun admitsOnward(request: TravelRequest, observation: TravelObservation, token: CancellationToken,
                     lease: ResourceLease, operationId: String): Boolean =
        admitsExploration(request, observation, token, lease, operationId) && roomCoverageComplete && routeModeled

    fun admitsCached(request: TravelRequest, observation: TravelObservation, token: CancellationToken,
                     lease: ResourceLease, onward: Boolean, operationId: String): Boolean =
        (if (onward) admitsOnward(request, observation, token, lease, operationId) else admitsExploration(request, observation, token, lease, operationId)) &&
            transitionsPhysicallyVerified && cacheCurrent && context?.let(predictiveCamera::validFor) == true
}

enum class TravelActivity(val label: String) {
    LEARNING("Learning room"), CONNECTIVITY("Calculating connectivity"), ROUTE("Calculating route"),
    VERIFYING("Verifying movement"), TRAVELING("Traveling"), SWITCHING_LCM("Switching to LCM"),
    SWITCHING_RCM("Switching to RCM"), ACQUIRING_KEY("Acquiring key"), OPENING_DOOR("Opening door"),
    RECALCULATING("Recalculating route")
}
data class TravelCounters(
    val candidatesEvaluated: Long = 0, val candidatesTotal: Long? = null,
    val directedPairsChecked: Long = 0, val directedPairsTotal: Long? = null,
    val validConnections: Long = 0, val unknownConnections: Long = 0, val failedConnections: Long = 0,
    val searchStates: Long = 0, val confirmedTransitions: Long = 0, val routeTransitions: Long? = null
) {
    init { require(listOfNotNull(candidatesEvaluated, candidatesTotal, directedPairsChecked, directedPairsTotal,
        validConnections, unknownConnections, failedConnections, searchStates, confirmedTransitions, routeTransitions).all { it >= 0 }) }
}
data class ModeledCost(val seconds: Double, val modelId: String, val evidence: String) {
    init { require(seconds.isFinite() && seconds >= 0 && modelId.isNotBlank() && evidence.isNotBlank()) }
}
data class TravelStatusSnapshot(
    val request: TravelRequest, val activity: TravelActivity, val gates: TravelGateSnapshot,
    val observation: TravelObservation?, val counters: TravelCounters = TravelCounters(),
    val missingInputs: List<String> = gates.missingInputs, val predictedCost: ModeledCost? = null,
    val modelId: String? = null, val cacheContext: String? = null, val failureReport: String? = null,
    val failedRecoveriesWithoutProgress: Int = 0
) { init { require(failedRecoveriesWithoutProgress in 0..3) } }
data class TravelEnqueueResult(val accepted: Boolean, val pendingPosition: Int? = null, val requestId: String? = null) {
    init { require(!accepted || (pendingPosition != null && pendingPosition >= 0 && requestId != null)) }
}

fun interface GeometrySnapshotPort { fun capture(request: TravelRequest, observation: TravelObservation): TravelGateSnapshot }
interface MovementPort {
    fun inspect(request: TravelRequest, observation: TravelObservation): TravelGateSnapshot
    fun tick(request: TravelRequest, observation: TravelObservation, token: CancellationToken, lease: ResourceLease)
    fun cancel(request: TravelRequest)
}
enum class EncounterLoadout { LCM, RCM }
enum class LoadoutApplication { UNAVAILABLE, OBSERVING, SELECTING, AWAITING_CONFIRMATION, APPLIED, REJECTED }
data class LoadoutStatus(val context: EvidenceContext, val mode: EncounterLoadout, val slot: Int,
                         val application: LoadoutApplication, val evidence: CapabilityEvidence) {
    init { require(slot in 1..9) }
}
interface LoadoutPort {
    fun inspect(context: EvidenceContext, mode: EncounterLoadout, slot: Int): LoadoutStatus
    fun request(context: EvidenceContext, mode: EncounterLoadout, slot: Int, token: CancellationToken, lease: ResourceLease)
}
data class ProgressionStatus(val context: EvidenceContext, val objective: String?, val keyObserved: Boolean,
                             val doorObservedOpen: Boolean, val requiredLoadout: EncounterLoadout?, val cost: ModeledCost?)
interface ProgressionPort {
    fun inspect(context: EvidenceContext): ProgressionStatus
    fun tick(context: EvidenceContext, token: CancellationToken, lease: ResourceLease)
}
data class TravelFailure(val context: EvidenceContext?, val request: TravelRequest, val reason: String,
                         val observation: TravelObservation?, val terminal: Boolean) {
    init { require(reason.isNotBlank()) }
}
fun interface FailureSink { fun record(failure: TravelFailure): String? }
