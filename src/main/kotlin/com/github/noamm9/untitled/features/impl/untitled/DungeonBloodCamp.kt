package com.github.noamm9.untitled.features.impl.untitled

import com.github.noamm9.NoammAddons
import com.github.noamm9.config.ConfigManager
import com.github.noamm9.config.types.*
import com.github.noamm9.event.impl.*
import com.github.noamm9.event.priority.EventPriority
import com.github.noamm9.features.Feature
import com.github.noamm9.untitled.autoclear.*
import com.github.noamm9.untitled.bloodcamp.*
import com.github.noamm9.untitled.bloodcamp.BloodCampController.Phase
import com.github.noamm9.untitled.dungeonmap.DungeonRoomTravel
import com.github.noamm9.untitled.etherwarp.EtherwarpPacketDiagnostics
import com.github.noamm9.utils.*
import com.github.noamm9.utils.dungeons.DungeonListener
import com.github.noamm9.utils.dungeons.enums.DungeonClass
import com.github.noamm9.utils.dungeons.map.core.UniqueRoom
import com.github.noamm9.utils.dungeons.map.handlers.ScoreTracker
import com.github.noamm9.utils.dungeons.map.utils.ScanUtils
import com.github.noamm9.utils.items.EtherwarpHelper
import com.github.noamm9.utils.items.ItemUtils
import com.github.noamm9.utils.items.ItemUtils.skyblockId
import com.github.noamm9.utils.items.ItemUtils.lore
import com.github.noamm9.utils.items.ItemUtils.itemUUID
import com.github.noamm9.utils.location.LocationUtils
import com.github.noamm9.utils.render.world.Render3D.renderBox
import com.github.noamm9.utils.render.world.Render3D.renderString
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.core.BlockPos
import net.minecraft.world.InteractionHand
import com.github.noamm9.untitled.etherwarp.core.Geometry.Vec
import net.minecraft.network.protocol.game.*
import net.minecraft.sounds.SoundEvents
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.decoration.ArmorStand
import net.minecraft.world.entity.player.Player
import net.minecraft.world.inventory.AbstractContainerMenu
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.ClipContext
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.phys.HitResult
import net.minecraft.world.phys.Vec3
import java.awt.Color
import kotlin.math.abs

/** Separate, disabled-by-default controller. The only runtime start is the successful Blood arrival handoff. */
object DungeonBloodCamp:Feature(name="Blood Camp",description="Prepare and camp Blood after successful Clear to Blood. Requires a validated recorded profile.",toggled=false,jsonName="crits_blood_camp") {
    private val saved by TextInputSetting("Recorded Profile", "").jsonName("crits_blood_camp_profile_v1").hideIf {true}
    private val lcmProof by TextInputSetting("LCM Equipment Proof", "").jsonName("crits_blood_lcm_proof_v1").hideIf {true}
    private val beamInterval by SliderSetting("Mage Beam Interval",250,100,1000,50," ms").jsonName("crits_camp_beam_interval")
        .withDescription("Bounded client tick cadence. 250 ms matches existing room clear; the fastest server-effective interval is unverified.")
    private val limitMinutes by SliderSetting("Camp Timeout",10,2,20,1," min").jsonName("crits_camp_timeout")
    private val lowHealth by SliderSetting("Stop Below Health",35,10,80,5," %").jsonName("crits_camp_health")
    private val cancelKey by KeybindSetting("Cancel Blood Camp").jsonName("crits_camp_cancel_key")
    private val state=BloodCampController()
    private var room:UniqueRoom?=null
    private var world:ClientLevel?=null
    private var profile:BloodCampProfile?=null
    private var profileText=""
    private var status="Record and validate a Blood profile before enabling."
    private var preview=false
    private var originalPlanner=false
    private var expectedSlot=-1
    private var began=0L
    private var movement=""
    private var moveStage=0
    private var moveAt=0L
    private var sent=false
    private var sentAt=0L
    private var acknowledged=false
    private val combatCycle=com.github.noamm9.untitled.bloodcamp.CampCombatRotation()
    private var groupSeen=false
    private var groupEmptyAt=0L
    private var beamClickAwaiting=false
    private var beamClickQueuedAt=0L
    private var beamNativeAim:com.github.noamm9.untitled.etherwarp.core.Geometry.Rotation?=null
    private var beamNativeAimAt=0L
    private var mobLogAt=0L
    private var targetId:Int?=null
    private var lastBeam=0L
    private val spawnClicks=com.github.noamm9.untitled.bloodcamp.BloodSpawnClickPolicy()
    private var beamSelectedAt=0L
    private var beamSelectedSlot=-1
    private var inventoryPausedAt=0L
    private var healthPausedAt=0L
    private var healthPhaseTime=0L
    private var returnAfterHealing=false
    private var fluxTexture:String?=null
    private var fluxItemId=""
    private var existingOrbs=emptySet<Int>()
    private var phaseHealth=0f
    private var lcmSlot=0
    private var lcmSelectedAt=Long.MIN_VALUE
    private var lcmClicked=false
    private var lcmMenuSelected=false
    private var lcmAcknowledged=false
    private var lcmConfirmedAt=0L
    private var loadoutMenu:AbstractContainerMenu?=null
    private val armorPackets=mutableSetOf<Int>()
    private var inventoryReceived=false
    private var proofAtStart=""
    private var portalArrivedAt=0L
    internal var plannerAccess=false
        private set
    private fun planner(action:()->Unit) {plannerAccess=true;try {action()}finally {plannerAccess=false}}
    private val fluxIds=listOf("PLASMAFLUX_POWER_ORB","OVERFLUX_POWER_ORB","MANA_FLUX_POWER_ORB")
    private fun now()=System.nanoTime()/1_000_000
    fun running()=state.active()
    data class View(val running:Boolean,val phase:String,val status:String)
    fun view()=View(running(),state.phase().name,status)
    fun report()=message("${state.phase()}: $status")
    private fun message(text:String)=ChatUtils.modMessage("[Crits Camp] $text")
    private fun plain(text:String)=DungeonClearPolicy.plain(text)
    private fun currentRoom()=mc.player?.let {ScanUtils.getRoomFromPos(it.position())}

