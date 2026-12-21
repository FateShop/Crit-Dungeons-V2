package com.github.noamm9.untitled.autoclear

import com.github.noamm9.NoammAddons
import com.github.noamm9.event.EventBus
import com.github.noamm9.event.impl.*
import com.github.noamm9.features.impl.dungeon.leapmenu.LeapMenu
import com.github.noamm9.init.types.ISelfInit
import com.github.noamm9.untitled.etherwarp.EtherwarpPacketDiagnostics
import com.github.noamm9.utils.GuiUtils
import com.github.noamm9.utils.dungeons.DungeonListener
import com.github.noamm9.utils.dungeons.map.utils.ScanUtils
import com.github.noamm9.utils.items.ItemUtils.skyblockId
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket

/** One real Infinileap menu transaction for each fresh upstream door-opener event. */
internal object DungeonDoorLeap:ISelfInit {
    enum class Result { BUSY, ARRIVED, UNAVAILABLE, FAILED }
    private val mc get()=NoammAddons.mc
    private var sequence=0L
    private var attempted=0L
    private var openedAt=0L
    private var openerName:String?=null
    private var targetName=""
    private var targetRoom=""
    private var corridor=emptyList<String>()
    fun traversedRooms()=corridor
    private var slot=-1
    private var stage="Idle"
    private var began=0L
    private var selectedAt=0L
    private var positionReceived=false
    private var messageReceived=false
    var status="";private set
    private fun now()=System.nanoTime()/1_000_000
    fun active()=stage!="Idle"
    private fun leapScreen()=mc.gui.screen()?.title?.string?.lowercase()?.let {it.contains("spirit leap")||it.contains("teleport to player")}==true
    fun ownsScreen()=active()&&leapScreen()
    override fun init() {
        EventBus.register<WorldChangeEvent> {cancel();sequence=0;attempted=0;openerName=null;openedAt=0}
        EventBus.register<ChatMessageEvent> {
            DoorLeapPolicy.opener(event.unformattedText)?.let {sequence++;openerName=it;openedAt=now()}
            if(stage=="Arrival"&&DungeonClearPolicy.plain(event.unformattedText)=="You have teleported to $targetName!")messageReceived=true
        }
        EventBus.register<MainThreadPacketReceivedEvent.Post> {
            if(stage=="Arrival"&&event.packet is ClientboundPlayerPositionPacket)positionReceived=true
        }
    }
    private fun mappedRoom(target:com.github.noamm9.utils.dungeons.DungeonPlayer):com.github.noamm9.utils.dungeons.map.core.UniqueRoom? {
        val entity=target.entity?.takeUnless {it.isRemoved}
        val point=entity?.position() ?: if(com.github.noamm9.utils.dungeons.map.utils.MapUtils.calibrated)target.getRealPos() else return null
        if(!point.x.isFinite()||!point.z.isFinite()||point.x !in -200.0..-10.0||point.z !in -200.0..-10.0)return null
        return ScanUtils.getRoomFromPos(point)
    }
    fun candidate(visited:Set<String>,pendingMovement:Boolean,recoverTool:Boolean=true):String? {
        if(active()||sequence==attempted)return null
        val p=mc.player ?: return null
        val target=DungeonListener.lastDoorOpener ?: return null
        if(target.name!=openerName)return null
        val room=mappedRoom(target) ?: return null
        val here=ScanUtils.getRoomFromPos(p.position()) ?: return null
        val roomId="${room.mainRoom.x}:${room.mainRoom.z}"
        val hereId="${here.mainRoom.x}:${here.mainRoom.z}"
        val type=room.data.type
        val connected=com.github.noamm9.untitled.etherwarp.core.EtherwarpPortalPlanner.corridor(hereId,roomId,com.github.noamm9.untitled.etherwarp.EtherwarpDungeonGraph.capture()).isNotEmpty()
        val ahead=connected&&roomId!=hereId&&roomId !in visited&&type!=com.github.noamm9.utils.dungeons.map.core.RoomType.PUZZLE&&type!=com.github.noamm9.utils.dungeons.map.core.RoomType.TRAP
        val found=(0..8).firstOrNull {p.inventory.getItem(it).skyblockId=="INFINITE_SPIRIT_LEAP"}
        if(found==null&&recoverTool&&DoorLeapPolicy.eligible(p.name.string,target.name,target.isDead,now()-openedAt,ahead,true,pendingMovement,DungeonRoomLoadouts.busy())) {
            InventoryTools.ensure("leap-tools",setOf("INFINITE_SPIRIT_LEAP"));return null
        }
        if(!DoorLeapPolicy.eligible(p.name.string,target.name,target.isDead,now()-openedAt,ahead,found!=null,pendingMovement,DungeonRoomLoadouts.busy()))return null
        if(p.cooldowns.isOnCooldown(p.inventory.getItem(found!!)))return null
        return target.name
    }
    fun begin(name:String):Boolean {
        val p=mc.player ?: return false
        val target=DungeonListener.lastDoorOpener?.takeIf {it.name==name&&!it.isDead} ?: return false
        val room=mappedRoom(target) ?: return false
        slot=(0..8).firstOrNull {p.inventory.getItem(it).skyblockId=="INFINITE_SPIRIT_LEAP"} ?: return false
        targetName=name;targetRoom="${room.mainRoom.x}:${room.mainRoom.z}";attempted=sequence
        val here=ScanUtils.getRoomFromPos(p.position()) ?: return false
        corridor=com.github.noamm9.untitled.etherwarp.core.EtherwarpPortalPlanner.corridor("${here.mainRoom.x}:${here.mainRoom.z}",targetRoom,com.github.noamm9.untitled.etherwarp.EtherwarpDungeonGraph.capture())
        if(corridor.isEmpty())return false
        stage="Select";began=now();positionReceived=false;messageReceived=false
        status="Leaping to door opener $name"
        NoammAddons.logger.info("[Crits Blood Leap] Begin opener=$name event=$sequence targetRoom=$targetRoom")
        return true
    }
    fun tick():Result {
        val p=mc.player ?: return fail("Disconnected during Infinileap")
        val target=DungeonListener.dungeonTeammatesNoSelf.firstOrNull {it.name==targetName&&!it.isDead}
        if(target==null&&stage!="Arrival")return unavailable("Door opener is no longer a living teammate")
        if(now()-began>6000)return if(stage=="Arrival")fail("Infinileap arrival was not server-confirmed") else unavailable("Infinileap menu unavailable; resuming ordinary travel")
        when(stage) {
            "Select" -> {
                if(mc.gui.screen()!=null)return unavailable("Another menu is open")
                if(p.inventory.getItem(slot).skyblockId!="INFINITE_SPIRIT_LEAP")return unavailable("Infinileap left the hotbar")
                if(p.inventory.selectedSlot!=slot) {
                    if(!EtherwarpPacketDiagnostics.allowAction("equip door opener Infinileap",1))return Result.BUSY
                    p.inventory.selectedSlot=slot;DungeonClearCombat.syncSlot()
                }
                selectedAt=now();stage="Use"
            }
            "Use" -> {
                if(p.inventory.selectedSlot!=slot)return fail("Held item changed during Infinileap")
                if(now()-selectedAt<100)return Result.BUSY
                if(!EtherwarpPacketDiagnostics.allowAction("open door opener Infinileap",1))return Result.BUSY
                if(!DungeonClearCombat.cast(p.eyePosition.add(p.lookAngle)))return unavailable("Could not open Infinileap")
                stage="Menu"
            }
            "Menu" -> {
                if(!leapScreen())return Result.BUSY
                // Reuse Noamm's exact head-name parsing and slot mapping, independent of its render mode.
                LeapMenu.updateLeapMenu()
                val choice=LeapMenu.players.filterNotNull().firstOrNull {it.player.name==targetName&&!it.player.isDead} ?: return Result.BUSY
                if(!EtherwarpPacketDiagnostics.allowAction("select door opener and close leap menu",2))return Result.BUSY
                stage="Arrival";positionReceived=false;messageReceived=false
                GuiUtils.clickSlot(choice.slotIndex,GuiUtils.ButtonType.LEFT);p.closeContainer()
                status="Waiting for server-confirmed leap to $targetName"
            }
            "Arrival" -> {
                val room=ScanUtils.getRoomFromPos(p.position())
                val inside=room?.let {"${it.mainRoom.x}:${it.mainRoom.z}"==targetRoom}==true
                if(DoorLeapPolicy.confirmed(positionReceived,messageReceived,inside)) {
                    if(ownsScreen()) {
                        if(!EtherwarpPacketDiagnostics.allowAction("close refreshed leap menu",1))return Result.BUSY
                        p.closeContainer()
                    }
                    stage="Idle";status="Arrived by Infinileap at door opener $targetName"
                    NoammAddons.logger.info("[Crits Blood Leap] $status room=${room?.name} message=$messageReceived position=$positionReceived")
                    return Result.ARRIVED
                }
            }
        }
        return Result.BUSY
    }
    private fun unavailable(reason:String):Result {status=reason;cancel();return Result.UNAVAILABLE}
    private fun fail(reason:String):Result {status=reason;AutomationJournal.stop("blood-leap",reason,mapOf("stage" to stage,"target" to targetName,"targetRoom" to targetRoom,"positionReceived" to positionReceived,"messageReceived" to messageReceived));cancel();return Result.FAILED}
    fun cancel() {if(ownsScreen())mc.player?.closeContainer();stage="Idle"}
}
