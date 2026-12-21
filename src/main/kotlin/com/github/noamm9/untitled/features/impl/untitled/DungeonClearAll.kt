package com.github.noamm9.untitled.features.impl.untitled

import com.github.noamm9.config.types.ButtonSetting
import com.github.noamm9.event.impl.TickEvent
import com.github.noamm9.features.Feature

/** Saved alternative mode; the existing door/clear runner owns all child actions and cleanup. */
object DungeonClearAll:Feature(name="Clear All",description="Clear every mapped normal, rare and miniboss room. Skips puzzles, traps and Blood.",toggled=false,jsonName="crits_clear_all") {
    private val startButton by ButtonSetting("Start Clear All") {start()}
    private val stopButton by ButtonSetting("Stop Clear All") {stop()}
    override fun init() {
        register<TickEvent.Start> {if(enabled&&DungeonBloodCamp.enabled)DungeonBloodCamp.toggle()}
    }
    override fun onEnable() {
        super.onEnable()
        if(DungeonBloodCamp.enabled)DungeonBloodCamp.toggle()
    }
    override fun onDisable() {
        super.onDisable()
        if(DungeonBloodClear.allRoomsMode())DungeonBloodClear.stop("Clear All disabled",false)
    }
    fun start(){if(!enabled)toggle();DungeonBloodClear.start(allRooms=true)}
    fun stop(){if(DungeonBloodClear.allRoomsMode())DungeonBloodClear.stop("Clear All stopped")}
    fun running()=DungeonBloodClear.view().let {it.running&&it.allRooms}
}
