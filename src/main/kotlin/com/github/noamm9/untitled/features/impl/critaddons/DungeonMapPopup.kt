package com.github.noamm9.untitled.features.impl.critaddons

import com.github.noamm9.config.types.KeybindSetting
import com.github.noamm9.features.Feature
import com.github.noamm9.event.impl.KeyboardEvent
import com.github.noamm9.event.impl.MouseClickEvent
import com.mojang.blaze3d.platform.InputConstants
import com.github.noamm9.NoammAddons
import com.github.noamm9.untitled.crit.control.ClientControlAdapter

object DungeonMapPopup : Feature("View Noamm's current dungeon map.", toggled = true) {
    internal val popupKey by KeybindSetting("Popup Key", InputConstants.KEY_M)
    private var toggleLogSequence = 0

    override fun init() {
        register<KeyboardEvent.KeyPressed> {
            val key = event.keyEvent.key
            if (key != InputConstants.KEY_ESCAPE && toggleFrom(key, false, event.action)) event.cancel()
        }
        register<MouseClickEvent> {
            if (toggleFrom(event.button, true, event.action)) event.cancel()
        }
    }

    private fun toggleFrom(code: Int, mouse: Boolean, action: Int): Boolean {
        if (action != InputConstants.PRESS || mc.player == null) return false
        val surface = when (mc.gui.screen()) {
            null -> PopupSurface.GAME
            is DungeonMapScreen -> PopupSurface.MAP
            else -> PopupSurface.OTHER
        }
        val request = MapContract.press(surface, popupKey.matches(code, mouse))
        if (request == PopupRequest.NONE) return false
        // Observe only an actual matching popup binding. These paired snapshots do
        // not refresh facts, clear a stop, or change the existing GUI operation.
        val traceSerial = if (toggleLogSequence < 32) ++toggleLogSequence else null
        traceSerial?.let { logToggle(request, code, mouse, it, "before") }
        try {
            when (request) {
                PopupRequest.OPEN -> if (mapReadyToOpen()) mc.gui.setScreen(DungeonMapScreen())
                PopupRequest.CLOSE -> mc.gui.setScreen(null)
                PopupRequest.NONE -> Unit
            }
        } finally {
            traceSerial?.let { logToggle(request, code, mouse, it, "after") }
        }
        return true
    }

    private fun logToggle(request: PopupRequest, code: Int, mouse: Boolean, serial: Int, stage: String) {
        val state = ClientControlAdapter.coordinator.state
        NoammAddons.logger.info("Crit map toggle transition=$request serial=$serial stage=$stage code=$code mouse=$mouse " +
            "epoch=${state.runEpoch} generation=${state.executionGeneration} stoppedEpoch=${state.stoppedRunEpoch} " +
            "stopped=${state.runEpoch != null && state.stoppedRunEpoch == state.runEpoch} " +
            "screen=${mc.gui.screen()?.javaClass?.simpleName ?: "none"}")
    }

    override fun onDisable() {
        super.onDisable()
        if (mc.gui.screen() is DungeonMapScreen) mc.gui.setScreen(null)
    }
}