    override fun init() {
        NoammBloodBridge.warmMobNames()
        register<PacketEvent.Sent>(priority=EventPriority.LOWEST) {
            // Native attack input sends on the client thread; another mod's background swings do not own this burst.
            if(!mc.isSameThread)return@register
            val packet=event.packet
            val aim=beamNativeAim
            if(running()&&spawnClicks.pending()&&aim!=null&&now()-beamNativeAimAt<=250&&packet is ServerboundMovePlayerPacket&&packet.hasRotation()&&
                kotlin.math.abs(net.minecraft.util.Mth.wrapDegrees(packet.getYRot(0f)-aim.yaw()))<.001f&&kotlin.math.abs(packet.getXRot(0f)-aim.pitch())<.001f) {
                EtherwarpPacketDiagnostics.claimNative(packet,"addon/DungeonBloodCamp.nativeBeamAim");beamNativeAim=null
            }
            if(beamClickAwaiting&&running()&&now()-beamClickQueuedAt<=500&&mc.player?.mainHandItem?.skyblockId=="DARK_CLAYMORE"&&
                (packet is ServerboundSwingPacket||packet is ServerboundInteractPacket||packet is ServerboundPlayerActionPacket))
                EtherwarpPacketDiagnostics.claimNative(packet,"addon/DungeonBloodCamp.nativeBeamClick")
            if(beamClickAwaiting&&running()&&state.phase()==Phase.INITIAL&&event.packet is ServerboundSwingPacket&&mc.player?.mainHandItem?.skyblockId=="DARK_CLAYMORE") {
                beamClickAwaiting=false
                if(combatCycle.shot())NoammAddons.logger.info("[Crits Camp] Combat point ${combatCycle.point()} beam dispatched ${combatCycle.shots()}/2")
            }
        }
        register<TickEvent.End> {if(running()){if(cancelKey.isPressed())stop()else tick()}}
        register<WorldChangeEvent> {
            val entry=state.canConfirmEntry(mc.connection!=null&&mc.level!=null&&mc.level!==world)
            stop(if(entry)"World transition during portal entry; Blood Camp finished" else "World changed / disconnected",false,entry);preview=false
        }
        register<MainThreadPacketReceivedEvent.Post>(priority=EventPriority.LOWEST,receiveCancelled=true) {
            if(!running())return@register
            val packet=event.packet
            if(state.phase()==Phase.LOADOUT && lcmClicked) {
                if(packet is ClientboundContainerSetSlotPacket && packet.containerId==0 && packet.slot in 5..8)armorPackets.add(packet.slot)
                if(packet is ClientboundSetPlayerInventoryPacket && packet.slot in 36..39)armorPackets.add(44-packet.slot)
                if(packet is ClientboundContainerSetContentPacket && packet.containerId==0)inventoryReceived=true
            }
            if(state.phase()==Phase.RAGNAROK&&sent&&mc.player?.mainHandItem?.skyblockId=="RAGNAROCK_AXE"&&packet is ClientboundSoundPacket) {
                val wolf=SoundEvents.WOLF_SOUNDS.values.any {it.adultSounds.deathSound.value().location==packet.sound.value().location}
                val nearby=mc.player!!.position().distanceTo(Vec3(packet.x,packet.y,packet.z))<=3
                if(wolf&&nearby&&abs(packet.pitch-1.4920635f)<.00001f&&now()-sentAt in 2500..5000)acknowledged=true
            }
            val text=when(packet) {
                is ClientboundSetActionBarTextPacket -> packet.text.string
                is ClientboundSystemChatPacket -> if(packet.overlay())packet.content.string else null
                else -> null
            }
            if(text!=null&&sent) {
                val value=plain(text)
                if(state.phase()==Phase.FLUX&&CampWandPolicy.acknowledged(value,"Deploy"))acknowledged=true
                if(value.contains("NOT ENOUGH",true))stop("Server rejected ability: $value")
            }
        }
        register<ChatMessageEvent> {
            if(!running())return@register
            val text=event.unformattedText
            if(state.phase()==Phase.LOADOUT&&lcmClicked&&LoadoutAcknowledgement.matches(text,lcmSlot))lcmAcknowledged=true
            if(state.phase()==Phase.RAGNAROK&&Regex("Ragnarock was cancelled due to (?:being hit|taking damage)!").matches(text))stop(text)
            if(sent && (text.contains("not enough soulflow",true)||text.contains("not enough mana",true)||text.contains("on cooldown",true)))stop("Server rejected action: $text")
        }
        register<RenderWorldEvent> {
            if(!preview)return@register
            val r=currentRoom() ?: return@register
            if(BloodCampProfile.frameError(r)!=null)return@register
            val p=BloodCampProfile.parse(saved.value) ?: return@register
            if(p.layout!=BloodCampProfile.layout(r))return@register
            p.points.forEach {(name,m)->
                if(!BloodCampProfile.active(name))return@forEach
                if(m.frameVersion!=2)return@forEach
                val color=when {name=="portal-entry"->Color.MAGENTA;name in BloodCampProfile.standing->Color.GREEN;else->Color.CYAN}
                val pos=p.world(m.point,r)
                event.ctx.renderBox(pos.x-.1,pos.y,pos.z-.1,.2,.2,color,fill=false)
                event.ctx.renderString(name,pos.add(0.0,.3,0.0),color,.8f)
            }
        }
    }
    override fun onEnable(){super.onEnable();if(DungeonClearAll.enabled)DungeonClearAll.toggle()}
    override fun onDisable(){super.onDisable();stop("Blood Camp disabled",false);preview=false}

