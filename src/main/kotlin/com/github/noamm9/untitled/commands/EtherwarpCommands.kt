package com.github.noamm9.untitled.commands

import com.github.noamm9.NoammAddons
import com.github.noamm9.commands.CommandBuilder
import com.github.noamm9.untitled.etherwarp.EtherwarpPacketDiagnostics
import com.github.noamm9.untitled.features.impl.untitled.EtherwarpPathFinder
import com.github.noamm9.untitled.features.impl.untitled.RoomConnectivity
import com.github.noamm9.utils.ChatUtils
import com.mojang.brigadier.arguments.IntegerArgumentType
import net.minecraft.core.BlockPos
import net.minecraft.world.phys.BlockHitResult

internal fun CommandBuilder.registerEtherwarpCommands() {
    literal("heatmap") {
        runs { RoomConnectivity.showHeatmap() }
        literal("on") { runs { RoomConnectivity.showHeatmap(true) } }
        literal("off") { runs { RoomConnectivity.showHeatmap(false) } }
    }
    literal("airmap") {
        runs { RoomConnectivity.showAirHeatmap() }
        literal("on") { runs { RoomConnectivity.showAirHeatmap(true) } }
        literal("off") { runs { RoomConnectivity.showAirHeatmap(false) } }
    }
    literal("connectivity") {
        runs { RoomConnectivity.report() }
        literal("scan") { runs { RoomConnectivity.scanCurrent() } }
        literal("status") { runs { RoomConnectivity.report() } }
        literal("cancel") { runs { RoomConnectivity.cancel() } }
    }
    literal("etherwarp") {
        runs { ChatUtils.modMessage("/crit etherwarp target [x y z] | calculate | recalculate | run | stop | clear | route. Coordinates identify the solid support block, not your feet.") }
        literal("target") {
            runs {
                val hit = NoammAddons.mc.hitResult as? BlockHitResult
                if (hit == null || hit.type != net.minecraft.world.phys.HitResult.Type.BLOCK)
                    ChatUtils.modMessage("Look at a block or enter /crit etherwarp target <x> <y> <z>.")
                else EtherwarpPathFinder.setTarget(hit.blockPos)
            }
            argument("x", IntegerArgumentType.integer(-30000000, 30000000)) {
                argument("y", IntegerArgumentType.integer(-2048, 2048)) {
                    argument("z", IntegerArgumentType.integer(-30000000, 30000000)) {
                        runs { context -> EtherwarpPathFinder.setTarget(BlockPos(
                            IntegerArgumentType.getInteger(context, "x"), IntegerArgumentType.getInteger(context, "y"),
                            IntegerArgumentType.getInteger(context, "z"))) }
                    }
                }
            }
        }
        literal("calculate") { runs { EtherwarpPathFinder.calculate() } }
        literal("recalculate") { runs { EtherwarpPathFinder.calculate() } }
        literal("clear") { runs { EtherwarpPathFinder.clear() } }
        literal("route") { runs { EtherwarpPathFinder.printRoute() } }
        literal("run") {
            runs { EtherwarpPathFinder.runRoute() }
            literal("confirmed") { runs { EtherwarpPathFinder.runRoute(confirmedOnly = true) } }
        }
        literal("stop") { runs { EtherwarpPathFinder.stopRun() } }
        literal("map") { runs { EtherwarpPathFinder.printMap() } }
        literal("packets") { runs { EtherwarpPacketDiagnostics.report() } }
    }
}
