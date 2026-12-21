package com.github.noamm9.untitled.etherwarp

import com.github.noamm9.untitled.etherwarp.core.EtherwarpPathSearch.Route
import com.github.noamm9.untitled.etherwarp.core.EtherwarpTargeting.Aim
import com.github.noamm9.utils.render.Render2D.drawString
import com.github.noamm9.utils.render.RenderHelper.width
import net.minecraft.client.gui.GuiGraphicsExtractor
import java.awt.Color
import java.util.Locale

object EtherwarpPathHUD {
    fun draw(ctx: GuiGraphicsExtractor, example: Boolean, route: Route?, step: Int, aim: Aim?, status: String,
             precision: Int, angles: Boolean): Pair<Number, Number> {
        val lines = if (example) listOf("Etherwarp Path Finder", "UNVERIFIED · Teleports: 4", "Step: 1 / 4", "Next: 125, 72, 430", "Yaw: -43.218  Pitch: 12.642")
        else buildList {
            add("Etherwarp Path Finder")
            add(status.take(100))
            if (route != null && (route.steps().isNotEmpty() || route.detail().startsWith("Already"))) {
                add("${if (route.status().name == "OPTIMAL_PROVEN") "Minimum" else "Route"} Teleports: ${route.steps().size}")
                add("Step: ${if (step >= route.steps().size) "Complete" else "${step + 1} / ${route.steps().size}"}")
                route.steps().getOrNull(step)?.target()?.let { add("Next: ${it.x()}, ${it.y()}, ${it.z()}") }
                if (angles && aim != null) {
                    val format = "%.${precision.coerceIn(0, 6)}f"
                    add("Yaw: ${String.format(Locale.ROOT, format, aim.rotation().yaw())}°")
                    add("Pitch: ${String.format(Locale.ROOT, format, aim.rotation().pitch())}°")
                }
            }
        }
        lines.forEachIndexed { i, text -> ctx.drawString(text, 0, i * 11, Color.WHITE) }
        return (lines.maxOfOrNull { it.width() } ?: 0) to lines.size * 11
    }
}
