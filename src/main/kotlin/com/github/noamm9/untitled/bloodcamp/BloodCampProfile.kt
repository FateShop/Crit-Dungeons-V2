package com.github.noamm9.untitled.bloodcamp

import com.github.noamm9.NoammAddons
import com.github.noamm9.untitled.bloodcamp.BloodCampController.Point
import com.github.noamm9.untitled.etherwarp.core.EtherwarpLandingValidator
import com.github.noamm9.untitled.etherwarp.core.Geometry.Block
import com.github.noamm9.untitled.features.impl.untitled.EtherwarpPathFinder
import com.github.noamm9.utils.dungeons.map.core.*
import com.github.noamm9.utils.dungeons.map.utils.ScanUtils
import com.google.gson.*
import net.minecraft.core.BlockPos
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.world.level.ClipContext
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.phys.HitResult
import net.minecraft.world.phys.Vec3
import kotlin.math.*

/** Versioned JSON lives in a normal Noamm setting. Commands are merely an editor for this durable format. */
internal data class BloodCampProfile(val layout:String,val points:Map<String,Mark>) {
    data class Mark(val point:Point,val support:Point?=null,val block:String?=null,val top:Double?=null,val direction:Boolean=false,val anchors:Map<Point,String> = emptyMap(),val frameVersion:Int=2)
    companion object {
        val combatNames=(1..16).map {"combat-$it"}
        val required=listOf("pillar","portal-wait","portal-entry","combat-1")
        val legacy=setOf("gap","gyro","ice")
        val names=required.take(3)+combatNames+legacy
        val standing=(names-legacy.toList()).toSet()+"gap"
        fun active(name:String)=name !in legacy
        fun layout(room:UniqueRoom)="${room.name}|${room.data.shape}|${room.data.cores.sorted().joinToString(",")}"
        fun frameError(room:UniqueRoom?):String? {
            if(room==null||room.data.type!=RoomType.BLOOD)return "Stand inside Noamm's identified Blood room."
            if(room.data.isUnknown())return "Blood layout is not identified."
            room.findRotation()
            if(room.clayPos==null||room.rotation !in listOf(0,90,180,270))return "Blood room origin/rotation is not verified yet; let Noamm scan the room."
            return null
        }
        fun parse(text:String):BloodCampProfile? = runCatching {
            val root=JsonParser.parseString(text).asJsonObject
            val version=root.get("version").asInt
            require(version in 1..2){"Unsupported Blood Camp profile version"}
            val layout=root.get("layout").asString
            fun point(e:JsonElement)=e.asJsonArray.let {require(it.size()==3);Point(it[0].asDouble,it[1].asDouble,it[2].asDouble).also {p->require(p.finite())}}
            val marks=root.getAsJsonObject("points").entrySet().associate {(key,value)->
                require(key in names)
                val o=value.asJsonObject
                val anchors=o.getAsJsonArray("anchors")?.also {require(it.size()<=75)}?.associate {entry->
                    val a=entry.asJsonObject;point(a.get("point")) to a.get("block").asString
                }.orEmpty()
                val frame=if(version==1)1 else o.get("frameVersion").asInt.also {require(it in 1..2)}
                key to Mark(point(o.get("point")),o.get("support")?.let(::point),o.get("block")?.asString,o.get("top")?.asDouble,o.get("direction")?.asBoolean ?: false,anchors,frame)
            }
            BloodCampProfile(layout,marks)
        }.getOrNull()
        fun blank(room:UniqueRoom)=BloodCampProfile(layout(room),emptyMap())
    }
    fun json():String {
        fun point(p:Point)=JsonArray().apply {add(p.x());add(p.y());add(p.z())}
        return JsonObject().apply {
            addProperty("version",2);addProperty("layout",layout)
            add("points",JsonObject().apply {points.forEach {(name,mark)->add(name,JsonObject().apply {
                add("point",point(mark.point));mark.support?.let {add("support",point(it))}
                mark.block?.let {addProperty("block",it)};mark.top?.let {addProperty("top",it)}
                addProperty("direction",mark.direction)
                addProperty("frameVersion",mark.frameVersion)
                add("anchors",JsonArray().apply {mark.anchors.forEach {(p,id)->add(JsonObject().apply {add("point",point(p));addProperty("block",id)})}})
            })}})
        }.toString()
    }
    private fun relative(p:Vec3,room:UniqueRoom)=Point(p.x,p.y,p.z).relativeToBlockOrigin(room.clayPos!!.x.toDouble(),room.clayPos!!.z.toDouble(),room.rotation!!)
    fun world(p:Point,room:UniqueRoom):Vec3=p.worldFromBlockOrigin(room.clayPos!!.x.toDouble(),room.clayPos!!.z.toDouble(),room.rotation!!).let {Vec3(it.x(),it.y(),it.z())}
    fun feet(name:String,room:UniqueRoom)=world(points.getValue(name).point,room)
    fun support(name:String,room:UniqueRoom)=BlockPos.containing(world(points.getValue(name).support!!,room))
    fun aim(name:String,room:UniqueRoom):Vec3 {
        val m=points.getValue(name)
        return if(!m.direction)world(m.point,room) else {
            val d=m.point.rotate(360-room.rotation!!)
            NoammAddons.mc.player!!.eyePosition.add(Vec3(d.x(),d.y(),d.z()).scale(7.0))
        }
    }
    fun record(name:String,room:UniqueRoom):BloodCampProfile {
        require(name in names){"Unknown point: $name"}
        require(layout==layout(room)){"This is a different Blood layout; reset the profile to replace it."}
        val mc=NoammAddons.mc;val p=mc.player!!;val level=mc.level!!
        val mark=if(name in standing) {
            require(p.onGround()){ "Stand still on the intended supported landing surface." }
            val pos=BlockPos.containing(p.x,p.y-.08,p.z)
            val state=level.getBlockState(pos)
            require(state.block!=Blocks.SLIME_BLOCK){"Slime blocks are blacklisted; record a stable landing surface."}
            val top=state.getCollisionShape(level,pos).toAabbs().filter {it.minX<=.5&&it.maxX>=.5&&it.minZ<=.5&&it.maxZ>=.5}.maxOfOrNull {it.maxY}
                ?: error("No center support under your feet.")
            require(abs(p.x-(pos.x+.5))<=.28&&abs(p.z-(pos.z+.5))<=.28){"Center yourself on this block for Etherwarp, then record again. Exact feet coordinates will be retained."}
            // Structural landmarks around pillar/gap distinguish layouts sharing a generic Blood scanner entry.
            // Portal-adjacent blocks are deliberately not fingerprinted: the portal changes as Blood completes.
            val anchors=if(name in setOf("pillar","gap")) buildMap {
                for(dx in -2..2)for(dz in -2..2)for(dy in 0..2) {
                    val anchor=BlockPos(pos.x+dx,ceil(p.y).toInt()+dy,pos.z+dz)
                    require(level.hasChunk(anchor.x shr 4,anchor.z shr 4)){"Load the pillar surroundings before recording."}
                    put(relative(Vec3.atCenterOf(anchor),room),BuiltInRegistries.BLOCK.getKey(level.getBlockState(anchor).block).toString())
                }
            } else emptyMap()
            Mark(relative(p.position(),room),relative(Vec3.atCenterOf(pos),room),BuiltInRegistries.BLOCK.getKey(state.block).toString(),top,anchors=anchors)
        } else {
            val range=if(name=="gyro")25.0 else 7.0
            val hit=level.clip(ClipContext(p.eyePosition,p.eyePosition.add(p.lookAngle.scale(range)),ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,p))
            if(hit.type==HitResult.Type.BLOCK)Mark(relative(hit.location,room))
            else {
                require(name=="ice"){"Gyro needs a visible ground block within 25 blocks. Aim at the center floor."}
                val v=p.lookAngle
                Mark(Point(v.x,v.y,v.z).rotate(room.rotation!!),direction=true)
            }
        }
        return copy(points=points+(name to mark))
    }
    /** Loaded geometry checks never accept a scanner identity as proof a landing is safe. */
    fun errors(room:UniqueRoom,complete:Boolean=true):List<String> {
        val issues=mutableListOf<String>()
        frameError(room)?.let {return listOf(it)}
        if(layout!=layout(room))return listOf("Recorded Blood layout does not match this room.")
        if(complete) {
            required.filter {it !in points}.forEach {issues.add("Missing $it")}
            val recorded=combatNames.mapNotNull {points[it]}
            if(recorded.size<2)issues.add("Record at least two combat points (combat-1 and another)")
            if(recorded.mapNotNull {it.support}.distinct().size!=recorded.size)issues.add("Combat points must be different supported blocks")
        }
        val mc=NoammAddons.mc;val level=mc.level ?: return listOf("No world")
        for((name,m) in points) {
            if(!active(name))continue // Preserve old recordings; obsolete wand/gap marks cannot block the new sequence.
            if(m.frameVersion!=2){issues.add("Legacy $name uses the old corner frame; /crit camp record $name again");continue}
            if(!m.point.finite()||abs(m.point.x())>100||abs(m.point.z())>100||abs(m.point.y())>320){issues.add("$name is out of bounds");continue}
            if(name !in standing) {
                if(m.direction&&abs(sqrt(m.point.x().pow(2)+m.point.y().pow(2)+m.point.z().pow(2))-1)>.01)issues.add("$name has an invalid aim direction")
                if(name=="gyro"&&m.direction)issues.add("Gyro must be a ground hit")
                continue
            }
            if(m.support==null||!m.support.finite()||abs(m.support.x())>100||abs(m.support.z())>100||abs(m.support.y())>320||m.top==null||!m.top.isFinite()||m.top<=0||m.top>2||m.direction){issues.add("$name has no valid support metadata");continue}
            val pos=support(name,room);val feet=feet(name,room)
            if(abs(feet.x-(pos.x+.5))>.28||abs(feet.z-(pos.z+.5))>.28){issues.add("$name is not centered on its saved support");continue}
            if(ScanUtils.getRoomFromPos(feet)!==room){issues.add("$name is outside Blood");continue}
            if(!level.hasChunk(pos.x shr 4,pos.z shr 4)){issues.add("$name terrain is unloaded");continue}
            val state=level.getBlockState(pos)
            if(state.block==Blocks.SLIME_BLOCK){issues.add("$name is on a blacklisted slime block");continue}
            val top=state.getCollisionShape(level,pos).toAabbs().filter {it.minX<=.5&&it.maxX>=.5&&it.minZ<=.5&&it.maxZ>=.5}.maxOfOrNull {it.maxY}
            if(BuiltInRegistries.BLOCK.getKey(state.block).toString()!=m.block||top==null||abs(top-m.top)>.001){issues.add("$name support changed / wrong layout");continue}
            if(abs(feet.y-(pos.y+top))>.12){issues.add("$name saved feet do not match the support surface");continue}
            val p=mc.player ?: continue
            val half=p.bbWidth/2.0
            if(!level.noCollision(p,net.minecraft.world.phys.AABB(feet.x-half,feet.y+.001,feet.z-half,feet.x+half,feet.y+p.bbHeight,feet.z+half)))issues.add("$name headroom is obstructed")
            if(name in setOf("pillar","gap")) {
                if(m.anchors.size!=75)issues.add("$name structural fingerprint missing; record it again")
                else if(m.anchors.any {(local,id)->
                    if(!local.finite()||abs(local.x())>100||abs(local.z())>100||abs(local.y())>320)true else {
                        val anchor=BlockPos.containing(world(local,room))
                        !level.hasChunk(anchor.x shr 4,anchor.z shr 4)||BuiltInRegistries.BLOCK.getKey(level.getBlockState(anchor).block).toString()!=id
                    }
                })issues.add("$name pillar structure changed / wrong layout")
            }
        }
        if(complete&&points.keys.containsAll(names)&&points.values.all {it.frameVersion==2}) {
            if(feet("pillar",room).distanceTo(feet("gap",room))<.8)issues.add("Pillar and gap must be separate positions")
            if(feet("portal-wait",room).distanceTo(feet("portal-entry",room))<.8)issues.add("Portal waiting and entry must be separate positions")
            if(!points.getValue("gyro").direction&&ScanUtils.getRoomFromPos(aim("gyro",room))!==room)issues.add("Gyro aim is outside Blood")
        }
        return issues
    }
    fun plannerError(name:String,room:UniqueRoom):String? {
        val mc=NoammAddons.mc;val p=mc.player ?: return "Disconnected"
        val slot=(0..8).firstOrNull {EtherwarpPathFinder.itemPlanningRules(p.inventory.getItem(it))!=null} ?: return "Etherwarp item missing"
        val rules=EtherwarpPathFinder.itemPlanningRules(p.inventory.getItem(slot))!!
        val pos=support(name,room)
        val landing=EtherwarpLandingValidator().validate(Block(pos.x,pos.y,pos.z),EtherwarpPathFinder.roomTerrain(),rules)
        if(!landing.valid())return "$name: ${landing.rejection()} (wait for terrain capture)"
        val expected=feet(name,room)
        if(abs(expected.y-landing.feet().y())>.12)return "$name surface height differs from Etherwarp rules; verify Surface Landing for half-height blocks."
        return null
    }
}
