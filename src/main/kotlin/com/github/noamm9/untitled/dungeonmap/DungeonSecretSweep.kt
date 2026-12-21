package com.github.noamm9.untitled.dungeonmap

import com.github.noamm9.NoammAddons
import com.github.noamm9.event.EventBus
import com.github.noamm9.event.impl.TickEvent
import com.github.noamm9.event.impl.WorldChangeEvent
import com.github.noamm9.init.types.ISelfInit
import com.github.noamm9.untitled.features.impl.untitled.InteractiveDungeonMap as MapFeature
import com.github.noamm9.utils.ChatUtils
import com.github.noamm9.utils.location.LocationUtils

object DungeonSecretSweep:ISelfInit {
    private var retryAfter=0L
    private var active=false
    private var waiting=false
    private var target:String?=null
    fun start(){retryAfter=0;active=true;waiting=false;target=null;ChatUtils.modMessage("Clear All finished. Collecting dungeon secrets.")}
    private fun stop(reason:String){active=false;waiting=false;target=null;ChatUtils.modMessage("[Crits Secrets] $reason")}
    override fun init(){
        EventBus.register<WorldChangeEvent>{active=false;waiting=false;target=null}
        EventBus.register<TickEvent.End>{
            if(!active)return@register
            if(!LocationUtils.inDungeon||LocationUtils.inBoss||NoammAddons.mc.player?.isAlive!=true||
                com.github.noamm9.untitled.autoclear.AutomationServerGuard.blocked()){
                stop("Dungeon secret sweep stopped");return@register
            }
            if(System.nanoTime()<retryAfter)return@register
            if(DungeonRoomTravel.running())return@register
            if(waiting){
                val view=MapFeature.view()
                val room=view.rooms[target]
                if(room==null||room.foundSecrets<room.secrets){
                    val reason=DungeonRoomTravel.view().status
                    if(reason.contains("cancel",true)||reason.contains("manual",true)||reason.contains("stop requested",true)){
                        stop(reason);return@register
                    }
                    com.github.noamm9.untitled.autoclear.AutomationJournal.stop("secret-sweep-retry",reason,mapOf("room" to target,"name" to room?.name))
                    waiting=false;retryAfter=System.nanoTime()+3_000_000_000L;return@register
                }
                waiting=false
            }
            val view=MapFeature.view()
            val player=NoammAddons.mc.player ?: return@register
            val next=view.rooms.values.filter {it.secrets>0&&it.foundSecrets<it.secrets&&it.type in setOf("NORMAL","RARE","CHAMPION")}
                .minByOrNull {val x=it.x-player.x;val z=it.z-player.z;x*x+z*z}
            if(next==null){stop("All eligible mapped room secrets confirmed complete");return@register}
            val cell=next.cells.first()
            DungeonRoomTravel.start(view.epoch,next,cell.first,cell.second,false,automaticSecrets=true)
            if(System.nanoTime()<retryAfter)return@register
            if(DungeonRoomTravel.running()){waiting=true;target=next.id}
            else {
                com.github.noamm9.untitled.autoclear.AutomationJournal.stop("secret-sweep-retry","Travel did not start",mapOf("room" to next.name,"status" to DungeonRoomTravel.view().status))
                retryAfter=System.nanoTime()+3_000_000_000L
            }
        }
    }
}
