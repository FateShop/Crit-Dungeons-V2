package com.github.noamm9.untitled.etherwarp

import com.github.noamm9.untitled.etherwarp.core.EtherwarpPathSearch.Route
import com.github.noamm9.untitled.etherwarp.core.Geometry.Vec
import com.github.noamm9.utils.render.world.RenderContext
import com.github.noamm9.utils.render.world.Render3D.renderBlock
import com.github.noamm9.utils.render.world.Render3D.renderLine
import com.github.noamm9.utils.render.world.Render3D.renderString
import com.github.noamm9.utils.render.world.Render3D.renderBox
import net.minecraft.core.BlockPos
import net.minecraft.world.phys.Vec3
import java.awt.Color

object EtherwarpRouteRenderer {
    fun draw(ctx: RenderContext, route: Route, step: Int, eye: Vec, liveAim: Vec?, showRoute: Boolean,
             showAim: Boolean, debug: Boolean, futureColor: Color) {
        if (showRoute) route.steps().drop(step).take(256).forEachIndexed { offset, aim ->
            val index = offset + step
            val color = when {
                index == route.steps().lastIndex -> Color(220, 100, 255)
                index == step -> Color(70, 255, 160)
                else -> futureColor
            }
            val p = aim.target()
            ctx.renderBlock(BlockPos(p.x(), p.y(), p.z()), color, fill = false)
            ctx.renderString("${index + 1}", aim.landing().mc().add(0.0, .35, 0.0), color, .8f)
            val from = if (index == step) eye else aim.sourceEye()
            val to = if (index == step) liveAim else aim.point()
            if (to != null) ctx.renderLine(from.mc(), to.mc(), color, 2)
            if (debug) ctx.renderString("${p.x()}, ${p.y()}, ${p.z()}", aim.landing().mc(), color, .6f)
        }
        if (showAim && step < route.steps().size && liveAim != null) {
            ctx.renderBox(liveAim.x(), liveAim.y() - .04, liveAim.z(), .08, .08, Color.YELLOW, fill = false)
        }
    }
}

fun Vec.mc() = Vec3(x(), y(), z())
fun Vec3.core() = Vec(x, y, z)
