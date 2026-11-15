package crit

import com.github.noamm9.untitled.crit.control.ManualInputState
import com.github.noamm9.untitled.crit.control.SessionCoordinator
import com.github.noamm9.untitled.crit.control.SessionKeyboardInput
import com.github.noamm9.untitled.crit.control.PauseReason
import com.github.noamm9.untitled.crit.movement.TravelTask
import com.github.noamm9.untitled.crit.movement.TravelRequest
import com.github.noamm9.untitled.crit.movement.TravelRoom
import com.github.noamm9.untitled.crit.movement.TravelObservation
import com.github.noamm9.untitled.crit.movement.TravelPose
import com.github.noamm9.untitled.crit.movement.TravelGateSnapshot

fun runInputLifecycle() {
    testIdleEscapeDoesNotStop()
    testOtherGuiEscapePreservesWork()
    testQueuedRouteIsNotRunning()
    testPopupEscapePreservesWork()
    testForeignWindowEscape()
    val input = ManualInputState()
    check(!input.paused(0))
    check(input.key(65, 1))
    check(input.paused(100))
    input.key(65, 0)
    check(!input.paused(100))
    input.motion(5)
    check(input.paused(6))
    check(!input.paused(7))
    check(input.key(256, 1))
    check(!input.key(256, 2))
    input.focus(false)
    check(input.paused(100))
    input.focus(true)
    check(!input.paused(100))
    input.button(0, 1)
    check(input.paused(100))
    input.button(0, 0)
    check(!input.paused(100))
}

private fun testIdleEscapeDoesNotStop() {
    val input = ManualInputState()
    val session = SessionCoordinator()
    session.select("enabled-without-route")
    session.observeRun(50)
    val before = session.state
    val keyboard = SessionKeyboardInput(input, session)
    val idle = keyboard.observe(true, 256, 1)
    check(!idle.escapePress && !idle.stoppedTransition && session.state == before) {
        "Gameplay Escape with no active route must not stop or latch an idle run: $idle state=${session.state}"
    }
    val newlyActive = TravelTask(TravelRequest("route-started-during-hold", TravelRoom("room-hold", "Room"),
        50, session.state.executionGeneration))
    session.enqueue(50, newlyActive)
    check(session.hasActiveRouteWork())
    for (action in listOf(2, 1)) {
        check(!keyboard.observe(true, 256, action).escapePress) {
            "An idle Escape hold must not become a stop when routing becomes active"
        }
    }
    check(session.state.activeTaskId == newlyActive.taskId && session.state.stoppedRunEpoch == null)
    keyboard.observe(true, 256, 0)
    check(keyboard.observe(true, 256, 1).stoppedTransition)
}

private fun testOtherGuiEscapePreservesWork() {
    val input = ManualInputState()
    val session = SessionCoordinator()
    session.observeRun(60)
    val active = TravelTask(TravelRequest("other-gui-active", TravelRoom("room-gui", "Room"),
        60, session.state.executionGeneration))
    val queued = ProbeTask("other-gui-queued", isRouteWork = true)
    session.enqueue(60, active)
    session.enqueue(60, queued)
    session.pause(60, PauseReason.GUI, true)
    val inspection = active.inspect(TravelObservation(60, session.state.executionGeneration,
        TravelPose(0.0, 70.0, 0.0, 0f, 0f), "fixture:dimension", "F7", "room-gui", null, null),
        TravelGateSnapshot(null))!!
    val keyboard = SessionKeyboardInput(input, session)
    val before = session.state
    // Inventory/chat/Noamm screens all supply true via screen()!=null, without a map-class exemption.
    val otherGui = keyboard.observe(true, 256, 1, guiOpen = true)
    check(otherGui.guiClosePress && !otherGui.escapePress && session.state == before)
    check(active.snapshot === inspection) { "GUI Escape must retain real route inspection/progress" }
    check(session.hasActiveRouteWork() && session.currentToken() == null)
    check(session.state.pendingTaskIds == listOf(queued.taskId) && queued.cancelled == 0)
    session.pause(60, PauseReason.GUI, false)
    check(!keyboard.observe(true, 256, 2).escapePress)
    keyboard.observe(true, 256, 0)
    check(keyboard.observe(true, 256, 1).stoppedTransition)
    check(session.state.activeTaskId == null && queued.cancelled == 1 && active.snapshot == null)

    session.terminate(60)
    session.observeRun(61)
    keyboard.observe(true, 256, 0)
    val empty = session.state
    check(keyboard.observe(true, 256, 1, guiOpen = true).guiClosePress)
    check(session.state == empty && !session.hasActiveRouteWork())
}

