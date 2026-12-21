package com.github.noamm9.untitled.etherwarp

import com.github.noamm9.NoammAddons
import com.github.noamm9.event.impl.RenderWorldEvent
import com.github.noamm9.untitled.etherwarp.core.Geometry.Block
import com.github.noamm9.untitled.etherwarp.core.RoomAirOpenness
import com.github.noamm9.utils.dungeons.map.core.RoomTile
import com.github.noamm9.utils.dungeons.map.core.RoomType
import com.github.noamm9.utils.dungeons.map.core.UniqueRoom
import com.github.noamm9.utils.dungeons.map.handlers.DungeonScanner
import com.github.noamm9.utils.dungeons.map.utils.ScanUtils
import com.github.noamm9.utils.location.LocationUtils
import com.github.noamm9.utils.render.world.Render3D.renderBoxBounds
import net.fabricmc.loader.api.FabricLoader
import net.minecraft.core.BlockPos
import net.minecraft.world.level.chunk.LevelChunk
import net.minecraft.world.level.chunk.status.ChunkStatus
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3
import java.awt.Color
import java.io.DataInputStream
import java.io.DataOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import kotlin.math.floor

/** Independent of the expensive directed-ground-link scan. MC capture/render only on client thread. */
internal object RoomAirHeatmap {
    private val mc get()=NoammAddons.mc
    private data class Entry(val field:RoomAirOpenness.Field,val guard:EtherwarpSnapshotCapture.Guard)
    private data class Work(val room:UniqueRoom,val key:String,val capture:EtherwarpSnapshotCapture,
                            val columns:Set<Pair<Int,Int>>,val cancel:AtomicBoolean)
    private val worker=Executors.newSingleThreadExecutor { Thread(it,"Crits-Air-Openness").apply {isDaemon=true;priority=Thread.MIN_PRIORITY} }
    private val entries=linkedMapOf<String,Entry>()
    private val retryAt=mutableMapOf<String,Long>()
    private var job:Work?=null
    private var busy=false
    private var generation=0L
    private var lastPoll=0L
    private data class DrawPoint(val x:Int,val y:Int,val z:Int,val score:Double)
    private var drawPoints=listOf<DrawPoint>()
    private var drawStamp=""
    private var nextDraw=0L
    var status="3D air: waiting for loaded rooms"
        private set
    private fun key(room:UniqueRoom)="${room.mainRoom.x}:${room.mainRoom.z}"
    fun reset() {
        generation++;job?.cancel?.set(true);job=null;busy=false
        entries.clear();retryAt.clear();drawPoints=emptyList();drawStamp="";nextDraw=0
        status="3D air: waiting for loaded rooms";lastPoll=0
    }
    fun changed(pos:BlockPos) {
        val time=System.currentTimeMillis()
        entries.entries.removeIf { (id,entry)->
            if(entry.guard.contains(pos)){retryAt[id]=time+1000;true}else false
        }
        job?.takeIf {it.capture.contains(pos)}?.let {
            it.cancel.set(true);retryAt[it.key]=time+1000;job=null;busy=false
        }
    }
    fun rescan() {
        val room=mc.player?.let {ScanUtils.getRoomFromPos(it.position())} ?: return
        entries.remove(key(room));retryAt.remove(key(room))
    }
    fun score(room:UniqueRoom,position:Vec3):Double = entries[key(room)]?.field?.score(
        floor(position.x).toInt(),floor(position.y).toInt(),floor(position.z).toInt()) ?: -1.0
    fun tick(automatic:Boolean) {
        if(!automatic || !LocationUtils.inDungeon || mc.level==null)return
        val now=System.currentTimeMillis()
        val active=job
        if(active!=null && !busy) {
            if(active.capture.chunksChanged()){active.cancel.set(true);job=null;return}
            active.capture.advance(1_000_000,8000)
            status="3D air: capturing ${active.room.name} ${(active.capture.fraction*100).toInt()}%"
            if(active.capture.done)launch(active)
            return
        }
        if(now-lastPoll<500)return
        lastPoll=now
        entries.entries.removeIf { (id,entry)->
            if(entry.guard.pollChangedChunks().isNotEmpty()){retryAt[id]=now+1000;true}else false
        }
        if(job!=null)return
        val current=mc.player?.let {ScanUtils.getRoomFromPos(it.position())}
        val known=DungeonScanner.dungeonList.filterIsInstance<RoomTile>().mapNotNull {it.uniqueRoom}
            .distinctBy(::key).sortedBy {if(it===current)0 else 1}
        for(room in known) {
            if(room.data.type==RoomType.PUZZLE || entries.containsKey(key(room)) || now<(retryAt[key(room)] ?: 0))continue
            if(begin(room))break
        }
    }
    private fun begin(room:UniqueRoom):Boolean {
        val level=mc.level ?: return false
        val roof=room.highestBlock ?: return false
        if(room.tiles.isEmpty())return false
        val columns=buildSet {
            room.tiles.forEach {tile->
                val dx=if(Math.floorMod(tile.x+185,32)==0)15 else 0
                val dz=if(Math.floorMod(tile.z+185,32)==0)15 else 0
                for(x in tile.x-dx..tile.x+dx)for(z in tile.z-dz..tile.z+dz)add(x to z)
            }
        }
        val chunks=columns.map { (x,z)->(x shr 4) to (z shr 4) }.toSet()
        if(chunks.any { (x,z)->
            val chunk=level.getChunk(x,z,ChunkStatus.FULL,false) as? LevelChunk
            chunk==null||chunk.javaClass.name=="de.johni0702.minecraft.bobby.FakeChunk"
        })return false
        val minX=columns.minOf {it.first};val minZ=columns.minOf {it.second}
        val sx=columns.maxOf {it.first}-minX+1;val sz=columns.maxOf {it.second}-minZ+1
        val height=(roof+4-level.minY).coerceAtMost(level.height)
        if(height<=0||sx.toLong()*height*sz>8_000_000)return false
        val capture=EtherwarpSnapshotCapture(level,Block(minX,level.minY,minZ),sx,height,sz,generation)
        job=Work(room,key(room),capture,columns,AtomicBoolean(false))
        return true
    }
    private fun launch(work:Work) {
        val raw=work.capture.freeze();val token=generation
        busy=true;status="3D air: scoring ${work.room.name}"
        worker.execute {
            try {
                val cells=ByteArray(raw.cellCount())
                val footprint=BooleanArray(raw.sizeX*raw.sizeZ) { index->
                    (raw.min.x()+index%raw.sizeX to raw.min.z()+index/raw.sizeX) in work.columns
                }
                for(y in 0 until raw.sizeY)for(z in 0 until raw.sizeZ) {
                    if(work.cancel.get())throw java.util.concurrent.CancellationException()
                    for(x in 0 until raw.sizeX) {
                        if(!footprint[z*raw.sizeX+x])continue
                        val c=raw.get(Block(raw.min.x()+x,raw.min.y()+y,raw.min.z()+z))
                        cells[(y*raw.sizeZ+z)*raw.sizeX+x]=if(!c.known())2 else if(c.collision().isEmpty()&&!c.clearanceBlocked()&&!c.slime())1 else 0
                    }
                }
                val digest=MessageDigest.getInstance("SHA-256")
                digest.update("air-openness-v1-local-lines:${raw.sizeX}:${raw.sizeY}:${raw.sizeZ}:".toByteArray())
                val hash=java.util.HexFormat.of().formatHex(digest.digest(cells))
                val directory=FabricLoader.getInstance().configDir.resolve("CritsAddons/room-air-openness-v1")
                val path=directory.resolve("$hash.air.gz")
                val cached=runCatching {
                    DataInputStream(GZIPInputStream(Files.newInputStream(path))).use {input->
                        check(input.readInt()==0x43414931)
                        check(input.readInt()==raw.cellCount())
                        val scores=ByteArray(raw.cellCount());input.readFully(scores)
                        RoomAirOpenness.Field(raw.min,raw.sizeX,raw.sizeY,raw.sizeZ,scores)
                    }
                }.getOrNull()
                val result=cached ?: RoomAirOpenness.scan(raw.min,raw.sizeX,raw.sizeY,raw.sizeZ,cells,work.cancel::get)
                if(work.cancel.get())throw java.util.concurrent.CancellationException()
                if(cached==null)runCatching {
                    Files.createDirectories(directory)
                    val temp=Files.createTempFile(directory,"air-",".tmp")
                    try {
                        DataOutputStream(GZIPOutputStream(Files.newOutputStream(temp))).use {out->
                            out.writeInt(0x43414931);out.writeInt(result.size());out.write(result.scores())
                        }
                        Files.move(temp,path,StandardCopyOption.REPLACE_EXISTING)
                    } finally {Files.deleteIfExists(temp)}
                }.onFailure {NoammAddons.logger.warn("[Crits Air] Score cache save failed",it)}
                mc.execute {
                    if(token!=generation || work.cancel.get() || job!==work)return@execute
                    // Keep visited rooms resident, bounded independently from ground scores.
                    while(entries.values.sumOf {it.field.size().toLong()}+result.size()>64L*1024*1024 && entries.isNotEmpty())
                        entries.remove(entries.keys.first())
                    entries[work.key]=Entry(result,work.capture.guard());job=null;busy=false
                    status="3D air: ${entries.size} rooms / ${entries.values.sumOf {it.field.size().toLong()}} grid cells resident"
                    NoammAddons.logger.info("[Crits Air] ${work.room.name}: ${result.size()} cells; ${if(cached==null)"scored" else "loaded saved scores"}")
                }
            } catch(e:Exception) {
                mc.execute {
                    if(token!=generation || job!==work)return@execute
                    job=null;busy=false;retryAt[work.key]=System.currentTimeMillis()+3000
                    status="3D air: ${if(work.cancel.get())"terrain changed; recapturing" else "scan failed: ${e.javaClass.simpleName}"}"
                    if(!work.cancel.get())NoammAddons.logger.warn("[Crits Air] Scan failed",e)
                }
            }
        }
    }
    fun render(event:RenderWorldEvent,distance:Int,vertical:Int,spacing:Int,opacity:Int) {
        val p=mc.player ?: return
        val level=mc.level ?: return
        val room=ScanUtils.getRoomFromPos(p.position()) ?: return
        val field=entries[key(room)]?.field ?: return
        val cx=floor(p.x).toInt();val cy=floor(p.y).toInt();val cz=floor(p.z).toInt()
        val stamp="${key(room)}:$cx:$cy:$cz:$distance:$vertical:$spacing:${System.identityHashCode(field)}"
        val now=System.currentTimeMillis()
        if(now>=nextDraw || stamp!=drawStamp) {
            nextDraw=now+250;drawStamp=stamp
            val points=mutableListOf<DrawPoint>()
            val loaded=hashMapOf<Pair<Int,Int>,Boolean>()
            // Horizontal rings and near-first heights; avoid enumerating the entire volume every frame.
            val heights=(-vertical..vertical).sortedBy {kotlin.math.abs(it)}
            fun collect(dx:Int,dz:Int) {
                for(dy in heights) {
                    if(points.size>=3000)return
                    val x=cx+dx;val y=cy+dy;val z=cz+dz
                    if(Math.floorMod(x,spacing)!=0||Math.floorMod(y,spacing)!=0||Math.floorMod(z,spacing)!=0)continue
                    if(dx*dx+dy*dy+dz*dz>distance*distance)continue
                    val score=field.score(x,y,z);if(score<0)continue
                    if(!loaded.getOrPut((x shr 4) to (z shr 4)) {
                        val chunk=level.getChunk(x shr 4,z shr 4,ChunkStatus.FULL,false) as? LevelChunk
                        chunk!=null&&chunk.javaClass.name!="de.johni0702.minecraft.bobby.FakeChunk"
                    })continue
                    points.add(DrawPoint(x,y,z,score))
                }
            }
            collect(0,0)
            for(radius in 1..distance) {
                if(points.size>=3000)break
                for(dx in -radius..radius){collect(dx,-radius);collect(dx,radius)}
                for(dz in -radius+1 until radius){collect(-radius,dz);collect(radius,dz)}
            }
            drawPoints=points
        }
        for(point in drawPoints) {
            val (x,y,z,score)=point
            val color=Color((230-185*score).toInt(),(65+145*score).toInt(),80,opacity)
            event.ctx.renderBoxBounds(AABB(x+.43,y+.43,z+.43,x+.57,y+.57,z+.57),color,outline=false,fill=true,phase=false)
        }
    }
}
