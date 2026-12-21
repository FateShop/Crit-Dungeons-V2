package com.github.noamm9.untitled.autoclear

import com.github.noamm9.NoammAddons
import com.github.noamm9.untitled.features.impl.untitled.EtherwarpPathFinder as Planner
import com.github.noamm9.untitled.dungeonmap.DungeonRoomLandingSelector
import com.github.noamm9.untitled.etherwarp.core.*
import com.github.noamm9.untitled.etherwarp.core.Geometry.*
import com.github.noamm9.utils.dungeons.map.core.UniqueRoom
import com.github.noamm9.utils.dungeons.map.handlers.DungeonScanner
import com.github.noamm9.utils.dungeons.map.utils.ScanUtils
import net.minecraft.core.BlockPos
import net.minecraft.world.phys.Vec3
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/** Owned by one explicit Auto Clear session. Empty entity scans trigger coverage, never completion. */
internal class DungeonRoomSearch {
    private val mc get()=NoammAddons.mc
    var active=false;private set
    var status="";private set
    var failure:String?=null;private set
    private var phase="Acquire"
    private var goal:Block?=null
    private var goalFeet:Vec?=null
    private var started=0L
    private var planStarted=0L
    private var waitUntil=0L
    private var resolveAt=0L
    private var busy=false
    private var serial=0L
    private var canceled=AtomicBoolean(false)
    private var rounds=0
    private val visited=mutableListOf<Vec>()
    private val attempted=mutableListOf<Vec>()
    private val rejected=mutableSetOf<Block>()
    private val worker=Executors.newSingleThreadExecutor { task->Thread(task,"Crits Clear Room Search").apply {isDaemon=true} }

    fun reset() {
        canceled.set(true);serial++;active=false;busy=false;phase="Acquire";goal=null;goalFeet=null
        visited.clear();attempted.clear();rejected.clear();rounds=0;started=0;failure=null;waitUntil=0;resolveAt=0
    }
    /** Record actual player positions during combat as well as exploration, never planned destinations. */
    fun observe(position:Vec3) {
        val point=Vec(position.x,position.y,position.z)
        if(visited.none {it.distance(point)<4.0})visited.add(point)
    }
    fun suspendForCombat() {
        if(phase=="Planning")Planner.clear(false)
        canceled.set(true);serial++;active=false;busy=false;goal=null;goalFeet=null;phase="Acquire"
    }
    private fun abandon(time:Long) {
        goalFeet?.let(attempted::add);goal?.let(rejected::add);Planner.clear(false);goal=null;goalFeet=null;phase="Acquire";waitUntil=time+DungeonRoomSearchPolicy.ABANDON_RETRY_MS
    }
    private fun arrived(time:Long) {
        mc.player?.position()?.let(::observe)
        // Arrival within tolerance retires the exact goal too, even when its feet differ from actual feet.
        goal?.let(rejected::add)
        Planner.clear(false);goal=null;goalFeet=null;phase="Acquire";waitUntil=time+DungeonRoomSearchPolicy.ARRIVAL_SETTLE_MS
    }
    /** Return false only when combat can resume; pending movement always finishes before weapon switching. */
    fun tick(time:Long,room:UniqueRoom,hasMobs:Boolean,blade:Int,etherwarp:Int,impactEnabled:Boolean,
             standoff:Double,band:Double,timeoutMillis:Long,select:(Int)->Boolean,ready:()->Boolean,
             cast:(DungeonImpactMovement.Move)->Boolean):Boolean {
        val p=mc.player ?: return true
        if(phase=="Moving") {
            val planner=Planner.menuState()
            if(planner.running){status="Searching room: waiting for confirmed Etherwarp landing";return true}
            if(planner.route==null || planner.step<planner.route.steps().size) {
                if(planner.replanUnsentAim){abandon(time);status="Replanning room coverage from confirmed position";return true}
                failure="Room search teleport interrupted: ${planner.status}";return true
            }
            arrived(time)
        }
        if(hasMobs){suspendForCombat();return false}
        if(!active) {
            active=true;started=time;failure=null;phase="Acquire"
            observe(p.position())
            Planner.requestRoomTerrain(room.tiles.map { BlockPos(it.x,p.blockY,it.z) })
            NoammAddons.logger.info("[Crits Auto Clear] No visible starred mobs but no server clear for ${room.name}; starting room coverage")
        }
        if(DungeonRoomSearchPolicy.decide(false,0,DungeonRoomSearchPolicy.EMPTY_GRACE_MS,time-started,DungeonRoomCoverage.timeout(timeoutMillis,room.tiles.count { !it.isSeparator }))==DungeonRoomSearchPolicy.Action.TIMEOUT) {
            failure="Room search timed out without a dungeon-map clear confirmation; room may still contain hidden mobs";return true
        }
        if(phase=="Planning") {
            if(etherwarp<0){failure="Etherwarp item removed during room search";return true}
            if(!select(etherwarp)){status="Waiting for room-search weapon budget";return true}
            val planner=Planner.menuState();val route=planner.route
            if(route==null) {
                if(!planner.planning || time-planStarted>5000)abandon(time)
                status="Planning the next room-search vantage";return true
            }
            if(route.steps().isEmpty()){if(route.status()==EtherwarpPathSearch.Status.OPTIMAL_PROVEN)arrived(time)else abandon(time);return true}
            if(route.steps().any { ScanUtils.getRoomFromPos(Vec3(it.landing().x(),it.landing().y(),it.landing().z()))!==room }) {
                abandon(time);return true
            }
            if(!Planner.routeTerrainReady()){status="Waiting for route terrain validation";if(time-planStarted>5000)abandon(time);return true}
            Planner.runAutomaticRoute()
            if(!Planner.menuState().running){abandon(time);return true}
            phase="Moving";return true
        }
        if(time<waitUntil){status="Rescanning for mobs and waiting for the room check mark";return true}
        val destination=goalFeet
        if(destination==null) {
            if(!busy && time>=resolveAt)resolve(room,time)
            status="Searching loaded room floors; clear not confirmed";return true
        }
        if(Vec(p.x,p.y,p.z).distance(destination)<=3.25){arrived(time);return true}
        if(impactEnabled) {
            val move=DungeonImpactMovement.explore(Vec3(destination.x(),destination.y(),destination.z()),room,standoff,band,emptyList())
            if(move!=null) {
                if(!select(blade)){status="Waiting for room-search weapon budget";return true}
                if(!ready()){status="Preparing Wither Impact room search";return true}
                if(!cast(move)){status="Waiting for shared packet budget";return true}
                status="Searching room with Wither Impact";return true
            }
        }
        if(etherwarp<0){attempted.add(destination);rejected.add(goal!!);goal=null;goalFeet=null;resolveAt=time+200;return true}
        if(!select(etherwarp)){status="Waiting for room-search weapon budget";return true};planStarted=time
        val b=goal!!;Planner.setTarget(BlockPos(b.x(),b.y(),b.z()),notify=false);Planner.calculate(forPacketRun=true)
        phase="Planning";status="Planning room-search movement";return true
    }

