package com.github.noamm9.untitled.autoclear

import com.github.noamm9.NoammAddons
import com.github.noamm9.config.types.MapSetting
import com.github.noamm9.event.EventBus
import com.github.noamm9.event.impl.*
import com.github.noamm9.features.impl.general.SlotBinding
import com.github.noamm9.init.types.ISelfInit
import com.github.noamm9.untitled.etherwarp.EtherwarpPacketDiagnostics
import com.github.noamm9.utils.ChatUtils
import com.github.noamm9.utils.items.EtherwarpHelper
import com.github.noamm9.utils.items.ItemUtils.itemUUID
import com.github.noamm9.utils.items.ItemUtils.skyblockId
import net.minecraft.client.gui.screens.inventory.InventoryScreen
import net.minecraft.network.protocol.game.*
import net.minecraft.world.inventory.ContainerInput
import net.minecraft.world.item.ItemStack

/** Uses the existing SlotBinding mapping and a real inventory SWAP, never arbitrary slot placement. */
object InventoryTools:ISelfInit {
    enum class State { READY, BUSY, MISSING, FAILED }
    val BLADES=setOf("HYPERION","ASTRAEA","SCYLLA","VALKYRIE")
    val ETHERWARP=setOf("ASPECT_OF_THE_VOID","ASPECT_OF_THE_END","ETHERWARP_CONDUIT")
    val ICE=setOf("ICE_SPRAY_WAND","STARRED_ICE_SPRAY_WAND")
    val CLEAR=listOf(BLADES,setOf("DARK_CLAYMORE"),ETHERWARP)
    private val mc get()=NoammAddons.mc
    private var stage="Idle"
    private var owner=""
    private var wanted=emptySet<String>()
    private var source=0
    private var destination=0
    private var identity=""
    private var began=0L
    private var confirmedAt=0L
    private var swapAt=Long.MIN_VALUE
    private var acknowledgement:InventorySwapAcknowledgement?=null
    private var screen:InventoryScreen?=null
    private var continuation:(()->Unit)?=null
    private var required=emptyList<Set<String>>()
    private var batch=false
    private var batchSwaps=0
    var status="";private set
    private fun now()=System.nanoTime()/1_000_000
    fun busy()=stage !in setOf("Idle","Failed")
    fun ownsScreen()=busy()&&mc.gui.screen()===screen&&screen!=null
    private fun matches(item:ItemStack,ids:Set<String>):Boolean {
        if(item.skyblockId !in ids)return false
        if(ids==ETHERWARP)return EtherwarpHelper.getEtherwarpDistance(item)!=null
        if(ids==BLADES)return com.github.noamm9.utils.items.TeleportUtils.getInfo(item)?.type==com.github.noamm9.utils.items.TeleportUtils.WitherImpact
        return true
    }
    private fun id(item:ItemStack)=if(item.isEmpty)"<empty>" else "${net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item.item)}|${item.skyblockId}:${item.itemUUID}|${item.count}"
    override fun init() {
        EventBus.register<TickEvent.Start> {if(busy())pump()}
        EventBus.register<WorldChangeEvent> {cancel()}
        EventBus.register<MainThreadPacketReceivedEvent.Post> {
            if(stage!="Confirm")return@register
            val packet=event.packet
            val ack=acknowledgement ?: return@register
            val relevant=when(packet) {
                is ClientboundContainerSetSlotPacket -> ack.menuSlot(packet.containerId,packet.slot,id(packet.item))
                is ClientboundSetPlayerInventoryPacket -> ack.inventorySlot(packet.slot(),id(packet.contents()))
                is ClientboundContainerSetContentPacket -> if(packet.containerId()==0) {
                    var changed=false
                    packet.items().forEachIndexed {slot,item->if(ack.menuSlot(0,slot,id(item)))changed=true}
                    changed
                } else false
                else -> false
            }
            if(relevant)NoammAddons.logger.info("[Crits Inventory] Swap evidence owner=$owner packet=${packet.javaClass.simpleName} ${ack.summary()}")
        }
    }
    fun ensure(who:String,ids:Set<String>):State {
        if(AutomationServerGuard.blocked()){status=AutomationServerGuard.reason();return State.FAILED}
        val p=mc.player ?: return State.MISSING
        if((0..8).any {matches(p.inventory.getItem(it),ids)})return if(busy())State.BUSY else State.READY
        if(busy())return State.BUSY
        if(stage=="Failed"&&owner==who&&wanted==ids)return State.FAILED
        val candidates=(9..35).filter {matches(p.inventory.getItem(it),ids)}
        val setting=SlotBinding.configSettings.filterIsInstance<MapSetting<*,*>>().firstOrNull {it.name=="bindings"}
        val slot=candidates.firstOrNull {HotbarBindingPolicy.destination(it,setting?.value)>=0} ?: candidates.firstOrNull() ?: run {
            status="Missing item in current inventory snapshot: ${ids.joinToString(" / ")}"
            NoammAddons.logger.warn("[Crits Inventory] $status owner=$who slots="+(0..35).joinToString {"$it:${p.inventory.getItem(it).skyblockId}"})
            return State.MISSING
        }
        val hotbar=HotbarBindingPolicy.destination(slot,setting?.value)
        if(hotbar<0){status="${p.inventory.getItem(slot).hoverName.string} is in inventory slot $slot but has no Noamm hotbar binding";return State.MISSING}
        owner=who;wanted=ids;source=slot;destination=hotbar;identity=id(p.inventory.getItem(slot))
        began=now();swapAt=Long.MIN_VALUE;acknowledgement=null;confirmedAt=0;stage="Open";status="Moving ${p.inventory.getItem(slot).hoverName.string} to bound hotbar slot ${destination+1}"
        NoammAddons.logger.info("[Crits Inventory] $status owner=$who source=$source")
        return State.BUSY
    }
    fun supplyAll(who:String,groups:List<Set<String>>):State {
        val p=mc.player ?: return State.MISSING
        val missing=groups.firstOrNull {ids->(0..8).none {matches(p.inventory.getItem(it),ids)}} ?: return if(busy())State.BUSY else State.READY
        return ensure(who,missing)
    }
    /** Defer an initial start until all required bound tools are supplied. */
    fun beforeStart(who:String,groups:List<Set<String>>,action:()->Unit):Boolean {
        if(busy())return true
        if(stage=="Failed"&&owner==who)stage="Idle"
        if(!batch)batchSwaps=0
        val missing=groups.firstOrNull {ids->mc.player?.let {p->(0..8).none {matches(p.inventory.getItem(it),ids)}}==true} ?: run {batch=false;return false}
        when(ensure(who,missing)) {
            State.BUSY -> {
                batch=true;batchSwaps++
                if(batchSwaps>8){fail("Noamm bindings keep replacing another required tool; use distinct hotbar slots for required combat tools");return true}
                required=groups;continuation=action;mc.gui.setScreen(null);return true
            }
            State.MISSING,State.FAILED -> {ChatUtils.modMessage("[Crits Inventory] $status");return true}
            else -> return false
        }
    }
    private fun pump() {
        val p=mc.player ?: return fail("Disconnected while finding a bound tool")
        if(!p.isAlive||com.github.noamm9.utils.dungeons.DungeonListener.thePlayer?.isDead==true)return fail("Player died during inventory recovery")
        if(LoadoutTransactionTiming.expired(now(),began,swapAt))return fail(
            if(swapAt==Long.MIN_VALUE)"Bound inventory swap could not be sent before its menu/admission deadline"
            else "Bound inventory swap was not server-confirmed")
        if(stage=="Open") {
            if(mc.gui.screen()!=null)return fail("Close the current menu before recovering a tool")
            if(p.containerMenu!==p.inventoryMenu||!p.inventoryMenu.carried.isEmpty)return fail("Inventory cursor/menu is not empty")
            screen=InventoryScreen(p);mc.gui.setScreen(screen);stage="Swap";return
        }
        if(mc.gui.screen()!==screen)return fail("Inventory was closed or replaced during tool recovery")
        if(stage=="Swap") {
            if(id(p.inventory.getItem(source))!=identity)return fail("The bound inventory item changed before its swap")
            if(!EtherwarpPacketDiagnostics.allowAction("Noamm-bound inventory swap",1))return
            val mode=mc.gameMode ?: return fail("Game mode unavailable for bound inventory swap")
            acknowledgement=InventorySwapAcknowledgement(source,destination,identity,id(p.inventory.getItem(destination)))
            swapAt=now();confirmedAt=0;stage="Confirm"
            mode.handleContainerInput(p.containerMenu.containerId,source,destination,ContainerInput.SWAP,p)
            NoammAddons.logger.info("[Crits Inventory] SWAP sent owner=$owner source=$source hotbar=${destination+1} ${acknowledgement?.summary()}")
        } else if(stage=="Confirm") {
            val ack=acknowledgement ?: return fail("Inventory swap confirmation state lost")
            if(!ack.confirmed(id(p.inventory.getItem(source)),id(p.inventory.getItem(destination)))) {
                confirmedAt=0;return
            }
            if(confirmedAt==0L){confirmedAt=now();return}
            if(now()-confirmedAt<100)return
            if(!EtherwarpPacketDiagnostics.allowAction("close recovered tool inventory",1))return
            p.closeContainer();screen=null;stage="Idle"
            NoammAddons.logger.info("[Crits Inventory] Bound tool confirmed owner=$owner hotbar=${destination+1} item=$identity")
            val next=continuation;continuation=null
            if(next!=null)mc.execute {if(!beforeStart(owner,required,next))next()}
        }
    }
    private fun fail(reason:String) {
        status=reason;ChatUtils.modMessage("[Crits Inventory] $reason");AutomationJournal.stop("inventory-recovery",reason,mapOf("owner" to owner,"source" to source,"hotbar" to destination+1,"item" to identity,"stage" to stage,"swapSent" to (swapAt!=Long.MIN_VALUE),"evidence" to acknowledgement?.summary(),"liveSource" to mc.player?.inventory?.getItem(source)?.let(::id),"liveDestination" to mc.player?.inventory?.getItem(destination)?.let(::id)))
        if(ownsScreen())mc.player?.closeContainer()
        stage="Failed";screen=null;continuation=null;batch=false
        val failedOwner=owner
        mc.execute {
            if(stage=="Failed"&&owner==failedOwner) {
                com.github.noamm9.untitled.features.impl.untitled.DungeonBloodClear.recover(reason)
                com.github.noamm9.untitled.features.impl.untitled.DungeonAutoClear.stop(reason,false)
                com.github.noamm9.untitled.features.impl.untitled.DungeonBloodCamp.stop(reason,false)
                com.github.noamm9.untitled.dungeonmap.DungeonRoomTravel.stop(reason,false)
                DungeonHealthRecovery.cancel();cancel()
            }
        }
    }
    fun cancel(who:String?=null) {if(who!=null&&owner!=who)return;if(ownsScreen())mc.player?.closeContainer();stage="Idle";screen=null;continuation=null;batch=false;acknowledgement=null;swapAt=Long.MIN_VALUE;confirmedAt=0}
}
