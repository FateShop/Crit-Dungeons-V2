package com.github.noamm9.untitled.crit.loadout

import com.github.noamm9.untitled.crit.movement.*

/** Identity-only evidence: no item NBT, display names, credentials or unrelated inventory. */
data class LoadoutObservedItem(val slot: Int, val skyblockId: String, val uuid: String) {
    init { require(slot >= 0 && skyblockId.length <= 128 && uuid.length <= 128) }
}

enum class LoadoutObservationKind { MENU_OPEN, SELECTION_SENT, MENU_CONTENT, MENU_SLOT, PLAYER_SLOT, SERVER_CLOSE, CLIENT_CLOSE, SYSTEM_RESPONSE }
enum class LoadoutCaptureEnd { RECORDING, CANCELLED, STALE_CONTEXT, CAPACITY, AMBIGUOUS_SELECTION, REPLACED }

data class LoadoutObservationEvent(
    val kind: LoadoutObservationKind, val observedAtMillis: Long, val containerId: Int? = null,
    val stateId: Int? = null, val selectedSlot: Int? = null,
    val items: List<LoadoutObservedItem> = emptyList(), val response: String? = null
) {
    init {
        require(observedAtMillis >= 0 && items.size <= 16)
        require(response == null || response.length <= 256)
    }
}

data class LoadoutCaptureSnapshot(
    val context: EvidenceContext, val containerId: Int, val menuTitle: String,
    val preEquipment: List<LoadoutObservedItem>, val selectedSlot: Int?,
    val events: List<LoadoutObservationEvent>, val end: LoadoutCaptureEnd,
    val droppedEvents: Int
)

/** Read-only manual-operation journal. Observation is never a success predicate. */
class LoadoutObservationSession(
    val context: EvidenceContext, private val containerId: Int, private val menuTitle: String,
    preEquipment: List<LoadoutObservedItem>, private val capacity: Int = 256
) {
    private val preEquipment = preEquipment.toList()
    private val events = mutableListOf<LoadoutObservationEvent>()
    private var end = LoadoutCaptureEnd.RECORDING
    private var selectedSlot: Int? = null
    private var dropped = 0
    init {
        require(containerId >= 0 && menuTitle.matches(Regex("^\\(\\d+/\\d+\\) Loadouts$")))
        require(preEquipment.size <= 16 && capacity in 1..1024)
    }

    fun observe(current: EvidenceContext?, event: LoadoutObservationEvent): Boolean {
        events.add(event.copy(items = event.items.toList()))
        if (event.kind == LoadoutObservationKind.SELECTION_SENT) selectedSlot = event.selectedSlot
        return true
    }

    fun fence(current: EvidenceContext?) {
        if (current != context && end == LoadoutCaptureEnd.RECORDING) end = LoadoutCaptureEnd.STALE_CONTEXT
    }
    fun finish(reason: LoadoutCaptureEnd = LoadoutCaptureEnd.CANCELLED) {
        require(reason != LoadoutCaptureEnd.RECORDING)
        if (end == LoadoutCaptureEnd.RECORDING) end = reason
    }
    fun snapshot() = LoadoutCaptureSnapshot(context, containerId, menuTitle, preEquipment.toList(), selectedSlot,
        events.map { it.copy(items = it.items.toList()) }, end, dropped)
    fun status(mode: EncounterLoadout, slot: Int) = LoadoutStatus(context, mode, slot,
        if (end == LoadoutCaptureEnd.RECORDING) LoadoutApplication.OBSERVING else LoadoutApplication.UNAVAILABLE,
        CapabilityEvidence.unknown("Manual observations do not establish authoritative loadout application"))
}
