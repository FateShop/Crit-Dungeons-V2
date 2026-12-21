package com.github.noamm9.untitled.autoclear

import com.github.noamm9.NoammAddons
import com.github.noamm9.utils.dungeons.DungeonListener
import com.github.noamm9.utils.dungeons.map.core.UniqueRoom
import com.github.noamm9.utils.dungeons.map.handlers.HotbarMapScanner
import com.github.noamm9.utils.dungeons.map.utils.MapUtils
import com.github.noamm9.utils.dungeons.map.handlers.DungeonScanner
import com.github.noamm9.utils.dungeons.map.utils.ScanUtils
import net.minecraft.core.BlockPos
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.decoration.ArmorStand
import net.minecraft.world.entity.player.Player
import net.minecraft.world.entity.boss.wither.WitherBoss
import net.minecraft.world.level.ClipContext
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.HitResult
import net.minecraft.world.phys.Vec3
import kotlin.math.*

/** Uses the pinned StarMobESP IDs when enabled; defensive enemies remain explicitly separate. */
internal object DungeonClearWorld {
    data class Mob(val entity: LivingEntity, val miniboss: Boolean, val starred:Boolean=true, val source:String="nametag") {
        val fel get()=entity is net.minecraft.world.entity.monster.EnderMan||DungeonClearPolicy.felName(entity.name.string)
        val lcmTarget get()=miniboss||fel
    }
    fun nearbyHostiles(room:UniqueRoom,radius:Double=7.0):List<Mob> {
        val mc=NoammAddons.mc;val player=mc.player ?: return emptyList()
        val native=mc.level?.entitiesForRendering()?.filterIsInstance<LivingEntity>()?.filter {
            val profile=mc.connection?.getPlayerInfo(it.uuid)?.profile?.name ?: it.name.string
            val npc=it is Player&&it.uuid.version()==2&&DungeonClearPolicy.defensiveNpcName(profile)
            val reach=if(npc&&DungeonClearPolicy.rangedThreatName(profile))maxOf(radius,12.0)else radius
            (it is net.minecraft.world.entity.monster.Enemy||npc)&&eligible(it)&&it.position().distanceTo(player.position())<=reach&&ScanUtils.getRoomFromPos(it.position())===room
        }?.map {Mob(it,false,false,"defense")} ?: emptyList()
        return (native+scan(room,radius).filter {!it.miniboss&&it.entity.position().distanceTo(player.position())<=radius}).distinctBy {it.entity.id}
    }
    private fun eligible(entity: LivingEntity): Boolean {
        if (!entity.isAlive || entity.health<=0 || entity.isRemoved || entity is ArmorStand || entity is WitherBoss || entity===NoammAddons.mc.player) return false
        if (entity is Player && DungeonListener.dungeonTeammates.any { it.entity===entity || it.name==entity.name.string }) return false
        return entity !is Player || entity.uuid.version()==2 || DungeonClearPolicy.minibossName(entity.name.string)
    }
    fun scan(room: UniqueRoom,nearbyRadius:Double=7.0): List<Mob> {
        val mc=NoammAddons.mc; val level=mc.level ?: return emptyList()
        val result=linkedMapOf<Int,Mob>()
        val highlighted=NoammStarMobBridge.snapshot()
        highlighted?.forEach {id->
            val mob=level.getEntity(id) as? LivingEntity ?: return@forEach
            if(eligible(mob)&&ScanUtils.getRoomFromPos(mob.position())===room) {
                val profile=mc.connection?.getPlayerInfo(mob.uuid)?.profile?.name ?: mob.name.string
                result[id]=Mob(mob,mob is Player&&DungeonClearPolicy.minibossName(profile),true,"noamm-star-esp")
            }
        }
        val entities=level.entitiesForRendering().toList()
        for(entity in entities) {
            if(highlighted==null&&entity is Player && eligible(entity)) {
                val profile=mc.connection?.getPlayerInfo(entity.uuid)?.profile?.name ?: entity.name.string
                if(DungeonClearPolicy.minibossName(profile) && ScanUtils.getRoomFromPos(entity.position())===room) result[entity.id]=Mob(entity,true)
            }
            if(entity !is ArmorStand) continue
            val name=entity.customName?.string ?: continue
            val starred=DungeonClearPolicy.starredTag(name)
            // When ESP is on it is authoritative: do not reinterpret its labels with a wider box.
            if(highlighted!=null&&starred)continue
            if(!DungeonClearPolicy.healthTag(name)) continue
            val expected=level.getEntity(entity.id-DungeonClearPolicy.nametagOffset(name)) as? LivingEntity
            val mob=expected?.takeIf { eligible(it) && it.position().distanceTo(entity.position())<5 } ?: level.getEntitiesOfClass(
                LivingEntity::class.java,entity.boundingBox.move(0.0,-1.0,0.0).inflate(.35,.75,.35)
            ) { eligible(it) }.minByOrNull { it.position().distanceTo(entity.position()) } ?: continue
            if(ScanUtils.getRoomFromPos(mob.position())!==room) continue
            if(!starred&&mob.position().distanceTo(mc.player?.position() ?: continue)>nearbyRadius)continue
            val mini=mob is Player && (DungeonClearPolicy.minibossName(mob.name.string) ||
                DungeonClearPolicy.minibossName(mc.connection?.getPlayerInfo(mob.uuid)?.profile?.name.orEmpty()))
            result[mob.id]=Mob(mob,mini || result[mob.id]?.miniboss==true,starred||result[mob.id]?.starred==true,result[mob.id]?.source ?: "nametag")
        }
        return result.values.toList()
    }
    /** Read Noamm's raw server map tiles, not entity count or secrets-found estimates. */
    fun serverClear(room:UniqueRoom):Boolean {
        val states=room.tiles.filter { !it.isSeparator }.mapNotNull { tile ->
            val x=(tile.x-DungeonScanner.startX)/16;val z=(tile.z-DungeonScanner.startZ)/16
            if(x !in 0..10 || z !in 0..10)null else HotbarMapScanner.getTile(x,z).state.name
        }
        return DungeonRoomSearchPolicy.confirmed(MapUtils.calibrated,states)
    }

