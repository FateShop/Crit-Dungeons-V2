package com.github.noamm9.untitled.features.impl.critaddons

import com.github.noamm9.config.types.KeybindSetting
import com.github.noamm9.config.types.TextInputSetting
import com.github.noamm9.event.impl.KeyboardEvent
import com.github.noamm9.event.impl.MouseClickEvent
import com.github.noamm9.features.Feature
import com.github.noamm9.utils.ChatUtils
import com.mojang.blaze3d.platform.InputConstants

object CommandKeybinds : Feature("Run a chat command by pressing its assigned key or mouse button.") {
    private val bindings = (1..8).map { slot ->
        val key = KeybindSetting("Button $slot")
        val command = TextInputSetting("Command $slot", "")
        configSettings.add(key)
        configSettings.add(command)
        key to command
    }

    override fun init() {
        register<KeyboardEvent.KeyPressed> {
            if (dispatch(event.keyEvent.key, false, event.action)) event.cancel()
        }
        register<MouseClickEvent> {
            if (dispatch(event.button, true, event.action)) event.cancel()
        }
    }

    private fun dispatch(code: Int, mouse: Boolean, action: Int): Boolean {
        if (action != InputConstants.PRESS || code < 0 || mc.player == null || mc.gui.screen() != null) return false
        if (!mouse && code == InputConstants.KEY_ESCAPE) return false
        for ((key, setting) in bindings) {
            if (!key.matches(code, mouse)) continue
            val command = setting.value.trim().removePrefix("/")
            if (command.isBlank()) continue
            ChatUtils.sendCommand(command)
            return true
        }
        return false
    }
}
