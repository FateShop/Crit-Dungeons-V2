package com.github.noamm9.untitled.dungeonmap

import com.github.noamm9.NoammAddons
import com.github.noamm9.event.EventBus
import com.github.noamm9.event.impl.TickEvent
import com.github.noamm9.event.impl.WorldChangeEvent
import com.github.noamm9.init.types.ISelfInit
import com.github.noamm9.untitled.features.impl.untitled.InteractiveDungeonMap as MapFeature
import com.github.noamm9.untitled.features.impl.untitled.EtherwarpPathFinder as Planner
import com.github.noamm9.untitled.features.impl.untitled.DungeonAutoClear
import com.github.noamm9.untitled.autoclear.DungeonClearCombat
import com.github.noamm9.untitled.autoclear.DungeonRoomLoadouts
import com.github.noamm9.untitled.etherwarp.EtherwarpPacketDiagnostics
import com.github.noamm9.utils.dungeons.map.core.RoomTile
import com.github.noamm9.untitled.etherwarp.core.Geometry.Block
import com.github.noamm9.untitled.etherwarp.core.Geometry.Vec
import com.github.noamm9.utils.ChatUtils
import com.github.noamm9.utils.dungeons.map.handlers.DungeonScanner
import com.github.noamm9.utils.dungeons.map.utils.ScanUtils
import com.github.noamm9.utils.items.EtherwarpHelper
import com.github.noamm9.utils.location.LocationUtils
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.core.BlockPos
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.phys.Vec3
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.min
import kotlin.math.ceil
import kotlin.math.hypot