    fun aimPoint(mob: LivingEntity) = mob.position().add(0.0,mob.bbHeight*.55,0.0)
    fun visible(eye: Vec3, target: Vec3): Boolean {
        val mc=NoammAddons.mc; val level=mc.level ?: return false; val player=mc.player ?: return false
        return level.clip(ClipContext(eye,target,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,player)).type==HitResult.Type.MISS
    }

    /** A moving mob does not obsolete a search if its existing goal still gives a useful attack position. */
    fun goalStillUseful(pos: BlockPos,mob: Mob,room: UniqueRoom,normalRange: Double,standoff: Double,band: Double): Boolean {
        val mc=NoammAddons.mc; val level=mc.level ?: return false; val player=mc.player ?: return false
        if(!level.hasChunk(pos.x shr 4,pos.z shr 4)) return false
        val top=level.getBlockState(pos).getCollisionShape(level,pos).toAabbs()
            .filter { it.minX<=.5 && it.maxX>=.5 && it.minZ<=.5 && it.maxZ>=.5 }.maxOfOrNull { it.maxY } ?: return false
        val feet=Vec3(pos.x+.5,pos.y+ceil(top),pos.z+.5)
        if(ScanUtils.getRoomFromPos(feet)!==room) return false
        val action=DungeonClearPolicy.decide(feet.distanceTo(mob.entity.position()),mob.lcmTarget,
            visible(feet.add(0.0,player.eyeHeight.toDouble(),0.0),aimPoint(mob.entity)),normalRange,standoff,band)
        return action==DungeonClearPolicy.Action.HYPERION || action==DungeonClearPolicy.Action.MAGE_BEAM
    }

