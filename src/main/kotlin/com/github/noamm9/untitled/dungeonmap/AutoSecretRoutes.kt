package com.github.noamm9.untitled.dungeonmap

import com.github.noamm9.NoammAddons
import com.github.noamm9.config.ConfigManager
import com.github.noamm9.untitled.bloodcamp.BloodCampProfile
import com.github.noamm9.untitled.features.impl.untitled.InteractiveDungeonMap as MapFeature
import com.github.noamm9.utils.ChatUtils
import com.github.noamm9.utils.dungeons.map.core.UniqueRoom
import com.github.noamm9.utils.dungeons.map.utils.ScanUtils
import com.google.gson.JsonParser
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import net.minecraft.core.BlockPos
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.world.level.block.Block
import net.minecraft.world.phys.Vec3
import java.security.MessageDigest
import com.github.noamm9.utils.render.world.Render3D.renderBlock
import com.github.noamm9.utils.render.world.Render3D.renderLine
import com.github.noamm9.utils.render.world.Render3D.renderString
import java.awt.Color
import com.github.noamm9.untitled.etherwarp.core.*
import com.github.noamm9.untitled.etherwarp.core.Geometry.Vec
import com.github.noamm9.untitled.etherwarp.core.Geometry.Block as Support
import com.github.noamm9.untitled.features.impl.untitled.EtherwarpPathFinder as Planner

object AutoSecretRoutes : com.github.noamm9.init.types.ISelfInit {
    private val evidence=mutableMapOf<UniqueRoom,MutableSet<Pair<String,BlockPos>>>()
    private enum class Phase { IDLE, CALCULATING, READY, APPROACHING, VERIFYING }
    private var phase = Phase.IDLE
    private var calculationStarted = 0L
    private var legDetail = java.util.concurrent.atomic.AtomicReference("")
    private fun elapsed() = "%.1f s".format(java.util.Locale.ROOT, (System.nanoTime()-calculationStarted)/1e9)
    fun calculationLines(): List<String> {
        if (phase != Phase.CALCULATING) return emptyList()
        return listOf("Secret route · ${room?.name} · ${elapsed()}", legDetail.get().ifEmpty { status })
    }
    private var legs = emptyMap<String,List<BlockPos>>()
    private var plannedBreaks = emptyMap<String,Map<BlockPos,List<BlockPos>>>()
    private var protectedBlocks = mutableSetOf<Support>()
    private data class RoomPlan(val entry: BlockPos, val legs: Map<String,List<BlockPos>>, val breaks: Map<String,Map<BlockPos,List<BlockPos>>>)
    private var legJob: java.util.concurrent.Future<RoomPlan>? = null
    private var entry: BlockPos? = null
    fun verifying() = phase == Phase.VERIFYING
    private var preview = false
    private var ordered = emptyList<Waypoint>()
    private fun message(text: String) = ChatUtils.modMessage("[Crits Secrets] $text")

    fun command(action: String) {
        if (action == "stop") {
            if (phase == Phase.IDLE) return
            cancel()
            message("Secret session stopped")
            return
        }
        val here = mc.player?.let { ScanUtils.getRoomFromPos(it.position()) }
        if (here == null) { message("Stand inside a mapped dungeon room"); return }
        if (action == "calculate") {
            if (DungeonRoomTravel.running() || SecretRouteExecutor.active()) { message("Stop the active route before calculating"); return }
            if (!Planner.enabled) { message("Enable Etherwarp Path Finder before calculating"); return }
            if (phase == Phase.CALCULATING && here === room) {
                message(calculationLines().joinToString(" — "))
                return
            }
            calculationStarted = System.nanoTime()
            begin(here)
            legDetail = java.util.concurrent.atomic.AtomicReference("")
            Planner.requestRoomTerrain(here.tiles.flatMap { tile -> (mc.level!!.minY..roof+16 step 16).map { y -> BlockPos(tile.x,y,tile.z) } })
            phase = Phase.CALCULATING
            message("Calculating all secret visits in ${here.name}")
            return
        }
        if (here !== room || phase != Phase.READY) { message("Calculate a route in this room first. $status"); return }
        if (action == "preview") {
            preview = !preview
            message(if (preview) "Showing numbered secret visits" else "Preview hidden")
        } else if (action == "verify") {
            val block = entry ?: return
            val level = mc.level ?: return
            val move = SecretRouteExecutor.Step(RoomTargetData.Kind.MOVE, Vec3.atCenterOf(block),
                BuiltInRegistries.BLOCK.getKey(level.getBlockState(block).block).toString())
            if (DungeonRoomTravel.running() || SecretRouteExecutor.active()) { message("Stop the active route before verifying"); return }
            SecretRouteExecutor.begin(here, listOf(move), ordered.first().kind)
            if (!SecretRouteExecutor.active()) { message("Could not start travel to the route entry"); return }
            phase = Phase.APPROACHING
            message("Traveling to the route start at ${block.toShortString()}")
        }
    }

