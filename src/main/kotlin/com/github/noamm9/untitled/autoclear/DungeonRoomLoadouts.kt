package com.github.noamm9.untitled.autoclear

import com.github.noamm9.NoammAddons
import com.github.noamm9.event.EventBus
import com.github.noamm9.event.impl.*
import com.github.noamm9.init.types.ISelfInit
import com.github.noamm9.untitled.features.impl.untitled.CritLoadouts
import com.github.noamm9.untitled.etherwarp.EtherwarpPacketDiagnostics
import com.github.noamm9.utils.GuiUtils
import com.github.noamm9.utils.items.ItemUtils.lore
import com.github.noamm9.utils.items.ItemUtils.itemUUID
import com.github.noamm9.utils.items.ItemUtils.skyblockId
import com.github.noamm9.utils.dungeons.map.core.*
import net.minecraft.network.protocol.game.*

/** One shared real-menu loadout transaction. Never changes another mod's settings. */
internal object DungeonRoomLoadouts:ISelfInit {
    enum class State { IDLE, BUSY, DONE, FAILED }
    private val mc get()=NoammAddons.mc
    private var state=State.IDLE
    private var owner=""
    private var key=""
    private var requested=0
    private var knownSlot:Int?=null
    private var knownArmor:String?=null
    private var began=0L
    private var opened=false
    private var selectedAt=Long.MIN_VALUE
    private var clicked=false
    private var menuSelected=false
    private var acknowledged=-1
    private var inventory=false
    private var confirmedAt=0L
    private var confirmedArmor:String?=null
    private val armor=mutableSetOf<Int>()
    private var world:net.minecraft.client.multiplayer.ClientLevel?=null
    var status=""
        private set
    private fun now()=System.nanoTime()/1_000_000
    private fun loadoutScreen()=mc.gui.screen()?.title?.string?.let {Regex("^\\(\\d+/\\d+\\) Loadouts$").matches(DungeonClearPolicy.plain(it))}==true
    fun busy()=state==State.BUSY
    fun ownsScreen(who:String)=busy()&&owner==who&&loadoutScreen()
    private fun armorIdentity()=mc.player?.let {p->listOf(net.minecraft.world.entity.EquipmentSlot.HEAD,net.minecraft.world.entity.EquipmentSlot.CHEST,
        net.minecraft.world.entity.EquipmentSlot.LEGS,net.minecraft.world.entity.EquipmentSlot.FEET).joinToString("|"){val s=p.getItemBySlot(it);"${s.skyblockId}:${s.itemUUID}"}}
    fun markEquipped(slot:Int){knownSlot=slot;knownArmor=armorIdentity()}
    private fun known(slot:Int)=knownSlot==slot&&knownArmor==armorIdentity()
    fun needsSlot(slot:Int)=!known(slot)
    private fun hasMini(room:UniqueRoom)=room.data.type==RoomType.CHAMPION&&!DungeonClearWorld.serverClear(room)||DungeonClearWorld.scan(room,0.0).any {it.miniboss}
    private fun desired(room:UniqueRoom)=RoomLoadoutPolicy.slot(room.data.type in setOf(RoomType.NORMAL,RoomType.RARE,RoomType.CHAMPION),
        hasMini(room),CritLoadouts.autoLcm(),CritLoadouts.autoRcm(),CritLoadouts.lcm(),CritLoadouts.rcm())
    fun needsSwitch(room:UniqueRoom)=desired(room).let {it!=0&&!known(it)}
    override fun init() {
        EventBus.register<TickEvent.Start> {if(busy())pump()}
        EventBus.register<WorldChangeEvent> {cancel(owner);knownSlot=null;key=""}
        EventBus.register<ChatMessageEvent> {
            if(busy()&&clicked&&LoadoutAcknowledgement.matches(event.unformattedText,requested))acknowledged=requested
        }
        EventBus.register<MainThreadPacketReceivedEvent.Post> {
            val packet=event.packet
            if(packet is ClientboundOpenScreenPacket&&!busy()&&Regex("^\\(\\d+/\\d+\\) Loadouts$").matches(DungeonClearPolicy.plain(packet.title.string)))knownSlot=null
            if(busy()&&clicked)when(packet) {
                is ClientboundContainerSetSlotPacket -> if(packet.containerId==0&&packet.slot in 5..8)armor.add(packet.slot)
                is ClientboundSetPlayerInventoryPacket -> if(packet.slot in 36..39)armor.add(44-packet.slot)
                is ClientboundContainerSetContentPacket -> if(packet.containerId==0)inventory=true
            }
        }
    }
    fun ensure(who:String,room:UniqueRoom):State {
        if(busy()&&owner!=who){status="Another loadout switch is active";return State.FAILED}
        if(busy())return state // Finish the one in-flight request before reevaluating new room data/settings.
        val mini=hasMini(room)
        val combat=room.data.type in setOf(RoomType.NORMAL,RoomType.RARE,RoomType.CHAMPION)
        val slot=RoomLoadoutPolicy.slot(combat,mini,CritLoadouts.autoLcm(),CritLoadouts.autoRcm(),CritLoadouts.lcm(),CritLoadouts.rcm())
        if(slot==0)return State.DONE
        val nextKey="$who:${room.mainRoom.x}:${room.mainRoom.z}:$slot"
        return request(who,nextKey,slot,"${if(mini)"LCM"else"RCM"} for ${room.name}")
    }
    fun ensureSlot(who:String,slot:Int,label:String)=request(who,"$who:explicit:$slot",slot,label)
    private fun request(who:String,nextKey:String,slot:Int,label:String):State {
        require(slot in 1..9)
        if(busy()&&owner!=who){status="Another loadout switch is active";return State.FAILED}
        if(busy())return state
        if(key==nextKey&&owner==who&&(state!=State.DONE||known(slot)))return state
        if(busy()){status="Destination changed during loadout switch";return State.FAILED}
        owner=who;key=nextKey;requested=slot
        if(known(slot)){state=State.DONE;status="Loadout $slot already confirmed";return state}
        began=now();selectedAt=Long.MIN_VALUE;world=mc.level;opened=false;clicked=false;menuSelected=false;acknowledged=-1;inventory=false;confirmedAt=0;confirmedArmor=null;armor.clear()
        state=State.BUSY;status="Equipping loadout $slot: $label"
        NoammAddons.logger.info("[Crits Loadout] $status owner=$who")
        pump();return state
    }
    fun cancel(who:String) {
        if(owner!=who)return
        if(ownsScreen(who))mc.player?.closeContainer()
        state=State.IDLE;owner="";key="";world=null;armor.clear()
    }
    private fun fail(reason:String) {
        if(ownsScreen(owner))mc.player?.closeContainer()
        knownSlot=null;state=State.FAILED;status=reason;world=null
    }
    private fun pump() {
        val p=mc.player ?: return fail("Disconnected during loadout switch")
        if(mc.level!==world||!p.isAlive)return fail("World changed / died during loadout switch")
        if(LoadoutTransactionTiming.expired(now(),began,selectedAt))return fail(
            if(selectedAt==Long.MIN_VALUE)"Loadout $requested menu/click timed out before equip was sent"
            else "Loadout $requested equip sent but not confirmed; check its contents")
        if(!opened) {
            if(mc.gui.screen()!=null)return fail("Unexpected screen before room loadout switch")
            if(!EtherwarpPacketDiagnostics.allowAction("room loadout command",1))return
            p.connection.sendCommand("loadout");opened=true;return
        }
        if((clicked||menuSelected)&&loadoutScreen()) {
            if(!EtherwarpPacketDiagnostics.allowAction("room loadout refreshed menu close",1))return
            p.closeContainer()
        }
        if(!clicked&&!menuSelected) {
            if(mc.gui.screen()==null)return
            if(!loadoutScreen())return fail("Unexpected screen during room loadout switch")
            val index=listOf(14,15,16,23,24,25,32,33,34)[requested-1]
            val item=p.containerMenu.slots.getOrNull(index)?.item ?: return
            val menuState=if(item.isEmpty)LoadoutMenuState.State.UNKNOWN else LoadoutMenuState.classify(item.hoverName.string,item.lore,requested)
            if(menuState==LoadoutMenuState.State.UNKNOWN)return
            if(menuState==LoadoutMenuState.State.SELECTED) {
                if(!EtherwarpPacketDiagnostics.allowAction("room selected loadout menu close",1))return
                menuSelected=true;selectedAt=now();p.closeContainer()
                NoammAddons.logger.info("[Crits Loadout] Loadout $requested already selected in server menu; no equip click owner=$owner")
                return
            }
            if(!EtherwarpPacketDiagnostics.allowAction("room loadout equip click",1))return
            armor.clear();inventory=false;clicked=true;selectedAt=now()
            GuiUtils.clickSlot(index,GuiUtils.ButtonType.LEFT)
            NoammAddons.logger.info("[Crits Loadout] Equip click sent slot=$requested owner=$owner after ${now()-began} ms; menu closes separately")
            return
        }
        if(menuSelected||DungeonOpenerController.loadoutConfirmed(clicked,inventory,armor.containsAll(listOf(5,6,7,8)),requested,acknowledged)) {
            val identity=armorIdentity()
            if(confirmedAt==0L||identity!=confirmedArmor){confirmedAt=now();confirmedArmor=identity;return}
            if(now()-confirmedAt<100)return
            markEquipped(requested);state=State.DONE;status="Loadout $requested confirmed";world=null
            NoammAddons.logger.info("[Crits Loadout] $status owner=$owner")
        }
    }
}
