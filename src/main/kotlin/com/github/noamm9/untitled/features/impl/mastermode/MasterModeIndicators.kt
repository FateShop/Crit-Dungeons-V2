package com.github.noamm9.untitled.features.impl.mastermode

import com.github.noamm9.config.types.SliderSetting
import com.github.noamm9.config.types.ToggleSetting
import com.github.noamm9.event.impl.*
import com.github.noamm9.lib.crits.mastermode.MasterModeCountdown
import com.github.noamm9.features.Feature
import com.github.noamm9.utils.ChatUtils
import com.github.noamm9.utils.location.LocationUtils
import com.github.noamm9.utils.render.Render2D.drawCenteredString
import com.github.noamm9.utils.render.RenderHelper.height
import com.github.noamm9.utils.render.RenderHelper.width
import com.github.noamm9.untitled.mastermode.TerracottaWaves
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.world.level.block.FlowerPotBlock
import java.awt.Color
import java.util.Locale

internal fun inFloor(floor: Int) = LocationUtils.inDungeon && LocationUtils.inBoss &&
    LocationUtils.isMasterMode && LocationUtils.dungeonFloorNumber == floor

object M3FireFreeze : MasterModeCountdown(
    "M3 Fire Freeze", "Counts down to using Fire Freeze during the Professor transition.",
    "crits_m3_fire_freeze", 3,
    "[BOSS] The Professor: Oh? You found my Guardians' one weakness?", 106,
    "FIRE FREEZE NOW!", 180f
)

object M5LividSpawn : MasterModeCountdown(
    "M5 Livid Spawn", "Counts down until Livid's opening invulnerability ends (not entity appearance).",
    "crits_m5_livid_spawn", 5,
    "[BOSS] Livid: This Orb you see, is Thorn, or what is left of him.", 260,
    "LIVID READY!", 210f
)

object M6TerracottaPhase : Feature(name = "M6 Terracotta Phase",
    description = "Shows terracotta wave 1-5 from observed pedestal respawns. Enable before boss entry.",
    toggled = false, jsonName = "crits_m6_terracotta_phase") {
    private val waves = TerracottaWaves()
    private val indicator = hudElement(name = "crits_m6_terracotta_phase_hud", centered = { true }) {
        context: GuiGraphicsExtractor, example: Boolean ->
        if (!example && (!inFloor(6) || waves.phase() == 0)) return@hudElement 0f to 0f
        val text = "Terracotta Phase: ${if (example) 3 else waves.phase()}/5"
        context.drawCenteredString(text, 0, 0, Color.ORANGE)
        text.width().toFloat() to text.height().toFloat()
    } defaults { x = 300f; y = 240f; scale = 2f }
    override fun init() {
        register<WorldChangeEvent> { waves.reset() }
        register<TickEvent.Start> { if (!inFloor(6)) waves.reset() }
        register<ChatMessageEvent> {
            if (!inFloor(6)) return@register
            when (event.unformattedText) {
                "[BOSS] Sadan: So you made it all the way here... Now you wish to defy me? Sadan?!" -> waves.start()
                "[BOSS] Sadan: ENOUGH!" -> waves.finish()
            }
        }
        register<BlockChangeEvent> {
            if (!inFloor(6)) return@register
            waves.block(event.pos.asLong(), event.oldBlock is FlowerPotBlock, event.newBlock is FlowerPotBlock)
        }
    }
    override fun onDisable() { super.onDisable(); waves.reset() }
}
