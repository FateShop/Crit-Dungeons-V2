package com.github.noamm9.lib.crits.mastermode

import com.github.noamm9.NoammAddons
import com.github.noamm9.config.types.SliderSetting
import com.github.noamm9.config.types.ToggleSetting
import com.github.noamm9.event.impl.*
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

import com.github.noamm9.untitled.mastermode.BossCountdown

/** Discovered subclasses remain Kotlin objects; each owns its listeners and persisted HUD. */
abstract class MasterModeCountdown(name: String, description: String, id: String,
    private val floor: Int, private val trigger: String, defaultTicks: Int,
    private val prompt: String, y: Float
) : Feature(name = name, description = description, toggled = false, jsonName = id) {
    private val delay by SliderSetting("Countdown Ticks", defaultTicks, 1, 600, 1, " ticks")
        .jsonName("skyhanni_countdown_ticks").withDescription("Elapsed time after the boss dialogue, in 50 ms units. 20 ticks = 1 second.")
    private val chatAlert by ToggleSetting("Chat Alert", true).jsonName("chat_alert")
    private val countdown = BossCountdown(trigger)
    private fun matchingFloor() = mc.level != null && LocationUtils.inDungeon &&
        LocationUtils.dungeonFloorNumber == floor
    private val indicator = hudElement(name = "${id}_hud", centered = { true }) {
        context: GuiGraphicsExtractor, example: Boolean ->
        val ticks = if (example) 40 else countdown.remaining()
        if (!example && (!matchingFloor() || ticks == null)) return@hudElement 0f to 0f
        val text = if (ticks!! > 0) "$name: ${String.format(Locale.ROOT, "%.1f", ticks / 20.0)}s"
            else prompt
        context.drawCenteredString(text, 0, 0, if (ticks > 0) Color.CYAN else Color.RED)
        text.width().toFloat() to text.height().toFloat()
    } defaults { x = 300f; this.y = y; scale = 2f }

    override fun init() {
        register<WorldChangeEvent> { reset() }
        register<ChatMessageEvent>(receiveCancelled = true) { observe(event.unformattedText, "Noamm") }
    }
    fun observe(text: String, source: String) {
        if (!enabled) return
        if (text.contains(trigger.substringAfter(": "))) {
            NoammAddons.logger.info("[Crits Master Mode] $name trigger observed via $source: inDungeon=${LocationUtils.inDungeon} floor=${LocationUtils.dungeonFloor} number=${LocationUtils.dungeonFloorNumber} master=${LocationUtils.isMasterMode}")
        }
        if (countdown.chat(matchingFloor(), text, delay.value)) {
            NoammAddons.logger.info("[Crits Master Mode] $name countdown started via $source: ${delay.value} 50 ms units")
        }
    }
    fun updateCountdown() {
        if (!enabled) return
        if (!matchingFloor()) { reset(); return }
        if (countdown.tick()) {
            ChatUtils.showTitle(prompt)
            if (chatAlert.value) ChatUtils.modMessage(prompt)
            NoammAddons.logger.info("[Crits Master Mode] $name alert displayed")
        }
    }
    fun resetCountdown() = reset()
    private fun reset() { countdown.reset() }
    override fun onDisable() { super.onDisable(); reset() }
}
