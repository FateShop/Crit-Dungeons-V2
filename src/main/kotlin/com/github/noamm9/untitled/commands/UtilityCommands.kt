package com.github.noamm9.untitled.commands

import com.github.noamm9.commands.CommandBuilder
import com.github.noamm9.untitled.autoclear.AutomationJournal
import com.github.noamm9.untitled.autoclear.AutomationServerGuard
import com.github.noamm9.untitled.dev.DeveloperControl
import com.github.noamm9.untitled.dev.DeveloperM3Test
import com.github.noamm9.untitled.dev.DeveloperRestart
import com.github.noamm9.utils.ChatUtils

internal fun CommandBuilder.registerUtilityCommands() {
    literal("safety") {
        runs {AutomationServerGuard.report()}
        literal("reset") {runs {AutomationServerGuard.reset()}}
    }
    literal("version") { runs {ChatUtils.modMessage("[Crits Build] ${AutomationJournal.buildId()}")} }
    literal("dev") {
        runs {DeveloperRestart.report()}
        literal("test") {
            literal("m3") {runs {DeveloperM3Test.start()}}
            literal("stop") {runs {DeveloperM3Test.stop()}}
        }
        literal("control") {
            literal("on") {runs {DeveloperControl.arm(true)}}
            literal("off") {runs {DeveloperControl.arm(false)}}
        }
        literal("status") {runs {DeveloperRestart.report()}}
        literal("restart") {
            runs {DeveloperRestart.request()}
            literal("check") {runs {DeveloperRestart.request(check=true)}}
            literal("hypixel") {runs {DeveloperRestart.request(hypixel=true)}}
        }
    }
    literal("menu") { runs { openMenu() } }
}
