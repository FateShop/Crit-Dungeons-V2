package com.github.noamm9.untitled.autoclear

import com.github.noamm9.NoammAddons
import com.github.noamm9.untitled.etherwarp.core.Geometry
import com.github.noamm9.untitled.etherwarp.core.Geometry.Vec
import com.github.noamm9.utils.dungeons.map.core.UniqueRoom
import com.github.noamm9.utils.dungeons.map.utils.ScanUtils
import com.github.noamm9.utils.items.InstantTransmissionHelper
import com.github.noamm9.utils.items.TeleportUtils
import net.minecraft.core.BlockPos
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.chunk.LevelChunk
import net.minecraft.world.level.chunk.status.ChunkStatus
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3
import kotlin.math.abs

/** Reuses Noamm 1.3.7's 10-block Wither Impact predictor; no local position or camera spoofing. */
internal object DungeonImpactMovement:com.github.noamm9.init.types.ISelfInit {
    private val failed=ImpactFailureCache()
    override fun init() {com.github.noamm9.event.EventBus.register<com.github.noamm9.event.impl.WorldChangeEvent>{failed.clear()}}
    fun reject(destination:Vec?) {
        val source=NoammAddons.mc.player?.position() ?: return
        if(destination==null)return
        failed.reject(Vec(source.x,source.y,source.z),destination,System.nanoTime()/1_000_000)
        NoammAddons.logger.info("[Crits Auto Clear] Excluding unconfirmed Impact movement source=$source destination=$destination for 30s; alternate movement required")
    }
    private fun rejected(source:Vec3,destination:Vec3)=failed.blocked(Vec(source.x,source.y,source.z),Vec(destination.x,destination.y,destination.z),System.nanoTime()/1_000_000)
    data class Move(val aim:Vec3,val landing:Vec3,val score:Double)
    private val hazards=setOf(Blocks.MAGMA_BLOCK,Blocks.CACTUS,Blocks.FIRE,Blocks.SOUL_FIRE,Blocks.POWDER_SNOW,Blocks.SLIME_BLOCK)
    fun safeLanding(position:Vec3,room:UniqueRoom):Boolean = safeEndpoint(position,room,false)
    fun safeTransit(position:Vec3,room:UniqueRoom):Boolean = safeEndpoint(position,room,true)
    private fun safeEndpoint(position:Vec3,room:UniqueRoom,allowAir:Boolean):Boolean {
        val mc=NoammAddons.mc;val level=mc.level ?: return false;val player=mc.player ?: return false
        if(ScanUtils.getRoomFromPos(position)!==room)return false
        if(com.github.noamm9.untitled.etherwarp.EtherwarpNpcLandings.blocked(position,player.bbWidth.toDouble(),player.bbHeight.toDouble()))return false
        val feet=BlockPos.containing(position)
        val chunk=level.getChunk(feet.x shr 4,feet.z shr 4,ChunkStatus.FULL,false) as? LevelChunk ?: return false
        if(chunk.javaClass.name=="de.johni0702.minecraft.bobby.FakeChunk")return false
        val half=player.bbWidth/2.0
        val body=AABB(position.x-half,position.y+.001,position.z-half,position.x+half,position.y+player.bbHeight,position.z+half)
        if(!level.noCollision(player,body))return false
        for(dy in -1..1) {
            val state=level.getBlockState(feet.offset(0,dy,0))
            if(!state.fluidState.isEmpty || state.block in hazards)return false
        }
        // Check the entire footprint and falling corridor, including neighboring chunks.
        // Grounded callers (healing, pickup, room-search goals) keep their old support rule.
        val maxDrop=if(allowAir)3.0 else .05
        for(ix in kotlin.math.floor(body.minX).toInt()..kotlin.math.floor(body.maxX).toInt())
            for(iz in kotlin.math.floor(body.minZ).toInt()..kotlin.math.floor(body.maxZ).toInt()) {
                val nearby=level.getChunk(ix shr 4,iz shr 4,ChunkStatus.FULL,false) as? LevelChunk ?: return false
                if(nearby.javaClass.name=="de.johni0702.minecraft.bobby.FakeChunk")return false
                for(iy in kotlin.math.floor(position.y-maxDrop-1).toInt()..kotlin.math.floor(body.maxY).toInt()) {
                    val state=level.getBlockState(BlockPos(ix,iy,iz))
                    if(!state.fluidState.isEmpty || state.block in hazards)return false
                }
            }
        for(iy in kotlin.math.floor(position.y).toInt() downTo kotlin.math.floor(position.y-maxDrop-1).toInt()) {
            val pos=BlockPos(feet.x,iy,feet.z)
            for(box in level.getBlockState(pos).getCollisionShape(level,pos).toAabbs()) {
                val floorY=iy+box.maxY
                val drop=position.y-floorY
                if(drop<-.001 || drop>maxDrop || !DungeonImpactController.safeDrop(drop.coerceAtLeast(0.0)))continue
                // Require the whole player footprint to be supported after the fall.
                if(body.minX<feet.x+box.minX || body.maxX>feet.x+box.maxX ||
                   body.minZ<feet.z+box.minZ || body.maxZ>feet.z+box.maxZ)continue
                val corridor=AABB(body.minX,floorY+.001,body.minZ,body.maxX,body.maxY,body.maxZ)
                if(level.noCollision(player,corridor))return true
            }
        }
        return false
    }
    fun predict(aim:Vec3):Vec3? {
        val player=NoammAddons.mc.player ?: return null
        val eye=player.eyePosition
        val rotation=Geometry.aim(Vec(eye.x,eye.y,eye.z),Vec(aim.x,aim.y,aim.z))
        return InstantTransmissionHelper.predictTeleport(10.0,player.position(),rotation.yaw(),rotation.pitch())
    }
    fun choose(mob:DungeonClearWorld.Mob,room:UniqueRoom,normalRange:Double,standoff:Double,band:Double,
               threats:List<DungeonClearWorld.Mob>):Move? {
        return toward(mob.entity.position(),mob.miniboss,room,normalRange,standoff,band,threats)
    }
    fun explore(destination:Vec3,room:UniqueRoom,standoff:Double,band:Double,threats:List<DungeonClearWorld.Mob>)=
        toward(destination,false,room,3.0,standoff,band,threats)
    /** Predict a real displacement away from every known threat, including player-model minibosses. */
    fun retreat(room:UniqueRoom,threats:List<DungeonClearWorld.Mob>):Move? {
        val p=NoammAddons.mc.player ?: return null
        val level=NoammAddons.mc.level ?: return null
        if(threats.isEmpty())return null
        val before=threats.minOf {it.entity.position().distanceTo(p.position())}
        var best:Move?=null
        for(i in 0 until 12)for(pitch in listOf(0f,12f,-12f)) {
            val yaw=i*30f
            if(!com.github.noamm9.untitled.etherwarp.PacketTeleportGuard.canTeleport(yaw,pitch))continue
            val destination=InstantTransmissionHelper.predictTeleport(10.0,p.position(),yaw,pitch) ?: continue
            if(rejected(p.position(),destination))continue
            val moved=p.position().distanceTo(destination)
            val separation=threats.minOf {it.entity.position().distanceTo(destination)}
            if(moved>11||!HealthRecoveryPolicy.retreatUseful(before,separation,moved)||!safeLanding(destination,room))continue
            if((0..10).any {step->
                val point=p.position().lerp(destination,step/10.0);val pos=BlockPos.containing(point)
                val chunk=level.getChunk(pos.x shr 4,pos.z shr 4,ChunkStatus.FULL,false)
                chunk==null||chunk.javaClass.name=="de.johni0702.minecraft.bobby.FakeChunk"||ScanUtils.getRoomFromPos(point)!==room
            })continue
            val look=Geometry.Rotation(yaw,pitch).direction()
            val score=-separation+moved*.05
            if(best==null||score<best.score)best=Move(p.eyePosition.add(look.x()*10,look.y()*10,look.z()*10),destination,score)
        }
        return best
    }
    private fun toward(target:Vec3,miniboss:Boolean,room:UniqueRoom,normalRange:Double,standoff:Double,band:Double,
                       threats:List<DungeonClearWorld.Mob>):Move? {
        val player=NoammAddons.mc.player ?: return null
        val level=NoammAddons.mc.level ?: return null
        val start=player.position();val before=start.distanceTo(target)
        val desired=if(miniboss) {
            if(before<DungeonClearPolicy.retreatThreshold(standoff,band))minOf(14.5,standoff+band*.5)else standoff
        } else normalRange*.65
        val direction=if(miniboss&&before<standoff-band)start.subtract(target) else target.subtract(start)
        val base=Geometry.aim(Vec(0.0,0.0,0.0),Vec(direction.x,0.0,direction.z))
        var best:Move?=null
        val targetPitch=Geometry.aim(Vec(player.eyePosition.x,player.eyePosition.y,player.eyePosition.z),
            Vec(target.x,target.y+.5,target.z)).pitch()
        // Include vertical approaches and sideways orbits, rather than only a flat forward cone.
        for(turn in listOf(0f,-25f,25f,-50f,50f,-90f,90f,-140f,140f))
            for(pitch in listOf(targetPitch,0f,25f,-25f,50f,-50f,70f).distinct()) {
            val yaw=base.yaw()+turn
            // Reuse upstream's mana/location/NPC interaction guard for movement casts.
            if(!com.github.noamm9.untitled.etherwarp.PacketTeleportGuard.canTeleport(yaw,pitch))continue
            val predicted=InstantTransmissionHelper.predictTeleport(10.0,start,yaw,pitch) ?: continue
            if(rejected(start,predicted))continue
            val progress=predicted.distanceTo(start)
            if(progress<1 || progress>11 || !safeTransit(predicted,room))continue
            if(!DungeonClearWorld.visible(player.eyePosition,predicted.add(0.0,player.eyeHeight.toDouble(),0.0)))continue
            val after=predicted.distanceTo(target)
            if(miniboss) {
                if(!DungeonImpactController.useful(before,after,true,desired,band))continue
            } else if(!DungeonImpactController.clearingMoveUseful(before,after,progress,normalRange))continue
            // A combat endpoint must be able to see the mob, not merely the source position.
            if(after<=minOf(4.0,normalRange) && !DungeonClearWorld.visible(
                    predicted.add(0.0,player.eyeHeight.toDouble(),0.0),target.add(0.0,.5,0.0)))continue
            if(threats.any { predicted.distanceTo(it.entity.position())<standoff-band })continue
            var known=true
            for(i in 0..10) {
                val pos=start.lerp(predicted,i/10.0)
                val chunk=level.getChunk(BlockPos.containing(pos).x shr 4,BlockPos.containing(pos).z shr 4,ChunkStatus.FULL,false)
                if(chunk==null || chunk.javaClass.name=="de.johni0702.minecraft.bobby.FakeChunk" || ScanUtils.getRoomFromPos(pos)!==room) {known=false;break}
            }
            if(!known)continue
            val look=Geometry.Rotation(yaw,pitch).direction()
            val aim=player.eyePosition.add(look.x()*10,look.y()*10,look.z()*10)
            // Use openness only to prefer otherwise-safe endpoints; it never authorizes a cast.
            val openness=com.github.noamm9.untitled.etherwarp.RoomAirHeatmap.score(room,predicted).coerceAtLeast(0.0)
            val score=abs(after-minOf(3.0,desired))+abs(turn)*.004-progress*.02-openness*.5
            if(best==null || score<best.score)best=Move(aim,predicted,score)
        }
        return best
    }
}
