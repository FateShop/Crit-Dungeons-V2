package com.github.noamm9.untitled.features.impl.untitled

import com.github.noamm9.config.types.*
import com.github.noamm9.event.impl.*
import com.github.noamm9.features.Feature
import com.github.noamm9.untitled.etherwarp.EtherwarpSnapshotCapture
import com.github.noamm9.untitled.etherwarp.core.*
import com.github.noamm9.untitled.etherwarp.core.Geometry.*
import com.github.noamm9.utils.ChatUtils
import com.github.noamm9.utils.dungeons.map.core.UniqueRoom
import com.github.noamm9.utils.dungeons.map.core.RoomTile
import com.github.noamm9.utils.dungeons.map.core.RoomType
import net.minecraft.core.BlockPos
import net.minecraft.world.level.chunk.LevelChunk
import net.minecraft.world.level.chunk.status.ChunkStatus
import com.github.noamm9.utils.dungeons.map.handlers.DungeonScanner
import com.github.noamm9.utils.dungeons.map.utils.ScanUtils
import com.github.noamm9.utils.location.LocationUtils
import com.github.noamm9.utils.render.world.Render3D.renderBoxBounds
import net.fabricmc.loader.api.FabricLoader
import net.minecraft.world.phys.AABB
import java.awt.Color
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/** Client-thread capture/rendering; immutable geometry, scoring and disk I/O on a single worker. */
object RoomConnectivity : Feature(
    name="Room Connectivity", description="Learn directed room-local Etherwarp links and display a depth-tested heat map.",
    toggled=false, jsonName="crits_room_connectivity"
) {
    private val automatic by ToggleSetting("Scan Rooms Automatically",true).jsonName("crits_connectivity_auto")
    private val mode by DropdownSetting("Scan Mode",0,listOf("Sampled (faster)","Full pair (thorough)"))
        .jsonName("crits_connectivity_mode").withDescription("Both use finite visibility tests. Full pair checks every in-range ordered landing pair and can take a long time.")
    private val samples by SliderSetting("Scan Rays Per Landing",768,128,4096,128)
        .jsonName("crits_connectivity_samples")
    private val heatmap by ToggleSetting("Show Heat Map",false).jsonName("crits_connectivity_heatmap")
    private val airHeatmap by ToggleSetting("Show 3D Air Heat Map",false).jsonName("crits_air_heatmap")
        .withDescription("Depth-tested points: local openness in a five-block-diameter sphere plus nearby same-height headroom. Not teleport reachability.")
    private val airDistance by SliderSetting("3D Air Distance",20,4,32,2).jsonName("crits_air_distance")
    private val airVertical by SliderSetting("3D Air Vertical Range",6,2,32,2).jsonName("crits_air_vertical")
    private val airSpacing by SliderSetting("3D Air Point Spacing",2,1,4,1).jsonName("crits_air_spacing")
        .withDescription("Scoring always includes every block-grid point; spacing only reduces drawing density. 1 draws each point, up to the nearest 3000.")
    private val opacity by SliderSetting("Heat Map Opacity",105,20,220,5).jsonName("crits_connectivity_opacity")
    private val drawDistance by SliderSetting("Heat Map Distance",48,8,96,4).jsonName("crits_connectivity_distance")
    private val scanButton by ButtonSetting("Scan Current Room") { scanCurrent() }
    private val statusButton by ButtonSetting("Report Scan Status") { report() }
    private val cancelButton by ButtonSetting("Cancel Scan") { cancel() }
    private val worker=Executors.newSingleThreadExecutor { task -> Thread(task,"Crits-Room-Connectivity").apply { isDaemon=true; priority=Thread.MIN_PRIORITY } }
    private val cache=EtherwarpConnectivityCache()
    private val io=Executors.newSingleThreadExecutor { task -> Thread(task,"Crits-Connectivity-Preload").apply { isDaemon=true; priority=Thread.MIN_PRIORITY } }
    private var preloadCancellation=AtomicBoolean(false)
    @Volatile private var preloadStatus="Saved scores not loaded yet"
    private val directory get()=FabricLoader.getInstance().configDir.resolve("CritsAddons/etherwarp-connectivity-v1")
    private var cancellation=AtomicBoolean(false)
    private var epoch=0L
    private var room:UniqueRoom?=null
    private var capture:EtherwarpSnapshotCapture?=null
    private var validation:EtherwarpSnapshotCapture.Guard?=null
    private var scanRules:EtherwarpRules?=null
    private var configuration=""
    private var active=false
    private var attempted=false
    private var nextAttempt=0L
    private var lastPoll=0L
    @Volatile private var status="No room scanned"
    private var columns:Set<Pair<Int,Int>> = emptySet()
    private var scores:Map<Block,Double> = emptyMap()
    private data class Completed(val signature:String,val guard:EtherwarpSnapshotCapture.Guard,val columns:Set<Pair<Int,Int>>,
                                 val heat:EtherwarpHeatmapState,val rules:EtherwarpRules)
    private data class Patch(val owner:Completed,val request:EtherwarpHeatmapState.Request,val capture:EtherwarpSnapshotCapture)
    private var patch:Patch?=null
    private val scanChanges=linkedSetOf<Block>()
    private var scanAllDirty=false
    private var lastChangeLog=0L
    private var validationCursor=0
    private val completed=linkedMapOf<String,Completed>()
    private val footprints=linkedMapOf<String,Set<Pair<Int,Int>>>()
    private fun roomKey(value:UniqueRoom)="${value.mainRoom.x}:${value.mainRoom.z}"
    private fun variant()="${mode.value}:${samples.value}"
    private fun preloadSaved() {
        preloadCancellation.set(true)
        val stopped=AtomicBoolean(false);preloadCancellation=stopped
        val path=directory
        preloadStatus="Loading saved room scores"
        io.execute {
            val start=System.nanoTime()
            try {
                cache.preload(path,stopped::get)
                if(!stopped.get()) {
                    preloadStatus="${cache.residentRooms()} saved scans / ${cache.residentLandings()} landings resident"
                    com.github.noamm9.NoammAddons.logger.info("[Crits Connectivity] $preloadStatus; preload ${(System.nanoTime()-start)/1_000_000} ms")
                }
            } catch(e:Exception) {
                if(!stopped.get())preloadStatus="Saved-score preload failed: ${e.message}"
            }
        }
    }
    override fun onEnable() { super.onEnable();preloadSaved() }

    override fun init() {
        register<TickEvent.End> { tick() }
        register<WorldChangeEvent> { reset();preloadSaved() }
        register<DungeonEvent.RunStartedEvent> { mc.execute { reset();preloadSaved() } }
        register<BlockChangeEvent> {
            val pos=event.pos.immutable();val old=event.oldState;val new=event.newState
            mc.execute {
                if(!enabled)return@execute
                val level=mc.level ?: return@execute
                if(old.block==new.block && old.getCollisionShape(level,pos).toAabbs()==new.getCollisionShape(level,pos).toAabbs() &&
                    old.getShape(level,pos).toAabbs()==new.getShape(level,pos).toAabbs())return@execute
                com.github.noamm9.untitled.etherwarp.RoomAirHeatmap.changed(pos)
                val block=Block(pos.x,pos.y,pos.z)
                var affected=0
                completed.values.forEach { entry ->
                    if(entry.guard.contains(pos) && (pos.x to pos.z) in entry.columns)
                        affected+=entry.heat.changed(block,entry.rules.playerHeight(),entry.rules.playerWidth())
                }
                val duringScan=active && validation?.contains(pos)==true && (pos.x to pos.z) in columns
                if(duringScan) {
                    if(scanChanges.size<4096)scanChanges.add(block)else scanAllDirty=true
                }
                val now=System.currentTimeMillis()
                if((affected>0 || duringScan) && now-lastChangeLog>=1000) {
                    lastChangeLog=now
                    com.github.noamm9.NoammAddons.logger.info("[Crits Connectivity] Local terrain update at $pos: ${old.block} -> ${new.block}; $affected landing checks queued; scan continues=$duringScan")
                }

            }
        }
        register<RenderWorldEvent> {
            if(airHeatmap.value)com.github.noamm9.untitled.etherwarp.RoomAirHeatmap.render(event,airDistance.value,airVertical.value,airSpacing.value,opacity.value)
            if(!heatmap.value) return@register
            val player=mc.player ?: return@register
            val distance=drawDistance.value.toDouble();val limit=distance*distance
            val r=rules() ?: return@register
            val vMode=variant()
            val loaded=hashMapOf<Pair<Int,Int>,Boolean>()
            for((key,entry) in completed) {
                val binding=cache.binding(key).orElse(null) ?: continue
                if(binding.signature()!=entry.signature || binding.rules()!=r || binding.variant()!=vMode)continue
                for((block,boxes) in entry.heat.visible()) {
                    if(!loaded.getOrPut((block.x() shr 4) to (block.z() shr 4)) { loadedChunk(block.x() shr 4,block.z() shr 4)!=null })continue
                    val v=entry.heat.score(block)
                    val color=Color((230*(1-v)+45*v).toInt(),(65*(1-v)+210*v).toInt(),65,opacity.value)
                    for(box in boxes) {
                        val bounds=AABB(box.x0(),box.y0(),box.z0(),box.x1(),box.y1(),box.z1())
                        if(player.position().distanceToSqr(bounds.center)<=limit)
                            event.ctx.renderBoxBounds(bounds,color,outline=false,fill=true,phase=false)
                    }
                }
            }
        }
    }
    override fun onDisable() { super.onDisable();reset() }
    private fun reset() {
        com.github.noamm9.untitled.etherwarp.RoomAirHeatmap.reset()
        preloadCancellation.set(true)
        cache.resetDungeon();completed.clear();footprints.clear()
        cancellation.set(true);epoch++;capture=null;validation=null;room=null;active=false;attempted=false
        scores=emptyMap();columns=emptySet();scanRules=null;patch=null;scanChanges.clear();scanAllDirty=false;status="No room scanned"
    }
    private fun invalidate(reason:String) {
        room?.let { cache.invalidate(roomKey(it)) }
        cancellation.set(true);epoch++;active=false;attempted=false;capture=null;validation=null
        scores=emptyMap();status=reason
        nextAttempt=System.currentTimeMillis()+2000
    }
    private fun rules():EtherwarpRules? {
        val p=mc.player ?: return null
        return EtherwarpPathFinder.heldPlanningRules() ?: (0..8).firstNotNullOfOrNull {
            EtherwarpPathFinder.itemPlanningRules(p.inventory.getItem(it))
        }
    }
    private fun currentRoom():UniqueRoom? {
        val p=mc.player ?: return null
        if(!LocationUtils.inDungeon)return null
        return ScanUtils.getRoomFromPos(p.position())?.takeUnless { it.data.type==RoomType.PUZZLE }
    }
    private fun stamp(value:UniqueRoom?=room,r:EtherwarpRules?=rules())="$r:${mode.value}:${samples.value}:${value?.highestBlock}:${value?.rotation}:${value?.data?.cores}:${value?.tiles?.map { it.x to it.z }}"
    private fun roomColumns(value:UniqueRoom):Set<Pair<Int,Int>> = buildSet {
        value.tiles.forEach { tile ->
            val dx=if(Math.floorMod(tile.x+185,32)==0)15 else 0
            val dz=if(Math.floorMod(tile.z+185,32)==0)15 else 0
            for(x in tile.x-dx..tile.x+dx)for(z in tile.z-dz..tile.z+dz)add(x to z)
        }
    }
    private fun descriptor(value:UniqueRoom,r:EtherwarpRules):String? {
        val level=mc.level ?: return null
        val rotation=value.rotation ?: return null
        val roof=value.highestBlock ?: return null
        if(value.data.type==RoomType.PUZZLE || value.data.cores.isEmpty() || value.tiles.isEmpty())return null
        val minX=value.tiles.minOf { it.x-15 };val minZ=value.tiles.minOf { it.z-15 }
        val layout=value.tiles.map { it.x-minX to it.z-minZ }.sortedWith(compareBy({it.first},{it.second}))
        val text="crits-room-v1-mc26.2:${value.name}:${value.data.cores.sorted()}:$rotation:$roof:${level.minY}:$layout:$r:${variant()}"
        return java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8)))
    }
    /** Map preloaded room-local scores as soon as Noamm identifies a room, even before it is visited. */
    private fun warmKnownRooms() {
        if(!LocationUtils.inDungeon)return
        val r=rules() ?: return
        val minY=mc.level?.minY ?: return
        DungeonScanner.dungeonList.filterIsInstance<RoomTile>().mapNotNull { it.uniqueRoom }.distinctBy(::roomKey).forEach { value ->
            if(value.data.type==RoomType.PUZZLE)return@forEach
            val id=roomKey(value);val signature=stamp(value,r)
            val existing=cache.binding(id).orElse(null)
            // Do not resurrect a room marked dirty by a terrain change.
            if(existing?.signature()==signature && (!existing.valid() || completed[id]?.signature==signature))return@forEach
            val descriptor=descriptor(value,r) ?: return@forEach
            val saved=cache.findRoom(descriptor).orElse(null) ?: return@forEach
            val minX=value.tiles.minOf { it.x-15 };val minZ=value.tiles.minOf { it.z-15 }
            val maximum=saved.scores().maxOfOrNull { it.value() } ?: 0
            val translated=saved.scores().associate { score ->
                val b=score.block()
                Block(minX+b.x(),minY+b.y(),minZ+b.z()) to EtherwarpConnectivity.normalized(score.value(),maximum)
            }
            cache.bind(id,signature,variant(),r,translated)
            val cols=roomColumns(value);footprints[id]=cols
            val heat=EtherwarpHeatmapState(translated);heat.enqueueAll()
            completed[id]=Completed(signature,guardFor(cols),cols,heat,r)
            if(value===room) {
                mc.player?.let { heat.prioritize(Vec(it.x,it.y,it.z)) }
                if(!active) {attempted=true;status="Validating cached heat map for ${value.name}"}
            }
        }
    }
    private fun tick() {
        com.github.noamm9.untitled.etherwarp.RoomAirHeatmap.tick(automatic.value || airHeatmap.value)
        val now=System.currentTimeMillis()
        if(now-lastPoll>=500) {
            lastPoll=now
            val current=currentRoom()
            if(current==null && LocationUtils.inDungeon && mc.player?.let { ScanUtils.getRoomFromPos(it.position()) }?.data?.type==RoomType.PUZZLE)status="Puzzle room skipped"
            if(current!==room) {
                cancellation.set(true);epoch++;active=false;capture=null;validation=null;attempted=false
                scores=emptyMap();columns=emptySet();scanRules=null;scanChanges.clear();scanAllDirty=false
                room=current;configuration=stamp();nextAttempt=now+1500
                val key=current?.let(::roomKey)
                val entry=key?.let { completed[it] }
                val binding=key?.let { cache.binding(it).orElse(null) }
                if(entry!=null && binding!=null && binding.valid() && binding.signature()==configuration) {
                    validation=null;columns=entry.columns
                    scores=binding.scores();scanRules=binding.rules();attempted=true
                    mc.player?.let { entry.heat.prioritize(Vec(it.x,it.y,it.z)) }
                    status="Reusing resident scores for ${current.name}"
                } else status=if(current==null && LocationUtils.inDungeon && mc.player?.let { ScanUtils.getRoomFromPos(it.position()) }?.data?.type==RoomType.PUZZLE) "Puzzle room skipped"
                    else "${current?.name ?: "No mapped room"}: saved scores remain resident"
            }
            val config=stamp()
            if(configuration!=config) { configuration=config;invalidate("Etherwarp rules changed; waiting to rescan") }
            completed.values.forEach { entry ->
                entry.guard.pollChangedChunks().forEach { (x,z) -> entry.heat.chunkChanged(x,z) }
            }
            warmKnownRooms()
        }
        val job=capture
        if(active && job!=null && !job.done) {
            job.advance(2_000_000,16000)
            status="Capturing room: ${(job.fraction*100).toInt()}%"
            if(job.done) launch(job)
        }
        validateSurfaces()
        if(!active && !attempted && automatic.value && room!=null && now>=nextAttempt)begin()
    }
    fun scanCurrent() {
        if(!enabled)toggle()
        if(mc.player?.let { ScanUtils.getRoomFromPos(it.position()) }?.data?.type==RoomType.PUZZLE) {
            status="Puzzle rooms are skipped";report();return
        }
        com.github.noamm9.untitled.etherwarp.RoomAirHeatmap.rescan()
        invalidate("Preparing room scan");room=currentRoom();begin();report()
    }
    fun cancel() {
        invalidate("Scan canceled");attempted=true;report()
    }
    fun scanStatus()="${com.github.noamm9.untitled.etherwarp.RoomAirHeatmap.status}; $status; ${completed.values.sumOf { it.heat.visible().size }} colored supports / ${completed.values.sumOf { it.heat.pending() }} checks queued; $preloadStatus; ${cache.boundRooms()} rooms retained in this dungeon"
    fun report() { ChatUtils.modMessage("[Crits Connectivity] ${scanStatus()}") }
    fun showAirHeatmap(value:Boolean?=null) {
        if(!enabled)toggle()
        airHeatmap.value=value ?: !airHeatmap.value
        ChatUtils.modMessage("[Crits Connectivity] 3D air heat map ${if(airHeatmap.value) "on" else "off"}; red = cramped, green = open. ${com.github.noamm9.untitled.etherwarp.RoomAirHeatmap.status}")
    }
    fun showHeatmap(value:Boolean?=null) {
        if(!enabled)toggle()
        heatmap.value=value ?: !heatmap.value
        ChatUtils.modMessage("[Crits Connectivity] Heat map ${if(heatmap.value) "on: red = fewer links, green = more links" else "off"}. $status")
    }
    /** Scores guide ordering only; actual route edges always use the planner's geometry validator. */
    fun priorities(rules:EtherwarpRules):Map<Block,Double> =
        if(enabled && LocationUtils.inDungeon) cache.priorities(rules,variant()) else emptyMap()

    private fun loadedChunk(x:Int,z:Int):LevelChunk? =
        (mc.level?.getChunk(x,z,ChunkStatus.FULL,false) as? LevelChunk)
            ?.takeUnless { it.javaClass.name=="de.johni0702.minecraft.bobby.FakeChunk" }
    private fun guardFor(cols:Set<Pair<Int,Int>>):EtherwarpSnapshotCapture.Guard {
        val level=mc.level!!
        val minX=cols.minOf { it.first };val maxX=cols.maxOf { it.first }
        val minZ=cols.minOf { it.second };val maxZ=cols.maxOf { it.second }
        val chunks=buildMap { for(x in (minX shr 4)..(maxX shr 4))for(z in (minZ shr 4)..(maxZ shr 4))
            put(x to z,loadedChunk(x,z)?.let { java.lang.ref.WeakReference(it) }) }
        return EtherwarpSnapshotCapture.Guard(level,Block(minX,level.minY,minZ),maxX-minX+1,level.height,maxZ-minZ+1,chunks)
    }
    private fun topSurfaces(block:Block,boxes:List<Box>)=boxes.map { box ->
        Box(block.x()+box.x0(),block.y()+box.y1()+.002,block.z()+box.z0(),
            block.x()+box.x1(),block.y()+box.y1()+.005,block.z()+box.z1())
    }
    private fun validateSurfaces() {
        val level=mc.level ?: return
        val deadline=System.nanoTime()+1_500_000
        val entries=completed.values.toList()
        var checked=0
        while(entries.isNotEmpty() && checked++<16 && System.nanoTime()<deadline) {
            var work=patch
            if(work==null) {
                val preferred=room?.let { completed[roomKey(it)] }
                val entry=if(preferred!=null && preferred.heat.pending()>0 && checked%3!=0) preferred
                    else entries[(validationCursor++ and Int.MAX_VALUE)%entries.size]
                val request=entry.heat.next() ?: continue
                val b=request.block()
                if(loadedChunk(b.x() shr 4,b.z() shr 4)==null) {entry.heat.defer(request);continue}
                val capture=EtherwarpSnapshotCapture(level,Block(b.x()-1,b.y()-1,b.z()-1),3,kotlin.math.ceil(entry.rules.playerHeight()).toInt()+4,3,request.version())
                work=Patch(entry,request,capture);patch=work
            }
            work.capture.advance((deadline-System.nanoTime()).coerceAtLeast(1),512)
            if(!work.capture.done)return
            val world=work.capture.freeze();val b=work.request.block()
            val landing=EtherwarpLandingValidator().validate(b,world,work.owner.rules)
            if(!world.get(b).known())work.owner.heat.defer(work.request)
            else work.owner.heat.complete(work.request,if(landing.valid())topSurfaces(b,world.get(b).collision())else emptyList())
            patch=null
        }
    }

    private fun begin() {
        attempted=true
        val level=mc.level ?: run {status="Enter a world first";return}
        val current=room ?: run {status="Enter a mapped non-puzzle dungeon room first";return}
        val rules=rules() ?: run {status="Put an Etherwarp item in your hotbar first";attempted=false;nextAttempt=System.currentTimeMillis()+3000;return}
        val roof=current.highestBlock ?: run {status="Waiting for Noamm to identify the room roof";attempted=false;nextAttempt=System.currentTimeMillis()+3000;return}
        val tiles=current.tiles.toList()
        val minX=tiles.minOf { it.x-15 };val minZ=tiles.minOf { it.z-15 }
        val maxX=tiles.maxOf { it.x+15 };val maxZ=tiles.maxOf { it.z+15 }
        val minY=level.minY;val height=(roof+4-minY).coerceAtMost(level.height)
        if(height<=0 || (maxX-minX+1).toLong()*height*(maxZ-minZ+1)>8_000_000) {status="Room exceeds capture bounds";return}
        configuration=stamp()
        columns=roomColumns(current)
        footprints[roomKey(current)]=columns
        scanChanges.clear();scanAllDirty=false
        cancellation=AtomicBoolean(false);scanRules=rules;active=true
        capture=EtherwarpSnapshotCapture(level,Block(minX,minY,minZ),maxX-minX+1,height,maxZ-minZ+1,epoch)
        validation=capture!!.guard()
        status="Capturing ${current.name}"
    }
    private fun launch(job:EtherwarpSnapshotCapture) {
        val raw=job.freeze();val origin=job.min;val rules=scanRules ?: return
        val token=epoch;val stopped=cancellation;val full=mode.value==1;val rays=samples.value
        val scanningRoom=room ?: return
        val roomId=roomKey(scanningRoom);val signature=configuration;val scanVariant=variant()
        val roomDescriptor=descriptor(scanningRoom,rules)
        val scanColumns=columns
        val name=scanningRoom.name
        // Snapshot the footprint now. No upstream room or Minecraft objects are read by the worker.
        val footprint=room!!.tiles.map { tile ->
            val dx=if(Math.floorMod(tile.x+185,32)==0)15 else 0
            val dz=if(Math.floorMod(tile.z+185,32)==0)15 else 0
            intArrayOf(tile.x-dx-origin.x(),tile.x+dx-origin.x(),tile.z-dz-origin.z(),tile.z+dz-origin.z())
        }
        val path=directory
        status="Checking saved scan for $name"
        worker.execute {
            try {
                val palette=mutableListOf(EtherwarpWorldSnapshot.Cell.UNKNOWN)
                val ids=hashMapOf(EtherwarpWorldSnapshot.Cell.UNKNOWN to 0)
                val data=ShortArray(raw.sizeX*raw.sizeY*raw.sizeZ)
                for(z in 0 until raw.sizeZ)for(x in 0 until raw.sizeX) {
                    if(stopped.get())throw EtherwarpPathSearch.Interrupted("Canceled")
                    if(footprint.none { x in it[0]..it[1] && z in it[2]..it[3] })continue
                    for(y in 0 until raw.sizeY) {
                        val cell=raw.get(Block(origin.x()+x,origin.y()+y,origin.z()+z))
                        check(cell.known()) { "Room terrain is not fully loaded; visit it before scanning" }
                        val id=ids.getOrPut(cell) { check(palette.size<65536);palette.add(cell);palette.lastIndex }
                        data[(y*raw.sizeZ+z)*raw.sizeX+x]=id.toShort()
                    }
                }
                val local=EtherwarpWorldSnapshot(Block(0,0,0),raw.sizeX,raw.sizeY,raw.sizeZ,data,palette,token)
                val key=EtherwarpConnectivity.fingerprint(local,rules,full,rays,stopped::get)
                val cached=cache.find(key).or { EtherwarpConnectivity.load(path,key) }
                val result=if(cached.isPresent)cached.get() else EtherwarpConnectivity.scan(local,rules,full,rays,stopped::get) { done,total ->
                    if(!stopped.get())status="Scanning $name: $done / $total landings (${if(full) "full pair" else "sampled"})"
                }
                if(stopped.get())return@execute
                cache.remember(key,result)
                var saved=true
                try {
                    if(cached.isEmpty)EtherwarpConnectivity.save(path,key,result)
                    if(roomDescriptor!=null)cache.describe(path,roomDescriptor,key)
                } catch(e:java.io.IOException) { saved=false }
                val maximum=result.scores().maxOfOrNull { it.value() } ?: 0
                val priorities=linkedMapOf<Block,Double>();val overlay=linkedMapOf<Block,List<Box>>()
                for(s in result.scores()) {
                    val b=s.block();val v=EtherwarpConnectivity.normalized(s.value(),maximum)
                    val world=Block(b.x()+origin.x(),b.y()+origin.y(),b.z()+origin.z());priorities[world]=v
                    overlay[world]=topSurfaces(world,local.get(b).collision())
                }
                mc.execute {
                    if(token!=epoch || stopped.get())return@execute
                    active=false;scores=priorities.toMap()
                    val heat=EtherwarpHeatmapState(scores)
                    overlay.forEach { (block,boxes) -> heat.seed(block,boxes) }
                    if(scanAllDirty)heat.enqueueAll() else scanChanges.forEach { heat.changed(it,rules.playerHeight(),rules.playerWidth()) }
                    cache.bind(roomId,signature,scanVariant,rules,scores)
                    completed[roomId]=Completed(signature,job.guard(),scanColumns,heat,rules)
                    capture=null;validation=null
                    status="$name: ${result.scores().size} landings, ${result.rays()} rays; ${if(cached.isPresent) "loaded saved scores" else if(saved) "scan saved" else "scan ready (disk save failed)"}; ${if(full) "full pair" else "sampled"}"
                    report()
                }
            } catch(e:Exception) {
                mc.execute {
                    if(token!=epoch || stopped.get())return@execute
                    active=false;status="Scan stopped: ${e.message}";report()
                }
            }
        }
    }
}
