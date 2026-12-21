package com.github.noamm9.untitled.commands

import com.github.noamm9.commands.CommandBuilder
import com.github.noamm9.untitled.dungeonmap.DungeonRoomTravel
import com.github.noamm9.untitled.features.impl.untitled.DungeonAutoClear
import com.github.noamm9.untitled.features.impl.untitled.DungeonBloodCamp
import com.github.noamm9.untitled.features.impl.untitled.DungeonBloodClear
import com.github.noamm9.untitled.features.impl.untitled.DungeonClearAll
import com.github.noamm9.untitled.features.impl.untitled.DungeonStartOpener
import com.github.noamm9.utils.ChatUtils

internal fun CommandBuilder.registerDungeonCommands() {
    literal("opener") {
        runs {ChatUtils.modMessage(DungeonStartOpener.status)}
        literal("cancel") {runs {DungeonStartOpener.stop()}}
    }
    literal("camp") {
        runs { ChatUtils.modMessage("/crit camp record pillar|portal-wait|portal-entry|combat-1..combat-16 | lcm-proof | inspect | validate | preview | reset | status | cancel. Stand centered on each block to record. Use remove combat-N to delete a combat point.") }
        literal("record") {
            (listOf("pillar","portal-wait","portal-entry")+(1..16).map {"combat-$it"}).forEach {point->
                literal(point) {runs {DungeonBloodCamp.setup("record",point)}}
            }
        }
        literal("remove") {(1..16).forEach {number->literal("combat-$number") {runs {DungeonBloodCamp.setup("remove","combat-$number")}}}}
        listOf("inspect","validate","preview","reset","lcm-proof").forEach {action->literal(action) {runs {DungeonBloodCamp.setup(action)}}}
        literal("status") {runs {DungeonBloodCamp.report()}}
        literal("cancel") {runs {DungeonBloodCamp.stop()}}
    }
    literal("clear") {
        literal("all") {
            runs {DungeonClearAll.start()}
            literal("start") {runs {DungeonClearAll.start()}}
            literal("stop") {runs {DungeonClearAll.stop()}}
            literal("status") {runs {DungeonBloodClear.report()}}
        }
        literal("blood") {
            runs {DungeonBloodClear.start()}
            literal("start") {runs {DungeonBloodClear.start()}}
            literal("stop") {runs {DungeonBloodClear.stop()}}
            literal("status") {runs {DungeonBloodClear.report()}}
        }
        runs { reportClearStatus() }
        literal("start") { runs { DungeonBloodClear.stop("Room clear requested",false);DungeonAutoClear.start() } }
        literal("stop") { runs {
            DungeonBloodCamp.stop()
            DungeonBloodClear.stop()
            DungeonRoomTravel.stop("Travel-and-clear canceled")
            DungeonAutoClear.stop()
        } }
        literal("status") { runs { reportClearStatus() } }
    }
}

private fun reportClearStatus() {
    if (DungeonBloodClear.view().running) DungeonBloodClear.report() else DungeonAutoClear.report()
}
