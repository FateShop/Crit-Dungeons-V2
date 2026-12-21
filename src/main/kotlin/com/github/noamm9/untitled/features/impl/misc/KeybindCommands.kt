package com.github.noamm9.untitled.features.impl.misc

import com.github.noamm9.config.types.KeybindSetting
import com.github.noamm9.config.types.TextInputSetting
import com.github.noamm9.event.impl.KeyboardEvent
import com.github.noamm9.event.impl.MouseClickEvent
import com.github.noamm9.features.Feature
import com.mojang.blaze3d.platform.InputConstants
import net.minecraft.client.gui.screens.ChatScreen

object KeybindCommands : Feature(
    name = "Keybind Commands", description = "Press a keyboard or mouse button to send a saved command.",
    toggled = false, jsonName = "crits_keybind_commands"
) {
    private val bindings = (1..8).map { slot ->
        val key = KeybindSetting("Key $slot").section("Binding $slot").jsonName("key_$slot")
        val command = TextInputSetting("Command $slot", "").jsonName("command_$slot")
            .withDescription("Enter a command such as /warp garden.")
        configSettings.add(key)
        configSettings.add(command)
        key to command
    }

    override fun init() {
        register<KeyboardEvent.KeyPressed> {
            if (event.action == InputConstants.PRESS && send(event.keyEvent.key, false)) event.isCanceled = true
        }
        register<MouseClickEvent> {
            if (event.action == InputConstants.PRESS && send(event.button, true)) event.isCanceled = true
        }
    }

    private fun send(code: Int, mouse: Boolean): Boolean {
        if (mc.gui.screen() != null || mc.player == null || mc.connection == null) return false
        val binding = bindings.firstOrNull { (key, command) -> key.matches(code, mouse) && command.value.isNotBlank() } ?: return false
        val text = binding.second.value.trim()
        if (text.contains('\n') || text.contains('\r') || text == "/") return false
        val command = if (text.startsWith('/') || text.startsWith('.')) text else "/$text"
        ChatScreen("", false).handleChatInput(command, false)
        return true
    }
}
