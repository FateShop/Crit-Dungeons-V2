package com.github.noamm9.untitled.features.impl.untitled

import com.github.noamm9.config.types.*
import com.github.noamm9.event.impl.*
import com.github.noamm9.features.Feature
import com.github.noamm9.untitled.autoclear.*
import com.github.noamm9.untitled.dungeonmap.DungeonRoomTravel
import com.github.noamm9.untitled.etherwarp.EtherwarpSnapshotCapture
import com.github.noamm9.untitled.etherwarp.EtherwarpPacketDiagnostics
import com.github.noamm9.untitled.etherwarp.core.*
import com.github.noamm9.untitled.etherwarp.core.Geometry.*
import com.github.noamm9.utils.ChatUtils
import com.github.noamm9.utils.dungeons.map.core.*
import com.github.noamm9.utils.dungeons.map.handlers.DungeonScanner
import com.github.noamm9.utils.dungeons.map.utils.ScanUtils
import com.github.noamm9.utils.items.EtherwarpHelper
import com.github.noamm9.utils.items.ItemUtils.skyblockId
import com.github.noamm9.utils.items.ItemUtils.lore
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.core.BlockPos
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.world.InteractionHand
import net.minecraft.world.entity.decoration.ArmorStand
import net.minecraft.world.level.ClipContext
import net.minecraft.world.phys.HitResult
import net.minecraft.world.phys.Vec3
import com.github.noamm9.utils.render.Render2D.drawString
import com.github.noamm9.utils.render.RenderHelper.width
import kotlin.math.ceil
import kotlin.math.sign

