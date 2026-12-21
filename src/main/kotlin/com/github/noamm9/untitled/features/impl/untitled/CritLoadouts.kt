package com.github.noamm9.untitled.features.impl.untitled

import com.github.noamm9.config.types.SliderSetting
import com.github.noamm9.config.types.ToggleSetting
import com.github.noamm9.features.Feature

/** Shared saved /loadout numbers. This settings holder owns no game inputs. */
object CritLoadouts : Feature(name="Crit Loadouts",description="Shared SkyBlock /loadout slots, independent of hotbar and wardrobe.",toggled=false,jsonName="crits_loadouts") {
    private val lcm by SliderSetting("LCM Loadout",1,1,9,1).jsonName("crits_lcm_loadout")
    private val rcm by SliderSetting("RCM Loadout",2,1,9,1).jsonName("crits_rcm_loadout")
    private val autoLcm by ToggleSetting("Auto LCM",true).jsonName("crits_auto_lcm")
        .withDescription("Equip LCM before entering a known miniboss destination; click closed Wither doors first.")
    private val autoRcm by ToggleSetting("Auto RCM",true).jsonName("crits_auto_rcm")
        .withDescription("Equip RCM before entering other normal clear-room destinations.")
    fun lcm()=lcm.value
    fun rcm()=rcm.value
    fun autoLcm()=autoLcm.value
    fun autoRcm()=autoRcm.value
}