    private fun resolve(room:UniqueRoom,time:Long) {
        val p=mc.player ?: return
        Planner.requestRoomTerrain(room.tiles.map { BlockPos(it.x,p.blockY,it.z) })
        val snapshot=Planner.roomTerrain()
        val rules=EtherwarpRules(10.0,true,false,false,p.eyeHeight.toDouble(),p.bbWidth.toDouble(),p.bbHeight.toDouble(),24)
        val source=Vec(p.x,p.y,p.z);val history=visited.toList();val tries=attempted.toList();val ignored=java.util.Set.copyOf(rejected)
        val sections=room.tiles.filter { !it.isSeparator }.map { DungeonRoomCoverage.Section(it.x,it.z) }.distinct()
        val columns=DungeonRoomCoverage.columns(sections)
        val roof=room.highestBlock;val request=++serial
        canceled.set(true);val stop=AtomicBoolean(false);canceled=stop;busy=true;resolveAt=time+1000
        worker.execute {
            try {
                val blocks=DungeonRoomLandingSelector.find(snapshot,rules,columns,source,source.x(),source.z(),roof,ignored,Int.MAX_VALUE,stop::get)
                val validator=EtherwarpLandingValidator()
                val points=blocks.associateWith { validator.validate(it,snapshot,rules).feet() }
                val byFeet=points.entries.filter { it.value!=null }.associate { it.value!! to it.key }
                val ordered=DungeonRoomCoverage.ordered(byFeet.keys,history,tries,source,sections,16).map { byFeet.getValue(it) to it }
                mc.execute {
                    if(!active || request!=serial || stop.get())return@execute
                    busy=false
                    val candidate=ordered.firstOrNull { (block,feet)->
                        val valid=DungeonImpactMovement.safeLanding(Vec3(feet.x(),feet.y(),feet.z()),room)
                        if(!valid){rejected.add(block);attempted.add(feet)}
                        valid
                    }
                    if(candidate!=null) {
                        goal=candidate.first;goalFeet=candidate.second
                        NoammAddons.logger.info("[Crits Auto Clear] Room-search vantage room=${room.name} goal=$goal visited=${visited.size} pass=${rounds+1}")
                    } else if(ordered.isNotEmpty()) {
                        resolveAt=System.nanoTime()/1_000_000+300
                    } else if(blocks.isNotEmpty() && rounds<1) {
                        rounds++;attempted.clear();waitUntil=System.nanoTime()/1_000_000+1500
                    } else {
                        status="Loaded vantage points exhausted; room still unconfirmed, waiting for mobs/map updates"
                        resolveAt=System.nanoTime()/1_000_000+2000
                    }
                }
            } catch(e:Exception) {
                mc.execute {if(request==serial&&active){busy=false;status="Room-search terrain unavailable: ${e.message}"}}
            }
        }
    }
}
