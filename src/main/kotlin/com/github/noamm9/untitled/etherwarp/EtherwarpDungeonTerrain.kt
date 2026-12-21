package com.github.noamm9.untitled.etherwarp

import com.github.noamm9.untitled.etherwarp.core.*
import com.github.noamm9.untitled.etherwarp.core.Geometry.Block
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.core.BlockPos
import net.minecraft.world.level.chunk.status.ChunkStatus
import java.lang.ref.WeakReference

/** Client-thread incremental mapper. Unloading retains history; replacement invalidates old chunk data. */
class EtherwarpDungeonTerrain {
    val cache = EtherwarpTerrainCache(4096)
    private val queue = linkedSetOf<Block>()
    private val identities = mutableMapOf<Pair<Int,Int>, WeakReference<Any>>()
    private var capture: EtherwarpSnapshotCapture? = null
    private var capturing: Block? = null
    private var world: ClientLevel? = null
    private var ticks = 0
    val pendingCount get() = queue.size + if (capture == null) 0 else 1
    fun prioritize(keys: List<Block>) {
        val level=world ?: return
        val urgent=keys.filter { !cache.has(it) && loaded(level,it.x(),it.z())!=null && it!=capturing }
        val old=queue.toList();queue.clear();queue.addAll(urgent);queue.addAll(old)
    }

    fun reset() { cache.clear(); queue.clear(); identities.clear(); capture=null; capturing=null; world=null }
    private fun loaded(level: ClientLevel, x: Int, z: Int) = level.getChunk(x,z,ChunkStatus.FULL,false)
        ?.takeUnless { it.javaClass.name == "de.johni0702.minecraft.bobby.FakeChunk" }

    fun request(level: ClientLevel, pos: BlockPos, radius: Int = 2, vertical: Int = 3) {
        if(world !== level) { reset(); world=level }
        val keys = mutableListOf<Block>()
        for(cx in (pos.x shr 4)-radius..(pos.x shr 4)+radius) for(cz in (pos.z shr 4)-radius..(pos.z shr 4)+radius) {
            val chunk = loaded(level,cx,cz) ?: continue
            val key = cx to cz
            if(identities.containsKey(key) && identities[key]?.get() !== chunk) cache.invalidateChunk(cx,cz)
            identities[key]=WeakReference(chunk)
            for(cy in (pos.y shr 4)-vertical..(pos.y shr 4)+vertical) {
                if(cy*16<level.minY || cy*16>level.maxY)continue
                val section=Block(cx,cy,cz)
                if(!cache.has(section) && section != capturing) keys.add(section)
            }
        }
        keys.sortBy { kotlin.math.abs(it.x()-(pos.x shr 4))+kotlin.math.abs(it.z()-(pos.z shr 4))+kotlin.math.abs(it.y()-(pos.y shr 4)) }
        for(key in keys) if(queue.size<4096)queue.add(key)
    }

    fun tick(level: ClientLevel, player: BlockPos, radius: Int = 2, vertical: Int = 3) {
        if(world !== level) { reset(); world=level }
        if(++ticks%10==0)request(level,player,radius,vertical)
        val deadline=System.nanoTime()+3_000_000
        var sections=0
        while(System.nanoTime()<deadline && sections++<6) {
        var job=capture
        if(job==null){
            val key=queue.firstOrNull() ?: return
            queue.remove(key)
            if(cache.has(key)||loaded(level,key.x(),key.z())==null)continue
            capturing=key
            job=EtherwarpSnapshotCapture(level,Block(key.x()*16,key.y()*16,key.z()*16),16,16,16,cache.revision())
            capture=job
        }
        job.advance((deadline-System.nanoTime()).coerceAtLeast(1))
        if(job.done){
            if(!job.chunksChanged()) cache.put(checkNotNull(capturing),job.freeze())
            capture=null;capturing=null
        }
        }
    }

    fun changed(pos: BlockPos) {
        // Neighbor-dependent voxel shapes can cross section boundaries.
        for(x in (pos.x-1 shr 4)..(pos.x+1 shr 4)) for(y in (pos.y-1 shr 4)..(pos.y+1 shr 4)) for(z in (pos.z-1 shr 4)..(pos.z+1 shr 4)) {
            val key=Block(x,y,z);cache.invalidate(key);queue.remove(key)
            if(capturing==key){capture=null;capturing=null}
        }
    }
}
