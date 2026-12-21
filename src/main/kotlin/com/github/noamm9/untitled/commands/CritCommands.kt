package com.github.noamm9.untitled.commands

import com.github.noamm9.commands.CommandBuilder
import com.github.noamm9.init.types.ICommandProvider
import com.github.noamm9.untitled.ui.CritMenuScreen
import com.github.noamm9.utils.GuiUtils

object CritCommands : ICommandProvider {
    override fun CommandBuilder.command() {
        setName("crit")
        description("Crit Addons commands")
        runs { openMenu() }
        registerUtilityCommands()
        registerMapCommands()
        registerDungeonCommands()
        registerEtherwarpCommands()
    }
}

internal fun openMenu() = GuiUtils.setScreen(CritMenuScreen())