    /** Called only after Clear to Blood has stopped/released its child controllers on actual Blood arrival. */
    fun onBloodArrival() {
        if(com.github.noamm9.untitled.autoclear.AutomationServerGuard.blocked())return message(com.github.noamm9.untitled.autoclear.AutomationServerGuard.reason())
        if(!enabled||DungeonClearAll.enabled||DungeonBloodClear.allRoomsMode())return
        val r=currentRoom()
        BloodCampProfile.frameError(r)?.let {return message(it)}
        val data=BloodCampProfile.parse(saved.value) ?: return message("Blood Camp blocked: profile missing/invalid. /crit camp record <point> then validate.")
        val errors=data.errors(r!!)
        if(errors.isNotEmpty())return message("Blood Camp blocked: ${errors.joinToString("; ")}")
        if(lcmProof.value.isBlank())return message("Capture the intended LCM armor first: manually equip LCM, then /crit camp lcm-proof.")
        if(!NoammBloodBridge.available())return message("Pinned Noamm blood timer/skull fields unavailable; stopped.")
        if(NoammBloodBridge.triggerbotActive())return message("Disable Noamm Blood Mobs Triggerbot before using automatic Blood Camp.")
        if(DungeonListener.thePlayer?.clazz!=DungeonClass.Mage)return message("Noamm must identify your dungeon class as Mage.")
        if(DungeonBloodClear.view().running||DungeonAutoClear.view().running||DungeonRoomTravel.running()||EtherwarpPathFinder.menuState().running)return message("Another movement/combat controller still owns the run.")
        if(DungeonListener.watcherClearTime!=null)return message("Watcher is already complete; preparation is no longer applicable.")
        val remaining=NoammBloodBridge.remaining() ?: return message("Noamm Blood-open timer is unavailable; no sequence started.")
        if(remaining<BloodCampController.RAGNAROK_TRIGGER_TICKS)return message("Blood Camp started too late for the six-second Ragnarock trigger; stopped.")
        room=r;world=mc.level;profile=data;profileText=saved.value;began=now()
        originalPlanner=EtherwarpPathFinder.enabled
        if(!EtherwarpPathFinder.enabled)EtherwarpPathFinder.toggle()
        expectedSlot=mc.player!!.inventory.selectedSlot
        state.start(now());resetPhase();status="Traveling behind pillar"
        lcmSlot=CritLoadouts.lcm();proofAtStart=lcmProof.value;portalArrivedAt=0
        spawnClicks.reset()
        lastBeam = 0
        targetId = null
        EtherwarpPacketDiagnostics.begin("blood-camp");message(status)
    }
    fun stop(reason:String="Blood Camp canceled",notify:Boolean=true,success:Boolean=false) {
        spawnClicks.reset()
        InventoryTools.cancel("camp-tools")
        DungeonHealthRecovery.cancel("blood-camp")
        if(!running())return
        com.github.noamm9.untitled.autoclear.AutomationJournal.stop("blood-camp",reason,mapOf("phase" to state.phase().name,"status" to status,"success" to success,"sent" to sent,"acknowledged" to acknowledged,"combatPoint" to combatCycle.point(),"beams" to combatCycle.shots()))
        if(beamClickAwaiting&&com.github.noamm9.untitled.autoclear.AutomationServerGuard.blocked()) {
            // Remove only this camp's queued native click, preserving any additional user clicks.
            val key=mc.options.keyAttack as com.github.noamm9.mixin.IKeyMapping
            key.setClickCount((key.getClickCount()-1).coerceAtLeast(0))
        }
        beamClickAwaiting=false;DungeonClearCombat.releaseBeam()
        val wasLoadout=state.phase()==Phase.LOADOUT
        state.stop(success,now())
        EtherwarpPathFinder.clear(false)
        if(!originalPlanner&&EtherwarpPathFinder.enabled)EtherwarpPathFinder.toggle()
        // No held movement/use/attack keys are synthesized by camp. The confirmed runner releases its own sneak.
        if(wasLoadout&&sent&&loadoutScreen())mc.player?.closeContainer()
        loadoutMenu=null;room=null;world=null;profile=null;movement="";targetId=null
        armorPackets.clear()
        status = reason
        // A SkyBlock loadout changes armor/pet/power. Never restore the pre-loadout hotbar index over it.
        EtherwarpPacketDiagnostics.end("blood-camp")
        if(notify)message(reason)
    }
    private fun resetPhase(){beamNativeAim=null;spawnClicks.cancelPending();beamClickAwaiting=false;sent=false;sentAt=0;acknowledged=false;movement="";moveStage=0;healthPhaseTime=0}
    private fun advance(){val phase=state.phase();if(state.acknowledge(phase,now())){resetPhase();if(state.phase()==Phase.INITIAL){combatCycle.reset();groupSeen=false;groupEmptyAt=0};NoammAddons.logger.info("[Crits Camp] $phase -> ${state.phase()}")}}
    private fun equip(slot:Int) {
        val p=mc.player ?: return
        if(p.inventory.selectedSlot!=slot){p.inventory.selectedSlot=slot;DungeonClearCombat.syncSlot()}
        expectedSlot=slot
    }
    private fun find(id:String)=(0..8).firstOrNull {mc.player!!.inventory.getItem(it).skyblockId==id}
    private fun supply(ids:Set<String>):Boolean {
        val result=InventoryTools.ensure("camp-tools",ids)
        if(result==InventoryTools.State.READY)return true
        status=InventoryTools.status
        if(result!=InventoryTools.State.BUSY)stop(status)
        return false
    }
    fun pauseForHealthRecovery() {
        if(!running())return
        healthPausedAt=now();moveStage=0;movement=""
    }
    fun resumeAfterHealthRecovery() {
        if(healthPausedAt==0L)return
        val duration=now()-healthPausedAt;healthPausedAt=0;began+=duration;healthPhaseTime+=duration
        expectedSlot=mc.player?.inventory?.selectedSlot ?: expectedSlot
        returnAfterHealing=state.phase() in setOf(Phase.INITIAL,Phase.WAVES)
    }
    private fun tick() {
        val p=mc.player ?: return stop("Disconnected",false)
        if(mc.level!==world)return stop("World changed",false)
        if(InventoryTools.busy()){if(inventoryPausedAt==0L)inventoryPausedAt=now();status=InventoryTools.status;return}
        if(inventoryPausedAt>0){
            val duration=now()-inventoryPausedAt;inventoryPausedAt=0;began+=duration;healthPhaseTime+=duration
            if(sentAt>0)sentAt+=duration
        }
        if(LocationUtils.inBoss) {
            val entry=state.canConfirmEntry(mc.connection!=null)
            return stop(if(entry)"Boss entry confirmed; Blood Camp finished" else "Unexpected boss transition before portal entry",true,entry)
        }
        if(!LocationUtils.inDungeon||DungeonListener.dungeonEnded)return stop("Left active dungeon")
        if(!p.isAlive||DungeonListener.thePlayer?.isDead==true)return stop("Player died during Blood Camp")
        if(state.phase() in setOf(Phase.INITIAL,Phase.WAVES,Phase.PORTAL_WAIT)||DungeonHealthRecovery.active()) {
            when(DungeonHealthRecovery.handle("blood-camp",lowHealth.value.toDouble())) {
                DungeonHealthRecovery.Result.BUSY -> {status=DungeonHealthRecovery.status;return}
                DungeonHealthRecovery.Result.FAILED -> return stop(DungeonHealthRecovery.status)
                else -> Unit
            }
        } else if(p.maxHealth>0&&p.health/p.maxHealth*100<lowHealth.value)return stop("Low health during timed Blood preparation; safe continuation is unavailable")
        if(!EtherwarpPathFinder.enabled)return stop("Etherwarp planner disabled")
        if(NoammBloodBridge.triggerbotActive())return stop("Noamm blood triggerbot enabled; competing attack ownership")
        if(DungeonBloodClear.view().running||DungeonAutoClear.view().running||DungeonRoomTravel.running())return stop("Another controller requested movement/combat")
        if(now()-began>limitMinutes.value*60_000L)return stop("Blood Camp timeout")
        if(saved.value!=profileText||lcmProof.value!=proofAtStart||CritLoadouts.lcm()!=lcmSlot)return stop("Profile/loadout settings changed; restart the run")
        val r=room ?: return stop("Room lost")
        if(currentRoom()!==r||BloodCampProfile.frameError(r)!=null)return stop("Blood room origin/identity changed")
        if(profile!!.errors(r).isNotEmpty())return stop("Recorded room geometry changed; /crit camp validate")
        if(mc.options.keyUp.isDown||mc.options.keyDown.isDown||mc.options.keyLeft.isDown||mc.options.keyRight.isDown||mc.options.keyJump.isDown||mc.options.keyAttack.isDown||mc.options.keyUse.isDown)return stop("Manual input; Blood Camp stopped")
        if(mc.gui.screen()!=null&&state.phase()!=Phase.LOADOUT)return stop("Screen opened; Blood Camp stopped")
        if(moveStage==0&&state.phase()!=Phase.LOADOUT&&p.inventory.selectedSlot!=expectedSlot)return stop("Manual hotbar change; Blood Camp stopped")
        if(state.phase()==Phase.RAGNAROK&&sent&&p.health<phaseHealth)return stop("Damage during Ragnarock channel; stopped")
        // A partial preparation must not replay after its opportunity has passed.
        if(state.phase() in setOf(Phase.LOADOUT,Phase.FLUX,Phase.RAGNAROK)) {
            val left=NoammBloodBridge.remaining() ?: return stop("Noamm timer invalid during preparation")
            if(left<0)return stop("Preparation missed Noamm kill time; stopped")
        }
        if(returnAfterHealing&&state.phase() in setOf(Phase.INITIAL,Phase.WAVES)) {
            if(!move(if(state.phase()==Phase.INITIAL)"combat-${combatCycle.point()}" else "portal-wait"))return
            if(state.phase()==Phase.INITIAL)combatCycle.reposition()
            returnAfterHealing=false;moveStage=0;movement="";expectedSlot=p.inventory.selectedSlot
        }
        val elapsed=now()-state.entered()-healthPhaseTime
        when(state.phase()) {
            Phase.PILLAR -> {if(move("pillar"))advance()}
            Phase.TIMER -> {
                val left=NoammBloodBridge.remaining()
                status="Flux deployed; waiting for Ragnarock at 6.0s: ${left?.let {"%.1f".format(it/20.0)} ?: "unknown"}s"
                when(state.timer(left)) {
                    BloodCampController.TimerAction.PREPARE->advance()
                    BloodCampController.TimerAction.INVALID->stop("Noamm blood timer invalid or reset")
                    BloodCampController.TimerAction.LATE->stop("Arrived too late to finish preparation")
                    else->if(left!=null&&left>BloodCampController.RAGNAROK_TRIGGER_TICKS) {
                        // Keep the old tool prefetch, but do it after the early orb is deployed.
                        val missing=listOf("RAGNAROCK_AXE","DARK_CLAYMORE").firstOrNull {find(it)==null}
                        if(missing!=null)supply(setOf(missing))
                        else if((0..8).none {EtherwarpHelper.getEtherwarpDistance(p.inventory.getItem(it))!=null})supply(InventoryTools.ETHERWARP)
                    }
                }
            }
            Phase.LOADOUT -> loadout()
            Phase.FLUX -> {
                if(!sent) {
                    if(!supply(fluxIds.toSet()))return
                    val slot=fluxIds.firstNotNullOfOrNull {find(it)} ?: return stop("Put Plasmaflux, Overflux or Mana Flux in the hotbar")
                    val item=p.inventory.getItem(slot)
                    fluxTexture=ItemUtils.getSkullTexture(item)
                    fluxItemId=item.skyblockId
                    existingOrbs=mc.level!!.entitiesForRendering().map {it.id}.toSet()
                    if(use(slot,p.eyePosition.add(0.0,-3.0,0.0),false))status="Flux requested; confirming deployed orb"
                } else {
                    val orb=mc.level!!.entitiesForRendering().filterIsInstance<ArmorStand>().any {it.id !in existingOrbs&&it.position().distanceTo(p.position())<5&&fluxTexture!=null&&ItemUtils.getSkullTexture(it.getItemBySlot(EquipmentSlot.HEAD))==fluxTexture}
                    val nearby=mc.level!!.entitiesForRendering().filterIsInstance<ArmorStand>()
                        .filter {it.position().distanceTo(p.position())<=5}
                    val named=nearby.any {FluxDeploymentPolicy.activeLabel(it.customName?.string,fluxItemId,it.position().distanceTo(p.position()))}
                    if(FluxDeploymentPolicy.confirmed(named,orb,acknowledged)) {
                        NoammAddons.logger.info("[Crits Camp] Flux confirmed item=$fluxItemId countdown=$named freshTexture=$orb manaAck=$acknowledged elapsed=${now()-sentAt}ms")
                        advance()
                    } else if(FluxDeploymentPolicy.timedOut(now(),sentAt)) {
                        NoammAddons.logger.warn("[Crits Camp] Flux unconfirmed item=$fluxItemId freshTexture=$orb manaAck=$acknowledged nearbyLabels=${nearby.mapNotNull {it.customName?.string}.map(::plain)}")
                        stop("Flux deployment unconfirmed; no repeat sent")
                    }
                }
            }
            Phase.RAGNAROK -> {
                if(!sent) {
                    if((NoammBloodBridge.remaining() ?: 0)<65)return stop("Insufficient time for Ragnarock channel after loadout/flux")
                    if(!supply(setOf("RAGNAROCK_AXE")))return
                    val slot=find("RAGNAROCK_AXE") ?: return stop("Ragnarock missing from hotbar")
                    if(use(slot,p.eyePosition.add(p.lookAngle),false)){phaseHealth=p.health;status="Holding Ragnarock until server buff sound"}
                } else if(acknowledged)advance()else if(now()-sentAt>5000)stop("No Ragnarock buff confirmation; stopped without retry")
            }
            Phase.INITIAL -> fightFromRecordedPoints()
            Phase.PORTAL_WAIT -> {if(move("portal-wait"))advance()}
            Phase.WAVES -> {
                val mobs=enemies()
                if(mobs.isNotEmpty()) {
                    if(state.resumeGroup(now())){resetPhase();combatCycle.reset();groupSeen=true;groupEmptyAt=0}
                } else {
                    state.encounter(false,false,DungeonListener.watcherClearTime!=null,now())
                    if(state.phase()==Phase.SCORE){resetPhase();return}
                    status="At portal-wait; waiting for the next live Blood mobs"
                }
            }
            Phase.SCORE -> {
                val floor=LocationUtils.dungeonFloor
                val score=ScoreTracker.score.takeIf {DungeonListener.dungeonStarted&&it>0}
                val threshold=BloodCampController.threshold(floor)
                val ready=portalReady()
                status=when {threshold<0->"Waiting for verified F1–F7 / M1–M7 floor";score==null->"Waiting for Noamm score";!ready->"Waiting for portal blocks/readiness";else->"Score $score / $threshold; Watcher complete"}
                if(state.portal(DungeonListener.watcherClearTime!=null,floor,score,ready,now()))resetPhase()
            }
            Phase.ENTER -> {
                if(!portalReady())return stop("Portal lost readiness before entry")
                if(move("portal-entry",true)) {
                    status="Portal destination reached; waiting for boss/world transition"
                    if(portalArrivedAt==0L)portalArrivedAt=now()
                    if(now()-portalArrivedAt>5000)stop("Portal entry did not transition; no repeat entry requested")
                }
            }
            else->Unit
        }
    }
    private fun move(name:String,single:Boolean=false):Boolean {
        val p=mc.player ?: return false;val r=room ?: return false;val data=profile ?: return false
        if(movement.isEmpty()) {movement=name;moveAt=now();moveStage=1}
        val desired=data.feet(name,r)
        fun arrived()=abs(p.x-desired.x)<=.4&&abs(p.z-desired.z)<=.4&&abs(p.y-desired.y)<=.25
        if(moveStage==4)return arrived()
        if(now()-moveAt>20000){stop("$name travel timed out");return false}
        if(moveStage==1) {
            if(arrived()) {if(single){stop("Already at $name; cannot confirm the required one-hop entry");return false};moveStage=4;return true}
            val slot=(0..8).firstOrNull {EtherwarpHelper.getEtherwarpDistance(p.inventory.getItem(it))!=null} ?: run {supply(InventoryTools.ETHERWARP);return false}
            if(p.inventory.selectedSlot!=slot&&!EtherwarpPacketDiagnostics.allowAction("equip Blood movement item",1))return false
            equip(slot)
            val goal=data.support(name,r)
            EtherwarpPathFinder.requestRoomTerrain(listOf(p.blockPosition(),goal))
            val error=data.plannerError(name,r)
            if(error!=null){status="Validating $name: $error";return false}
            planner {EtherwarpPathFinder.setTarget(goal,false);EtherwarpPathFinder.calculate(forPacketRun=true)};moveStage=2
        } else if(moveStage==2) {
            val plan=EtherwarpPathFinder.menuState()
            if(plan.planning)return false
            val route=plan.route ?: run {stop("$name path failed: ${plan.status}");return false}
            if(route.steps().isEmpty()){if(arrived()){moveStage=4;return true};stop("$name has no usable path");return false}
            if(single&&route.steps().size!=1){stop("$name requires exactly one validated Etherwarp; planner found ${route.steps().size}");return false}
            if(route.steps().any {ScanUtils.getRoomFromPos(Vec3(it.landing().x(),it.landing().y(),it.landing().z()))!==r}){stop("$name route leaves Blood");return false}
            if(!EtherwarpPathFinder.routeTerrainReady())return false
            planner {EtherwarpPathFinder.runAutomaticRoute(allowRecovery=!single)}
            if(!EtherwarpPathFinder.menuState().running){stop("$name travel refused: ${EtherwarpPathFinder.menuState().status}");return false}
            if(name=="portal-entry")state.requestEntry()
            moveStage=3
        } else if(moveStage==3) {
            val plan=EtherwarpPathFinder.menuState()
            if(plan.running)return false
            if(plan.route==null||plan.step<plan.route.steps().size||!arrived()){stop("$name arrival unconfirmed: ${plan.status}");return false}
            EtherwarpPathFinder.clear(false);expectedSlot=p.inventory.selectedSlot;moveStage=4;return true
        }
        status="Travel to $name; waiting for confirmed arrival";return false
    }
    private fun loadoutScreen()=mc.gui.screen()?.title?.string?.let {Regex("^\\(\\d+/\\d+\\) Loadouts$").matches(plain(it))}==true
    private fun loadout() {
        val p=mc.player ?: return
        if(!sent) {
            if(!EtherwarpPacketDiagnostics.allowMenuAfterTeleport("blood loadout",1))return
            p.connection.sendCommand("loadout");sent=true;sentAt=now();lcmSelectedAt=Long.MIN_VALUE;lcmClicked=false;lcmMenuSelected=false;lcmAcknowledged=false;lcmConfirmedAt=0;loadoutMenu=null
            armorPackets.clear();inventoryReceived=false;status="Opening /loadout for LCM slot $lcmSlot";return
        }
        if(com.github.noamm9.untitled.autoclear.LoadoutTransactionTiming.expired(now(),sentAt,lcmSelectedAt))return stop(
            if(lcmSelectedAt==Long.MIN_VALUE)"LCM loadout menu/click timed out before equip was sent"
            else if(lcmAcknowledged||lcmMenuSelected)"Server selected LCM slot $lcmSlot, but saved armor proof differs; equip intended LCM and /crit camp lcm-proof"
            else "LCM equip click sent but not confirmed; check /loadout slot $lcmSlot")
        if((lcmClicked||lcmMenuSelected)&&loadoutScreen()) {
            if(!EtherwarpPacketDiagnostics.allowAction("blood loadout refreshed menu close",1))return
            p.closeContainer();loadoutMenu=null;lcmConfirmedAt=0
        }

        if(!lcmClicked&&!lcmMenuSelected) {
            val screen=mc.gui.screen() ?: return
            if(!Regex("^\\(\\d+/\\d+\\) Loadouts$").matches(plain(screen.title.string)))return stop("Unexpected screen while opening loadouts")
            val menu=p.containerMenu
            loadoutMenu=menu
            val slot=listOf(14,15,16,23,24,25,32,33,34)[lcmSlot-1]
            val item=menu.slots.getOrNull(slot)?.item ?: return
            val menuState=if(item.isEmpty)LoadoutMenuState.State.UNKNOWN else LoadoutMenuState.classify(item.hoverName.string,item.lore,lcmSlot)
            if(menuState==LoadoutMenuState.State.UNKNOWN){status="Waiting for populated loadout slot $lcmSlot";return}
            if(menuState==LoadoutMenuState.State.SELECTED) {
                if(!EtherwarpPacketDiagnostics.allowAction("blood selected loadout menu close",1))return
                lcmMenuSelected=true;lcmSelectedAt=now();p.closeContainer();loadoutMenu=null
                NoammAddons.logger.info("[Crits Camp] LCM slot $lcmSlot already selected in server menu; checking saved armor proof without equip click")
                return
            }
            if(!EtherwarpPacketDiagnostics.allowAction("blood loadout equip click",1)){status="Waiting for LCM equip-click budget";return}
            loadoutMenu=menu
            // Same slot map, equipability test and underlying vanilla click as Noamm LoadoutKeybinds.click.
            lcmClicked=true;lcmSelectedAt=now();GuiUtils.clickSlot(slot,GuiUtils.ButtonType.LEFT)
            status="LCM equip clicked; waiting for menu-close budget and armor confirmation"
            NoammAddons.logger.info("[Crits Camp] LCM slot $lcmSlot equip click sent after ${now()-sentAt} ms; menu close is a separate admitted action")
        } else if((lcmMenuSelected||lcmAcknowledged||inventoryReceived||armorPackets.containsAll(listOf(5,6,7,8)))&&armorProof()==proofAtStart) {
            // Keep ownership through one short UI-settlement window so a server menu refresh is closed too.
            if(lcmConfirmedAt==0L){lcmConfirmedAt=now();return}
            if(now()-lcmConfirmedAt<100)return
            DungeonRoomLoadouts.markEquipped(lcmSlot)
            if(p.containerMenu===loadoutMenu)p.closeContainer()
            loadoutMenu=null;expectedSlot=p.inventory.selectedSlot
            // Deploy flux immediately after armor confirmation; each later phase supplies its own tools.
            advance()
        }
    }
    private fun armorProof():String = listOf(EquipmentSlot.HEAD,EquipmentSlot.CHEST,EquipmentSlot.LEGS,EquipmentSlot.FEET).joinToString("|") {
        val item=mc.player!!.getItemBySlot(it)
        // Presentation lore changes with dungeon scaling/blessings; identity must survive those refreshes.
        "${item.skyblockId}:${item.itemUUID}"
    }
    private fun phaseElapsed()=now()-state.entered()-healthPhaseTime
    private fun use(slot:Int,point:Vec3,left:Boolean):Boolean {
        val p=mc.player ?: return false;val item=p.inventory.getItem(slot)
        if(p.inventory.selectedSlot!=slot) {
            if(!EtherwarpPacketDiagnostics.allowAction("equip Blood ability item",1))return false
            equip(slot);return false
        }
        if(p.cooldowns.isOnCooldown(item)) {
            status="Waiting for ${item.hoverName.string} cooldown";if(phaseElapsed()>1500)stop("Ability is still on cooldown");return false
        }
        val lore=item.lore.map(::plain)
        val ability=if(left)lore.takeWhile {!it.contains("Cells Alignment")}else lore
        val manaLine=ability.firstOrNull {it.contains("Mana Cost:")}
        val mana=manaLine?.substringAfter("Mana Cost:")?.let {line->
            val number=Regex("[\\d,.]+").find(line)?.value?.replace(",","")?.toDoubleOrNull()
            if(number==null)null else if('%' in line)ActionBarParser.maxMana*number/100.0 else number
        } ?: run {stop("Unable to read actual mana requirement for ${item.hoverName.string}");return false}
        if(ActionBarParser.maxMana<=0||ActionBarParser.currentMana+ActionBarParser.overflowMana<mana){status="Waiting for mana (${mana.toInt()} required)";if(phaseElapsed()>1500)stop("Insufficient / unknown mana for ${item.hoverName.string}");return false}
        val vitality=ability.firstNotNullOfOrNull {line->if(line.contains("Vitality Cost:"))Regex("[\\d,]+").find(line.substringAfter("Vitality Cost:"))?.value?.replace(",","")?.toIntOrNull() else null}
        if(vitality!=null&&(!ActionBarParser.isVitalityShown||ActionBarParser.currentVitality<vitality)){stop("Insufficient / unknown vitality for flux ($vitality required)");return false}
        val cost=(if(left)3 else 1)+(if(p.inventory.selectedSlot!=slot)1 else 0)
        if(!EtherwarpPacketDiagnostics.allowAction("blood ability",cost,kind=if(left)com.github.noamm9.untitled.etherwarp.core.ActionTickPolicy.Group.LEFT_CLICK else com.github.noamm9.untitled.etherwarp.core.ActionTickPolicy.Group.RIGHT_CLICK))return false
        equip(slot)
        if(left)DungeonClearCombat.beam(point)else if(!DungeonClearCombat.cast(point)){stop("Ability packet sender unavailable");return false}
        sent=true;sentAt=now();acknowledged=false
        NoammAddons.logger.info("[Crits Camp] ${state.phase()} requested item=${item.skyblockId} slot=${p.inventory.selectedSlot+1} eye=${p.eyePosition} aim=$point distance=${p.eyePosition.distanceTo(point)}; awaiting evidence without blocking combat indefinitely")
        return true
    }
    private fun enemies():List<LivingEntity> {
        NoammBloodBridge.warmMobNames()
        val r=room ?: return emptyList()
        val skulls=NoammBloodBridge.skulls(false);val watcher=NoammBloodBridge.skulls(true)
        val names=NoammBloodBridge.mobNames()
        val targets=mc.level?.entitiesForRendering()?.filterIsInstance<LivingEntity>()?.filter {entity->
            if(ScanUtils.getRoomFromPos(entity.position())!==r)return@filter false
            val skin=ItemUtils.getSkullTexture(entity.getItemBySlot(EquipmentSlot.HEAD))
            val name=plain(entity.name.string).trim()
            val profile=mc.connection?.getPlayerInfo(entity.uuid)?.profile?.name ?: name
            val teammate=entity is Player&&DungeonListener.dungeonTeammates.any {it.entity===entity||it.name==profile}
            BloodMobPolicy.target(entity.isAlive&&entity.health>0&&!entity.isRemoved,entity is ArmorStand,entity===mc.player,teammate,
                skin in watcher||name=="The Watcher"||profile=="The Watcher",entity is Player,
                name in names||profile in names,entity is net.minecraft.world.entity.monster.Enemy,skin in skulls)
        }.orEmpty()
        if(now()-mobLogAt>=1000) {
            mobLogAt=now()
            NoammAddons.logger.info("[Crits Camp Targets] phase=${state.phase()} liveNames=${names.size} candidates=${targets.map {"${it.id}:${it.javaClass.simpleName}:${it.name.string}"}}")
        }
        return targets
    }

