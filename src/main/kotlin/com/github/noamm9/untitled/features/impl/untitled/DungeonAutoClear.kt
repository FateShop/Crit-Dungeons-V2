package com.github.noamm9.untitled.features.impl.untitled

import com.github.noamm9.config.types.*
import com.github.noamm9.event.impl.MainThreadPacketReceivedEvent
import com.github.noamm9.event.priority.EventPriority
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket
import net.minecraft.world.entity.PositionMoveRotation
import com.github.noamm9.untitled.autoclear.DungeonRoomSearch
import com.github.noamm9.untitled.autoclear.DungeonRoomSearchPolicy
import com.github.noamm9.utils.dungeons.map.core.RoomType
import com.github.noamm9.untitled.autoclear.DungeonImpactController
import com.github.noamm9.untitled.autoclear.DungeonImpactMovement
import com.github.noamm9.event.impl.TickEvent
import com.github.noamm9.event.impl.WorldChangeEvent
import com.github.noamm9.features.Feature
import com.github.noamm9.untitled.autoclear.DungeonHealthRecovery
import com.github.noamm9.untitled.autoclear.InventoryTools
import com.github.noamm9.untitled.autoclear.DungeonClearCombat
import com.github.noamm9.untitled.autoclear.DungeonClearSurvival
import com.github.noamm9.untitled.autoclear.DungeonClearPolicy
import com.github.noamm9.untitled.autoclear.DungeonClearWorld
import com.github.noamm9.untitled.autoclear.MinibossIceController
import com.github.noamm9.untitled.etherwarp.core.Geometry.Vec
import com.github.noamm9.untitled.etherwarp.EtherwarpPacketDiagnostics
import com.github.noamm9.utils.ChatUtils
import com.github.noamm9.utils.ActionBarParser
import com.github.noamm9.utils.dungeons.DungeonListener
import com.github.noamm9.utils.dungeons.enums.DungeonClass
import com.github.noamm9.utils.dungeons.map.core.UniqueRoom
import com.github.noamm9.utils.dungeons.map.utils.ScanUtils
import com.github.noamm9.utils.items.EtherwarpHelper
import com.github.noamm9.utils.items.ItemUtils.skyblockId
import com.github.noamm9.utils.items.ItemUtils.lore
import com.github.noamm9.utils.items.TeleportUtils
import com.github.noamm9.utils.location.LocationUtils
import net.minecraft.core.BlockPos
import net.minecraft.world.phys.Vec3

