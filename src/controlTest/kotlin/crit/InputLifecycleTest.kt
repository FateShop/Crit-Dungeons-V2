package crit

import com.github.noamm9.untitled.crit.control.ManualInputState
import com.github.noamm9.untitled.crit.control.SessionCoordinator
import com.github.noamm9.untitled.crit.control.SessionKeyboardInput

fun runInputLifecycle() {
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
}