private fun testQueuedRouteIsNotRunning() {
    val input = ManualInputState()
    val session = SessionCoordinator()
    session.select("route-mode-enabled")
    session.observeRun(70)
    val unrelated = ProbeTask("unrelated-active")
    val pendingRoute = TravelTask(TravelRequest("queued-route", TravelRoom("room-q", "Room"),
        70, session.state.executionGeneration))
    session.enqueue(70, unrelated)
    session.enqueue(70, pendingRoute)
    check(!session.hasActiveRouteWork())
    val before = session.state
    val keyboard = SessionKeyboardInput(input, session)
    check(!keyboard.observe(true, 256, 1).escapePress)
    check(session.state == before && unrelated.cancelled == 0)
    keyboard.observe(true, 256, 0)
    check(session.complete(session.currentToken()!!))
    check(session.hasActiveRouteWork() && session.state.activeTaskId == pendingRoute.taskId)
    session.pause(70, PauseReason.MANUAL, true)
    check(session.currentToken() == null && session.hasActiveRouteWork())
    check(keyboard.observe(true, 256, 1).stoppedTransition) {
        "A calculating/paused active route must still be stoppable without a GUI"
    }
    check(session.state.stoppedRunEpoch == 70L && !session.hasActiveRouteWork())
}

private fun testPopupEscapePreservesWork() {
    val input = ManualInputState()
    val session = SessionCoordinator()
    session.observeRun(10)
    val active = ProbeTask("popup-active", isRouteWork = true)
    val queued = ProbeTask("popup-queued", isRouteWork = true)
    session.enqueue(10, active)
    session.enqueue(10, queued)
    session.pause(10, PauseReason.GUI, true)
    val keyboard = SessionKeyboardInput(input, session)
    val before = session.state
    val foreign = keyboard.observe(false, 256, 1, guiOpen = true)
    check(!foreign.accepted && !foreign.guiClosePress && session.state == before && !input.paused(0))
    val result = keyboard.observe(true, 256, 1, guiOpen = true)
    check(result.guiClosePress && !result.escapePress && !result.stoppedTransition && session.state == before) {
        "Popup Escape must dismiss only and preserve active/FIFO/run state: $result state=${session.state}"
    }
    check(session.state.activeTaskId == active.taskId && session.state.pendingTaskIds == listOf(queued.taskId))
    check(active.cancelled == 0 && queued.cancelled == 0 && session.currentToken() == null)
    session.pause(10, PauseReason.MANUAL, input.paused(0))
    session.pause(10, PauseReason.GUI, false) // Native Screen dismissal, not an early close in the raw hook.
    session.pause(10, PauseReason.DEATH, true)
    check(!keyboard.observe(false, 256, 0).accepted)
    for (action in listOf(2, 1, 2)) {
        val heldOutside = keyboard.observe(true, 256, action, guiOpen = false)
        check(!heldOutside.escapePress && !heldOutside.stoppedTransition && !heldOutside.guiClosePress)
        check(session.state.activeTaskId == active.taskId && session.state.pendingTaskIds == listOf(queued.taskId))
    }
    check(session.currentToken() == null && active.cancelled == 0 && queued.cancelled == 0)
    keyboard.observe(true, 256, 0)
    session.pause(10, PauseReason.MANUAL, input.paused(0))
    check(session.currentToken() == null) { "Popup dismissal must not override death pause" }
    session.pause(10, PauseReason.DEATH, false)
    check(session.currentToken() == null) { "Popup dismissal must not bypass actual-state revalidation" }
    check(session.revalidate(ObservedState))
    check(session.state.activeTaskId == active.taskId && session.state.pendingTaskIds == listOf(queued.taskId))
    val outside = keyboard.observe(true, 256, 1)
    check(outside.escapePress && outside.stoppedTransition && !outside.guiClosePress)
    check(active.cancelled == 1 && queued.cancelled == 1 && session.state.stoppedRunEpoch == 10L)
    keyboard.observe(true, 256, 0)
    val stoppedPopup = keyboard.observe(true, 256, 1, guiOpen = true)
    check(stoppedPopup.guiClosePress && !stoppedPopup.escapePress && session.state.stoppedRunEpoch == 10L)
    check(!session.enqueue(10, ProbeTask("cannot-rearm")))
    session.terminate(10)
    session.observeRun(11)
    val fatalTask = ProbeTask("fatal-before-popup")
    session.enqueue(11, fatalTask)
    session.fatalStop(11)
    keyboard.observe(true, 256, 0)
    check(keyboard.observe(true, 256, 1, guiOpen = true).guiClosePress)
    check(session.state.stoppedRunEpoch == 11L && fatalTask.cancelled == 1)
    session.terminate(11)
    session.observeRun(12)
    val terminalTask = ProbeTask("terminal-after-popup")
    session.enqueue(12, terminalTask)
    session.pause(12, PauseReason.GUI, true)
    keyboard.observe(true, 256, 0)
    check(keyboard.observe(true, 256, 1, guiOpen = true).guiClosePress)
    session.terminate(12) // Boss entry/run end/exit/disconnect retain their existing termination path.
    check(terminalTask.cancelled == 1 && session.state.runEpoch == null && session.state.activeTaskId == null)
    session.observeRun(13)
    check(session.state.stoppedRunEpoch == null && session.state.pendingTaskIds.isEmpty())
    check(!keyboard.observe(true, 256, 2).escapePress)
}

