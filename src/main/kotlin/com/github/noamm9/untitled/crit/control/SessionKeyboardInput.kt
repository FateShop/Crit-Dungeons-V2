package com.github.noamm9.untitled.crit.control

data class SessionKeyObservation(val accepted: Boolean, val escapePress: Boolean, val stoppedTransition: Boolean,
                                 val guiClosePress: Boolean = false)

/** Production native-input admission and stop path, shared with deterministic regression tests. */
class SessionKeyboardInput(private val input: ManualInputState, private val coordinator: SessionCoordinator) {
    fun observe(windowMatches: Boolean, code: Int, action: Int, guiOpen: Boolean = false): SessionKeyObservation {
        // Mirrors vanilla KeyboardHandler's guard before touching held keys or the stop latch.
        if (!windowMatches) return SessionKeyObservation(false, false, false)
        val pressed = input.key(code, action)
        val freshEscape = code == 256 && pressed
        val guiClose = freshEscape && guiOpen
        val escape = freshEscape && !guiOpen && coordinator.hasActiveRouteWork()
        val epoch = coordinator.state.runEpoch
        val wasStopped = epoch != null && coordinator.state.stoppedRunEpoch == epoch
        if (escape && epoch != null) coordinator.emergencyStop(epoch)
        return SessionKeyObservation(true, escape,
            !wasStopped && epoch != null && coordinator.state.stoppedRunEpoch == epoch, guiClose)
    }
}
