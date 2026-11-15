package crit

import com.github.noamm9.untitled.crit.control.ManualInputState
import com.github.noamm9.untitled.crit.control.SessionCoordinator
import com.github.noamm9.untitled.crit.control.SessionKeyboardInput
import com.github.noamm9.untitled.crit.control.PauseReason

fun runInputLifecycle() {
    testIdleEscapeDoesNotStop()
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
}

private fun testPopupEscapePreservesWork() {
    val input = ManualInputState()
    val session = SessionCoordinator()
    session.observeRun(10)
    val active = ProbeTask("popup-active")
    val queued = ProbeTask("popup-queued")
    session.enqueue(10, active)
    session.enqueue(10, queued)
    session.pause(10, PauseReason.GUI, true)
    val keyboard = SessionKeyboardInput(input, session)
    val before = session.state
    val foreign = keyboard.observe(false, 256, 1, mapPopupOpen = true)
    check(!foreign.accepted && !foreign.popupClosePress && session.state == before && !input.paused(0))
    val result = keyboard.observe(true, 256, 1, mapPopupOpen = true)
    check(result.popupClosePress && !result.escapePress && !result.stoppedTransition && session.state == before) {
        "Popup Escape must dismiss only and preserve active/FIFO/run state: $result state=${session.state}"
    }
    check(session.state.activeTaskId == active.taskId && session.state.pendingTaskIds == listOf(queued.taskId))
    check(active.cancelled == 0 && queued.cancelled == 0 && session.currentToken() == null)
    session.pause(10, PauseReason.MANUAL, input.paused(0))
    session.pause(10, PauseReason.GUI, false) // Native Screen dismissal, not an early close in the raw hook.
    session.pause(10, PauseReason.DEATH, true)
    check(!keyboard.observe(false, 256, 0).accepted)
    for (action in listOf(2, 1, 2)) {
        val heldOutside = keyboard.observe(true, 256, action, mapPopupOpen = false)
        check(!heldOutside.escapePress && !heldOutside.stoppedTransition && !heldOutside.popupClosePress)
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
    check(outside.escapePress && outside.stoppedTransition && !outside.popupClosePress)
    check(active.cancelled == 1 && queued.cancelled == 1 && session.state.stoppedRunEpoch == 10L)
    keyboard.observe(true, 256, 0)
    val stoppedPopup = keyboard.observe(true, 256, 1, mapPopupOpen = true)
    check(stoppedPopup.popupClosePress && !stoppedPopup.escapePress && session.state.stoppedRunEpoch == 10L)
    check(!session.enqueue(10, ProbeTask("cannot-rearm")))
    session.terminate(10)
    session.observeRun(11)
    val fatalTask = ProbeTask("fatal-before-popup")
    session.enqueue(11, fatalTask)
    session.fatalStop(11)
    keyboard.observe(true, 256, 0)
    check(keyboard.observe(true, 256, 1, mapPopupOpen = true).popupClosePress)
    check(session.state.stoppedRunEpoch == 11L && fatalTask.cancelled == 1)
    session.terminate(11)
    session.observeRun(12)
    val terminalTask = ProbeTask("terminal-after-popup")
    session.enqueue(12, terminalTask)
    session.pause(12, PauseReason.GUI, true)
    keyboard.observe(true, 256, 0)
    check(keyboard.observe(true, 256, 1, mapPopupOpen = true).popupClosePress)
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
    val active = ProbeTask("actual-request")
    val pending = ProbeTask("queued-request")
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
        "Real Minecraft-window Escape must still cancel in another GUI"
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
    check(session.enqueue(2, ProbeTask("fresh-run")))
    check(keyboard.observe(true, 256, 1).stoppedTransition)
    check(session.state.stoppedRunEpoch == 2L)
    session.terminate(2)
    session.observeRun(3)
    val fatalTask = ProbeTask("fatal-still-stops")
    session.enqueue(3, fatalTask)
    session.fatalStop(3)
    check(session.state.stoppedRunEpoch == 3L && fatalTask.cancelled == 1)
}
