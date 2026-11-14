package crit

import com.github.noamm9.untitled.crit.loadout.*
import com.github.noamm9.untitled.crit.movement.*

/** Executes the same manual-operation collector consumed by the native event adapter. */
fun runLoadout() {
    val context = EvidenceContext(12, 4, "travel-1", "manual-1", "a".repeat(64), "observed-server")
    fun session(capacity: Int = 256) = LoadoutObservationSession(context, 5, "(1/1) Loadouts",
        listOf(LoadoutObservedItem(0, "ASPECT_OF_THE_VOID", "item-1")), capacity)
    fun event(kind: LoadoutObservationKind, slot: Int? = null, menu: Int? = 5) =
        LoadoutObservationEvent(kind, 1000, menu, 1, slot)
    val capture = session()
    check(capture.observe(context, event(LoadoutObservationKind.MENU_OPEN)))
    check(capture.observe(context, event(LoadoutObservationKind.SELECTION_SENT, 2)))
    check(capture.observe(context, event(LoadoutObservationKind.SERVER_CLOSE)))
    check(capture.snapshot().selectedSlot == 2)
    check(capture.status(EncounterLoadout.LCM, 2).application == LoadoutApplication.OBSERVING)
    check(capture.status(EncounterLoadout.LCM, 2).evidence.state != EvidenceState.VALID)
    check(!capture.observe(context, LoadoutObservationEvent(LoadoutObservationKind.SYSTEM_RESPONSE, 1000, response = "unrelated system message")))
    check(capture.observe(context, LoadoutObservationEvent(LoadoutObservationKind.SYSTEM_RESPONSE, 1000,
        response = "loadout-system-response sha256=redacted; text redacted")))
    check(capture.status(EncounterLoadout.LCM, 2).application != LoadoutApplication.APPLIED)
    check(!session().observe(context, LoadoutObservationEvent(LoadoutObservationKind.SYSTEM_RESPONSE, 1000,
        response = "loadout-system-response before any selection")))

    val stale = session()
    check(!stale.observe(context.copy(generation = 5), event(LoadoutObservationKind.MENU_OPEN))) {
        "A stale operation must not be journaled as belonging to the active manual loadout observation"
    }
    check(stale.snapshot().events.isEmpty() && stale.snapshot().end == LoadoutCaptureEnd.STALE_CONTEXT)
    listOf(context.copy(epoch = 13), context.copy(requestId = "other"), context.copy(operationId = "other"),
        context.copy(artifactSha256 = "b".repeat(64)), context.copy(serverContext = "other")).forEach { wrong ->
        check(!session().observe(wrong, event(LoadoutObservationKind.MENU_OPEN)))
    }
    val cancelled = session()
    cancelled.finish()
    check(!cancelled.observe(context, event(LoadoutObservationKind.MENU_OPEN)))
    check(!session().observe(context, event(LoadoutObservationKind.SELECTION_SENT, 10)))
    check(!session().observe(context, event(LoadoutObservationKind.SELECTION_SENT, 0)))
    check(!session().observe(context, event(LoadoutObservationKind.SELECTION_SENT, 1, 9)))
    val ambiguous = session()
    check(ambiguous.observe(context, event(LoadoutObservationKind.SELECTION_SENT, 1)))
    check(!ambiguous.observe(context, event(LoadoutObservationKind.SELECTION_SENT, 2)))
    check(ambiguous.snapshot().end == LoadoutCaptureEnd.AMBIGUOUS_SELECTION)
    val bounded = session(1)
    check(bounded.observe(context, event(LoadoutObservationKind.MENU_OPEN)))
    check(!bounded.observe(context, event(LoadoutObservationKind.SERVER_CLOSE)))
    check(bounded.snapshot().events.size == 1 && bounded.snapshot().droppedEvents == 1 && bounded.snapshot().end == LoadoutCaptureEnd.CAPACITY)
    val source = mutableListOf(LoadoutObservedItem(0, "HYPERION", "item-2"))
    val copied = session()
    copied.observe(context, LoadoutObservationEvent(LoadoutObservationKind.PLAYER_SLOT, 1000, items = source))
    source.clear()
    check(copied.snapshot().events.single().items.size == 1)
    check(runCatching { session().status(EncounterLoadout.RCM, 10) }.isFailure)
    check(runCatching { LoadoutObservationSession(context, 5, "Other Menu", emptyList()) }.isFailure)
    val immutablePre = mutableListOf(LoadoutObservedItem(0, "HYPERION", "item-3"))
    val retainedPre = LoadoutObservationSession(context, 5, "(1/1) Loadouts", immutablePre)
    immutablePre.clear()
    check(retainedPre.snapshot().preEquipment.size == 1)
}
