package com.github.noamm9.untitled.features.impl.untitled

import com.github.noamm9.config.types.KeybindSetting
import com.github.noamm9.config.types.ToggleSetting
import com.github.noamm9.event.impl.*
import com.github.noamm9.features.Feature
import com.github.noamm9.untitled.autoclear.*
import com.github.noamm9.untitled.dungeonmap.DungeonRoomTravel
import com.github.noamm9.untitled.etherwarp.EtherwarpPacketDiagnostics
import com.github.noamm9.utils.ChatUtils
import com.github.noamm9.utils.dungeons.DungeonListener
import com.github.noamm9.utils.location.LocationUtils

/** Saved identifiers retained; startup only equips RCM and optionally starts normal pathfinding. */
object DungeonStartOpener:Feature(name="Dungeon Start Automation",description="Equip RCM and optionally start the selected dungeon clear mode.",toggled=true,jsonName="crits_dungeon_start_opener") {
    private val cancelKey by KeybindSetting("Cancel Dungeon Start").jsonName("crits_opener_cancel")
    private val autoClear by ToggleSetting("Auto-start Dungeon Clear",false).jsonName("crits_opener_auto_blood")
        .withDescription("Start Clear All when selected, otherwise Clear to Blood, after initial RCM is confirmed.")
    private val state=DungeonOpenerController()
    @Volatile private var epoch=0
    private var world:net.minecraft.client.multiplayer.ClientLevel?=null
    private var slot=0
    var status="Waiting for dungeon start"
        private set
    fun autoBloodEnabled()=enabled&&autoClear.value
    fun setAutoBlood(value:Boolean) {autoClear.value=value;if(value&&!enabled)toggle()}
    fun running()=state.active()
    private fun message(text:String)=ChatUtils.modMessage("[Crits Start] $text")
    override fun init() {
        register<DungeonEvent.RunStartedEvent> {val token=epoch;mc.execute {if(token==epoch)begin()}}
        register<WorldChangeEvent> {epoch++;stop("World changed",false);state.reset()}
        register<TickEvent.End> {if(running())tick()}
    }
    override fun onDisable(){super.onDisable();stop("Disabled",false)}
    private fun begin() {
        if(AutomationServerGuard.blocked()){status=AutomationServerGuard.reason();return}
        if(!enabled||!LocationUtils.inDungeon||LocationUtils.inBoss||!DungeonListener.dungeonStarted||!state.start())return
        if(DungeonAutoClear.view().running||DungeonBloodClear.view().running||DungeonBloodCamp.running()||DungeonRoomTravel.running()||EtherwarpPathFinder.menuState().running||DungeonRoomLoadouts.busy())return stop("Another controller is already running")
        world=mc.level;slot=CritLoadouts.rcm()
        EtherwarpPacketDiagnostics.begin("dungeon-start")
        status="Equipping RCM loadout $slot";message(status)
        tick()
    }
    fun stop(reason:String="Dungeon start canceled",notify:Boolean=true) {
        if(!running())return
        com.github.noamm9.untitled.autoclear.AutomationJournal.stop("dungeon-start",reason,mapOf("loadout" to slot,"status" to status))
        state.stop();DungeonRoomLoadouts.cancel("start");world=null;status=reason
        EtherwarpPacketDiagnostics.end("dungeon-start")
        if(notify)message(reason)
    }
    private fun tick() {
        val p=mc.player ?: return stop("Disconnected",false)
        if(mc.level!==world||!p.isAlive||DungeonListener.thePlayer?.isDead==true||!LocationUtils.inDungeon||LocationUtils.inBoss||DungeonListener.dungeonEnded)return stop("Left active dungeon / died",false)
        if(cancelKey.isPressed()||mc.options.keyUp.isDown||mc.options.keyDown.isDown||mc.options.keyLeft.isDown||mc.options.keyRight.isDown||mc.options.keyJump.isDown||mc.options.keyAttack.isDown||mc.options.keyUse.isDown)return stop("Manual input; dungeon start stopped")
        if(CritLoadouts.rcm()!=slot)return stop("RCM setting changed")
        when(DungeonRoomLoadouts.ensureSlot("start",slot,"RCM at dungeon start")) {
            DungeonRoomLoadouts.State.BUSY -> status=DungeonRoomLoadouts.status
            DungeonRoomLoadouts.State.FAILED -> stop(DungeonRoomLoadouts.status)
            else -> {
                state.equipped();DungeonRoomLoadouts.cancel("start");world=null
                status="RCM confirmed; ${if(autoClear.value)if(DungeonClearAll.enabled)"starting Clear All"else"starting Clear to Blood"else"ready"}"
                message(status);EtherwarpPacketDiagnostics.end("dungeon-start")
                if(autoClear.value){if(DungeonClearAll.enabled)DungeonClearAll.start()else DungeonBloodClear.start()}
            }
        }
    }
}