/** Explicitly armed room-local controller; this feature never starts combat just because config enabled it. */
object DungeonAutoClear : Feature(
    name="Dungeon Auto Clear",
    description="Clear loaded starred mobs with a Wither Blade and kite minibosses using Dark Claymore mage beams.",
    toggled=false,
    jsonName="crits_dungeon_auto_clear"
) {
    private val impactMovement by ToggleSetting("Wither Impact Movement",true).section("Positioning")
        .jsonName("crits_clear_impact_movement")
        .withDescription("Prefer predicted 10-block Wither Impact casts to approach mobs or improve miniboss standoff. Etherwarp is a fallback.")
    private val autoIce by ToggleSetting("Ice Spray Minibosses",true).jsonName("crits_clear_ice_minis")
        .withDescription("Use a hotbar Ice Spray Wand in range, then reapply after its item cooldown while the miniboss lives.")
    private val ice=MinibossIceController()
    private val hyperionRange by SliderSetting("Wither Blade Approach Distance",5,1,5,1," blocks").section("Combat")
        .jsonName("Hyperion Approach Distance")
        .withDescription("Approach ordinary starred mobs to within this distance before casting Wither Impact.")
    private val hyperionInterval by SliderSetting("Wither Impact Interval",250,100,1000,50," ms")
        .jsonName("Hyperion Interval")
        .withDescription("Minimum time between Wither Impact casts. Weapon selection and visibility are rechecked each time.")
    private val beamInterval by SliderSetting("Mage Beam Interval",250,150,1000,50," ms")
        .withDescription("Minimum time between ranged left clicks with Dark Claymore.")
    private val miniDistance by SliderSetting("Miniboss Standoff",10,6,12,1," blocks").section("Positioning")
        .withDescription("Preferred distance from minibosses while firing mage beams.")
    private val miniBand by SliderSetting("Standoff Tolerance",2,1,2,1," blocks")
        .withDescription("Preferred landing band. Retreat starts half a block below its lower edge to avoid tiny-distance oscillation; visible mage beams continue up to 15 blocks.")
    private val lowHealth by SliderSetting("Stop Below Health",35,10,80,5," %").section("Controls")
        .withDescription("Stop if client health falls below this percentage. This does not guarantee survival.")
    private val roomSearchTimeout by SliderSetting("Room Search Timeout",90,30,180,5," s")
        .jsonName("crits_clear_room_search_timeout")
        .withDescription("Search time per full room section; scales with room size, capped at 15 minutes. Only a server map check mark confirms completion.")
    private val targetTimeout by SliderSetting("Target Timeout",45,10,120,5," s")
        .withDescription("Stop rather than keep fighting or planning indefinitely for the same target.")
    private val stopOnInput by ToggleSetting("Stop On Manual Input",true)
        .withDescription("Stop when movement, attack, use, jump, or hotbar selection is manually changed.")

    data class View(val running: Boolean,val status: String,val room: String?,val target: String?,val remaining: Int,val attacks: Int,val observedPercent:Int?=null)
    private val observedMobs=mutableMapOf<Int,net.minecraft.world.entity.LivingEntity>()
    private val observedDefeated=mutableSetOf<Int>()
    private val impact=DungeonImpactController()
    private val roomSearch=DungeonRoomSearch()
    private var active=false
    private var status="Ready. Start inside a mapped dungeon room."
    private var room: UniqueRoom?=null
    private var target: DungeonClearWorld.Mob?=null
    private var mobs=emptyList<DungeonClearWorld.Mob>()
    private val recentMinis=mutableMapOf<Int,Pair<DungeonClearWorld.Mob,Long>>()
    private var phase="Acquire"
    private var nextScan=0L
    private var selectedAt=0L
    private var emptySince=0L
    private var lastAttack=0L
    private var lastReposition=0L
    private var lastDefense=0L
    private var previousHealth=1f
    private var rangedDefenseUntil=0L
    private var occludedSince=0L
    private var equippedAt=0L
    private var originalSlot=-1
    private var expectedSlot=-1
    private var originalPlannerEnabled=false
    private var ownsPlanner=false
    private var goal: BlockPos?=null
    private var plannedMobPosition: Vec3?=null
    private var emergencyPlan=false
    private var planStarted=0L
    private var nextPlanAt=0L
    private var combatLoadoutPending=false
    private var planAttempts=0
    private var attackCount=0
    private var lastLoggedTarget=-1
    private var confirmedMovement=false
    private var impactFallback=false
    private var completedRoom:String?=null
    fun completedRoomId()=completedRoom
    private val rejectedGoals=mutableSetOf<BlockPos>()
    private val deferredApproaches=mutableMapOf<Int,Pair<Long,Vec3>>()
    private fun now()=System.nanoTime()/1_000_000
    fun view()=View(active,status,room?.name,target?.entity?.name?.string,mobs.size,attackCount,
        if(active&&observedMobs.isNotEmpty())(observedDefeated.size*100/observedMobs.size).coerceIn(0,99)else null)

    override fun init() {
        register<TickEvent.End> { if(active)try {tick()} finally {DungeonBloodClear.updateRunTiming()} }
        register<WorldChangeEvent> { stop("World changed",false);ice.reset() }
        register<MainThreadPacketReceivedEvent.Post>(receiveCancelled=true) {
            if(!active)return@register
            val text=when(val packet=event.packet) {
                is net.minecraft.network.protocol.game.ClientboundSetActionBarTextPacket -> packet.text.string
                is net.minecraft.network.protocol.game.ClientboundSystemChatPacket -> if(packet.overlay())packet.content.string else null
                else -> null
            } ?: return@register
            if(Regex("-[\\d,]+ Mana \\(Ice Spray\\)").containsMatchIn(DungeonClearPolicy.plain(text))) {
                val id=ice.acknowledge(now())
                if(id>=0)com.github.noamm9.NoammAddons.logger.info("[Crits Auto Clear] Ice Spray server ability acknowledgement target=$id; hit/freeze not directly confirmed")
            }
        }
        register<MainThreadPacketReceivedEvent.Pre>(priority=EventPriority.HIGHEST,receiveCancelled=true) {
            if(!active || impact.state()!=DungeonImpactController.State.WAITING)return@register
            val packet=event.packet as? ClientboundPlayerPositionPacket ?: return@register
            val player=mc.player ?: return@register
            val position=PositionMoveRotation.calculateAbsolute(PositionMoveRotation.of(player),packet.change,packet.relatives).position()
            if(impact.confirm(packet.id,Vec(position.x,position.y,position.z)))
                com.github.noamm9.NoammAddons.logger.info("[Crits Auto Clear] Wither Impact server position id=${packet.id} at $position; state=${impact.state()}")
        }
    }
    override fun onDisable() { super.onDisable(); stop("Module disabled",false) }

    private val witherBladeIds=setOf("HYPERION","ASTRAEA","SCYLLA","VALKYRIE")
    private data class Equipment(val witherBlade: Int,val claymore: Int,val etherwarp: Int)
    private fun equipment(): Equipment? {
        val player=mc.player ?: return null
        val stacks=(0..8).map { player.inventory.getItem(it) }
        // Match capability on each candidate so an unscrolled blade cannot hide a usable one.
        val blade=stacks.indexOfFirst { it.skyblockId in witherBladeIds && TeleportUtils.getInfo(it)?.type==TeleportUtils.WitherImpact }
        val claymore=stacks.indexOfFirst { it.skyblockId=="DARK_CLAYMORE" }
        val etherwarp=stacks.indexOfFirst { EtherwarpHelper.getEtherwarpDistance(it)!=null }
        return if(blade>=0 && claymore>=0) Equipment(blade,claymore,etherwarp) else null
    }
    fun readinessError():String? {
        if(com.github.noamm9.untitled.autoclear.DungeonRoomLoadouts.busy())return "Wait for the doorway loadout switch to finish."
        if(DungeonStartOpener.running())return "Dungeon start is equipping RCM; wait or /crit opener cancel."
        if(mc.player==null) return "Enter a dungeon first."
        if(!LocationUtils.inDungeon || LocationUtils.inBoss) return "Start in a dungeon room outside the floor boss area."
        if(DungeonListener.thePlayer?.clazz!=DungeonClass.Mage) return "Mage class must be detected before starting; Dark Claymore is used for ranged mage beams."
        val gear=equipment() ?: return "Put a Wither Impact blade (Hyperion, Astraea, Scylla, or Valkyrie) and Dark Claymore in your hotbar. Etherwarp is optional for fallback movement."
        if(!impactMovement.value && gear.etherwarp<0)return "Enable Wither Impact Movement or add an Etherwarp item to the hotbar."
        return null
    }
    fun start(confirmedMovement:Boolean=false,plannerBaseline:Boolean?=null,slotBaseline:Int?=null) {
        if(com.github.noamm9.untitled.autoclear.AutomationServerGuard.blocked())return message(com.github.noamm9.untitled.autoclear.AutomationServerGuard.reason())
        DungeonBloodCamp.stop("Room clear requested",false)
        if(active) return message("Already running. /crit clear stop cancels.")
        if(InventoryTools.beforeStart("auto-clear-tools",InventoryTools.CLEAR){start(confirmedMovement,plannerBaseline,slotBaseline)})return
        readinessError()?.let { return message(it) }
        val player=mc.player ?: return message("Enter a dungeon first.")
        val current=ScanUtils.getRoomFromPos(player.position()) ?: return message("The current room is not mapped yet. Wait for Noamm's dungeon map.")
        if(current.data.type==RoomType.PUZZLE)return message("Puzzle rooms are skipped by Auto Clear.")
        if(EtherwarpPathFinder.menuState().running) return message("Stop the current Etherwarp run before starting Auto Clear.")
        if(!enabled) toggle()
        originalPlannerEnabled=plannerBaseline ?: EtherwarpPathFinder.enabled
        if(!EtherwarpPathFinder.enabled) EtherwarpPathFinder.toggle()
        ownsPlanner=true
        EtherwarpPathFinder.clear(false)
        originalSlot=slotBaseline ?: player.inventory.selectedSlot; expectedSlot=player.inventory.selectedSlot
        this.confirmedMovement=confirmedMovement
        room=current; target=null; mobs=emptyList(); phase="Acquire"; nextScan=0
        emptySince=0; selectedAt=0; lastAttack=0; equippedAt=now(); attackCount=0
        lastReposition=0;occludedSince=0
        lastDefense=0;previousHealth=if(player.maxHealth>0)player.health/player.maxHealth else 1f
        planAttempts=0;nextPlanAt=0;combatLoadoutPending=false; rejectedGoals.clear(); goal=null; plannedMobPosition=null; lastLoggedTarget=-1
        impact.reset();roomSearch.reset();completedRoom=null
        observedMobs.clear();observedDefeated.clear();recentMinis.clear();deferredApproaches.clear();impactFallback=false;rangedDefenseUntil=0
        active=true; status="Scanning ${current.name} for starred mobs"
        EtherwarpPacketDiagnostics.begin("auto-clear")
        message("Started in ${current.name}. Wither Impact clear + Dark Claymore mage beams. /crit clear stop cancels.")
    }
    fun stop(reason: String="Stopped",notify: Boolean=true) {
        InventoryTools.cancel("auto-clear-tools")
        DungeonHealthRecovery.cancel("auto-clear")
        val wasActive=active
        if(wasActive)DungeonClearCombat.releaseBeam()
        if(wasActive)com.github.noamm9.untitled.autoclear.AutomationJournal.stop("auto-clear",reason,mapOf("phase" to phase,"status" to status,"goal" to goal?.toString(),"target" to target?.entity?.id,"targetPosition" to target?.entity?.position()?.toString(),"roomSearch" to roomSearch.status))
        active=false;impact.reset();roomSearch.reset();ice.clearPending()
        com.github.noamm9.untitled.autoclear.DungeonRoomLoadouts.cancel("combat");combatLoadoutPending=false
        observedMobs.clear();observedDefeated.clear();recentMinis.clear();deferredApproaches.clear();impactFallback=false;rangedDefenseUntil=0
        if(ownsPlanner) {
            EtherwarpPathFinder.clear(false)
            if(!originalPlannerEnabled && EtherwarpPathFinder.enabled) EtherwarpPathFinder.toggle()
        }
        ownsPlanner=false
        mc.player?.let { player ->
            if(wasActive && originalSlot in 0..8 && player.inventory.selectedSlot==expectedSlot&&
                player.inventory.selectedSlot!=originalSlot&&EtherwarpPacketDiagnostics.allowAction("restore auto-clear weapon",1)) {
                player.inventory.selectedSlot=originalSlot
                DungeonClearCombat.syncSlot()
            }
        }
        target=null; mobs=emptyList(); room=null; goal=null; plannedMobPosition=null
        rejectedGoals.clear(); expectedSlot=-1; originalSlot=-1; phase="Acquire"
        status=reason
        if(notify && wasActive) message(reason)
        if(wasActive)EtherwarpPacketDiagnostics.end("auto-clear")
    }
    private fun selectSlot(slot: Int,time: Long):Boolean {
        val player=mc.player ?: return false
        if(player.inventory.selectedSlot!=slot) {
            val critical=emergencyAllowance()
            if(!EtherwarpPacketDiagnostics.allowAction("auto-clear weapon switch",1,urgent=true,critical=critical)){status="Waiting for weapon-switch packet budget";return false}
            player.inventory.selectedSlot=slot
            DungeonClearCombat.syncSlot()
            equippedAt=time
        }
        expectedSlot=slot
        return true
    }
    private fun emergencyAllowance():Boolean {
        val p=mc.player ?: return false
        val closeMini=mobs.any {it.miniboss&&it.entity.position().distanceTo(p.position())<=7}
        val exposed=mobs.any {
            val d=it.entity.position().distanceTo(p.position())
            d<=6||d<=12&&DungeonClearPolicy.rangedThreatName(it.entity.name.string)&&
                DungeonClearWorld.visible(p.eyePosition,DungeonClearWorld.aimPoint(it.entity))
        }
        return DungeonClearSurvival.emergencyAllowance(if(p.maxHealth>0)(p.health/p.maxHealth).toDouble() else Double.NaN,closeMini,exposed)
    }
    private fun cancelPlan() {
        if(ownsPlanner) EtherwarpPathFinder.clear(false)
        goal=null; plannedMobPosition=null; emergencyPlan=false; phase="Acquire"
    }

    fun readyForHealthRecovery():Boolean {
        if(!active)return true
        if(impact.poll(now())==DungeonImpactController.State.WAITING)return false
        impact.clear();return true
    }
    fun pauseForHealthRecovery() {if(active){cancelPlan();roomSearch.suspendForCombat()}}
    fun resumeAfterHealthRecovery() {if(active){expectedSlot=mc.player?.inventory?.selectedSlot ?: expectedSlot;phase="Acquire"}}
    private fun tick() {
        val player=mc.player ?: return stop("Disconnected",false)
        if(mc.level==null || !LocationUtils.inDungeon || LocationUtils.inBoss) return stop("Left the dungeon room area")
        if(!enabled || !EtherwarpPathFinder.enabled) return stop("Required module disabled")
        if(InventoryTools.busy()){status=InventoryTools.status;return}
        if(mc.gui.screen()!=null&&!com.github.noamm9.untitled.autoclear.DungeonRoomLoadouts.ownsScreen("combat")) return stop("Screen opened; start again when ready")
        if(!player.isAlive || DungeonListener.thePlayer?.isDead==true) return stop("Player died")
        when(DungeonHealthRecovery.handle("auto-clear",lowHealth.value.toDouble())) {
            DungeonHealthRecovery.Result.BUSY -> {status=DungeonHealthRecovery.status;return}
            DungeonHealthRecovery.Result.FAILED -> return stop(DungeonHealthRecovery.status)
            else -> Unit
        }
        val currentRoom=ScanUtils.getRoomFromPos(player.position())
        if(currentRoom!==room) return stop("Room changed or became unmapped; stopped")
        roomSearch.observe(player.position())
        if(combatLoadoutPending) {
            if(mc.options.keyUp.isDown||mc.options.keyDown.isDown||mc.options.keyLeft.isDown||mc.options.keyRight.isDown||mc.options.keyJump.isDown||mc.options.keyAttack.isDown||mc.options.keyUse.isDown)return stop("Manual input during combat loadout switch")
            when(com.github.noamm9.untitled.autoclear.DungeonRoomLoadouts.ensureSlot("combat",CritLoadouts.lcm(),"LCM for revealed miniboss")) {
                com.github.noamm9.untitled.autoclear.DungeonRoomLoadouts.State.BUSY -> {status=com.github.noamm9.untitled.autoclear.DungeonRoomLoadouts.status;return}
                com.github.noamm9.untitled.autoclear.DungeonRoomLoadouts.State.FAILED -> return stop(com.github.noamm9.untitled.autoclear.DungeonRoomLoadouts.status)
                else -> {
                    combatLoadoutPending=false;expectedSlot=player.inventory.selectedSlot;originalSlot=expectedSlot;phase="Acquire"
                    com.github.noamm9.untitled.autoclear.DungeonRoomLoadouts.cancel("combat")
                }
            }
        }
        if(stopOnInput.value && (player.inventory.selectedSlot!=expectedSlot || mc.options.keyUp.isDown || mc.options.keyDown.isDown ||
            mc.options.keyLeft.isDown || mc.options.keyRight.isDown || mc.options.keyJump.isDown || mc.options.keyAttack.isDown || mc.options.keyUse.isDown)) return stop("Manual input; Auto Clear stopped")
        val equipped=equipment() ?: run {
            if(InventoryTools.supplyAll("auto-clear-tools",InventoryTools.CLEAR)==InventoryTools.State.BUSY){status=InventoryTools.status;return}
            return stop("Required weapon or Etherwarp item is missing from the hotbar")
        }
        if(equipped.etherwarp<0 && (phase=="Planning" || phase=="Moving"))return stop("Etherwarp fallback item was removed")
        val time=now()
        when(impact.poll(time)) {
            DungeonImpactController.State.WAITING -> {status="Waiting for Wither Impact landing confirmation";return}
            DungeonImpactController.State.TIMED_OUT -> {
                DungeonImpactMovement.reject(impact.destination())
                impact.clear();cancelPlan();impactFallback=true
                target=null;planAttempts=0;rejectedGoals.clear()
                status="Unconfirmed Impact excluded; finding a fresh Etherwarp approach"
                com.github.noamm9.NoammAddons.logger.info("[Crits Auto Clear] Impact confirmation timed out; retaining room progress and falling back from actual position ${player.position()} without replaying the cast")
                return
            }
            DungeonImpactController.State.DIVERGED -> return stop("Wither Impact landed away from its prediction; stopped")
            DungeonImpactController.State.CONFIRMED -> {
                com.github.noamm9.NoammAddons.logger.info("[Crits Auto Clear] Wither Impact landing server-confirmed at ${player.position()}")
                impact.clear();lastReposition=time;phase="Acquire"
            }
            else -> Unit
        }
        if(DungeonClearWorld.serverClear(room!!)&&DungeonClearWorld.nearbyHostiles(room!!).none {it.entity.position().distanceTo(player.position())<=5}) {
            if(EtherwarpPathFinder.menuState().running) {status="Room clear confirmed; waiting for the active landing";return}
            com.github.noamm9.NoammAddons.logger.info("[Crits Auto Clear] Room completion confirmed by server dungeon-map check mark: ${room?.name}")
            completedRoom=room?.let { "${it.mainRoom.x}:${it.mainRoom.z}" }
            return stop("Room clear confirmed by dungeon map: ${room?.name}")
        }
        if(time>=nextScan) {
            val found=(DungeonClearWorld.scan(room!!)+DungeonClearWorld.nearbyHostiles(room!!)).distinctBy {it.entity.id}
            found.filter {it.miniboss}.forEach {recentMinis[it.entity.id]=it to time}
            recentMinis.entries.removeIf {(_,recent)->
                val entity=recent.first.entity
                !MinibossIceController.keepRecent(time,recent.second,mc.level?.getEntity(entity.id)===entity,
                    entity.isAlive&&entity.health>0&&!entity.isRemoved,ScanUtils.getRoomFromPos(entity.position())===room)
            }
            deferredApproaches.entries.removeIf {(_,entry)->time>=entry.first||player.position().distanceTo(entry.second)>=4}
            mobs=(found+recentMinis.values.map {it.first}).distinctBy {it.entity.id}.filter {mob->
                val deferred=deferredApproaches[mob.entity.id]
                deferred==null||DungeonClearPolicy.retryApproach(time,deferred.first,player.position().distanceTo(deferred.second),mob.entity.position().distanceTo(player.position()))
            }
            mobs.forEach {observedMobs[it.entity.id]=it.entity};nextScan=time+100
        }
        if(tryIceSpray(time))return
        val revealedMini=room!!.data.type==RoomType.CHAMPION||mobs.any {it.miniboss}
        val needsLcm=com.github.noamm9.untitled.autoclear.DungeonRoomLoadouts.needsSlot(CritLoadouts.lcm())
        if(CritLoadouts.autoLcm()&&revealedMini&&needsLcm&&EtherwarpPathFinder.menuState().pendingUse) {
            EtherwarpPathFinder.requestCombatPause();status="Miniboss revealed: waiting for landing before LCM";return
        }
        if(com.github.noamm9.untitled.autoclear.RoomLoadoutPolicy.switchForRevealedMini(CritLoadouts.autoLcm(),revealedMini,!needsLcm,EtherwarpPathFinder.menuState().pendingUse)) {
            cancelPlan();roomSearch.suspendForCombat();combatLoadoutPending=true
            com.github.noamm9.untitled.autoclear.DungeonRoomLoadouts.ensureSlot("combat",CritLoadouts.lcm(),"LCM for revealed miniboss")
            status="Miniboss revealed; switching to LCM before continuing combat";return
        }
        if(trySprayFollowup(time,equipped))return
        observedMobs.forEach {(id,entity)->if(entity.health<=0)observedDefeated.add(id)}
        val health=if(player.maxHealth>0)player.health/player.maxHealth else 1f
        val damage=(previousHealth-health).coerceAtLeast(0f);previousHealth=health
        if(health<.85||damage>=.08)rangedDefenseUntil=time+1500
        val defendRanged=time<rangedDefenseUntil
        val close=mobs.filter {it.entity.position().distanceTo(player.position())<=6}
        val allowDefensiveRcm=DungeonClearSurvival.impactUseful(close.count {!it.lcmTarget},health.toDouble(),DungeonClearCombat.shieldCooldown.ready(time),close.any {it.fel})
        if(allowDefensiveRcm&&time-lastAttack>=hyperionInterval.value&&EtherwarpPathFinder.menuState().pendingUse&&DungeonClearSurvival.defense(time,lastDefense,false,close.size,
            close.filter {it.miniboss}.minOfOrNull {it.entity.position().distanceTo(player.position())} ?: Double.MAX_VALUE,health.toDouble(),damage.toDouble())) {
            EtherwarpPathFinder.requestCombatPause();status="Nearby threats: waiting for current landing before defending";return
        }
        if(allowDefensiveRcm&&time-lastAttack>=hyperionInterval.value&&DungeonClearSurvival.defense(time,lastDefense, EtherwarpPathFinder.menuState().pendingUse,close.size,
                close.filter {it.miniboss}.minOfOrNull {it.entity.position().distanceTo(player.position())} ?: Double.MAX_VALUE,health.toDouble(),damage.toDouble())) {
            val down=player.position().add(0.0,.01,0.0)
            val landing=DungeonImpactMovement.predict(down)
            if(landing!=null&&DungeonImpactMovement.safeLanding(landing,room!!)) {
                if(roomSearch.active)roomSearch.suspendForCombat()
                cancelPlan();if(!selectSlot(equipped.witherBlade,time))return
                if(!EtherwarpPacketDiagnostics.allowAction("defensive Wither Impact",1,urgent=true)){status="Waiting for defensive ability packet budget";return}
                if(landing.distanceTo(player.position())>.75)impact.begin(Vec(landing.x,landing.y,landing.z),time)
                if(!DungeonClearCombat.cast(down))return stop("Defensive Wither Impact could not be sent")
                lastAttack=time;lastDefense=time;attackCount++;phase="Acquire";status="Clearing nearby threats with Wither Impact"
                com.github.noamm9.NoammAddons.logger.info("[Crits Auto Clear] Defensive Impact: nearby=${close.size} health=$health damage=$damage; pursuit interrupted")
                return
            }
        }
        if(roomSearch.active && searchRoom(time,equipped))return
        val old=target
        val refreshed=old?.let { previous -> mobs.find { it.entity.id==previous.entity.id && it.entity.isAlive &&
            DungeonClearPolicy.pursuable(it.starred,it.entity.position().distanceTo(player.position()),DungeonClearPolicy.rangedThreatName(it.entity.name.string),defendRanged) } }
        if(old!=null && refreshed==null) {
            if(phase=="Moving" && EtherwarpPathFinder.menuState().running) { status="Waiting for the current landing after target disappeared"; return }
            cancelPlan(); target=null; planAttempts=0; rejectedGoals.clear()
        } else if(refreshed!=null) target=refreshed
        // Interrupt a distant pursuit at a confirmed landing when local ranged pressure is visible.
        val rangedPressure=mobs.filter {(it.starred||defendRanged)&&!it.lcmTarget&&DungeonClearPolicy.rangedThreatName(it.entity.name.string)&&
            it.entity.position().distanceTo(player.position())<=12&&DungeonClearWorld.visible(player.eyePosition,DungeonClearWorld.aimPoint(it.entity))}
            .minByOrNull {it.entity.position().distanceTo(player.position())}
        if(rangedPressure!=null&&target?.entity?.id!=rangedPressure.entity.id&&phase=="Moving") {
            if(EtherwarpPathFinder.menuState().pendingUse){EtherwarpPathFinder.requestCombatPause();status="Finishing current landing before clearing ranged pressure";return}
            cancelPlan()
        }
        if(phase!="Moving") {
            val nearbyOrdinary=mobs.filter {it.fel&&it.entity.position().distanceTo(player.position())<=6}.minByOrNull {it.entity.position().distanceTo(player.position())}
                ?: mobs.filter {!it.lcmTarget&&it.entity.position().distanceTo(player.position())<=5}.minByOrNull {it.entity.position().distanceTo(player.position())}
            val threat=nearbyOrdinary ?: rangedPressure ?: mobs.filter { it.miniboss && it.entity.position().distanceTo(player.position())<miniDistance.value-miniBand.value }
                .minByOrNull { it.entity.position().distanceTo(player.position()) }
            if(threat!=null && threat.entity.id!=target?.entity?.id) {
                cancelPlan(); target=threat; selectedAt=time; emptySince=0; planAttempts=0; rejectedGoals.clear()
            }
        }
        if(target==null) {
            val p=player.position()
            val picked=DungeonClearPolicy.nearest(mobs.filter {DungeonClearPolicy.pursuable(it.starred,it.entity.position().distanceTo(p),DungeonClearPolicy.rangedThreatName(it.entity.name.string),defendRanged)}
                .map { DungeonClearPolicy.Target(it.entity.id,Vec(it.entity.x,it.entity.y,it.entity.z),it.miniboss,room,true) },Vec(p.x,p.y,p.z),room)
            target=mobs.find { it.entity.id==picked?.id() }
            if(target==null) {
                if(emptySince==0L) emptySince=time
                status="No starred mobs detected; waiting for the dungeon-map clear signal"
                if(DungeonRoomSearchPolicy.decide(false,0,time-emptySince,0,roomSearchTimeout.value*1000L)==DungeonRoomSearchPolicy.Action.SEARCH)
                    searchRoom(time,equipped)
                return
            }
            selectedAt=time; emptySince=0; planAttempts=0; rejectedGoals.clear()
        }
        val mob=target!!
        if(lastLoggedTarget!=mob.entity.id) {
            occludedSince=0
            com.github.noamm9.NoammAddons.logger.info("[Crits Auto Clear] Acquired id=${mob.entity.id} name=${mob.entity.name.string} type=${mob.entity.javaClass.simpleName} miniboss=${mob.miniboss} lcmTarget=${mob.lcmTarget} starred=${mob.starred} detector=${mob.source} targetPos=${mob.entity.position()} source=${player.position()} room=${room?.name}")
            lastLoggedTarget=mob.entity.id
        }
        if(time-selectedAt>targetTimeout.value*1000L) return stop("Target timed out; stopped without retrying indefinitely")
        if(mob.lcmTarget && DungeonListener.thePlayer?.clazz!=DungeonClass.Mage) return stop("Mage class is required for the ranged miniboss attack")
        val point=DungeonClearWorld.aimPoint(mob.entity)
        val distance=player.position().distanceTo(mob.entity.position())
        val visible=DungeonClearWorld.visible(player.eyePosition,point)
        if(visible)occludedSince=0 else if(occludedSince==0L)occludedSince=time
        val decision=if(impactFallback&&!mob.lcmTarget)DungeonClearPolicy.Action.APPROACH else
            DungeonClearPolicy.decide(distance,mob.lcmTarget,visible,hyperionRange.value.toDouble(),miniDistance.value.toDouble(),miniBand.value.toDouble())

        if(phase=="Planning" || phase=="Moving") {
            val planner=EtherwarpPathFinder.menuState()
            val moved=plannedMobPosition?.distanceTo(mob.entity.position())?.let { it>2.0 }==true
            val obsolete=moved && time-planStarted>=500 && goal?.let {
                !DungeonClearWorld.goalStillUseful(it,mob,room!!,hyperionRange.value.toDouble(),miniDistance.value.toDouble(),miniBand.value.toDouble())
            }==true
            if(DungeonClearPolicy.replacePlanningGoal(phase=="Moving",obsolete,decision)) {
                if(obsolete) com.github.noamm9.NoammAddons.logger.info("[Crits Auto Clear] Replanning moved target id=${mob.entity.id}; previous goal=$goal is outside its useful range/visibility")
                cancelPlan()
                if(moved) { rejectedGoals.clear(); planAttempts=0 }
            } else {
                val expected=goal
                if(expected!=null && planner.target?.let { it.x()!=expected.x || it.y()!=expected.y || it.z()!=expected.z }==true) return stop("Planner target changed manually")
                if(phase=="Planning") {
                    if(!selectSlot(equipped.etherwarp,time))return
                    val route=planner.route
                    if(route!=null) {
                        if(route.steps().isEmpty()) {
                            if(route.status()==com.github.noamm9.untitled.etherwarp.core.EtherwarpPathSearch.Status.OPTIMAL_PROVEN) { goal?.let(rejectedGoals::add);planAttempts++;nextPlanAt=time+200;cancelPlan(); return }
                            DungeonBloodClear.timingRouteFailed(route.detail())
                            com.github.noamm9.NoammAddons.logger.info("[Crits Auto Clear] Rejected goal=$goal for id=${mob.entity.id}: ${route.detail()}")
                            goal?.let { rejectedGoals.add(it) }; planAttempts++;nextPlanAt=time+200; cancelPlan(); return
                        }
                        if(route.steps().any { ScanUtils.getRoomFromPos(Vec3(it.landing().x(),it.landing().y(),it.landing().z()))!==room }) return stop("Computed route leaves the selected room; stopped")
                        if(!EtherwarpPathFinder.routeTerrainReady()) {
                            status="Waiting for route terrain validation"
                            if(time-planStarted>5000){DungeonBloodClear.timingRouteFailed("Route terrain validation timeout");goal?.let(rejectedGoals::add);planAttempts++;cancelPlan()}
                            return
                        }
                        if(emergencyPlan&&route.steps().size!=1) {
                            DungeonBloodClear.timingRouteFailed("Escape route was not a single hop")
                            goal?.let(rejectedGoals::add);planAttempts++;cancelPlan()
                            status="Escape must be a direct single hop; checking another landing";return
                        }
                        EtherwarpPathFinder.runAutomaticRoute(allowRecovery=!emergencyPlan)
                        if(!EtherwarpPathFinder.menuState().running) return stop("Etherwarp could not start: ${EtherwarpPathFinder.menuState().status}")
                        phase="Moving"
                    } else if(!planner.planning) {
                        DungeonBloodClear.timingRouteFailed(planner.status)
                        com.github.noamm9.NoammAddons.logger.warn("[Crits Auto Clear] Approach search ended without a route for id=${mob.entity.id} goal=$goal: ${planner.status}; trying another bounded candidate")
                        goal?.let(rejectedGoals::add);planAttempts++;nextPlanAt=time+200;cancelPlan()
                        status="Trying another approach after path search ended";return
                    } else if(time-planStarted>45000) return stop("Path planning timed out")
                    status="Planning approach to ${mob.entity.name.string}"
                    return
                }
                if(planner.running) { status="Moving toward ${mob.entity.name.string}"; return }
                if(planner.route==null || planner.step<planner.route.steps().size) {
                    if(planner.replanUnsentAim) {
                        com.github.noamm9.NoammAddons.logger.info("[Crits Auto Clear] Replanning an unsent hop from the last confirmed landing; goal=$goal attempts=$planAttempts")
                        goal?.let(rejectedGoals::add);planAttempts++;cancelPlan()
                        status="Finding another approach from confirmed position";return
                    }
                    return stop("Etherwarp interrupted: ${planner.status}")
                }
                cancelPlan(); lastReposition=time;planAttempts=0; rejectedGoals.clear();impactFallback=false
            }
        }

        // Pursuit and combat share the same displacement choice. Prefer a moving blast
        // even when the mob is already close; never add the stationary attack interval.
        if(impactMovement.value && !mob.lcmTarget&&!impactFallback) {
            val move=DungeonImpactMovement.choose(mob,room!!,minOf(4.0,hyperionRange.value.toDouble()),
                miniDistance.value.toDouble(),miniBand.value.toDouble(),mobs.filter {it.miniboss})
            if(move!=null) {
                val switching=player.inventory.selectedSlot!=equipped.witherBlade
                if(!selectSlot(equipped.witherBlade,time) || switching)return
                if(!EtherwarpPacketDiagnostics.allowAction("Wither Impact movement",1,urgent=true,kind=null,critical=emergencyAllowance())) {
                    status="Waiting for shared packet budget";return
                }
                val source=player.position()
                impact.begin(Vec(move.landing.x,move.landing.y,move.landing.z),time)
                if(!DungeonClearCombat.cast(move.aim))return stop("Wither Impact movement could not be sent")
                lastAttack=time;attackCount++;phase="ImpactWaiting"
                com.github.noamm9.NoammAddons.logger.info("[Crits Auto Clear] Wither Impact movement toward id=${mob.entity.id}, source=$source, expected=${move.landing}, targetDistance=${move.landing.distanceTo(mob.entity.position())}, airborneAllowed=true")
                status="Moving with Wither Impact toward ${mob.entity.name.string}";return
            }
        }

        when(decision) {
            DungeonClearPolicy.Action.HYPERION, DungeonClearPolicy.Action.MAGE_BEAM -> {
                phase="Attack"
                val mini=decision==DungeonClearPolicy.Action.MAGE_BEAM
                if(!selectSlot(if(mini) equipped.claymore else equipped.witherBlade,time))return
                status=if(mini) "Mage beam: ${mob.entity.name.string} at %.1f blocks".format(distance) else "Wither Impact: ${mob.entity.name.string}"
                val interval=if(mini) beamInterval.value else hyperionInterval.value
                if(DungeonClearPolicy.ready(time,lastAttack,equippedAt,interval.toLong())) {
                    if(!EtherwarpPacketDiagnostics.allowAction(if(mini)"mage beam" else "Wither Impact attack",if(mini)DungeonClearCombat.beamCost(point) else 1,urgent=mini,critical=emergencyAllowance()||mini&&player.health<player.maxHealth*.5)) {
                        status="Waiting for shared packet budget";return
                    }
                    if(mini) {
                        DungeonClearCombat.beam(point);lastAttack=time;attackCount++
                    } else {
                        // Keep attacking casts low; if they move us, confirm them before changing weapons or targeting.
                        var aim=mob.entity.position().add(0.0,.1,0.0)
                        var landing=DungeonImpactMovement.predict(aim)
                        if(landing==null || !DungeonImpactMovement.safeLanding(landing,room!!)) {
                            aim=player.position().add(0.0,.01,0.0);landing=DungeonImpactMovement.predict(aim)
                        }
                        if(landing!=null && !DungeonImpactMovement.safeLanding(landing,room!!))return stop("No safe Wither Impact attack landing")
                        if(landing!=null && landing.distanceTo(player.position())>.75)
                            impact.begin(Vec(landing.x,landing.y,landing.z),time)
                        if(!DungeonClearCombat.cast(aim))return stop("Wither Impact could not be sent")
                        lastAttack=time;attackCount++
                        if(impact.state()==DungeonImpactController.State.WAITING)phase="ImpactWaiting"
                    }
                }
            }
            else -> {
                if(mob.lcmTarget && decision!=DungeonClearPolicy.Action.RETREAT &&
                    (time-lastReposition<750 || !visible && time-occludedSince<300)) {
                    status="Holding position; rechecking miniboss visibility";return
                }
                if(equipped.etherwarp<0)return stop(if(mob.lcmTarget)"Miniboss repositioning requires an Etherwarp item; stopped" else "No safe Wither Impact approach found; add an Etherwarp item for fallback movement")
                if(planAttempts>=10) {
                    if(mob.lcmTarget&&distance<=15){holdAgainstMini(time,equipped,mob,visible);return}
                    if(!mob.lcmTarget){deferApproach(mob,time);return}
                    return stop("No usable in-room approach found after ten landing candidates")
                }
                fun candidate(emergency: Boolean = false, visible: Boolean = true, staging: Boolean = false) =
                    DungeonClearWorld.landing(
                        mob, room!!, miniDistance.value.toDouble(), miniBand.value.toDouble(),
                        hyperionRange.value.toDouble(), rejectedGoals, mobs, emergency, visible, staging
                    )

                val retreat = decision == DungeonClearPolicy.Action.RETREAT
                val escape = if (mob.lcmTarget && retreat) candidate(emergency = true) else null
                val landing = escape ?: candidate() ?: when {
                    !mob.lcmTarget -> candidate(visible = false)
                    !retreat -> candidate(visible = false, staging = true)
                    else -> null
                }
                if(landing==null) {
                    if(mob.lcmTarget&&distance<=15){holdAgainstMini(time,equipped,mob,visible);return}
                    if(!mob.lcmTarget){deferApproach(mob,time);return}
                    return stop("No loaded, unobstructed landing in the required distance band")
                }
                if(escape!=null)com.github.noamm9.NoammAddons.logger.info("[Crits Auto Clear] Emergency one-hop escape id=${mob.entity.id} distance=$distance goal=$escape; attack visibility may be sacrificed")
                if(time<nextPlanAt){status="Checking next approach shortly";return}
                if(!selectSlot(equipped.etherwarp,time))return
                goal=landing; plannedMobPosition=mob.entity.position(); planStarted=time;emergencyPlan=escape!=null
                com.github.noamm9.NoammAddons.logger.info("[Crits Auto Clear] Plan id=${mob.entity.id} miniboss=${mob.miniboss} lcmTarget=${mob.lcmTarget} starred=${mob.starred} detector=${mob.source} targetPos=${mob.entity.position()} source=${player.position()} goal=$landing distance=$distance failedCandidates=$planAttempts")
                EtherwarpPathFinder.setTarget(landing,notify=false); EtherwarpPathFinder.calculate(forPacketRun=true)
                phase="Planning"
                status=if(decision==DungeonClearPolicy.Action.RETREAT) "Repositioning away from ${mob.entity.name.string}" else "Planning approach to ${mob.entity.name.string}"
            }
        }
    }
    private fun deferApproach(mob:DungeonClearWorld.Mob,time:Long) {
        val p=mc.player ?: return
        deferredApproaches[mob.entity.id]=(time+10000) to p.position()
        cancelPlan();target=null;planAttempts=0;rejectedGoals.clear();emptySince=0
        mobs=mobs.filter {it.entity.id!=mob.entity.id}
        status="Exploring another approach to ${mob.entity.name.string}"
        com.github.noamm9.NoammAddons.logger.info("[Crits Auto Clear] Deferred unreachable target=${mob.entity.id} source=${p.position()} target=${mob.entity.position()}; retry after 10s, four blocks of movement, or local threat")
    }
    private fun tryIceSpray(time:Long):Boolean {
        if(!autoIce.value)return false
        val p=mc.player ?: return false
        val mini=mobs.filter {it.miniboss&&it.entity.isAlive&&it.entity.health>0&&p.eyePosition.distanceTo(DungeonClearWorld.aimPoint(it.entity))<=7.0}
            .minByOrNull {it.entity.distanceToSqr(p)} ?: return false
        val slot=(0..8).firstOrNull {MinibossIceController.wand(p.inventory.getItem(it).skyblockId)} ?: run {
            if(InventoryTools.ensure("auto-clear-tools",InventoryTools.ICE)==InventoryTools.State.BUSY){status=InventoryTools.status;return true}
            return false
        }
        val item=p.inventory.getItem(slot)
        val lore=item.lore.map(DungeonClearPolicy::plain)
        val mana=lore.firstOrNull {it.contains("Mana Cost:")}?.substringAfter("Mana Cost:")?.let {Regex("[\\d,.]+").find(it)?.value?.replace(",","")?.toDoubleOrNull()} ?: return false
        val cooldown=lore.firstOrNull {it.contains("Cooldown:")}?.substringAfter("Cooldown:")?.let {Regex("([\\d.]+)s").find(it)?.groupValues?.get(1)?.toDoubleOrNull()?.times(1000)?.toLong()} ?: return false
        if(cooldown !in 100..60000)return false
        val pending=EtherwarpPathFinder.menuState().pendingUse||impact.state()==DungeonImpactController.State.WAITING
        val point=DungeonClearWorld.aimPoint(mini.entity)
        if(!ice.ready(time,pending,true,DungeonClearWorld.visible(p.eyePosition,point),
                ActionBarParser.maxMana>0&&ActionBarParser.currentMana+ActionBarParser.overflowMana>=mana,p.cooldowns.isOnCooldown(item)))return false
        // Do not interrupt an already-sent teleport; unsent planning can be replaced by a close spray.
        if(phase=="Planning"||phase=="Moving")cancelPlan()
        if(!selectSlot(slot,time)){status="Preparing Ice Spray; retaining crowd-control action";return true}
        if(!EtherwarpPacketDiagnostics.allowAction("miniboss Ice Spray",1,urgent=true,critical=true)) {
            status="Waiting to cast Ice Spray; no competing weapon switch";return true
        }
        if(!DungeonClearCombat.cast(point)){stop("Ice Spray cast could not be sent");return true}
        ice.sent(time,cooldown,mini.entity.id)
        lastAttack=time;attackCount++;status="Ice Spray cast; resuming miniboss combat"
        com.github.noamm9.NoammAddons.logger.info("[Crits Auto Clear] Ice Spray requested target=${mini.entity.id} item=${item.skyblockId} cooldownMs=$cooldown distance=${p.eyePosition.distanceTo(point)}")
        return true
    }
    private fun trySprayFollowup(time:Long,equipped:Equipment):Boolean {
        val id=ice.followup(time);if(id<0)return false
        val p=mc.player ?: return false
        val mini=mobs.firstOrNull {it.entity.id==id&&it.miniboss&&it.entity.isAlive&&it.entity.health>0}
        if(mini==null||DungeonListener.thePlayer?.clazz!=DungeonClass.Mage) {ice.finishFollowup();return false}
        val point=DungeonClearWorld.aimPoint(mini.entity)
        if(p.eyePosition.distanceTo(point)>15||!DungeonClearWorld.visible(p.eyePosition,point)) {ice.finishFollowup();return false}
        if(EtherwarpPathFinder.menuState().pendingUse)return false
        // Spraying canceled unsent movement. Give the intended target one beam before
        // another defensive swap or minimum-distance retreat can take ownership again.
        if(!selectSlot(equipped.claymore,time)){status="Preparing post-spray mage beam";return true}
        if(!DungeonClearPolicy.ready(time,lastAttack,equippedAt,beamInterval.value.toLong()))return true
        if(!EtherwarpPacketDiagnostics.allowAction("post-spray mage beam",DungeonClearCombat.beamCost(point),urgent=true,critical=true)) {
            status="Waiting for post-spray mage beam budget";return true
        }
        DungeonClearCombat.beam(point);lastAttack=time;attackCount++;ice.finishFollowup()
        status="Post-spray mage beam; resuming positioning"
        com.github.noamm9.NoammAddons.logger.info("[Crits Auto Clear] Post-spray mage beam target=$id; resuming positioning, freeze not assumed")
        return true
    }
    private fun holdAgainstMini(time:Long,equipped:Equipment,mob:DungeonClearWorld.Mob,visible:Boolean) {
        status="No safe escape: defending against ${mob.entity.name.string}; rechecking terrain"
        // Keep the routine alive: normal defense/health gates run before this on every tick.
        if(!visible)return
        if(!selectSlot(equipped.claymore,time))return
        if(!DungeonClearPolicy.ready(time,lastAttack,equippedAt,beamInterval.value.toLong()))return
        if(!EtherwarpPacketDiagnostics.allowAction("trapped miniboss mage beam",DungeonClearCombat.beamCost(DungeonClearWorld.aimPoint(mob.entity)),urgent=true,critical=true))return
        DungeonClearCombat.beam(DungeonClearWorld.aimPoint(mob.entity));lastAttack=time;attackCount++
    }
    private fun searchRoom(time:Long,equipped:Equipment):Boolean {
        val current=room ?: return true
        val hasTarget=mobs.any {DungeonClearPolicy.pursuable(it.starred,it.entity.position().distanceTo(mc.player?.position() ?: return true))}
        val consumed=roomSearch.tick(time,current,hasTarget,equipped.witherBlade,equipped.etherwarp,false,
            miniDistance.value.toDouble(),miniBand.value.toDouble(),roomSearchTimeout.value*1000L,
            {slot->selectSlot(slot,time)},
            {DungeonClearPolicy.ready(time,lastAttack,equippedAt,hyperionInterval.value.toLong())}) cast@{move->
            if(!EtherwarpPacketDiagnostics.allowAction("Wither Impact room search",1))return@cast false
            val source=mc.player?.position()
            impact.begin(Vec(move.landing.x,move.landing.y,move.landing.z),time)
            val sent=DungeonClearCombat.cast(move.aim)
            if(!sent){impact.clear();stop("Wither Impact room-search cast could not be sent");return@cast false}
            if(sent) {
                lastAttack=time;attackCount++;phase="SearchImpact"
                com.github.noamm9.NoammAddons.logger.info("[Crits Auto Clear] Room-search Impact source=$source expected=${move.landing}")
            }
            sent
        }
        if(!active)return true
        status=roomSearch.status
        roomSearch.failure?.let {stop(it)}
        if(!consumed){phase="Acquire";target=null;emptySince=0}
        return consumed
    }
    fun report()=message(status)
    private fun message(text: String)=ChatUtils.modMessage("[Crits Auto Clear] $text")
}