    private fun fightFromRecordedPoints() {
        val p=mc.player ?: return
        val r=room ?: return
        val data=profile ?: return
        val mobs=enemies()
        if(mobs.isNotEmpty()){groupSeen=true;groupEmptyAt=0}
        else if(groupSeen||DungeonListener.watcherClearTime!=null) {
            if(groupEmptyAt==0L)groupEmptyAt=now()
            val movementState=EtherwarpPathFinder.menuState()
            if(now()-groupEmptyAt>=500&&!movementState.running&&!movementState.planning){advance();return}
        }
        if(beamClickAwaiting&&now()-beamClickQueuedAt>500)beamClickAwaiting=false // No swing dispatched: retry, never count a fake shot.
        if(combatCycle.landed()&&p.position().distanceTo(data.feet("combat-${combatCycle.point()}",r))>1&&!spawnClicks.pending()&&!beamClickAwaiting) {
            combatCycle.reposition();moveStage=0;movement=""
        }
        if(!combatCycle.landed()) {
            status="Travel to combat-${combatCycle.point()}"
            if(move("combat-${combatCycle.point()}")){combatCycle.arrived();moveStage=0;movement=""}
            return
        }
        if(mobs.isEmpty()){status="Combat point ${combatCycle.point()}: waiting for live Blood mobs";return}
        fun visibleFrom(feet:Vec3,mob:LivingEntity):Boolean {
            val eye=feet.add(0.0,p.eyeHeight.toDouble(),0.0);val aim=DungeonClearWorld.aimPoint(mob)
            return eye.distanceTo(aim)<=15&&DungeonClearWorld.visible(eye,aim)
        }
        val visible=mobs.filter {visibleFrom(p.position(),it)}
        if(combatCycle.needsNext()||visible.isEmpty()) {
            if(spawnClicks.pending()||beamClickAwaiting)return
            val stops=BloodCampProfile.combatNames.filter {it in data.points}.map {name->
                val feet=data.feet(name,r)
                com.github.noamm9.untitled.bloodcamp.CampCombatRotation.Stop(name.substringAfter('-').toInt(),com.github.noamm9.untitled.bloodcamp.BloodCampController.Point(feet.x,feet.y,feet.z))
            }
            val usable=stops.filter {stop->val q=stop.feet();mobs.any {visibleFrom(Vec3(q.x(),q.y(),q.z()),it)}}
            val mobPoints=mobs.map {com.github.noamm9.untitled.bloodcamp.BloodCampController.Point(it.x,it.y,it.z)}
            var next=com.github.noamm9.untitled.bloodcamp.CampCombatRotation.farthest(usable,mobPoints,combatCycle.point())
            if(next<0)next=com.github.noamm9.untitled.bloodcamp.CampCombatRotation.farthest(stops,mobPoints,combatCycle.point())
            if(next<0)return stop("Record at least two different combat points")
            combatCycle.choose(next);moveStage=0;movement="";status="Reposition to combat-$next, farthest from nearest mob"
            return
        }
        status="Combat point ${combatCycle.point()}: ${combatCycle.shots()}/2 beams"
        attack(visible)
    }
    private fun attack(mobs:List<LivingEntity>) {
        val p=mc.player ?: return
        fun valid(e:LivingEntity)=p.eyePosition.distanceTo(DungeonClearWorld.aimPoint(e))<=15&&DungeonClearWorld.visible(p.eyePosition,DungeonClearWorld.aimPoint(e))
        val target=mobs.firstOrNull {it.id==targetId&&valid(it)} ?: mobs.filter(::valid).minByOrNull {it.distanceToSqr(p)} ?: run {targetId=null;return}
        targetId=target.id
        if(now()-lastBeam<beamInterval.value)return
        if(!supply(setOf("DARK_CLAYMORE")))return
        val slot=find("DARK_CLAYMORE") ?: return
        if(p.inventory.selectedSlot!=slot) {
            if(!EtherwarpPacketDiagnostics.allowAction("equip Blood LCM weapon",1))return
            equip(slot);beamSelectedSlot=slot;beamSelectedAt=now();return
        }
        if(spawnClicks.pending()||beamClickAwaiting)return
        val point=DungeonClearWorld.aimPoint(target)
        val key="initial:${target.uuid}:${now()}"
        if(!queueNativeBeam(key,point,slot,Phase.INITIAL) {target.isAlive&&!target.isRemoved&&valid(target)&&DungeonClearWorld.aimPoint(target).distanceTo(point)<=1})return
        lastBeam=now()
        NoammAddons.logger.info("[Crits Camp Attack] Mage beam target=${target.id} name=${target.name.string} distance=${p.eyePosition.distanceTo(DungeonClearWorld.aimPoint(target))}")
    }
    private fun queueNativeBeam(key:String,point:Vec3,slot:Int,phase:Phase,stillValid:()->Boolean):Boolean {
        val player=mc.player ?: return false
        val direction=point.subtract(player.eyePosition)
        val rotate=direction.lengthSqr()>.0001&&player.lookAngle.dot(direction.normalize())<.99999999
        if(rotate&&!EtherwarpPacketDiagnostics.allowAction("blood native beam aim",1))return false
        DungeonClearCombat.releaseBeam()
        val token=spawnClicks.queue(key)
        val expectedWorld=world
        com.github.noamm9.utils.PlayerUtils.rotateTo(point)
        if(rotate){beamNativeAim=com.github.noamm9.untitled.etherwarp.core.Geometry.Rotation(player.yRot,player.xRot);beamNativeAimAt=now()}
        fun dispatch() {
            if(!spawnClicks.valid(key,token))return
            var sent=false
            var waiting=false
            try {
                val p=mc.player
                if(!running()||state.phase()!=phase||mc.level!==expectedWorld||mc.gui.screen()!=null||p==null||!p.isAlive||p.health<=0||
                    DungeonHealthRecovery.active()||InventoryTools.busy()||p.inventory.selectedSlot!=slot||p.mainHandItem.skyblockId!="DARK_CLAYMORE"||
                    NoammBloodBridge.triggerbotActive()||!stillValid())return
                val d=point.subtract(p.eyePosition)
                if(d.lengthSqr()>.0001&&p.lookAngle.dot(d.normalize())<.995)return
                val hit=mc.hitResult
                val cost=com.github.noamm9.untitled.bloodcamp.NativeBeamPolicy.clickCost(hit!=null&&hit.type!=HitResult.Type.MISS)
                val admitted=EtherwarpPacketDiagnostics.allowAction("Noamm Blood native click",cost,urgent=cost>1)
                if(com.github.noamm9.untitled.bloodcamp.NativeBeamPolicy.waitForBudget(true,admitted)) {
                    // Preserve this exact pending action; repeated denial must not buy/restart another aim.
                    waiting=true;status="Waiting to dispatch beam ${combatCycle.shots()+1}/2 at combat-${combatCycle.point()}"
                    com.github.noamm9.utils.ThreadUtils.scheduledTaskServer(1) {dispatch()}
                    return
                }
                beamNativeAim=null;beamClickAwaiting=true;beamClickQueuedAt=now()
                com.github.noamm9.utils.PlayerUtils.leftClick();sent=true
                NoammAddons.logger.info("[Crits Camp] Native left click queued point=${combatCycle.point()} burst=${combatCycle.shots()+1}/2 cost=$cost key=$key")
            } finally {
                if(!waiting){beamNativeAim=null;spawnClicks.finish(key,token,sent)}
            }
        }
        com.github.noamm9.utils.ThreadUtils.scheduledTaskServer(1) {dispatch()}
        return true
    }
    private fun portalReady():Boolean {
        if(DungeonListener.watcherClearTime==null)return false
        val data=profile ?: return false;val r=room ?: return false;val level=mc.level ?: return false
        val feet=data.feet("portal-entry",r);val pos=BlockPos.containing(feet)
        val p=mc.player ?: return false;val half=p.bbWidth/2.0
        val body=net.minecraft.world.phys.AABB(feet.x-half,feet.y,feet.z-half,feet.x+half,feet.y+p.bbHeight,feet.z+half)
        return BlockPos.betweenClosed(pos.offset(-1,0,-1),pos.offset(1,2,1)).any {
            level.hasChunk(it.x shr 4,it.z shr 4)&&level.getBlockState(it).block==Blocks.END_PORTAL&&body.intersects(net.minecraft.world.phys.AABB(it))
        }
    }
    fun setup(action:String,name:String?=null) {
        if(running())return message("Cancel Blood Camp before editing its profile.")
        if(action=="status")return report()
        if(action=="preview") {
            if(!enabled)toggle()
            preview=!preview;message("Profile preview ${if(preview)"on: green combat/standing points, magenta portal entry" else "off"}");return
        }
        if(action=="inspect") {
            val data=BloodCampProfile.parse(saved.value) ?: return message("No valid Blood Camp profile. Record a point to begin.")
            message("Layout ${data.layout}; saved points:")
            (BloodCampProfile.required+(BloodCampProfile.combatNames.filter {it in data.points})).distinct().forEach {message("$it: ${data.points[it] ?: "MISSING"}")};return
        }
        if(action=="lcm-proof") {
            if(mc.player==null)return message("Enter SkyBlock first")
            val value=armorProof()
            if(listOf(EquipmentSlot.HEAD,EquipmentSlot.CHEST,EquipmentSlot.LEGS,EquipmentSlot.FEET).any {mc.player!!.getItemBySlot(it).let {item->item.isEmpty||item.itemUUID.isBlank()}})return message("Equip all four intended LCM armor pieces with server item UUIDs first")
            lcmProof.value=value;save();message("Saved exact LCM armor proof for /loadout slot ${CritLoadouts.lcm()}. Recapture after changing this loadout's armor.");return
        }
        val r=currentRoom()
        BloodCampProfile.frameError(r)?.let {return message(it)}
        val data=BloodCampProfile.parse(saved.value)
        when(action) {
            "reset"->{saved.value=BloodCampProfile.blank(r!!).json();save();message("Profile reset. Record pillar, portal-wait, portal-entry and at least two combat points.")}
            "remove"->{
                if(data==null||name !in BloodCampProfile.combatNames)return message("Choose a saved combat point")
                saved.value=data.copy(points=data.points-name!!).json();save();message("Removed $name")
            }
            "record"->runCatching {
                val updated=(data ?: BloodCampProfile.blank(r!!)).record(name!!,r!!)
                saved.value=updated.json();save();message("Saved/replaced $name. ${BloodCampProfile.combatNames.count {it in updated.points}} combat points saved.")
            }.onFailure {message(it.message ?: "Recording failed")}
            "validate"->{
                if(data==null)return message("Profile missing or malformed")
                val errors=data.errors(r!!).toMutableList()
                if(lcmProof.value.isBlank())errors.add("Missing /crit camp lcm-proof")
                if(!NoammBloodBridge.available())errors.add("Pinned Noamm blood bridge unavailable")
                if(errors.isEmpty())message("Blood profile and combat points validate. Preview the positions; live routing/combat still need testing.")
                else message("Blocked: ${errors.joinToString("; ")}")
            }
        }
    }
    private fun save() {mc.execute {ConfigManager.save()}}
}
