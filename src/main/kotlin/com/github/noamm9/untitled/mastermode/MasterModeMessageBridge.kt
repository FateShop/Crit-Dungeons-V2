package com.github.noamm9.untitled.mastermode

import com.github.noamm9.init.types.ISelfInit
import com.github.noamm9.untitled.features.impl.mastermode.M3FireFreeze
import com.github.noamm9.untitled.features.impl.mastermode.M5LividSpawn
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLevelEvents
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents

/** Fabric callbacks survive missing upstream nested chat dispatch. Each action checks the feature toggle. */
object MasterModeMessageBridge : ISelfInit {
    override fun init() {
        ClientReceiveMessageEvents.ALLOW_GAME.register { message, overlay ->
            if (!overlay) {
                M3FireFreeze.observe(message.string, "Fabric")
                M5LividSpawn.observe(message.string, "Fabric")
            }
            true
        }
        ClientTickEvents.END_CLIENT_TICK.register {
            M3FireFreeze.updateCountdown()
            M5LividSpawn.updateCountdown()
        }
        ClientLevelEvents.AFTER_CLIENT_LEVEL_CHANGE.register { _, _ -> reset() }
        ClientPlayConnectionEvents.DISCONNECT.register { _, _ -> reset() }
    }
    private fun reset() {
        M3FireFreeze.resetCountdown()
        M5LividSpawn.resetCountdown()
    }
}
