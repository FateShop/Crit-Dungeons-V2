package crit

import com.github.noamm9.untitled.crit.control.ManualInputState
import com.github.noamm9.untitled.crit.control.SessionCoordinator
import com.github.noamm9.untitled.crit.control.SessionKeyboardInput
import com.github.noamm9.untitled.crit.control.PauseReason

fun runInputLifecycle() {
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
    val result = keyboard.observe(true, 256, 1, mapPopupOpen = true)
    check(result.popupClosePress && !result.escapePress && !result.stoppedTransition && session.state == before) {
        "Popup Escape must dismiss only and preserve active/FIFO/run state: $result state=${session.state}"
    }
    check(session.state.activeTaskId == active.taskId && session.state.pendingTaskIds == listOf(queued.taskId))
    check(active.cancelled == 0 && queued.cancelled == 0 && session.currentToken() == null)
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
