package com.github.noamm9.untitled.ui

import com.github.noamm9.config.ConfigManager
import com.github.noamm9.untitled.autoclear.DungeonHealthRecovery
import com.github.noamm9.untitled.autoclear.InventoryTools
import com.github.noamm9.untitled.autoclear.stopDungeonTasks
import com.github.noamm9.untitled.features.impl.untitled.DungeonBloodCamp
import com.github.noamm9.untitled.features.impl.untitled.DungeonClearAll
import com.github.noamm9.untitled.features.impl.untitled.DungeonStartOpener
import com.github.noamm9.untitled.features.impl.untitled.EtherwarpPathFinder

/** A reversible test preset survives closing/reopening screens, without changing combat tuning. */
internal object CritMenuWorkflow {
    private data class Previous(val automaticBlood:Boolean,val camp:Boolean,val clearAll:Boolean)
    private var previous:Previous?=null
    fun canRestore()=previous!=null
    fun stopAll() {
        stopDungeonTasks("Canceled from menu")
        EtherwarpPathFinder.clear(false)
        InventoryTools.cancel()
        DungeonHealthRecovery.cancel()
    }
    fun prepareTravel() {
        if(previous==null)previous=Previous(DungeonStartOpener.autoBloodEnabled(),DungeonBloodCamp.enabled,DungeonClearAll.enabled)
        stopAll()
        DungeonStartOpener.setAutoBlood(false)
        if(DungeonBloodCamp.enabled)DungeonBloodCamp.toggle()
        if(DungeonClearAll.enabled)DungeonClearAll.toggle()
        ConfigManager.save()
    }
    fun restore() {
        val saved=previous ?: return
        DungeonStartOpener.setAutoBlood(saved.automaticBlood)
        if(DungeonBloodCamp.enabled!=saved.camp)DungeonBloodCamp.toggle()
        if(DungeonClearAll.enabled!=saved.clearAll)DungeonClearAll.toggle()
        previous=null
        ConfigManager.save()
    }
}