private fun testForeignWindowEscape() {
    val input = ManualInputState()
    val session = SessionCoordinator()
    session.observeRun(1)
    val active = ProbeTask("actual-request", isRouteWork = true)
    val pending = ProbeTask("queued-request", isRouteWork = true)
    session.enqueue(1, active)
    session.enqueue(1, pending)
    val keyboard = SessionKeyboardInput(input, session)
    val generation = session.state.executionGeneration
    val result = keyboard.observe(false, 256, 1)
    check(!result.accepted && session.state.stoppedRunEpoch == null) {
        "A foreign-window Escape discarded by vanilla must not stop Crit: $result stopped=${session.state.stoppedRunEpoch}"
    }
    check(session.state.executionGeneration == generation && session.state.activeTaskId == active.taskId)
    check(session.state.pendingTaskIds == listOf(pending.taskId) && active.cancelled == 0 && pending.cancelled == 0)
    check(!input.paused(0)) { "Rejected native input must not contaminate held-key state" }

    check(!keyboard.observe(false, 77, 1).accepted && !input.paused(0))
    session.pause(1, PauseReason.GUI, true)
    repeat(3) {
        val m = keyboard.observe(true, 77, 1)
        check(m.accepted && !m.escapePress && !m.stoppedTransition)
        session.pause(1, PauseReason.MANUAL, input.paused(0))
        check(!keyboard.observe(false, 77, 0).accepted && input.paused(0)) {
            "A foreign release cannot clear an actual held key"
        }
        keyboard.observe(true, 77, 0)
        session.pause(1, PauseReason.MANUAL, input.paused(0))
        session.pause(1, PauseReason.GUI, false) // Popup M-close path is an ordinary GUI transition.
        session.pause(1, PauseReason.GUI, true)
        check(session.state.stoppedRunEpoch == null && session.state.activeTaskId == active.taskId)
        check(session.state.pendingTaskIds == listOf(pending.taskId) && session.currentToken() == null)
    }
    val escape = keyboard.observe(true, 256, 1)
    check(escape.accepted && escape.escapePress && escape.stoppedTransition) {
        "No-GUI Escape must still cancel an active route despite a stale GUI-pause flag"
    }
    check(session.state.stoppedRunEpoch == 1L && session.state.activeTaskId == null && session.state.pendingTaskIds.isEmpty())
    check(active.cancelled == 1 && pending.cancelled == 1 && session.currentToken() == null)
    val stoppedGeneration = session.state.executionGeneration
    check(!keyboard.observe(false, 256, 0).accepted)
    check(!keyboard.observe(true, 256, 2).escapePress)
    check(!keyboard.observe(true, 256, 1).escapePress) { "Foreign release must not defeat real-Escape deduplication" }
    check(session.state.executionGeneration == stoppedGeneration)
    keyboard.observe(true, 256, 0)
    keyboard.observe(true, 77, 1)
    keyboard.observe(true, 77, 0)
    session.pause(1, PauseReason.GUI, false)
    session.pause(1, PauseReason.GUI, true)
    check(session.state.stoppedRunEpoch == 1L && !session.enqueue(1, ProbeTask("forbidden-rearm")))
    session.terminate(1)
    session.observeRun(2)
    check(session.state.stoppedRunEpoch == null && session.state.activeTaskId == null)
    check(session.enqueue(2, ProbeTask("fresh-run", isRouteWork = true)))
    check(keyboard.observe(true, 256, 1).stoppedTransition)
    check(session.state.stoppedRunEpoch == 2L)
    session.terminate(2)
    session.observeRun(3)
    val fatalTask = ProbeTask("fatal-still-stops")
    session.enqueue(3, fatalTask)
    session.fatalStop(3)
    check(session.state.stoppedRunEpoch == 3L && fatalTask.cancelled == 1)
}