/** Always-registered service; it owns work only after an explicit map action, never on startup. */
object DungeonRoomTravel:ISelfInit {
    private val mc get()=NoammAddons.mc
    private var active=false
    private var phase="Idle"
    private var token=0L
    private var epoch=0L
    private var target:MapFeature.Room?=null
    private var clearOnArrival=false
    private var savedDestinations=emptyList<SavedRoomTargets.Destination>()
    private var destinationIndex=0
    private var world:ClientLevel?=null
    private var startedAt=0L
    private var healthPausedAt=0L
    private var originalSlot=-1
    private var travelSlot=-1
    private var originalPlanner=false
    private var ownsPlanner=false
    private var goal:Block?=null
    private var busy=false
    private var scannedCells=-1
    private var planCells=-1
    private var scannedRevision=-1L
    private var planRevision=-1L
    private var retryReason=""
    private var failures=0
    private var planningSpent=0L
    private var planStarted=0L
    private var preferredX=0.0
    private var preferredZ=0.0
    private var lastRoomId:String?=null
    private var lastStatus=""
    private var canceled=AtomicBoolean(false)
    private val rejected=mutableSetOf<Block>()
    private val worker by lazy { Executors.newSingleThreadExecutor { job->Thread(job,"Crits Room Destination").apply { isDaemon=true } } }
    private fun now()=System.nanoTime()/1_000_000
    fun running()=active
    data class View(val running:Boolean,val room:String?,val phase:String,val status:String,val clearOnArrival:Boolean)
    fun view()=View(active,target?.name,phase,lastStatus,clearOnArrival)
    fun statusFor(roomId:String)=lastStatus.takeIf { lastRoomId==roomId && it.isNotBlank() }
    override fun init() {
        EventBus.register<TickEvent.End> { if(active)try {tick()} finally {com.github.noamm9.untitled.features.impl.untitled.DungeonBloodClear.updateRunTiming()} }
        EventBus.register<WorldChangeEvent> { stop("World changed",false) }
    }
    private fun inside(roomId:String):Boolean {
        val p=mc.player ?: return false
        if(p.x !in -200.0..-10.0 || p.z !in -200.0..-10.0)return false
        val current=ScanUtils.getRoomFromPos(p.position()) ?: return false
        return "${current.mainRoom.x}:${current.mainRoom.z}"==roomId
    }
    private var autoSecrets=false
    fun start(viewEpoch:Long,room:MapFeature.Room,column:Int,row:Int,clear:Boolean,targets:List<SavedRoomTargets.Destination> = emptyList(),automaticSecrets:Boolean=false) {
        if(com.github.noamm9.untitled.autoclear.AutomationServerGuard.blocked())return message(com.github.noamm9.untitled.autoclear.AutomationServerGuard.reason())
        val tools=if(clear)com.github.noamm9.untitled.autoclear.InventoryTools.CLEAR else listOf(com.github.noamm9.untitled.autoclear.InventoryTools.ETHERWARP)
        if(com.github.noamm9.untitled.autoclear.InventoryTools.beforeStart("map-tools",tools){start(viewEpoch,room,column,row,clear,targets,automaticSecrets)})return
        if(DungeonRoomLoadouts.busy())return message("Wait for the current doorway loadout switch.")
        if(com.github.noamm9.untitled.features.impl.untitled.DungeonStartOpener.running())return message("Wait for the dungeon opener or /crit opener cancel.")
        com.github.noamm9.untitled.features.impl.untitled.DungeonBloodCamp.stop("Map travel requested",false)
        if(!MapFeature.validRequest(viewEpoch,room.id))return
        lastRoomId=room.id;lastStatus=""
        val p=mc.player ?: return
        if(!LocationUtils.inDungeon || LocationUtils.inBoss)return message("Travel is available in dungeon rooms outside the floor boss area.")
        if(clear) DungeonAutoClear.readinessError()?.let { return message(it) }
        val slot=(0..8).firstOrNull { EtherwarpHelper.getEtherwarpDistance(p.inventory.getItem(it))!=null }
            ?: return message("Put an Etherwarp-capable item in your hotbar first.")
        stop("Replaced by a new map request",false)
        if(DungeonAutoClear.view().running) DungeonAutoClear.stop("Map travel requested",false)
        originalSlot=p.inventory.selectedSlot;travelSlot=slot;originalPlanner=Planner.enabled
        epoch=viewEpoch;target=room;clearOnArrival=clear;world=mc.level
        autoSecrets=automaticSecrets; savedDestinations=targets.toList();destinationIndex=0
        preferredX=DungeonScanner.startX+column*16.0;preferredZ=DungeonScanner.startZ+row*16.0
        startedAt=now();token++;canceled=AtomicBoolean(false);rejected.clear();failures=0;planningSpent=0;goal=null;busy=false;scannedCells=-1
        mc.gui.setScreen(null)
        if(!Planner.enabled)Planner.toggle()
        ownsPlanner=true;Planner.clear(false)
        p.inventory.selectedSlot=slot;DungeonClearCombat.syncSlot()
        active=true
        phase="Loadout"
        val captureY=room.roof?.let { min(p.blockY,it-32) } ?: p.blockY
        val positions=room.cells.filter { it.first%2==0 && it.second%2==0 }.map { (x,z)->BlockPos(DungeonScanner.startX+x*16,captureY,DungeonScanner.startZ+z*16) }
        val segments=ceil(hypot(preferredX-p.x,preferredZ-p.z)/24).toInt().coerceIn(1,16)
        val corridor=(0..segments).map { index ->
            val t=index.toDouble()/segments
            BlockPos.containing(p.x+(preferredX-p.x)*t,p.y+(captureY-p.y)*t,p.z+(preferredZ-p.z)*t)
        }
        Planner.requestRoomTerrain(listOf(p.blockPosition())+positions+corridor)
        message("Planning route to ${room.name}${if(clear) "; will clear after arrival" else ""}.")
    }
    fun stop(reason:String="Stopped",notify:Boolean=true) {
        com.github.noamm9.untitled.autoclear.DungeonHealthRecovery.cancel("map-travel")
        com.github.noamm9.untitled.autoclear.InventoryTools.cancel("map-tools")
        com.github.noamm9.untitled.autoclear.InventoryTools.cancel("map-clear-tools")
        if(!active && !ownsPlanner)return
        val wasActive=active
        com.github.noamm9.untitled.autoclear.AutomationJournal.stop("map-travel",reason,mapOf("phase" to phase,"destination" to target?.name,"goal" to goal?.toString(),"failures" to failures,"planningMs" to planningSpent,"lastStatus" to lastStatus,"savedTargetIndex" to destinationIndex+1,"savedTargetCount" to savedDestinations.size))
        lastStatus=reason
        AutoSecretRoutes.cancel();SecretRouteExecutor.cancel()
        active=false;token++;canceled.set(true);busy=false
        DungeonRoomLoadouts.cancel("map")
        if(ownsPlanner){Planner.clear(false);if(!originalPlanner && Planner.enabled)Planner.toggle()}
        ownsPlanner=false
        mc.player?.let { if(it.inventory.selectedSlot==travelSlot && originalSlot in 0..8){it.inventory.selectedSlot=originalSlot;DungeonClearCombat.syncSlot()} }
        phase="Idle";target=null;world=null;goal=null;rejected.clear();savedDestinations=emptyList();destinationIndex=0
        if(notify && wasActive)message(reason)
    }
    fun pauseForHealthRecovery() {
        if(!active)return
        if(healthPausedAt==0L)healthPausedAt=now()
        if(phase=="Secrets"){SecretRouteExecutor.pauseForHealthRecovery();return}
        if(phase!="Loadout"&&phase!="ClearTools"){phase="Resolving";scannedCells=-1;goal=null;busy=false;rejected.clear();failures=0;planningSpent=0;token++;canceled.set(true);canceled=AtomicBoolean(false)}
    }
    fun resumeAfterHealthRecovery(){
        if(healthPausedAt>0){startedAt+=now()-healthPausedAt;healthPausedAt=0}
        SecretRouteExecutor.resumeAfterHealthRecovery()
        if(active&&phase!="Secrets")mc.player?.let {travelSlot=it.inventory.selectedSlot}
    }
    private fun tick() {
        val p=mc.player ?: return stop("Disconnected",false)
        val room=target ?: return stop("Selected room is no longer available")
        if(mc.level!==world || !MapFeature.validRequest(epoch,room.id))return stop("Dungeon or selected room changed")
        if(!LocationUtils.inDungeon || LocationUtils.inBoss || !p.isAlive || com.github.noamm9.utils.dungeons.DungeonListener.thePlayer?.isDead==true || p.isPassenger)return stop("Player cannot travel now")
        when(com.github.noamm9.untitled.autoclear.DungeonHealthRecovery.handle("map-travel",35.0)) {
            com.github.noamm9.untitled.autoclear.DungeonHealthRecovery.Result.BUSY -> {lastStatus=com.github.noamm9.untitled.autoclear.DungeonHealthRecovery.status;return}
            com.github.noamm9.untitled.autoclear.DungeonHealthRecovery.Result.FAILED -> return stop(com.github.noamm9.untitled.autoclear.DungeonHealthRecovery.status)
            else -> Unit
        }
        if(com.github.noamm9.untitled.autoclear.InventoryTools.busy()){lastStatus=com.github.noamm9.untitled.autoclear.InventoryTools.status;return}
        if(mc.gui.screen()!=null&&!SecretRouteExecutor.ownsScreen()&&!DungeonRoomLoadouts.ownsScreen("map"))return stop("Screen opened; map travel canceled")
        if(phase=="Loadout") {
            if(mc.options.keyUp.isDown||mc.options.keyDown.isDown||mc.options.keyLeft.isDown||mc.options.keyRight.isDown||mc.options.keyJump.isDown||mc.options.keyAttack.isDown||mc.options.keyUse.isDown)return stop("Manual input; map travel canceled")
            val native=DungeonScanner.dungeonList.filterIsInstance<RoomTile>().mapNotNull {it.uniqueRoom}.firstOrNull {"${it.mainRoom.x}:${it.mainRoom.z}"==room.id}
                ?: return stop("Destination room metadata unavailable for loadout selection")
            when(DungeonRoomLoadouts.ensure("map",native)) {
                DungeonRoomLoadouts.State.BUSY -> {lastStatus=DungeonRoomLoadouts.status;return}
                DungeonRoomLoadouts.State.FAILED -> return stop(DungeonRoomLoadouts.status)
                else -> Unit
            }
            val slot=(0..8).firstOrNull {EtherwarpHelper.getEtherwarpDistance(p.inventory.getItem(it))!=null} ?: return stop("Loadout has no Etherwarp item")
            if(p.inventory.selectedSlot!=slot&&!EtherwarpPacketDiagnostics.allowAction("map weapon after loadout",1))return
            originalSlot=p.inventory.selectedSlot;travelSlot=slot;p.inventory.selectedSlot=slot;DungeonClearCombat.syncSlot()
            phase="Resolving"
            if(inside(room.id)&&atSavedDestination()){finish();return}
        }
        if(phase=="ClearTools"){finish();return}
        if(!Planner.enabled)return stop("Etherwarp planner disabled")
        if(phase!="Secrets"&&p.inventory.selectedSlot!=travelSlot || mc.options.keyUp.isDown || mc.options.keyDown.isDown || mc.options.keyLeft.isDown ||
            mc.options.keyRight.isDown || mc.options.keyJump.isDown || mc.options.keyAttack.isDown || mc.options.keyUse.isDown)return stop("Manual input; map travel canceled")
        if(phase!="Secrets"&&EtherwarpHelper.getEtherwarpDistance(p.mainHandItem)==null)return stop("Etherwarp item changed")
        if(!autoSecrets&&now()-startedAt>minOf(300000L,60000L*savedDestinations.size.coerceAtLeast(1)))return stop("Room travel timed out")
        when(phase) {
            "Secrets" -> {
                when(if(autoSecrets) AutoSecretRoutes.tick() else SecretRouteExecutor.tick()) {
                    SecretRouteExecutor.Result.BUSY -> lastStatus=if(autoSecrets)AutoSecretRoutes.status else SecretRouteExecutor.status
                    SecretRouteExecutor.Result.FAILED -> stop(if(autoSecrets)AutoSecretRoutes.status else SecretRouteExecutor.status)
                    SecretRouteExecutor.Result.DONE -> if(autoSecrets)stop(AutoSecretRoutes.status) else advanceSavedTarget()
                }
            }
            "Resolving" -> resolve(room)
            "Planning" -> {
                val state=Planner.menuState();val route=state.route
                if(route==null){if(!state.planning)retry(state.status);return}
                if(route.steps().isEmpty()) {
                    if(route.status()==com.github.noamm9.untitled.etherwarp.core.EtherwarpPathSearch.Status.OPTIMAL_PROVEN && inside(room.id)&&atSavedDestination()){finish();return}
                    planningSpent+=now()-planStarted
                    if(route.detail().startsWith("Room map incomplete"))return stop("Room connections are not mapped yet; visit/load the route first")
                    if(route.detail().startsWith("Bounded room search incomplete")) {retry(route.detail());return}
                    val captured=Planner.roomTerrain()
                    if(captured.cellCount()!=planCells || captured.revision!=planRevision){phase="Resolving";scannedCells=-1;return}
                    if(Planner.pendingRoomTerrain()>0){phase="WaitingTerrain";retryReason=route.detail();return}
                    retry(route.detail());return
                }
                if(!Planner.routeTerrainReady())return
                NoammAddons.logger.info("[Crits Map Travel] Route ready in ${now()-startedAt}ms since map request; ${route.steps().size} teleports")
                Planner.runAutomaticRoute()
                if(!Planner.menuState().running)return stop("Could not start room travel: ${Planner.menuState().status}")
                phase="Moving"
            }
            "WaitingTerrain" -> {
                val captured=Planner.roomTerrain()
                if(captured.cellCount()!=planCells || captured.revision!=planRevision){phase="Resolving";scannedCells=-1}
                else if(Planner.pendingRoomTerrain()==0)retry(retryReason)
            }
            "Moving" -> {
                val state=Planner.menuState()
                if(!state.running&&state.replanUnsentAim){retry("Next hop was not sent; choose another route from the confirmed position");return}
                val confirmed=state.route?.let { state.step>=it.steps().size }==true
                when(DungeonRoomTravelPolicy.arrival(state.running,confirmed,inside(room.id)&&atSavedDestination(),clearOnArrival)) {
                    DungeonRoomTravelPolicy.Outcome.WAIT -> Unit
                    DungeonRoomTravelPolicy.Outcome.FAIL -> stop("Room travel interrupted before confirmed arrival: ${state.status}")
                    else -> finish()
                }
            }
        }
    }
    private fun resolve(room:MapFeature.Room) {
        if(busy)return
        val snapshot=Planner.roomTerrain();val count=snapshot.cellCount()
        if(savedDestinations.isNotEmpty()) {
            val destination=savedDestinations[destinationIndex];val block=destination.block
            if(!snapshot.get(block).known()) {
                Planner.requestRoomTerrain(listOf(BlockPos(block.x(),block.y(),block.z())))
                lastStatus="Waiting for saved target ${destinationIndex+1} terrain"
                if(Planner.pendingRoomTerrain()==0)stop("Saved target terrain is unavailable; load or visit the room first")
                return
            }
            val level=mc.level ?: return
            val pos=BlockPos(block.x(),block.y(),block.z())
            if(level.hasChunk(block.x() shr 4,block.z() shr 4)&&net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).block).toString()!=destination.blockId)
                return stop("Saved target ${destinationIndex+1} block has changed; record it again")
            val rules=Planner.heldPlanningRules()?.forExecution() ?: return stop("Hold an Etherwarp item")
            val landing=com.github.noamm9.untitled.etherwarp.core.EtherwarpLandingValidator().validate(block,snapshot,rules)
            if(!landing.valid())return stop("Saved target ${destinationIndex+1} is invalid: ${landing.rejection()}")
            if(!liveDestination(block,room.id))return stop("Saved target is outside the selected room or unsafe")
            goal=block;planCells=count;planRevision=snapshot.revision;planStarted=now()
            Planner.setTarget(pos,notify=false);Planner.calculate(skipMappingWait=true,forPacketRun=true);phase="Planning"
            lastStatus="Traveling to saved target ${destinationIndex+1}/${savedDestinations.size} in ${room.name}"
            return
        }

        if(count==scannedCells && snapshot.revision==scannedRevision){if(Planner.pendingRoomTerrain()==0)stop("No recorded walkable destination in ${room.name}; load or visit its terrain first.");return}
        val rules=Planner.heldPlanningRules() ?: return stop("Hold an Etherwarp-capable item")
        val p=mc.player ?: return
        val source=Vec(p.x,p.y,p.z)
        val columns=room.cells.filter { it.first%2==0 && it.second%2==0 }.flatMap { (x,z)->
            buildList { for(dx in listOf(-10,-5,0,5,10))for(dz in listOf(-10,-5,0,5,10))add(DungeonRoomLandingSelector.Column(DungeonScanner.startX+x*16+dx,DungeonScanner.startZ+z*16+dz)) }
        }
        val current=ScanUtils.getRoomFromPos(p.position())
        val sourceId=current?.let {"${it.mainRoom.x}:${it.mainRoom.z}"}
        val entryColumns=if(sourceId!=null)DungeonEntranceLandings.columns(com.github.noamm9.untitled.etherwarp.EtherwarpDungeonGraph.capture(),sourceId,room.id) else emptyList()
        val ignored=java.util.Set.copyOf(rejected);val request=token;val cancel=canceled
        scannedCells=count;scannedRevision=snapshot.revision;busy=true
        worker.execute {
            try {
                val entranceGoals=if(entryColumns.isNotEmpty())DungeonRoomLandingSelector.find(snapshot,rules,entryColumns,source,preferredX,preferredZ,room.roof,ignored,16){cancel.get()} else emptyList()
                val goals=if(entranceGoals.isNotEmpty())entranceGoals else DungeonRoomLandingSelector.find(snapshot,rules,columns,source,preferredX,preferredZ,room.roof,ignored,16){cancel.get()}
                mc.execute {
                    if(!active || token!=request || cancel.get())return@execute
                    busy=false
                    val candidate=goals.firstOrNull { liveDestination(it,room.id) }
                    if(candidate==null){if(Planner.pendingRoomTerrain()==0)stop("No recorded walkable destination in ${room.name}; load or visit its terrain first.");return@execute}
                    goal=candidate;planCells=count;planRevision=snapshot.revision
                    Planner.setTarget(BlockPos(candidate.x(),candidate.y(),candidate.z()),notify=false)
                    planStarted=now();Planner.calculate(skipMappingWait=true,forPacketRun=true);phase="Planning"
                }
            } catch(error:Exception){mc.execute { if(active && token==request)stop("Destination search failed: ${error.message}") }}
        }
    }
    private fun liveDestination(block:Block,roomId:String):Boolean {
        val level=mc.level ?: return false
        val room=ScanUtils.getRoomFromPos(Vec3(block.x()+.5,block.y()+1.0,block.z()+.5)) ?: return false
        if("${room.mainRoom.x}:${room.mainRoom.z}"!=roomId)return false
        if(!level.hasChunk(block.x() shr 4,block.z() shr 4))return true // Recorded geometry; execution still requires loaded hops.
        val hazards=setOf(Blocks.MAGMA_BLOCK,Blocks.CACTUS,Blocks.FIRE,Blocks.SOUL_FIRE,Blocks.POWDER_SNOW)
        return (0..2).all { dy ->
            val state=level.getBlockState(BlockPos(block.x(),block.y()+dy,block.z()))
            state.fluidState.isEmpty && state.block !in hazards
        }
    }
    private fun retry(reason:String) {
        if(savedDestinations.isNotEmpty())return stop("Saved target ${destinationIndex+1}/${savedDestinations.size} could not be reached: $reason")
        NoammAddons.logger.info("[Crits Map Travel] Destination rejected goal=$goal: $reason")
        com.github.noamm9.untitled.features.impl.untitled.DungeonBloodClear.timingRouteFailed(reason)
        goal?.let { rejected.add(it) };failures++
        if(planningSpent>=2000)return stop("Fast room search could not connect nearby landings within its retry budget; no dungeon-wide fallback was started")
        if(failures>=8)return stop("No reachable landing found in the selected room after eight candidates")
        Planner.clear(false);phase="Resolving";scannedCells=-1
    }
    private fun atSavedDestination():Boolean {
        if(savedDestinations.isEmpty())return true
        val p=mc.player ?: return false
        val rules=Planner.heldPlanningRules()?.forExecution() ?: return false
        val landing=com.github.noamm9.untitled.etherwarp.core.EtherwarpLandingValidator().validate(savedDestinations[destinationIndex].block,Planner.roomTerrain(),rules)
        val feet=landing.feet() ?: return false
        return p.position().distanceTo(Vec3(feet.x(),feet.y(),feet.z()))<=.75
    }
    private fun advanceSavedTarget() {
        val room=target ?: return stop("Saved target room lost")
        if(destinationIndex+1<savedDestinations.size) {
            val p=mc.player ?: return stop("Disconnected")
            val slot=(0..8).firstOrNull {Planner.itemPlanningRules(p.inventory.getItem(it))!=null} ?: run {
                if(com.github.noamm9.untitled.autoclear.InventoryTools.ensure("secret-tools",com.github.noamm9.untitled.autoclear.InventoryTools.ETHERWARP)==com.github.noamm9.untitled.autoclear.InventoryTools.State.BUSY){phase="Secrets";return}
                return stop(com.github.noamm9.untitled.autoclear.InventoryTools.status)
            }
            if(!EtherwarpPacketDiagnostics.allowAction("restore saved-target travel item",1)){phase="Secrets";lastStatus="Waiting for movement tool budget";return}
            p.inventory.selectedSlot=slot;DungeonClearCombat.syncSlot();travelSlot=slot
            destinationIndex++;goal=null;rejected.clear();scannedCells=-1;planningSpent=0;Planner.clear(false);phase="Resolving"
            lastStatus="Next saved target ${destinationIndex+1}/${savedDestinations.size} in ${room.name}";return
        }
        val total=savedDestinations.size
        stop("Completed $total target(s) and secret routes in ${room.name}",false);message("Completed $total target(s) and secret routes in ${room.name}.")
    }
    private fun finish() {
        val room=target ?: return stop("Selected room unavailable")
        if(!inside(room.id))return stop("Arrival was outside the selected room; clear was not started")
        if(autoSecrets) {
            val real=ScanUtils.getRoomFromPos(mc.player!!.position()) ?: return stop("Secret room unavailable")
            AutoSecretRoutes.begin(real)
            phase="Secrets"
            return
        }
        if(savedDestinations.isNotEmpty()) {
            if(!atSavedDestination())return stop("Saved-target arrival was not confirmed at the requested block")
            NoammAddons.logger.info("[Crits Map Targets] Arrived target=${destinationIndex+1}/${savedDestinations.size} room=${room.name} block=${savedDestinations[destinationIndex].block}")
            val real=ScanUtils.getRoomFromPos(mc.player!!.position()) ?: return stop("Secret route room is no longer mapped")
            val route=savedDestinations[destinationIndex].steps
            if(route.isNotEmpty()){SecretRouteExecutor.begin(real,route);phase="Secrets";lastStatus="Running secret route for target ${destinationIndex+1}";return}
            advanceSavedTarget();return
        }
        if(clearOnArrival) {
            if(com.github.noamm9.untitled.autoclear.InventoryTools.beforeStart("map-clear-tools",com.github.noamm9.untitled.autoclear.InventoryTools.CLEAR){finish()}){phase="ClearTools";return}
            DungeonAutoClear.readinessError()?.let { return stop("Arrived, but cannot clear: $it") }
            DungeonAutoClear.start(confirmedMovement=true,plannerBaseline=originalPlanner,slotBaseline=originalSlot)
            if(!DungeonAutoClear.view().running)return stop("Arrived, but Auto Clear did not start")
            // Transfer the enabled planner and hotbar baseline without flushing the terrain cache.
            ownsPlanner=false;active=false;token++;canceled.set(true);phase="Idle";target=null;world=null
            message("Arrived in ${room.name}; Auto Clear started.")
        } else {
            stop("Arrived in ${room.name} (server confirmed)",false)
            message("Arrived in ${room.name}.")
        }
    }
    private fun message(text:String){lastStatus=text;ChatUtils.modMessage("[Crits Map] $text")}
}
