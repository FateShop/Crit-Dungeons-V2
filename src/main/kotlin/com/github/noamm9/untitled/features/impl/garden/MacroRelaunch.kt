package com.github.noamm9.untitled.features.impl.garden

import com.github.noamm9.config.ConfigManager
import com.github.noamm9.config.types.ButtonSetting
import com.github.noamm9.features.Feature
import com.github.noamm9.untitled.dev.DeveloperRestart
import com.github.noamm9.utils.ChatUtils
import com.github.noamm9.utils.location.LocationUtils
import com.github.noamm9.utils.location.WorldType
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.loader.api.FabricLoader
import net.minecraft.client.gui.screens.ChatScreen
import net.minecraft.client.gui.screens.DisconnectedScreen
import java.nio.file.Files

object MacroRelaunch : Feature(
    name = "Macro Relaunch",
    description = "Restart Prism after a connection reset or invalid session, join Hypixel, return to Garden and start the Nether Wart S-shape script.",
    toggled = false,
    jsonName = "crits_macro_relaunch"
) {
    private val restart by ButtonSetting("Relaunch and resume now") { relaunch() }
    private val marker get() = FabricLoader.getInstance().configDir.resolve("crits-addons/macro-relaunch.pending")
    private var startupTicks = 0
    private var resumeChecked = false
    private var phase = "Idle"
        set(value) {
            if (field != value) com.github.noamm9.NoammAddons.logger.info("[Macro Relaunch] $field -> $value")
            field = value
        }
    private var deadline = 0L
    private var nextAction = 0L
    private var lastScreen: DisconnectedScreen? = null

    override fun init() {
        ClientTickEvents.END_CLIENT_TICK.register {
            if (++startupTicks < 100) return@register
            if (!resumeChecked) {
                resumeChecked = true
        if (Files.isRegularFile(marker)) {
            if (System.currentTimeMillis() - Files.getLastModifiedTime(marker).toMillis() < 600_000) {
                phase = "Hypixel"
                deadline = System.currentTimeMillis() + 180_000
            } else Files.deleteIfExists(marker)
        }
            }
            if (phase == "Hypixel" && !enabled) toggle()
            if (!enabled && phase == "Idle") return@register
            val screen = mc.gui.screen()
            if (screen is DisconnectedScreen && screen !== lastScreen) {
                lastScreen = screen
                val reason = screen.narrationMessage.string
                if (phase == "Hypixel" && reason.contains("invalid session", ignoreCase = true)) {
                    finish("Session still invalid after relaunch. Sign back into Prism and reconnect.")
                } else if (shouldRelaunch(reason)) {
                    relaunch()
                }
            }
            if (phase in listOf("Idle", "Restarting")) return@register
            val now = System.currentTimeMillis()
            if (now > deadline) {
                finish("Resume timed out while waiting for $phase")
                return@register
            }
            if (now < nextAction || mc.player == null || mc.level == null || !LocationUtils.onHypixel) return@register
            when (phase) {
                "Hypixel" -> {
                    if (LocationUtils.inSkyblock) phase = "Garden"
                    else {
                        mc.player!!.connection.sendCommand("skyblock")
                        phase = "SkyBlock"
                        nextAction = now + 15000
                    }
                }
                "SkyBlock" -> if (LocationUtils.inSkyblock) phase = "Garden" else {
                    mc.player!!.connection.sendCommand("skyblock")
                    nextAction = now + 15000
                }
                "Garden" -> {
                    if (inGarden()) {
                        phase = "Start script"
                        nextAction = now + 2000
                    } else {
                        mc.player!!.connection.sendCommand("warp garden")
                        phase = "Wait Garden"
                        nextAction = now + 15000
                    }
                }
                "Wait Garden" -> if (LocationUtils.inSkyblock && inGarden()) {
                    phase = "Start script"
                    nextAction = now + 2000
                } else {
                    mc.player!!.connection.sendCommand("warp garden")
                    nextAction = now + 15000
                }
                "Start script" -> if (LocationUtils.inSkyblock && inGarden()) {
                    // Pass through the normal chat input hook so Taunahi can consume its dot command.
                    ChatScreen("", false).handleChatInput(".ez-startscript netherwart:sshape", false)
                    finish("Garden confirmed; Nether Wart S-shape start command submitted")
                } else phase = "Wait Garden"
            }
        }
    }

    private fun inGarden(): Boolean {
        if (LocationUtils.world == WorldType.Garden) return true
        return mc.connection?.onlinePlayers?.any {
            val line = it.tabListDisplayName?.string?.replace(Regex("§."), "")?.trim()
            line == "Area: Garden" || line == "Area: The Garden"
        } == true
    }

    private fun relaunch() {
        if (phase == "Restarting") return
        if (!enabled) toggle()
        Files.createDirectories(marker.parent)
        Files.writeString(marker, "netherwart:sshape")
        ConfigManager.save()
        phase = "Restarting"
        DeveloperRestart.request(hypixel = true, installStagedUpdate = false, restartLauncher = true)
    }

    private fun finish(message: String) {
        phase = "Idle"
        Files.deleteIfExists(marker)
        ChatUtils.modMessage("[Macro Relaunch] $message")
    }

    override fun onDisable() {
        super.onDisable()
        phase = "Idle"
        if (resumeChecked) Files.deleteIfExists(marker)
    }
}

internal fun shouldRelaunch(reason: String): Boolean =
    reason.contains("connection reset", ignoreCase = true) ||
        reason.contains("invalid session", ignoreCase = true)
