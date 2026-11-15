package com.github.noamm9.untitled.crit.control

data class SessionKeyObservation(val accepted: Boolean, val escapePress: Boolean, val stoppedTransition: Boolean)

/** Production native-input admission and stop path, shared with deterministic regression tests. */
class SessionKeyboardInput(private val input: ManualInputState, private val coordinator: SessionCoordinator) {
    fun observe(windowMatches: Boolean, code: Int, action: Int): SessionKeyObservation {
        // RED extraction retains the previous HEAD hook's missing source-window admission.
        val pressed = input.key(code, action)
        val escape = code == 256 && pressed
        val epoch = coordinator.state.runEpoch
        val wasStopped = epoch != null && coordinator.state.stoppedRunEpoch == epoch
        if (escape && epoch != null) coordinator.emergencyStop(epoch)
        return SessionKeyObservation(true, escape,
            !wasStopped && epoch != null && coordinator.state.stoppedRunEpoch == epoch)
    }
}
