package com.github.noamm9.untitled.features.impl.untitled

import com.github.noamm9.config.types.SliderSetting
import com.github.noamm9.config.types.ToggleSetting
import com.github.noamm9.features.Feature

/** Read-only overlay; enabling it never starts movement, pathfinding or combat. */
object TaskStatusHud:Feature(name="Task Status HUD",description="Always-visible task queue in the Crit menu style.",toggled=true,jsonName="crits_task_status_hud") {
    private val x by SliderSetting("Horizontal Position",2,0,100,1," %")
    private val y by SliderSetting("Vertical Position",48,0,100,1," %")
    private val size by SliderSetting("HUD Size",100,60,150,5," %")
    private val idle by ToggleSetting("Show While Idle",true)
    fun x()=x.value/100f
    fun y()=y.value/100f
    fun size()=size.value/100f
    fun showIdle()=idle.value
}
