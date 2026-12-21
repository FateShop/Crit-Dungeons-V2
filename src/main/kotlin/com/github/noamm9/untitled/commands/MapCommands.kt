package com.github.noamm9.untitled.commands

import com.github.noamm9.commands.CommandBuilder
import com.github.noamm9.untitled.dungeonmap.AutoSecretRoutes
import com.github.noamm9.untitled.dungeonmap.DungeonRoomTravel
import com.github.noamm9.untitled.dungeonmap.SavedRoomTargets
import com.github.noamm9.untitled.features.impl.untitled.InteractiveDungeonMap
import com.github.noamm9.utils.ChatUtils
import com.mojang.brigadier.arguments.IntegerArgumentType

internal fun CommandBuilder.registerMapCommands() {
    literal("secret") {
        for (action in listOf("calculate", "verify", "preview", "stop")) {
            literal(action) { runs { AutoSecretRoutes.command(action) } }
        }
    }
    literal("map") {
        runs { InteractiveDungeonMap.open() }
        literal("stop") { runs { DungeonRoomTravel.stop("Map travel canceled") } }
        literal("secrets") {
            literal("status") {runs {AutoSecretRoutes.cache(false)}}
            literal("clear") {runs {AutoSecretRoutes.cache(true)}}
        }
        literal("route") {
            literal("run") {runs {SavedRoomTargets.runCurrent()}}
            runs {ChatUtils.modMessage("/crit map route <target> add move|break|click|item | list | remove <step> | clear")}
            argument("target",IntegerArgumentType.integer(1,32)) {
                literal("add") {listOf("move","break","click","item").forEach {kind->literal(kind) {runs {c->SavedRoomTargets.route(IntegerArgumentType.getInteger(c,"target"),"add",kind)}}}}
                literal("list") {runs {c->SavedRoomTargets.route(IntegerArgumentType.getInteger(c,"target"),"list")}}
                literal("clear") {runs {c->SavedRoomTargets.route(IntegerArgumentType.getInteger(c,"target"),"clear")}}
                literal("remove") {argument("step",IntegerArgumentType.integer(1,64)) {runs {c->SavedRoomTargets.route(IntegerArgumentType.getInteger(c,"target"),"remove",number=IntegerArgumentType.getInteger(c,"step"))}}}
            }
        }
        literal("target") {
            runs {ChatUtils.modMessage("/crit map target add | list | remove <number> | clear. Look at a support block in the current room to add it; Shift-click its map room to visit saved targets.")}
            listOf("add","list","clear").forEach {action->literal(action) {runs {SavedRoomTargets.edit(action)}}}
            literal("remove") {
                argument("number",IntegerArgumentType.integer(1,32)) {runs {context->SavedRoomTargets.edit("remove",IntegerArgumentType.getInteger(context,"number"))}}
            }
        }
    }
}