    override fun init(){
        com.github.noamm9.event.EventBus.register<com.github.noamm9.event.impl.TickEvent.End> {
            if (phase == Phase.IDLE) return@register
            if (mc.player?.let { ScanUtils.getRoomFromPos(it.position()) } !== room ||
                com.github.noamm9.untitled.autoclear.AutomationServerGuard.blocked()) {
                cancel(); message("Secret session interrupted"); return@register
            }
            if (phase == Phase.READY) return@register
            if (phase == Phase.APPROACHING) {
                when (SecretRouteExecutor.tick()) {
                    SecretRouteExecutor.Result.BUSY -> return@register
                    SecretRouteExecutor.Result.FAILED -> {
                        message("Could not reach the route start: ${SecretRouteExecutor.status}")
                        phase = Phase.READY
                        return@register
                    }
                    SecretRouteExecutor.Result.DONE -> phase = Phase.VERIFYING
                }
            }
            val result = tick()
            if (result != SecretRouteExecutor.Result.BUSY) { message(status); cancel() }
        }
        com.github.noamm9.event.EventBus.register<com.github.noamm9.event.impl.RenderWorldEvent> {
            if (!preview) return@register
            val block = entry ?: return@register
            var previous: Vec3? = Vec3.atBottomCenterOf(block.above())
            event.ctx.renderBlock(block, Color.ORANGE, fill=false)
            event.ctx.renderString("Route start", previous!!.add(0.0,.3,0.0), Color.ORANGE,.8f)
            for ((i, point) in ordered.withIndex()) {
                val center = Vec3.atCenterOf(point.pos)
                event.ctx.renderBlock(point.pos, Color.CYAN, fill=false)
                for (block in plannedBreaks[point.id].orEmpty().values.flatten()) event.ctx.renderBlock(block, Color.RED, fill=false)
                for (hop in legs[point.id].orEmpty()) {
                    val feet = Vec3.atBottomCenterOf(hop.above())
                    previous?.let { from -> event.ctx.renderLine(from, feet, Color.GREEN, 2) }
                    event.ctx.renderBlock(hop, Color.GREEN, fill=false)
                    previous = feet
                }
                previous?.let { event.ctx.renderLine(it, center, Color.CYAN, 1) }
                event.ctx.renderString("${i+1} ${point.kind}", center.add(0.0,.6,0.0), Color.WHITE,.8f)

            }
        }
        com.github.noamm9.event.EventBus.register<com.github.noamm9.event.impl.WorldChangeEvent>{evidence.clear();if(phase!=Phase.IDLE)cancel()}
        com.github.noamm9.event.EventBus.register<com.github.noamm9.event.impl.DungeonEvent.RunStartedEvent>{evidence.clear();if(phase!=Phase.IDLE)cancel()}
        com.github.noamm9.event.EventBus.register<com.github.noamm9.event.impl.DungeonEvent.SecretEvent>{
            val real=ScanUtils.getRoomFromPos(Vec3.atCenterOf(event.pos)) ?: return@register
            val radius=when(event.type.name){"BAT"->144.0;"ITEM"->25.0;else->0.0}
            val matches=real.secretCoords[event.type].orEmpty().filter {it.distSqr(event.pos)<=radius}
            matches.singleOrNull()?.let {evidence.getOrPut(real){mutableSetOf()}.add(event.type.name to it)}
        }
    }
    private data class Waypoint(val id:String,val kind:SecretVisitPlanner.Kind,val pos:BlockPos)
    private var room:UniqueRoom?=null
    private var points=emptyMap<String,Waypoint>()
    private var columns=emptyList<BlockPos>()
    private var column=0
    private var roof=0
    private var fingerprint=""
    private var digest=MessageDigest.getInstance("SHA-256")
    private val pending=ArrayDeque<String>()
    private val completed=mutableListOf<String>()
    private var current:String?=null
    private val deferred=mutableSetOf<String>()
    private var prepared=false
    private val worker=java.util.concurrent.Executors.newSingleThreadExecutor { task -> Thread(task,"Secret visit order").apply { isDaemon=true } }
    private var search:java.util.concurrent.Future<List<String>>?=null
    private val attempts=mutableMapOf<String,Int>()
    private val retryAt=mutableMapOf<String,Long>()
    private var replay=false
    private var movements=JsonObject()
    fun replaying()=replay
    fun recordLanding(pos:BlockPos){
        if(replay)return
        val r=room ?: return
        val id=current ?: return
        val rel=ScanUtils.getRelativeCoord(pos,r.clayPos!!,360-r.rotation!!)
        val path=movements.getAsJsonArray(id) ?: JsonArray().also {movements.add(id,it)}
        path.add(JsonArray().apply {add(rel.x);add(rel.y);add(rel.z);add(BuiltInRegistries.BLOCK.getKey(mc.level!!.getBlockState(pos).block).toString())})
    }
    private val mc get()=NoammAddons.mc
    var status="Idle";private set
    private fun entries()=JsonParser.parseString(MapFeature.generated()).asJsonObject
    private fun persist(entries:JsonObject){MapFeature.storeGenerated(entries.toString());ConfigManager.save()}
    fun cache(clear:Boolean){
        if(clear){DungeonRoomTravel.stop("Clearing generated routes",false);persist(JsonObject())}
        ChatUtils.modMessage("Generated secret routes: ${entries().size()}. $status")
    }
    fun cancel(){if(phase==Phase.APPROACHING || verifying())SecretRouteExecutor.cancel();phase=Phase.IDLE;preview=false;ordered=emptyList();legJob?.cancel(true);legJob=null;legs=emptyMap();plannedBreaks=emptyMap();protectedBlocks=mutableSetOf();entry=null;search?.cancel(true);search=null;attempts.clear();retryAt.clear();room=null;pending.clear();completed.clear();current=null;prepared=false;points=emptyMap();columns=emptyList()}
    fun begin(real:UniqueRoom){
        cancel();deferred.clear();movements=JsonObject();room=real;status="Capturing room terrain"
        real.findRotation()
        val origin=real.clayPos ?: return
        val rotation=real.rotation ?: return
        val coords = real.data.secretCoords
        val all=mutableListOf<Waypoint>()
        fun add(kind:SecretVisitPlanner.Kind, positions:List<BlockPos>?){
            positions.orEmpty().forEach {p->
                val id="${kind.name}/${p.x}/${p.y}/${p.z}"
                all+=Waypoint(id,kind,ScanUtils.getRealCoord(p,origin,360-rotation))
            }
        }
        add(SecretVisitPlanner.Kind.CHEST,coords.chest);add(SecretVisitPlanner.Kind.ITEM,coords.item)
        add(SecretVisitPlanner.Kind.BAT,coords.bat);add(SecretVisitPlanner.Kind.LEVER,coords.lever)
        add(SecretVisitPlanner.Kind.REDSTONE_KEY,coords.redstoneKey);add(SecretVisitPlanner.Kind.WITHER_ESSENCE,coords.wither)
        points=all.associateBy {it.id}
        roof=real.highestBlock ?: return
        columns=real.tiles.flatMap {tile->(-15..15).flatMap {x->(-15..15).map {z->BlockPos(tile.x+x,0,tile.z+z)}}}.distinct()
            .sortedWith(compareBy({ScanUtils.getRelativeCoord(it,origin,360-rotation).x},{ScanUtils.getRelativeCoord(it,origin,360-rotation).z}))
        digest=MessageDigest.getInstance("SHA-256");column=0;fingerprint="";replay=false
        digest.update(points.keys.sorted().joinToString("|").toByteArray())
    }
    private fun fail(text:String):SecretRouteExecutor.Result {status=text;return SecretRouteExecutor.Result.FAILED}
    fun tick():SecretRouteExecutor.Result {
        val r=room ?: return fail("Secret room unavailable")
        val p=mc.player ?: return fail("Player unavailable")
        val level=mc.level ?: return fail("Room terrain unavailable")
        if(ScanUtils.getRoomFromPos(p.position())!==r)return fail("Secret room identity changed")

        if(columns.isEmpty()||points.isEmpty())return fail("Incomplete room rotation, terrain or secret waypoints")
        val key=BloodCampProfile.layout(r)
        search?.let { job ->
            if(!job.isDone){status="Optimizing the first secret visit order";return SecretRouteExecutor.Result.BUSY}
            pending.addAll(job.get());search=null;prepared=true
        }
        if(!prepared){
            val end=minOf(columns.size,column+16)
            while(column<end){
                val pos=columns[column++]
                if(!level.hasChunk(pos.x shr 4,pos.z shr 4))return fail("Incomplete terrain in ${r.name}")
                for(y in level.minY..roof){
                    val block=level.getBlockState(BlockPos(pos.x,y,pos.z)).block
                    if(!SecretRouteExecutor.breakable(block))protectedBlocks.add(Support(pos.x,y,pos.z))
                    val id=BuiltInRegistries.BLOCK.getId(block)
                    digest.update((id ushr 8).toByte());digest.update(id.toByte())
                }
            }
            status="Checking terrain · column $column of ${columns.size}"
            if(column<columns.size)return SecretRouteExecutor.Result.BUSY
            fingerprint=digest.digest().joinToString(""){"%02x".format(it)}
            val store=entries()
            val cached=store.getAsJsonObject(key)?.takeIf { phase != Phase.CALCULATING }?.takeIf { it.get("freeStart")?.asBoolean == true }
            if(cached!=null){
                val order=cached.getAsJsonArray("order").map {it.asString}
                if(cached.get("fingerprint").asString!=fingerprint||order.size!=points.size||order.toSet()!=points.keys){
                    store.remove(key);persist(store);return fail("Room terrain or waypoints changed. Cached route removed. Use /crit secret calculate again.")
                }
                movements=cached.getAsJsonObject("movements") ?: JsonObject();pending.addAll(order);replay=true
            }else if(phase != Phase.CALCULATING){
                val levers=points.values.filter {it.kind==SecretVisitPlanner.Kind.LEVER}.map {it.id}.toSet()
                val targets=points.values.map {SecretVisitPlanner.Target(it.id,it.kind,if(it.kind==SecretVisitPlanner.Kind.LEVER)emptySet() else levers,0.0)}
                fun estimate(a:String,b:String):Double {
                    if (a.isEmpty()) return 0.0
                    val from=Vec3.atCenterOf(points.getValue(a).pos)
                    val to=Vec3.atCenterOf(points.getValue(b).pos)
                    val delta=to.subtract(from)
                    val distance=delta.length()
                    val samples=kotlin.math.ceil(distance).toInt().coerceAtLeast(1)
                    var obstructionCost=0.0
                    var previous:BlockPos?=null
                    for(i in 1 until samples){
                        val pos=BlockPos.containing(from.add(delta.scale(i.toDouble()/samples)))
                        if(pos==previous)continue
                        previous=pos
                        val state=level.getBlockState(pos)
                        if(!state.getCollisionShape(level,pos).isEmpty){
                            obstructionCost+=if(SecretRouteExecutor.breakable(state.block))250.0 else 1000.0
                        }
                    }
                    return 300.0*kotlin.math.ceil(distance/60.0)+distance+obstructionCost
                }
                val ids=targets.map {it.id()}
                val costs=(ids+"").associateWith {a->ids.associateWith {b->estimate(a,b)}}
                search=worker.submit<List<String>> {
                    val visited=mutableSetOf<String>()
                    val order=mutableListOf<String>()
                    var best=SecretVisitPlanner.order("",targets,emptySet(),emptySet()){a,b->costs.getValue(a).getValue(b)}.order().toList()
                    var bound=(listOf("")+best).zipWithNext().sumOf {(a,b)->costs.getValue(a).getValue(b)}
                    val memo=mutableMapOf<Pair<String,Set<String>>,Double>()
                    fun visit(from:String,cost:Double){
                        if(Thread.currentThread().isInterrupted)throw InterruptedException()
                        if(cost>=bound)return
                        if(order.size==ids.size){bound=cost;best=order.toList();return}
                        val state=from to visited.toSet()
                        if(cost >= (memo[state] ?: Double.POSITIVE_INFINITY))return
                        memo[state]=cost
                        for(t in targets){
                            val id=t.id()
                            if(id in visited||!visited.containsAll(t.prerequisites()))continue
                            visited.add(id);order.add(id)
                            visit(id,cost+costs.getValue(from).getValue(id))
                            order.removeAt(order.lastIndex);visited.remove(id)
                        }
                    }
                    visit("",0.0);best
                }
                return SecretRouteExecutor.Result.BUSY
            }
            prepared=true
        }
        if (phase == Phase.CALCULATING) {
            ordered = pending.map(points::getValue)
            val job = legJob
            if (job == null) {
                if (Planner.pendingRoomTerrain() > 0) { status="Waiting for room terrain capture"; return SecretRouteExecutor.Result.BUSY }
                val world = Planner.roomTerrain()
                val rules = (0..8).firstNotNullOfOrNull { Planner.itemPlanningRules(p.inventory.getItem(it)) }?.forExecution()
                    ?: return fail("Put an Etherwarp item in the hotbar and calculate again")
                val tiles = r.tiles.map { EtherwarpPortalPlanner.Tile(it.x,it.z) }
                val visits = points.values.toList()
                val progress = legDetail
                val protected = protectedBlocks.toSet()
                val bottom = level.minY
                val top = roof
                val footprint = columns
                legJob = worker.submit<RoomPlan> {
                    val validator = EtherwarpLandingValidator()
                    val targeting = EtherwarpTargeting()
                    val stops = mutableListOf<Support>()
                    val positions = mutableListOf<Vec>()
                    fun checkCancel() { if(Thread.currentThread().isInterrupted)throw InterruptedException() }
                    for ((i,column) in footprint.withIndex()) {
                        checkCancel()
                        progress.set("Indexing room column ${i+1}/${footprint.size}")
                        for(y in bottom..top){
                            val support=Support(column.x,y,column.z)
                            if(!world.get(support).known()) error("Incomplete room terrain at $support")
                            val landing=validator.validate(support,world,rules).feet() ?: continue
                            stops.add(support)
                            positions.add(landing)
                        }
                    }
                    val links=Array(stops.size){java.util.BitSet()}
                    val breaks=mutableMapOf<Pair<Int,Int>,List<BlockPos>>()
                    for ((i,feet) in positions.withIndex()) {
                        checkCancel()
                        val eye=rules.eyeAt(feet)
                        progress.set("Checking outgoing teleports · landing ${i+1}/${stops.size}")
                        for ((j,goal) in stops.withIndex()) {
                            checkCancel()
                            if(i==j)continue
                            val center=goal.origin().add(Vec(.5,.5,.5))
                            if(eye.distance(center)>rules.range()+.87)continue
                            if(targeting.findValidEtherwarpAim(feet,goal,world,rules){Thread.currentThread().isInterrupted}.aim()!=null){
                                links[i].set(j);continue
                            }
                            val removed=linkedSetOf<Support>()
                            var model=world
                            val direction=Geometry.aim(eye,center).direction()
                            while(true){
                                checkCancel()
                                val hit=targeting.trace(eye,direction,model,rules)
                                val block=hit.block() ?: break
                                if(hit.unknown())break
                                if(block==goal){
                                    if(removed.isNotEmpty() && targeting.findValidEtherwarpAim(feet,goal,model,rules){Thread.currentThread().isInterrupted}.aim()!=null){
                                        links[i].set(j)
                                        breaks[i to j]=removed.map { BlockPos(it.x(),it.y(),it.z()) }
                                    }
                                    break
                                }
                                if(block==stops[i] || block in protected || block.y() !in bottom..top ||
                                    eye.distance(block.origin().add(Vec(.5,.5,.5)))>3.5 ||
                                    tiles.none { kotlin.math.abs(it.x()-block.x())<=15 && kotlin.math.abs(it.z()-block.z())<=15 } ||
                                    !removed.add(block))break
                                model=world.withPlannedOpenings(removed)
                            }
                        }
                    }
                    // Visiting a reachable secret has a fixed cost common to every complete route.
                    val near=positions.map { feet -> visits.indices.filter { n ->
                        val v=visits[n]
                        val point=Vec(v.pos.x+.5,v.pos.y+.5,v.pos.z+.5)
                        when(v.kind){
                            SecretVisitPlanner.Kind.ITEM -> feet.distance(point)<=1.25
                            SecretVisitPlanner.Kind.BAT -> feet.distance(point)<=3
                            else -> rules.eyeAt(feet).distance(point)<=3.5
                        }
                    }.sortedBy { visits[it].kind!=SecretVisitPlanner.Kind.LEVER } }
                    val levers=visits.indices.filter { visits[it].kind==SecretVisitPlanner.Kind.LEVER }
                    data class State(val node:Int,val seen:java.math.BigInteger)
                    data class Label(val state:State,val cost:Long)
                    fun arrive(node:Int,seen:java.math.BigInteger):State {
                        var mask=seen
                        for(n in near[node])if(visits[n].kind==SecretVisitPlanner.Kind.LEVER || levers.all(mask::testBit))mask=mask.setBit(n)
                        return State(node,mask)
                    }
                    val queue=java.util.PriorityQueue(compareBy<Label>{it.cost}.thenBy{it.state.node})
                    val distance=mutableMapOf<State,Long>()
                    val parent=mutableMapOf<State,State>()
                    for(i in stops.indices){
                        val start=arrive(i,java.math.BigInteger.ZERO)
                        if(start.seen.signum()!=0){distance[start]=0;queue.add(Label(start,0))}
                    }
                    var expanded=0L
                    var finish:State?=null
                    while(queue.isNotEmpty()){
                        checkCancel()
                        val (state,cost)=queue.remove()
                        if(distance[state]!=cost)continue
                        if(state.seen.bitCount()==visits.size){finish=state;break}
                        if(expanded++%256==0L)progress.set("Optimizing whole-room route · $expanded states")
                        var j=links[state.node].nextSetBit(0)
                        while(j>=0){
                            val next=arrive(j,state.seen)
                            val total=cost+300L+250L*breaks[state.node to j].orEmpty().size
                            if(total<(distance[next] ?: Long.MAX_VALUE)){
                                distance[next]=total;parent[next]=state;queue.add(Label(next,total))
                            }
                            j=links[state.node].nextSetBit(j+1)
                        }
                    }
                    val chain=generateSequence(finish ?: error("No complete route in the captured, sampled room graph")){parent[it]}.toList().asReversed()
                    fun pos(i:Int)=stops[i].let {BlockPos(it.x(),it.y(),it.z())}
                    val paths=linkedMapOf<String,List<BlockPos>>()
                    val digs=mutableMapOf<String,Map<BlockPos,List<BlockPos>>>()
                    val hops=mutableListOf<BlockPos>()
                    val openings=mutableMapOf<BlockPos,List<BlockPos>>()
                    for ((index,state) in chain.withIndex()){
                        val prev=chain.getOrNull(index-1)
                        if(prev!=null){
                            val block=pos(state.node);hops.add(block)
                            breaks[prev.node to state.node]?.let {openings[block]=it}
                        }
                        for(n in near[state.node])if(state.seen.testBit(n) && prev?.seen?.testBit(n)!=true){
                            val id=visits[n].id
                            paths[id]=hops.toList();digs[id]=openings.toMap()
                            hops.clear();openings.clear()
                        }
                    }
                    RoomPlan(pos(chain.first().node),paths,digs)
                }
                status="Planning Etherwarp legs for ${r.name}"
                return SecretRouteExecutor.Result.BUSY
            }
            if(!job.isDone)return SecretRouteExecutor.Result.BUSY
            try { val plan=job.get(); legs=plan.legs; pending.clear();pending.addAll(legs.keys);ordered=pending.map(points::getValue); plannedBreaks=plan.breaks; entry=plan.entry } catch(e:java.util.concurrent.ExecutionException){return fail(e.cause?.message ?: "Etherwarp planning failed")}
            phase = Phase.READY
            status = "${ordered.size} secret visits ready in ${r.name} (${elapsed()}). Use /crit secret preview or /crit secret verify."
            message(status)
            return SecretRouteExecutor.Result.BUSY
        }
        if(current!=null){
            val waypoint=points.getValue(current!!)
            val proven=(waypoint.kind.name to waypoint.pos) in evidence[r].orEmpty()
            val result=if(proven){SecretRouteExecutor.cancel();SecretRouteExecutor.Result.DONE}else SecretRouteExecutor.tick()
            when(result){
                SecretRouteExecutor.Result.BUSY->{status=SecretRouteExecutor.status;return SecretRouteExecutor.Result.BUSY}
                SecretRouteExecutor.Result.FAILED->{
                    if (phase == Phase.VERIFYING) return fail("Verification failed at ${waypoint.pos.toShortString()} (${waypoint.kind}): ${SecretRouteExecutor.status}")
                    val id=waypoint.id
                    val attempt=(attempts[id] ?: 0)+1
                    attempts[id]=attempt
                    retryAt[id]=System.nanoTime()+minOf(30,attempt)*1_000_000_000L
                    com.github.noamm9.untitled.autoclear.AutomationJournal.stop("secret-retry",SecretRouteExecutor.status,mapOf("room" to r.name,"waypoint" to id,"block" to waypoint.pos.toShortString(),"attempt" to attempt,"found" to r.foundSecrets,"total" to r.data.secrets))
                    pending.addLast(id);current=null;status="Deferred $id after attempt $attempt"
                    return SecretRouteExecutor.Result.BUSY
                }
                SecretRouteExecutor.Result.DONE->{completed+=current!!;current=null}
            }
        }
        if(pending.isEmpty()){
            if(r.data.secrets<=0||r.foundSecrets!=r.data.secrets){status="Waiting for room secret count ${r.foundSecrets}/${r.data.secrets}";return SecretRouteExecutor.Result.BUSY}
            if(!replay){
                val store=entries();val record=JsonObject();record.addProperty("fingerprint",fingerprint);record.addProperty("freeStart",true)
                record.add("movements",movements);record.add("order",JsonArray().apply {completed.forEach {add(it)}});store.add(key,record);persist(store)
            }
            status="Confirmed ${r.data.secrets} secrets in ${r.name}";return SecretRouteExecutor.Result.DONE
        }
        val ready=pending.firstOrNull { (retryAt[it] ?: 0)<=System.nanoTime() || r.foundSecrets==r.data.secrets }
            ?: run {status="Waiting to retry unconfirmed secrets";return SecretRouteExecutor.Result.BUSY}
        pending.remove(ready)
        val target=points.getValue(ready)
        if((target.kind.name to target.pos) in evidence[r].orEmpty()){
            completed+=target.id
            return SecretRouteExecutor.Result.BUSY
        }
        val pickup=target.kind in setOf(SecretVisitPlanner.Kind.ITEM,SecretVisitPlanner.Kind.BAT)
        val step=SecretRouteExecutor.Step(if(pickup)RoomTargetData.Kind.PICKUP else RoomTargetData.Kind.INTERACT,Vec3.atCenterOf(target.pos),
            if(pickup)"" else BuiltInRegistries.BLOCK.getKey(level.getBlockState(target.pos).block).toString())
        if(!verifying()&&pickup&&deferred.add(target.id)&&pending.isNotEmpty()&&r.foundSecrets<r.data.secrets&&!SecretRouteExecutor.pickupAvailable(step.point)){
            pending.addLast(target.id)
            status="Deferred ${target.kind} in ${r.name}";return SecretRouteExecutor.Result.BUSY
        }
        val route=mutableListOf<SecretRouteExecutor.Step>()
        if(verifying())for(pos in legs.getValue(target.id)){
            val openings=plannedBreaks[target.id]?.get(pos).orEmpty()
            for(block in openings)route+=SecretRouteExecutor.Step(RoomTargetData.Kind.BREAK,Vec3.atCenterOf(block),BuiltInRegistries.BLOCK.getKey(level.getBlockState(block).block).toString())
            route+=SecretRouteExecutor.Step(RoomTargetData.Kind.MOVE,Vec3.atCenterOf(pos),BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).block).toString(),openings)
        }
        else if(replay)movements.getAsJsonArray(target.id)?.forEach {entry->
            val a=entry.asJsonArray
            val pos=ScanUtils.getRealCoord(BlockPos(a[0].asInt,a[1].asInt,a[2].asInt),r.clayPos!!,360-r.rotation!!)
            if(BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).block).toString()!=a[3].asString){
                val store=entries();store.remove(key);persist(store);return fail("Cached landing changed; route removed")
            }
            route+=SecretRouteExecutor.Step(RoomTargetData.Kind.MOVE,Vec3.atCenterOf(pos),a[3].asString)
        }
        route+=step
        current=target.id;SecretRouteExecutor.begin(r,route,target.kind);return SecretRouteExecutor.Result.BUSY
    }
}
