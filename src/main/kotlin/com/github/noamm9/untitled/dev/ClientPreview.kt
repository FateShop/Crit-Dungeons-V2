package com.github.noamm9.untitled.dev

import com.github.noamm9.NoammAddons
import com.github.noamm9.untitled.autoclear.AutomationJournal
import com.github.noamm9.untitled.dungeonmap.DungeonMapScreen
import com.github.noamm9.untitled.ui.CritImGuiBackend
import com.github.noamm9.untitled.ui.CritMenuScreen
import com.github.noamm9.untitled.ui.TaskStatusOverlay
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK
import net.fabricmc.loader.api.FabricLoader
import net.minecraft.client.Screenshot
import net.minecraft.network.Connection
import java.nio.file.Files
import java.util.UUID

/** Opt-in, world-free smoke run. The normal client installs no preview tick handler. */
internal object ClientPreview {
    fun install() {
        val runId = UUID.randomUUID().toString()
        var elapsed = 0
        var startupTicks = 0
        var opened = false
        END_CLIENT_TICK.register { mc ->
            if (!opened && ++startupTicks > 100 && mc.gui.screen() != null && mc.level == null) {
                mc.gui.setScreen(CritMenuScreen())
                opened = true
            }
            if (opened) when (++elapsed) {
                45 -> checkNotNull(mc.gui.screen() as? CritMenuScreen).previewPage("Auto Clear")
                60 -> Screenshot.grab(mc, false)
                65 -> mc.gui.setScreen(DungeonMapScreen(preview=true))
                70 -> checkNotNull(mc.gui.screen() as? DungeonMapScreen).previewVerifyClicks()
                75 -> Screenshot.grab(mc, false)
                80 -> {mc.gui.setScreen(null);TaskStatusOverlay.preview=true}
                90 -> {
                    CritImGuiBackend.verifyStyleScaling()
                    Class.forName(Connection::class.java.name)
                    NoammAddons.logger.info("Packet queue hook native preview: Connection mixin loaded")
                    check(!CritImGuiBackend.hudCapturesInput){"Task HUD captured game input"}
                    NoammAddons.logger.info("Task HUD native preview: passive input check passed")
                    AutomationJournal.stop("preview","Incident journal smoke check",mapOf("phase" to "preview", "runId" to runId))
                    Screenshot.grab(mc,false)
                }
                95 -> TaskStatusOverlay.preview=false
                100 -> {
                    mc.window.setWindowed(1000, 660)
                    mc.gui.setScreen(DungeonMapScreen(preview=true))
                }
                120 -> checkNotNull(mc.gui.screen() as? DungeonMapScreen).previewVerifyClicks()
                140 -> Screenshot.grab(mc, false)
                150 -> mc.gui.setScreen(DungeonMapScreen())
                160 -> Screenshot.grab(mc, false)
                165 -> mc.gui.setScreen(com.github.noamm9.untitled.garden.GardenScreen(1,com.github.noamm9.untitled.garden.Progress()))
                175 -> Screenshot.grab(mc,false)
                180 -> {
                    val garden=com.github.noamm9.features.FeatureManager.features.filter { it.category.name=="GARDEN" }
                    check(garden.map { it.name }.sorted()==listOf("Garden Assistant","Macro Relaunch"))
                    NoammAddons.logger.info("Garden category verified: "+garden.map { it.name })
                    mc.gui.setScreen(com.github.noamm9.ui.clickgui.ClickGuiScreen())
                }
                200 -> Screenshot.grab(mc,false)
                205 -> mc.gui.setScreen(com.github.noamm9.untitled.garden.GardenScreen(0,com.github.noamm9.untitled.garden.Progress()))
                214 -> Screenshot.grab(mc,false)
                215 -> mc.gui.setScreen(com.github.noamm9.untitled.garden.GardenScreen(2,com.github.noamm9.untitled.garden.Progress()))
                224 -> Screenshot.grab(mc,false)
                225 -> mc.gui.setScreen(com.github.noamm9.ui.hud.HudEditorScreen())
                238 -> Screenshot.grab(mc,false)
                245 -> {
                    val journal=FabricLoader.getInstance().configDir.resolve("crits-addons/automation-incidents.jsonl")
                    val recorded = Files.lines(journal).use { lines ->
                        lines.anyMatch { it.contains(runId) && it.contains(AutomationJournal.buildId()) && it.contains("sourceSha256") }
                    }
                    check(recorded) { "No incident record for this preview run" }
                    NoammAddons.logger.info("Incident journal native preview: versioned JSON record written")
                    mc.stop()
                }
            }
        }
    }
}