    /** Bounded ring search on the client thread; the actual multi-hop path uses the existing async planner. */
    fun landing(mob: Mob, room: UniqueRoom, standoff: Double, band: Double, normalRange: Double,
                rejected: Set<BlockPos>, minibosses: List<Mob>, emergency:Boolean=false, requireVisibility:Boolean=true, staging:Boolean=false): BlockPos? {
        val mc=NoammAddons.mc; val level=mc.level ?: return null; val player=mc.player ?: return null
        val center=mob.entity.position(); val start=player.position()
        val landingThreats=if(mob.lcmTarget)(minibosses+nearbyHostiles(room,Double.POSITIVE_INFINITY)).distinctBy {it.entity.id}else minibosses
        val before=start.distanceTo(center)
        val retreating=mob.lcmTarget&&before<DungeonClearPolicy.retreatThreshold(standoff,band)
        val desired=if(retreating)min(14.5,standoff+band*.5)else standoff
        val candidates=linkedMapOf<BlockPos,Double>()
        val radii=if(emergency)listOf(6.5,8.0,10.0,13.0,16.0)else if(staging)listOf(standoff,15.0,20.0,25.0,30.0)else if(mob.lcmTarget) (listOf(standoff,standoff-band+.5,standoff+band-.5)+listOf(0.0,2.0,4.0,6.0,8.0)).distinct() else listOf(0.0,1.0,2.0,3.25,(normalRange-.4).coerceAtLeast(1.0))
        val escapeRules=if(emergency)(0..8).firstNotNullOfOrNull {com.github.noamm9.untitled.features.impl.untitled.EtherwarpPathFinder.itemPlanningRules(player.inventory.getItem(it))}?.let {
            com.github.noamm9.untitled.etherwarp.core.EtherwarpRules(it.range(),it.includeHalfBlocks(),false,false,it.eyeHeight(),it.playerWidth(),it.playerHeight(),24)
        } else null
        if(emergency&&escapeRules==null)return null
        val escapeDeadline=System.nanoTime()+30_000_000L
        val first=atan2(start.z-center.z,start.x-center.x)
        val floors=if(emergency)(-5..5).map {floor(center.y).toInt()-1+it}.toIntArray() else DungeonClearPolicy.landingFloorYs(start.y,center.y)
        val dangerous=setOf(Blocks.MAGMA_BLOCK,Blocks.CACTUS,Blocks.FIRE,Blocks.SOUL_FIRE,Blocks.POWDER_SNOW,Blocks.SLIME_BLOCK)
        for(radius in radii) for(i in 0 until 16) {
            if(emergency&&System.nanoTime()>=escapeDeadline)break
            val angle=first+i*PI/8
            val x=floor(center.x+cos(angle)*radius).toInt(); val z=floor(center.z+sin(angle)*radius).toInt()
            if(!level.hasChunk(x shr 4,z shr 4)) continue
            for(y in floors) {
                val pos=BlockPos(x,y,z)
                if(pos in rejected || pos in candidates) continue
                val state=level.getBlockState(pos)
                if(state.block is net.minecraft.world.level.block.CarpetBlock || state.block is net.minecraft.world.level.block.MossyCarpetBlock)continue
                val above=level.getBlockState(pos.above()).block
                if(above is net.minecraft.world.level.block.CarpetBlock || above is net.minecraft.world.level.block.MossyCarpetBlock)continue
                if(!state.fluidState.isEmpty || state.block in dangerous) continue
                val top=state.getCollisionShape(level,pos).toAabbs().filter { it.minX<=.5 && it.maxX>=.5 && it.minZ<=.5 && it.maxZ>=.5 }.maxOfOrNull { it.maxY } ?: continue
                if(top<=0) continue
                // Match the planner's default rounded-up landing; it performs final exact validation.
                val feet=Vec3(x+.5,pos.y+ceil(top),z+.5)
                if(ScanUtils.getRoomFromPos(feet)!==room) continue
                val distance=feet.distanceTo(center)
                if(emergency&&!DungeonClearPolicy.escapeLandingUseful(before,distance))continue
                if(!emergency&&!staging&&mob.lcmTarget && (distance<standoff-band || distance>min(15.0,standoff+band))) continue
                if(staging&&!DungeonClearPolicy.stagingLandingUseful(before,distance,feet.distanceTo(start),standoff-band))continue
                if(!emergency&&retreating && !DungeonClearPolicy.retreatLandingUseful(before,distance,standoff))continue
                if(!mob.lcmTarget && distance>min(5.0,normalRange)) continue
                if(landingThreats.any { it.entity!==mob.entity && it.entity.position().distanceTo(feet)<(if(it.miniboss)standoff-band else if(mob.lcmTarget)5.5 else 0.0) }) continue
                val feetPos=BlockPos.containing(feet)
                if(!level.getBlockState(feetPos).fluidState.isEmpty || level.getBlockState(feetPos).block in dangerous) continue
                val half=player.bbWidth/2.0
                if(!level.noCollision(player,AABB(feet.x-half,feet.y+.001,feet.z-half,feet.x+half,feet.y+player.bbHeight,feet.z+half))) continue
                if(!emergency&&requireVisibility&&!visible(feet.add(0.0,player.eyeHeight.toDouble(),0.0),aimPoint(mob.entity))) continue
                if(emergency) {
                    val core=com.github.noamm9.untitled.etherwarp.core.Geometry.Block(pos.x,pos.y,pos.z)
                    val source=com.github.noamm9.untitled.etherwarp.core.Geometry.Vec(start.x,start.y,start.z)
                    val aim=com.github.noamm9.untitled.etherwarp.core.EtherwarpTargeting().findValidEtherwarpAim(source,core,
                        com.github.noamm9.untitled.features.impl.untitled.EtherwarpPathFinder.roomTerrain(),escapeRules!!,
                        {System.nanoTime()>=escapeDeadline}).aim() ?: continue
                    // Direct witness only: do not accept a multi-hop escape while the Assassin is on us.
                    if(aim.landing().distance(com.github.noamm9.untitled.etherwarp.core.Geometry.Vec(feet.x,feet.y,feet.z))>.25)continue
                }
                candidates[pos]=if(staging)feet.distanceTo(start)+distance*.4 else if(emergency)feet.distanceTo(start)*.25-distance else if(retreating)abs(distance-desired)*3+feet.distanceTo(start)*.2
                    else feet.distanceTo(start)+abs(distance-(if(mob.lcmTarget) standoff else normalRange*.7))*.2
            }
        }
        return candidates.minByOrNull { it.value }?.key
    }
}