/** Explicit room-by-room run. Reuses Noamm door topology/key counters and the existing clear/travel controllers. */
object DungeonBloodClear:Feature(name="Clear to Blood",description="Clear each room on the Blood route, collect keys, open doors and stop on arrival in Blood.",
    toggled=false,jsonName="crits_clear_to_blood") {
    private val leapToOpener by ToggleSetting("Leap to Door Opener",true).jsonName("crits_blood_leap_door_opener")
        .withDescription("Use hotbar Infinileap to follow Noamm's last living Wither-door opener after clearing the current room.")
    private val maxMinutes by SliderSetting("Run Timeout",15,3,30,1," min").jsonName("crits_blood_timeout").hideIf {true}
    private val minimumHealth by SliderSetting("Recover Below Health",35,10,80,5," %").jsonName("crits_blood_health")
    private val startButton by ButtonSetting("Start Clear to Blood") {start()}
    private val stopButton by ButtonSetting("Stop Blood Run") {stop()}
    private val splits by ToggleSetting("Show Run Splits",true).jsonName("crits_blood_run_splits")
    private val timings=BloodRushTimings()
    private val splitHud=hudElement(name="crits_blood_run_splits_hud",centered={false}) { context: net.minecraft.client.gui.GuiGraphicsExtractor, example: Boolean ->
        val lines=if(example)listOf("Blood Rush · Run Splits", "Total Time: 12450 ms", "HyperionSpam: 3200 ms", "Waiting for Packets: 750 ms", "Calculating: 1800 ms", "Failed Route: 1200 ms", "Recalculating: 600 ms") else if(splits.value)timingLines() else emptyList()
        lines.forEachIndexed { i,text -> context.drawString(text,0,i*11,java.awt.Color.WHITE) }
        (lines.maxOfOrNull { it.width() } ?: 0).toFloat() to (lines.size*11).toFloat()
    } defaults { x=12f;y=140f;scale=1f }
    fun timingLines():List<String> {
        if(!timings.hasRun())return emptyList()
        val values=timings.snapshot()
        return buildList {
            add("${if(allRooms)"Clear All"else"Blood Rush"} · ${if(active) "Running" else "Finished"}")
            add("Total Time: ${values.values.sum()} ms")
            values.forEach { (label,ms)->add("$label: $ms ms${if(active&&label==timings.current()) " *" else ""}") }
            add("Failed routes: ${timings.failures()}")
        }
    }
    fun lastRouteFailure()=timings.failure()
    fun timingRouteStarted(){timings.beginRoute()}
    fun timingRouteFailed(reason:String){timings.routeFailed(reason)}
    fun timingRouteSucceeded(){timings.routeSucceeded()}
    /** Wall time attributed to the blocking controller state, including time between client ticks. */
    fun updateRunTiming() {
        if(!active)return
        val clear=DungeonAutoClear.view();val travel=DungeonRoomTravel.view();val planner=EtherwarpPathFinder.menuState()
        val detail=when {clear.running->clear.status;travel.running->travel.status;else->status}.lowercase()
        val label=when {
            status.startsWith("Paused")||status.contains("revival")->"Paused / revival"
            InventoryTools.busy()||DungeonRoomLoadouts.busy()->"Loadout / inventory"
            healthPausedAt!=0L->"Health recovery"
            phase=="Retry"->"Retry backoff"
            detail.contains("budget")||detail.contains("packet allowance")||detail.contains("packet-switch")->"Waiting for Packets"
            detail.contains("landing confirmation")||planner.pendingUse->"Waiting for landing"
            planner.status.startsWith("RECOVERING")->"Recalculating"
            planner.running&&(planner.status.contains("budget",true)||planner.status.contains("packet allowance",true))->"Waiting for Packets"
            detail.contains("terrain")||travel.phase=="WaitingTerrain"->"Terrain capture / validation"
            planner.planning||phase=="Planning"||travel.phase in setOf("Planning","Resolving")->if(timings.recalculating())"Recalculating" else "Calculating"
            planner.running->"Etherwarp movement"
            phase=="Leap"->"Infinileap"
            phase=="Loadout"||detail.contains("weapon")||detail.contains("spray; retaining")->"Loadout / inventory"
            detail.contains("impact")||detail.contains("wither impact") ->"HyperionSpam"
            detail.contains("mage beam")||detail.contains("ice spray")->"Mage beam / Ice Spray"
            detail.contains("map clear")||detail.contains("clear signal")->"Waiting for room clear"
            phase=="Clearing"->"Room / mob scanning"
            detail.contains("entrance gate")->"Entrance gate"
            phase=="Pickup"||detail.contains("key")->"Key pickup / spawn"
            phase in setOf("Door","WaitDoor","Reveal")->"Door interaction / opening"
            else->"Controller / scanning"
        }
        timings.state(label)
    }
    private var retryCount=0
    private var retryAt=0L
    private var retryReason=""
    private var active=false
    private var phase="Idle"
    private var status="Ready. Start in a mapped dungeon with the room-clear equipment and Etherwarp."
    private var world:ClientLevel?=null
    private var began=0L
    private var phaseAt=0L
    private var keyAt=0L
    private var healthPausedAt=0L
    private var pickupStartedAt=0L
    private var pickupEntity=-1
    private var pickupMoves=0
    private var pickupMovedAt=0L
    private var pickupInFlight=false
    private var defenseAt=0L
    private var defenseSelectedAt=0L
    private val pickupTried=mutableSetOf<BlockPos>()
    private var keySpawnUntil=0L
    private var originalSlot=-1
    private var expectedSlot=-1
    private var originalPlanner=false
    private var originalMap=false
    private var roomId:String?=null
    private var nextRoom:UniqueRoom?=null
    private var door:DoorTile?=null
    private var goal:BlockPos?=null
    private var afterMovement="Door"
    private var attempts=0
    private val rejected=mutableSetOf<BlockPos>()
    private val crossedDoors=mutableSetOf<String>()
    private val visitedRooms=mutableSetOf<String>()
    private var revealApproached=false
    private var entranceReported=false
    private fun doorId(d:DoorTile)="${d.x}:${d.z}"
    private var doorProbe:EtherwarpSnapshotCapture?=null
    private var probeKey:Pair<Int,Int>?=null
    private fun now()=System.nanoTime()/1_000_000
    private fun id(room:UniqueRoom)="${room.mainRoom.x}:${room.mainRoom.z}"
    private var allRooms=false
    fun allRoomsMode()=allRooms
    private fun combatRoom(room:UniqueRoom)=ClearAllFrontier.combatType(room.data.type.name)
    fun clearAllProgress():Pair<Int,Int> {
        val rooms=DungeonScanner.dungeonList.filterIsInstance<RoomTile>().mapNotNull {it.uniqueRoom}.distinctBy(::id).filter {combatRoom(it)&&!it.data.isUnknown()}
        return rooms.count {DungeonClearWorld.serverClear(it)} to rooms.size
    }
    data class View(val running:Boolean,val status:String,val phase:String="Idle",val currentRoom:String?=null,val nextRoom:String?=null,val allRooms:Boolean=false)
    fun view()=View(active,status,phase,currentRoom()?.name,nextRoom?.name,allRooms)
    override fun init() {
        register<TickEvent.End> {if(active)try {tick()} finally {updateRunTiming()}}
        register<WorldChangeEvent> {stop("World changed",false)}
        register<BlockChangeEvent> {
            val pos=event.pos.immutable()
            mc.execute { if(active && doorProbe?.contains(pos)==true)doorProbe=null }
        }
    }
    override fun onDisable(){super.onDisable();stop("Blood run disabled",false)}
    fun start(allRooms:Boolean=false) {
        if(com.github.noamm9.untitled.autoclear.AutomationServerGuard.blocked())return message(com.github.noamm9.untitled.autoclear.AutomationServerGuard.reason())
        if(active&&this.allRooms==allRooms)return report()
        if(active)stop("Dungeon clear mode changed",false)
        this.allRooms=allRooms
        if(allRooms){if(!DungeonClearAll.enabled)DungeonClearAll.toggle()}
        else if(DungeonClearAll.enabled)DungeonClearAll.toggle()
        DungeonBloodCamp.stop("Dungeon clear requested",false)
        if(InventoryTools.beforeStart("blood-tools",InventoryTools.CLEAR){start(allRooms)})return
        DungeonAutoClear.readinessError()?.let {return message(it)}
        val p=mc.player ?: return
        if((0..8).none { EtherwarpHelper.getEtherwarpDistance(p.inventory.getItem(it))!=null })return message("Put an Etherwarp item in your hotbar for door/room travel.")
        DungeonRoomTravel.stop("Clear to Blood requested",false);DungeonAutoClear.stop("Clear to Blood requested",false)
        if(!enabled)toggle()
        originalSlot=p.inventory.selectedSlot;expectedSlot=originalSlot
        originalPlanner=EtherwarpPathFinder.enabled;originalMap=InteractiveDungeonMap.enabled
        if(!EtherwarpPathFinder.enabled)EtherwarpPathFinder.toggle()
        retryCount=0;retryAt=0;retryReason="";world=mc.level;began=now();phaseAt=began;keyAt=0;healthPausedAt=0;phase="Room"
        crossedDoors.clear();visitedRooms.clear();revealApproached=false;entranceReported=false
        pickupInFlight=false;defenseAt=0;defenseSelectedAt=0;pickupStartedAt=0;keySpawnUntil=0;pickupEntity=-1;pickupMoves=0;pickupMovedAt=0;pickupTried.clear()
        currentRoom()?.let {current->
            visitedRooms.add(id(current))
            ScanUtils.lastKnownRoom?.takeIf {id(it)!=id(current)}?.let {previous->
                visitedRooms.add(id(previous))
                DungeonScanner.dungeonList.filterIsInstance<DoorTile>().firstOrNull {d->
                    val ids=d.roomTiles.mapNotNull {it.uniqueRoom?.let(::id)};id(current) in ids&&id(previous) in ids
                }?.let {crossedDoors.add(doorId(it))}
            }
        }
        roomId=null;nextRoom=null;door=null;goal=null;doorProbe=null;probeKey=null;attempts=0;rejected.clear();active=true
        timings.start()
        EtherwarpPacketDiagnostics.begin("blood-run")
        mc.gui.setScreen(null);status=if(allRooms)"Clear All: clearing normal and miniboss rooms" else "Clearing toward the next Wither/Blood door";message(status)
    }
    fun stop(reason:String="Clear to Blood stopped",notify:Boolean=true) {
        InventoryTools.cancel("blood-tools")
        InventoryTools.cancel("leap-tools")
        DungeonHealthRecovery.cancel("blood")
        if(!active)return
        com.github.noamm9.untitled.autoclear.AutomationJournal.stop("blood",reason,mapOf("clearAll" to allRooms,"phase" to phase,"status" to status,"nextRoom" to nextRoom?.name,"goal" to goal?.toString(),"door" to door?.let {"${it.x}:${it.z}"},"pickupMoves" to pickupMoves,"attempts" to attempts))
        timings.stop()
        active=false
        com.github.noamm9.NoammAddons.logger.info("[Crits Blood Splits] ${timingLines().joinToString(" | ")}; last failure=${timings.failure()}")
        DungeonDoorLeap.cancel();DungeonClearCombat.releaseBeam()
        DungeonRoomLoadouts.cancel("blood")
        DungeonAutoClear.stop(reason,false);DungeonRoomTravel.stop(reason,false);EtherwarpPathFinder.clear(false)
        if(!originalPlanner&&EtherwarpPathFinder.enabled)EtherwarpPathFinder.toggle()
        if(!originalMap&&InteractiveDungeonMap.enabled)InteractiveDungeonMap.toggle()
        if(!reason.contains("Manual",ignoreCase=true))mc.player?.let {if(originalSlot in 0..8){it.inventory.selectedSlot=originalSlot;DungeonClearCombat.syncSlot()}}
        phase="Idle";world=null;door=null;nextRoom=null;goal=null;doorProbe=null;probeKey=null;status=reason
        if(notify)message(reason)
        EtherwarpPacketDiagnostics.end("blood-run")
    }
    /** Retain the run request; reconcile from current server state before starting another child action. */
    fun recover(reason:String) {
        if(!active)return
        if(phase in setOf("Planning","Moving","Travel"))timingRouteFailed(reason)
        val reason=BloodRushRetryPolicy.rootReason(reason)
        retryCount=(retryCount+1).coerceAtMost(Int.MAX_VALUE-1)
        retryReason=reason;retryAt=now()+BloodRushRetryPolicy.delay(retryCount)
        AutomationJournal.retry("blood",reason,mapOf("phase" to phase,"retry" to retryCount,"delayMs" to BloodRushRetryPolicy.delay(retryCount)))
        DungeonDoorLeap.cancel();DungeonRoomLoadouts.cancel("blood")
        InventoryTools.cancel("blood-tools");InventoryTools.cancel("leap-tools")
        DungeonHealthRecovery.cancel("blood")
        DungeonAutoClear.stop("Blood Rush recovering: $reason",false)
        DungeonRoomTravel.stop("Blood Rush recovering: $reason",false)
        EtherwarpPathFinder.clear(false)
        roomId=null;nextRoom=null;door=null;goal=null;doorProbe=null;probeKey=null
        attempts=0;rejected.clear();pickupInFlight=false;pickupStartedAt=0;pickupMoves=0;pickupEntity=-1;pickupTried.clear();keyAt=0;keySpawnUntil=0
        healthPausedAt=0;expectedSlot=mc.player?.inventory?.selectedSlot ?: expectedSlot
        phase("Retry");status="Retry $retryCount: $reason"
        com.github.noamm9.NoammAddons.logger.info("[Crits Blood Retry] $status; will reconcile the current room after bounded backoff")
    }
    fun report()=message(status)
    private fun message(value:String)=ChatUtils.modMessage("[Crits ${if(allRooms)"Clear All"else"Blood"}] $value")
    private fun phase(value:String){phase=value;phaseAt=now()}
    private fun equip(slot:Int) {
        val p=mc.player ?: return
        if(p.inventory.selectedSlot!=slot){p.inventory.selectedSlot=slot;DungeonClearCombat.syncSlot()}
        expectedSlot=slot
    }
    private fun currentRoom()=mc.player?.let { ScanUtils.getRoomFromPos(it.position()) }
    fun pauseForHealthRecovery() {
        if(!active)return
        if(healthPausedAt==0L)healthPausedAt=now()
        if(phase in setOf("Planning","Moving")){goal=null;phase(afterMovement)}
    }
    fun resumeAfterHealthRecovery() {
        if(healthPausedAt==0L)return
        val duration=now()-healthPausedAt;healthPausedAt=0;began+=duration;phaseAt+=duration
        if(pickupStartedAt>0)pickupStartedAt+=duration
        if(keyAt>0)keyAt+=duration
    }
    private fun tick() {
        val p=mc.player ?: return stop("Disconnected",false)
        if(mc.level!==world || !com.github.noamm9.utils.location.LocationUtils.inDungeon || com.github.noamm9.utils.location.LocationUtils.inBoss)return stop("Left the dungeon room area")
        if(com.github.noamm9.utils.dungeons.DungeonListener.dungeonEnded)return stop("Dungeon run ended; no live room remains to retry")
        if(InventoryTools.busy()){status=InventoryTools.status;return}
        if(mc.gui.screen()!=null&&!DungeonDoorLeap.ownsScreen()&&!DungeonRoomLoadouts.ownsScreen("blood")&&!(phase=="Clearing"&&DungeonRoomLoadouts.ownsScreen("combat"))) {
            if(phase!="Retry")recover("Waiting for the open menu to close")
            status="Paused: close the menu to resume Blood Rush";return
        }
        if(!p.isAlive||com.github.noamm9.utils.dungeons.DungeonListener.thePlayer?.isDead==true) {
            if(phase!="Retry")recover("Waiting for revival")
            status="Waiting for revival; Blood Rush remains active";return
        }
        if(!EtherwarpPathFinder.enabled)EtherwarpPathFinder.toggle()
        if(mc.options.keyUp.isDown||mc.options.keyDown.isDown||mc.options.keyLeft.isDown||mc.options.keyRight.isDown||mc.options.keyJump.isDown||mc.options.keyAttack.isDown||mc.options.keyUse.isDown) {
            if(phase!="Retry")recover("Waiting for manual input to finish")
            status="Paused for manual input; release controls to resume Blood Rush";return
        }
        if(phase=="Retry") {
            if(now()<retryAt){status="Retry $retryCount pending: $retryReason";return}
            expectedSlot=p.inventory.selectedSlot;phase("Room")
            status="Retry $retryCount: checking the current room and server clear state"
        }
        if(phase=="Leap") {
            when(DungeonDoorLeap.tick()) {
                DungeonDoorLeap.Result.BUSY -> {status=DungeonDoorLeap.status;return}
                DungeonDoorLeap.Result.FAILED -> return recover(DungeonDoorLeap.status)
                DungeonDoorLeap.Result.ARRIVED -> {
                    status=DungeonDoorLeap.status;message(status)
                    door?.let {crossedDoors.add(doorId(it))}
                    val traversed=DungeonDoorLeap.traversedRooms()
                    visitedRooms.addAll(traversed)
                    traversed.zipWithNext().forEach { (a,b)->
                        DungeonScanner.dungeonList.filterIsInstance<DoorTile>().filter {d->
                            val adjacent=d.roomTiles.mapNotNull {it.uniqueRoom?.let(::id)}
                            a in adjacent&&b in adjacent
                        }.forEach {crossedDoors.add(doorId(it))}
                    }
                    roomId=null;door=null;nextRoom=null;goal=null;doorProbe=null;probeKey=null
                    attempts=0;rejected.clear();keyAt=0;phase("Room")
                }
                DungeonDoorLeap.Result.UNAVAILABLE -> {
                    com.github.noamm9.NoammAddons.logger.info("[Crits Blood Leap] ${DungeonDoorLeap.status}")
                    roomId=null;door=null;nextRoom=null;goal=null;phase("Room")
                }
            }
            expectedSlot=p.inventory.selectedSlot
        }
        when(DungeonHealthRecovery.handle("blood",minimumHealth.value.toDouble())) {
            DungeonHealthRecovery.Result.BUSY -> {status=DungeonHealthRecovery.status;return}
            DungeonHealthRecovery.Result.FAILED -> return recover(DungeonHealthRecovery.status)
            else -> Unit
        }
        val room=currentRoom() ?: run {status="Waiting for Noamm to identify the current room";if(now()-phaseAt>10000)recover("Current room remains unmapped");return}
        if(!allRooms&&room.data.type==RoomType.BLOOD) {
            stop("Reached Blood room; clear-to-Blood run complete")
            DungeonBloodCamp.onBloodArrival()
            return
        }
        if(phase !in setOf("Room","Travel") && roomId!=null && id(room)!=roomId)return recover("Room changed unexpectedly during $phase")
        val transit=phase in setOf("Door","Pickup","Planning","Moving","Travel","WaitDoor","Loadout","Reveal")
        val clearRoom=phase=="Room"&&(room.data.type in setOf(RoomType.ENTRANCE,RoomType.FAIRY)||DungeonClearWorld.serverClear(room))
        if(!allRooms&&leapToOpener.value&&(transit||clearRoom)&&!DungeonRoomLoadouts.busy()) {
            val planner=EtherwarpPathFinder.menuState()
            if(planner.pendingUse) {
                if(DungeonDoorLeap.candidate(visitedRooms,false,recoverTool=false)!=null)EtherwarpPathFinder.requestCombatPause()
            } else {
                val candidate=DungeonDoorLeap.candidate(visitedRooms,false)
                if(candidate!=null&&DungeonDoorLeap.begin(candidate)) {
                    DungeonRoomTravel.stop("Following teammate door opener with Infinileap",false)
                    EtherwarpPathFinder.clear(false)
                    phase("Leap");status="Leaping to door opener $candidate";return
                }
            }
        }
        if(InventoryTools.busy()){status=InventoryTools.status;return}
        if(phase in setOf("Pickup","Door","WaitDoor","Reveal")&&!DungeonRoomLoadouts.busy()&&defendWhileWaiting(room))return
        when(phase) {
            "Room" -> {
                roomId=id(room)
                if(room.data.type in setOf(RoomType.PUZZLE,RoomType.TRAP))return recover("Route enters ${room.data.type.name.lowercase()}; automatic puzzle/trap solving is not supported")
                val safeClear=DungeonClearWorld.serverClear(room)&&DungeonClearWorld.nearbyHostiles(room).none {it.entity.position().distanceTo(p.position())<=5}
                if(allRooms&&room.data.isUnknown()){status="Clear All: waiting for room identification";return}
                if(DungeonBloodPolicy.next(false,if(allRooms)combatRoom(room)else room.data.type !in setOf(RoomType.ENTRANCE,RoomType.FAIRY),safeClear,false,false,0)==DungeonBloodPolicy.Action.CLEAR) {
                    if(!DungeonAutoClear.view().running)DungeonAutoClear.start(confirmedMovement=true)
                    if(InventoryTools.busy()){status=InventoryTools.status;return}
                    if(!DungeonAutoClear.view().running)return recover("Could not start room clear: ${DungeonAutoClear.view().status}")
                    phase("Clearing");status="Clearing all sections of ${room.name}";return
                }
                if(!collectKeyBeforeExit(room))chooseDoor(room)
            }
            "Clearing" -> {
                status="Clearing ${room.name}: ${DungeonAutoClear.view().status}"
                if(DungeonAutoClear.view().running)return
                if(DungeonAutoClear.completedRoomId()!=roomId)return recover("Room clear stopped before confirmation: ${DungeonAutoClear.view().status}")
                keySpawnUntil=now()+500;phase("Room")
            }
            "Door" -> handleDoor(room)
            "Pickup" -> {if(!collectKeyBeforeExit(room))chooseDoor(room)}
            "Planning" -> {
                if(afterMovement=="Door"&&door?.let {observe(it).passage==DungeonDoorPassage.State.OPEN&&kotlin.math.hypot(p.x-it.x,p.z-it.z)<=6.0}==true) {
                    EtherwarpPathFinder.clear(false);travelNext();return
                }
                if(p.inventory.selectedSlot!=expectedSlot)return recover("Manual hotbar change; Blood run stopped")
                val state=EtherwarpPathFinder.menuState();val route=state.route
                if(route==null){if(!state.planning||now()-phaseAt>5000)rejectGoal();return}
                if(route.steps().isEmpty()) {if(route.status()==EtherwarpPathSearch.Status.OPTIMAL_PROVEN)phase(afterMovement)else rejectGoal();return}
                if(route.steps().any { id(ScanUtils.getRoomFromPos(Vec3(it.landing().x(),it.landing().y(),it.landing().z())) ?: return recover("Door approach reaches unmapped terrain"))!=roomId })return recover("Door approach would leave the current room")
                if(!EtherwarpPathFinder.routeTerrainReady()){status="Waiting for door-route terrain validation";if(now()-phaseAt>5000)rejectGoal();return}
                EtherwarpPathFinder.runAutomaticRoute()
                if(!EtherwarpPathFinder.menuState().running)return recover("Door approach could not start: ${EtherwarpPathFinder.menuState().status}")
                phase("Moving")
            }
            "Moving" -> {
                val state=EtherwarpPathFinder.menuState()
                if(state.running)return
                if(state.route==null||state.step<state.route.steps().size) {
                    if(state.replanUnsentAim){rejectGoal();return}
                    return recover("Door approach interrupted: ${state.status}")
                }
                if(pickupInFlight){pickupMovedAt=now();pickupInFlight=false}
                EtherwarpPathFinder.clear(false);phase(afterMovement)
            }
            "WaitDoor" -> {
                val loadout=nextRoom?.let {DungeonRoomLoadouts.ensure("blood",it)} ?: DungeonRoomLoadouts.State.DONE
                if(loadout==DungeonRoomLoadouts.State.FAILED)return recover(DungeonRoomLoadouts.status)
                if(loadout==DungeonRoomLoadouts.State.BUSY){status="${DungeonRoomLoadouts.status}; waiting for door";return}
                expectedSlot=p.inventory.selectedSlot
                if(door?.let { observe(it).passage==DungeonDoorPassage.State.OPEN }==true)travelNext()
                else if(now()-phaseAt>5000)recover("Door did not open after the right click; stopped without spamming it")
            }
            "Loadout" -> travelNext()
            "Travel" -> {
                if(DungeonRoomTravel.running()){status="Traveling into ${nextRoom?.name}";return}
                if(nextRoom?.let(::id)!=id(room))return recover("Next-room travel stopped: ${nextRoom?.let { DungeonRoomTravel.statusFor(id(it)) }}")
                door?.let {crossedDoors.add(doorId(it))};visitedRooms.add(id(room))
                keyAt=0;attempts=0;rejected.clear();phase("Room")
            }
            "Reveal" -> {
                val d=door ?: return recover("Next doorway is no longer mapped")
                nextRoom=d.roomTiles.mapNotNull {it.uniqueRoom}.firstOrNull {id(it)!=roomId}
                if(nextRoom!=null){travelNext();return}
                status="Approaching the next doorway; waiting for its adjacent room to load"
                if(!revealApproached) {
                    revealApproached=true
                    val side=d.roomTiles.firstOrNull {it.uniqueRoom?.let(::id)==roomId}
                    if(side!=null) {
                        val near=findLanding(room,d.x+sign((side.x-d.x).toDouble())*2.5,d.z+sign((side.z-d.z).toDouble())*2.5,69.0,3.5)
                        if(near!=null&&p.position().distanceTo(Vec3(near.x+.5,near.y+1.0,near.z+.5))>1){move(near,"Reveal");return}
                    }
                }
                if(now()-phaseAt>10000)recover("The room immediately beyond the doorway is still unloaded; stopped before entering unknown terrain")
            }
        }
    }
    /** Do not leave a visible uncollected key behind on the way through an open Fairy entrance. */
    private fun collectKeyBeforeExit(room:UniqueRoom):Boolean {
        val p=mc.player ?: return false
        val key=mc.level?.entitiesForRendering()?.filterIsInstance<ArmorStand>()?.filter {
            !it.isRemoved&&ScanUtils.getRoomFromPos(it.position())===room&&when(DungeonClearPolicy.plain(it.customName?.string.orEmpty())) {
                "Wither Key"->DoorType.WITHER.keys<1
                "Blood Key"->DoorType.BLOOD.keys<1
                else->false
            }
        }?.minByOrNull {it.position().distanceTo(p.position())}
        if(key==null) {
            if(now()<keySpawnUntil){status="Room clear confirmed; checking for its key drop";return true}
            pickupStartedAt=0;pickupEntity=-1;return false
        }
        if(phase!="Pickup")phase("Pickup")
        status="Collecting ${DungeonClearPolicy.plain(key.customName?.string.orEmpty())} before leaving ${room.name}"
        approachKey(room,key,"Pickup")
        return true
    }
    private fun approachKey(room:UniqueRoom,key:ArmorStand,after:String) {
        val p=mc.player ?: return
        if(pickupEntity!=key.id){pickupEntity=key.id;pickupStartedAt=now();pickupMoves=0;pickupMovedAt=0;pickupTried.clear()}
        if(now()-pickupStartedAt>15000){recover("Key pickup was not confirmed after $pickupMoves nearby repositionings");return}
        val initial=pickupTried.isEmpty()
        if(!initial&&!com.github.noamm9.untitled.autoclear.KeyPickupRecovery.mayReposition(now()-pickupStartedAt,now()-pickupMovedAt,pickupMoves))return
        val near=findLanding(room,key.x,key.z,key.y,3.5,pickupTried) ?: return
        pickupTried.add(near)
        val feet=Vec3(near.x+.5,near.y+1.0,near.z+.5)
        if(p.position().distanceTo(feet)<=.75){pickupMovedAt=now();return}
        if(!initial)pickupMoves++
        pickupMovedAt=now()
        com.github.noamm9.NoammAddons.logger.info("[Crits Blood] Key pickup reposition entity=${key.id} key=${key.customName?.string} target=$near retry=$pickupMoves elapsed=${now()-pickupStartedAt}ms")
        pickupInFlight=true;move(near,after)
    }
    private fun defendWhileWaiting(room:UniqueRoom):Boolean {
        val p=mc.player ?: return false
        if(EtherwarpPathFinder.menuState().pendingUse)return false
        val threats=(DungeonClearWorld.scan(room)+DungeonClearWorld.nearbyHostiles(room)).distinctBy {it.entity.id}
        val target=threats.filter {it.entity.position().distanceTo(p.position())<=(if(it.lcmTarget)15.0 else 5.0)&&DungeonClearWorld.visible(p.eyePosition,DungeonClearWorld.aimPoint(it.entity))}
            .sortedWith(compareBy<DungeonClearWorld.Mob> {!it.lcmTarget}.thenBy {it.entity.distanceToSqr(p)}).firstOrNull() ?: return false
        val ids=if(target.lcmTarget)setOf("DARK_CLAYMORE")else InventoryTools.BLADES
        val supply=InventoryTools.ensure("blood-tools",ids)
        if(supply==InventoryTools.State.BUSY){status=InventoryTools.status;return true}
        if(supply!=InventoryTools.State.READY)return false
        val slot=(0..8).firstOrNull {p.inventory.getItem(it).skyblockId in ids} ?: return false
        if(p.inventory.selectedSlot!=slot) {
            if(!EtherwarpPacketDiagnostics.allowAction("equip key-wait defense",1))return true
            equip(slot);defenseSelectedAt=now();return true
        }
        status="Defending while waiting for the key: ${target.entity.name.string}"
        if(now()-defenseAt<350)return true
        if(target.lcmTarget) {
            if(!EtherwarpPacketDiagnostics.allowAction("key-wait mage beam",DungeonClearCombat.beamCost(DungeonClearWorld.aimPoint(target.entity))))return true
            DungeonClearCombat.beam(DungeonClearWorld.aimPoint(target.entity))
        } else {
            val item=p.inventory.getItem(slot)
            val mana=item.lore.map(DungeonClearPolicy::plain).firstOrNull {it.contains("Mana Cost:")}?.substringAfter("Mana Cost:")?.let {Regex("[\\d,.]+").find(it)?.value?.replace(",","")?.toDoubleOrNull()} ?: return false
            if(p.cooldowns.isOnCooldown(item)||com.github.noamm9.utils.ActionBarParser.currentMana+com.github.noamm9.utils.ActionBarParser.overflowMana<mana)return false
            val aim=p.position().add(0.0,-.2,0.0)
            val landing=DungeonImpactMovement.predict(aim) ?: return false
            if(landing.distanceTo(p.position())>1.25||!DungeonImpactMovement.safeLanding(landing,room))return false
            if(!EtherwarpPacketDiagnostics.allowAction("key-wait defensive Wither Impact",1))return true
            if(!DungeonClearCombat.cast(aim))return false
        }
        defenseAt=now()
        com.github.noamm9.NoammAddons.logger.info("[Crits Blood Defense] target=${target.entity.id} lcm=${target.lcmTarget} phase=$phase position=${p.position()}")
        return true
    }
    private fun chooseDoor(room:UniqueRoom) {
        val doors=DungeonScanner.dungeonList.filterIsInstance<DoorTile>()
        val rooms=DungeonScanner.dungeonList.filterIsInstance<RoomTile>().mapNotNull {it.uniqueRoom}.distinctBy(::id)
        val edges=doors.mapNotNull {d->
            val adjacent=d.roomTiles.mapNotNull {it.uniqueRoom?.let(::id)}.distinct()
            if(adjacent.isEmpty())null else DungeonBloodFrontier.Door(doorId(d),adjacent[0],adjacent.getOrNull(1),d.type==DoorType.WITHER||d.type==DoorType.BLOOD)
        }
        val blocked=rooms.filter {it.data.type in setOf(RoomType.PUZZLE,RoomType.TRAP)}.map(::id).toSet()
        if(allRooms) {
            val allBlocked=blocked+rooms.filter {it.data.type==RoomType.BLOOD}.map(::id)
            val allEdges=doors.filter {it.type!=DoorType.BLOOD||room.data.type==RoomType.BLOOD}.mapNotNull {d->
                val adjacent=d.roomTiles.mapNotNull {it.uniqueRoom?.let(::id)}.distinct()
                if(adjacent.isEmpty())null else ClearAllFrontier.Door(doorId(d),adjacent[0],adjacent.getOrNull(1),d.type==DoorType.WITHER&&d.type.keys<1&&observe(d).passage!=DungeonDoorPassage.State.OPEN)
            }
            val result=ClearAllFrontier.next(id(room),rooms.map {ClearAllFrontier.Room(id(it),combatRoom(it),!it.data.isUnknown(),DungeonClearWorld.serverClear(it))},allEdges,allBlocked,crossedDoors)
            when(result.action()) {
                ClearAllFrontier.Action.COMPLETE->{
                    if(!DungeonScanner.hasScanned){status="Clear All: identified combat rooms cleared; waiting for Noamm's full map scan";return}
                    stop("Clear All complete: ${result.total()} combat rooms server-confirmed cleared")
                    return
                }
                ClearAllFrontier.Action.WAIT->{status="Clear All: ${result.remaining()} uncleared / ${result.total()} identified combat rooms; waiting for connected rooms/doors";return}
                else->Unit
            }
            val selected=doors.firstOrNull {doorId(it)==result.door()} ?: return
            nextRoom=rooms.firstOrNull {id(it)==result.next()};door=selected;attempts=0;rejected.clear();revealApproached=false;phase("Door")
            status="Clear All: ${result.total()-result.remaining()}/${result.total()} cleared; next ${nextRoom?.name ?: "unidentified room"}"
            return
        }
        val step=DungeonBloodFrontier.next(id(room),edges,crossedDoors,visitedRooms,blocked)
        if(step==null){status="Waiting for a nearby Wither/Blood doorway to be discovered";if(now()-phaseAt>10000)recover("No unvisited doorway is currently mapped near the cleared rooms");return}
        val selected=doors.first {doorId(it)==step.door()}
        val next=rooms.firstOrNull {id(it)==step.nextRoom()}
        nextRoom=next;door=selected;attempts=0;rejected.clear();revealApproached=false;phase("Door")
        status="Next doorway: ${selected.type}; ${next?.name ?: "adjacent room loading"}"
        com.github.noamm9.NoammAddons.logger.info("[Crits Blood] Local door selected ${room.name} -> ${next?.name ?: "unknown"} at ${selected.x},${selected.z}; metadata=${selected.type} opened=${selected.opened}; full Blood route not required")
    }

    private fun nearbyDoorBlockCounts(door: DoorTile): Map<String, Int> {
        val level = mc.level ?: return emptyMap()
        val counts = mutableMapOf<String, Int>()
        for (x in door.x - 1..door.x + 1) {
            for (z in door.z - 1..door.z + 1) {
                for (y in 68..72) {
                    val block = level.getBlockState(BlockPos(x, y, z)).block
                    val name = BuiltInRegistries.BLOCK.getKey(block).toString()
                    counts[name] = (counts[name] ?: 0) + 1
                }
            }
        }
        return counts
    }

    private fun handleDoor(room:UniqueRoom) {
        val d=door ?: return recover("Door no longer available")
        val observation=observe(d)
        if(observation.passage==DungeonDoorPassage.State.OPEN) {
            com.github.noamm9.NoammAddons.logger.info("[Crits Blood] Doorway physically open ${room.name} -> ${nextRoom?.name}; crossing without a key/click (metadata=${d.type}, opened=${d.opened})")
            travelNext();return
        }
        val entrance=room.data.type==RoomType.ENTRANCE||d.type==DoorType.ENTRANCE
        if(DungeonDoorPassage.waitForEntrance(entrance,observation.passage,observation.keyType!=null,now()-phaseAt)) {
            if(!entranceReported&&observation.passage==DungeonDoorPassage.State.BLOCKED) {
                entranceReported=true
                val blocks = nearbyDoorBlockCounts(d)
                com.github.noamm9.NoammAddons.logger.info("[Crits Blood] Waiting for physical entrance gate at ${d.x},${d.z}; metadata=${d.type} opened=${d.opened}; nearby blocks=$blocks")
            }
            status="Waiting for the dungeon entrance gate to physically open"
            return
        }
        if(entrance&&observation.keyType==null&&now()-phaseAt>=10000)return recover("Entrance gate remains blocked after 10 seconds; check the starting doorway")
        if(observation.passage==DungeonDoorPassage.State.UNKNOWN) {
            status="Waiting for loaded doorway geometry"
            if(now()-phaseAt>5000)recover("Doorway terrain is not available; stopped before clicking or crossing")
            return
        }
        if(observation.keyType==null) {
            if(!DungeonDoorPassage.tryUnkeyedRoute(observation.passage,false,now()-phaseAt)) {
                status="Rechecking doorway after lock blocks disappeared";return
            }
            val blocks = nearbyDoorBlockCounts(d)
            com.github.noamm9.NoammAddons.logger.info("[Crits Blood] Unkeyed walking obstruction ${room.name} -> ${nextRoom?.name} door=${d.x},${d.z} metadata=${d.type} opened=${d.opened} blocks=$blocks; attempting normal ray/landing-validated room route, without a door click")
            travelNext();return
        }
        val required=observation.keyType
        val action=DungeonBloodPolicy.next(false,false,true,true,false,required.keys)
        if(action==DungeonBloodPolicy.Action.WAIT_KEY) {
            if(keyAt==0L)keyAt=now()
            status="Waiting/looking for a ${required.name.lowercase()} key (Noamm has ${required.keys.coerceAtLeast(0)})"
            if(now()-keyAt>15000)return recover("No confirmed ${required.name.lowercase()} key available for the next door")
            val key=mc.level?.entitiesForRendering()?.filterIsInstance<ArmorStand>()?.filter { !it.isRemoved &&
                DungeonClearPolicy.plain(it.customName?.string.orEmpty())==(if(required==DoorType.BLOOD)"Blood Key" else "Wither Key") && ScanUtils.getRoomFromPos(it.position())===room }
                ?.minByOrNull {it.position().distanceTo(mc.player!!.position())}
            if(key!=null)approachKey(room,key,"Door")
            return
        }
        when(clickDoor(d,required)){DoorClick.SENT,DoorClick.WAIT->return;DoorClick.UNREACHABLE->Unit}
        val neighbor=d.roomTiles.firstOrNull {it.uniqueRoom?.let(::id)==id(room)} ?: return recover("Door's current side is unknown")
        val x=d.x+sign((neighbor.x-d.x).toDouble())*2.5
        val z=d.z+sign((neighbor.z-d.z).toDouble())*2.5
        val near=findLanding(room,x,z,69.0,3.5)
        if(near==null)return recover("No loaded safe landing within reach of the door")
        if(mc.player!!.position().distanceTo(Vec3(near.x+.5,near.y+1.0,near.z+.5))<.5) {
            rejected.add(near);attempts++
            if(attempts>=4)recover("Door face remains blocked from the available near-side positions")
            return
        }
        move(near,"Door")
    }
    private fun findLanding(room:UniqueRoom,x:Double,z:Double,y:Double,maxDistance:Double,extraRejected:Set<BlockPos> = emptySet()):BlockPos? {
        val p=mc.player ?: return null;val level=mc.level ?: return null
        val candidates=mutableListOf<Pair<BlockPos,Double>>()
        for(dx in -1..1)for(dz in -1..1)for(dy in -3..2) {
            val pos=BlockPos.containing(x+dx,y+dy-1,z+dz)
            if(pos in rejected||pos in extraRejected||!level.hasChunk(pos.x shr 4,pos.z shr 4))continue
            val top=level.getBlockState(pos).getCollisionShape(level,pos).toAabbs().filter {it.minX<=.5&&it.maxX>=.5&&it.minZ<=.5&&it.maxZ>=.5}.maxOfOrNull {it.maxY} ?: continue
            val feet=Vec3(pos.x+.5,pos.y+ceil(top),pos.z+.5)
            if(feet.distanceTo(Vec3(x,y,z))>maxDistance||!DungeonImpactMovement.safeLanding(feet,room))continue
            candidates.add(pos to (p.position().distanceTo(feet)*.1+feet.distanceTo(Vec3(x,y,z))*8))
        }
        return candidates.minByOrNull {it.second}?.first
    }
    private fun move(pos:BlockPos,after:String) {
        val p=mc.player ?: return
        val slot=(0..8).firstOrNull {EtherwarpHelper.getEtherwarpDistance(p.inventory.getItem(it))!=null} ?: return recover("Etherwarp item missing")
        equip(slot);goal=pos;afterMovement=after
        EtherwarpPathFinder.requestRoomTerrain(listOf(p.blockPosition(),pos));EtherwarpPathFinder.setTarget(pos,notify=false)
        EtherwarpPathFinder.calculate(forPacketRun=true);phase("Planning");status="Approaching ${if(door?.type==DoorType.BLOOD) "Blood" else "Wither"} door/key"
    }
    private fun rejectGoal() {
        timingRouteFailed("Door/key route rejected: ${EtherwarpPathFinder.menuState().status}")
        if(pickupInFlight){pickupMovedAt=now();pickupInFlight=false}
        goal?.let(rejected::add);attempts++;EtherwarpPathFinder.clear(false)
        if(attempts>=4)recover("Could not reach the next door/key after four landing attempts")else phase(afterMovement)
    }
    private data class DoorObservation(val passage:DungeonDoorPassage.State,val keyType:DoorType?)
    private fun observe(d:DoorTile):DoorObservation {
        val p=mc.player ?: return DoorObservation(DungeonDoorPassage.State.UNKNOWN,null)
        val level=mc.level ?: return DoorObservation(DungeonDoorPassage.State.UNKNOWN,null)
        val key=d.x to d.z
        if(probeKey!=key){probeKey=key;doorProbe=null}
        val capture=doorProbe ?: EtherwarpSnapshotCapture(level,Block(d.x-3,65,d.z-3),7,10,7,0).also {doorProbe=it}
        capture.advance(2_000_000,512)
        if(!capture.done)return DoorObservation(DungeonDoorPassage.State.UNKNOWN,null)
        doorProbe=null
        if(capture.chunksChanged())return DoorObservation(DungeonDoorPassage.State.UNKNOWN,null)
        val neighbors=d.roomTiles
        val alongX=neighbors.firstOrNull()?.let {it.x!=d.x}
            ?: return DoorObservation(DungeonDoorPassage.State.UNKNOWN,null)
        val state=DungeonDoorPassage.probe(capture.freeze(),d.x,d.z,alongX,p.bbWidth.toDouble(),maxOf(1.8,p.bbHeight.toDouble()))
        var witherBlocks=0;var bloodBlocks=0
        for(x in d.x-1..d.x+1)for(z in d.z-1..d.z+1)for(y in 69..72) {
            val block=level.getBlockState(BlockPos(x,y,z)).block
            if(block==DoorType.BLOOD.source)bloodBlocks++
            else if(block==DoorType.WITHER.source)witherBlocks++
        }
        val type=when {
            bloodBlocks>witherBlocks -> DoorType.BLOOD
            witherBlocks>bloodBlocks -> DoorType.WITHER
            bloodBlocks>0 && d.type==DoorType.BLOOD -> DoorType.BLOOD
            witherBlocks>0 -> DoorType.WITHER
            else -> null
        }
        return DoorObservation(state,type)
    }
    private enum class DoorClick { SENT,WAIT,UNREACHABLE }
    private fun clickDoor(d:DoorTile,required:DoorType):DoorClick {
        val p=mc.player ?: return DoorClick.UNREACHABLE;val level=mc.level ?: return DoorClick.UNREACHABLE;val gameMode=mc.gameMode ?: return DoorClick.UNREACHABLE
        val hits=mutableListOf<net.minecraft.world.phys.BlockHitResult>()
        for(x in d.x-1..d.x+1)for(z in d.z-1..d.z+1)for(y in 69..72) {
            val pos=BlockPos(x,y,z)
            if(level.getBlockState(pos).block!=required.source)continue
            val point=Vec3(x+.5,y+.5,z+.5)
            val hit=level.clip(ClipContext(p.eyePosition,point,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p))
            if(hit.type==HitResult.Type.BLOCK && p.eyePosition.distanceTo(hit.location)<=3.5 &&
                kotlin.math.abs(hit.blockPos.x-d.x)<=1&&kotlin.math.abs(hit.blockPos.z-d.z)<=1&&hit.blockPos.y in 69..72&&
                level.getBlockState(hit.blockPos).block==required.source)hits.add(hit)
        }
        val hit=hits.minByOrNull {p.eyePosition.distanceTo(it.location)} ?: return DoorClick.UNREACHABLE
        val slot=(0..8).firstOrNull {p.inventory.getItem(it).isEmpty} ?: (0..8).firstOrNull {p.inventory.getItem(it).skyblockId=="DARK_CLAYMORE"} ?: return DoorClick.UNREACHABLE
        if(p.inventory.selectedSlot!=slot) {
            if(!EtherwarpPacketDiagnostics.allowAction("equip door interaction item",1))return DoorClick.WAIT
            equip(slot);return DoorClick.WAIT
        }
        val cost=1
        if(!EtherwarpPacketDiagnostics.allowAction("door click",cost)){status="Waiting for packet allowance to right-click door";return DoorClick.WAIT}
        // Vanilla's block-use packet carries position, face and hit vector; no artificial look/restore needed.
        gameMode.useItemOn(p,InteractionHand.MAIN_HAND,hit)
        com.github.noamm9.NoammAddons.logger.info("[Crits Blood] Right-clicked $required door at ${hit.blockPos}, keys=${required.keys}, actionPackets=$cost; waiting for open confirmation")
        phase("WaitDoor");status="Clicked door; waiting for server open confirmation"
        // Door interaction is queued FIRST; switch armor while the server opens it.
        nextRoom?.let {DungeonRoomLoadouts.ensure("blood",it)}
        return DoorClick.SENT
    }
    private fun travelNext() {
        if(nextRoom==null)nextRoom=door?.roomTiles?.mapNotNull {it.uniqueRoom}?.firstOrNull {id(it)!=roomId}
        val next=nextRoom ?: run {phase("Reveal");return}
        // For an already-open doorway, reach its current-room side before changing gear.
        val d=door
        val p=mc.player
        if(d!=null&&p!=null&&DungeonRoomLoadouts.needsSwitch(next)&&kotlin.math.hypot(p.x-d.x,p.z-d.z)>6.0) {
            val current=currentRoom()
            val side=d.roomTiles.firstOrNull {it.uniqueRoom?.let(::id)==roomId}
            if(current!=null&&side!=null) {
                val near=findLanding(current,d.x+sign((side.x-d.x).toDouble())*3,d.z+sign((side.z-d.z).toDouble())*3,69.0,3.0)
                if(near!=null){move(near,"Door");return}
            }
        }
        when(DungeonRoomLoadouts.ensure("blood",next)) {
            DungeonRoomLoadouts.State.BUSY -> {if(phase!="Loadout")phase("Loadout");status=DungeonRoomLoadouts.status;return}
            DungeonRoomLoadouts.State.FAILED -> return recover(DungeonRoomLoadouts.status)
            else -> expectedSlot=mc.player?.inventory?.selectedSlot ?: return
        }
        EtherwarpPathFinder.clear(false)
        if(!InteractiveDungeonMap.travelTo(id(next)))return recover("Next room is not available in the interactive map yet")
        phase("Travel");status="Traveling to ${next.name}"
    }
}
