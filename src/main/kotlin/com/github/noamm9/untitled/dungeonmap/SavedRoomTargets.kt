package com.github.noamm9.untitled.dungeonmap

import com.github.noamm9.NoammAddons
import com.github.noamm9.config.ConfigManager
import com.github.noamm9.untitled.bloodcamp.BloodCampController.Point
import com.github.noamm9.untitled.bloodcamp.BloodCampProfile
import com.github.noamm9.untitled.etherwarp.EtherwarpSnapshotCapture
import com.github.noamm9.untitled.etherwarp.core.EtherwarpLandingValidator
import com.github.noamm9.untitled.etherwarp.core.Geometry.Block
import com.github.noamm9.untitled.features.impl.untitled.EtherwarpPathFinder as Planner
import com.github.noamm9.untitled.features.impl.untitled.InteractiveDungeonMap as MapFeature
import com.github.noamm9.utils.ChatUtils
import com.github.noamm9.utils.dungeons.map.core.*
import com.github.noamm9.utils.dungeons.map.handlers.DungeonScanner
import com.github.noamm9.utils.dungeons.map.utils.ScanUtils
import net.minecraft.core.BlockPos
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.HitResult

object SavedRoomTargets {
    data class Destination(val block:Block,val blockId:String,val steps:List<SecretRouteExecutor.Step> = emptyList())
    private val mc get()=NoammAddons.mc
    private var cachedText:String?=null
    private var cachedData:Result<Map<String,List<RoomTargetData.Target>>> = Result.success(emptyMap())
    private fun data():Map<String,List<RoomTargetData.Target>> {
        val text=MapFeature.savedTargets()
        if(text!=cachedText){cachedText=text;cachedData=runCatching {RoomTargetData.read(text)}}
        return cachedData.getOrThrow()
    }
    private fun native(id:String)=DungeonScanner.dungeonList.filterIsInstance<RoomTile>().mapNotNull {it.uniqueRoom}.firstOrNull {"${it.mainRoom.x}:${it.mainRoom.z}"==id}
    private fun frame(room:UniqueRoom) {
        require(!room.data.isUnknown()){ "Let Noamm identify this room layout first." }
        room.findRotation()
        require(room.clayPos!=null&&room.rotation in listOf(0,90,180,270)){ "Room origin/rotation is not identified yet; let Noamm scan it first." }
    }
    fun count(id:String)=runCatching {native(id)?.let {data()[BloodCampProfile.layout(it)]?.size} ?: 0}.getOrDefault(0)
    fun start(selected:MapFeature.Selection,room:MapFeature.Room) {
        runCatching {
            val real=native(room.id) ?: error("Selected room metadata is unavailable.")
            frame(real)
            val records=data()[BloodCampProfile.layout(real)].orEmpty()
            require(records.isNotEmpty()){ "No targets saved for ${real.name}. Look at a landing block there and use /crit map target add." }
            val targets=records.map {record->
                val pos=record.point().worldFromBlockOrigin(real.clayPos!!.x.toDouble(),real.clayPos!!.z.toDouble(),real.rotation!!)
                Destination(Block.at(com.github.noamm9.untitled.etherwarp.core.Geometry.Vec(pos.x(),pos.y(),pos.z())),record.block(),record.steps().map {step->
                    val world=step.point().worldFromBlockOrigin(real.clayPos!!.x.toDouble(),real.clayPos!!.z.toDouble(),real.rotation!!)
                    SecretRouteExecutor.Step(step.kind(),net.minecraft.world.phys.Vec3(world.x(),world.y(),world.z()),step.value())
                })
            }
            DungeonRoomTravel.start(selected.epoch,room,selected.column,selected.row,false,targets)
        }.onFailure {message(it.message ?: "Could not load saved room targets.")}
    }
    fun runCurrent() {
        val real=mc.player?.let {ScanUtils.getRoomFromPos(it.position())} ?: return message("Stand in a mapped room.")
        val view=MapFeature.view()
        val room=view.rooms["${real.mainRoom.x}:${real.mainRoom.z}"] ?: return message("Open the dungeon map to identify this room.")
        val cell=room.cells.first()
        start(MapFeature.Selection(view.epoch,room.id,DungeonMapLayout.Gesture.SHIFT_LEFT,cell.first,cell.second),room)
    }
    fun edit(action:String,index:Int=0) {
        runCatching {
            require(!DungeonRoomTravel.running()){ "Stop map travel before editing targets." }
            val p=mc.player ?: error("Join a dungeon first.")
            val room=ScanUtils.getRoomFromPos(p.position()) ?: error("Stand inside an identified dungeon room.")
            require(com.github.noamm9.utils.location.LocationUtils.inDungeon){ "Targets are recorded inside dungeons." }
            frame(room)
            val all=LinkedHashMap(data())
            val key=BloodCampProfile.layout(room);val rows=all[key].orEmpty().toMutableList()
            when(action) {
                "add" -> {
                    require(rows.size<32){ "This room already has 32 targets." }
                    val hit=mc.hitResult as? BlockHitResult
                    require(hit!=null&&hit.type==HitResult.Type.BLOCK){ "Look at the solid support block you want to teleport onto." }
                    val pos=hit.blockPos
                    require(ScanUtils.getRoomFromPos(net.minecraft.world.phys.Vec3.atCenterOf(pos))===room){ "The target block must be in your current room." }
                    val item=(0..8).map {p.inventory.getItem(it)}.firstOrNull {Planner.itemPlanningRules(it)!=null} ?: error("Put an Etherwarp item in your hotbar.")
                    val rules=Planner.itemPlanningRules(item)!!.forExecution()
                    val capture=EtherwarpSnapshotCapture(mc.level!!,Block(pos.x-1,pos.y-1,pos.z-1),3,5,3,0)
                    capture.advance(10_000_000,128)
                    require(capture.done&&!capture.chunksChanged()){ "Target terrain is not available; try again." }
                    val landing=EtherwarpLandingValidator().validate(Block(pos.x,pos.y,pos.z),com.github.noamm9.untitled.etherwarp.EtherwarpNpcLandings.apply(capture.freeze()),rules)
                    require(landing.valid()){ "Invalid teleport target: ${landing.rejection()}" }
                    val point=Point(pos.x+.5,pos.y+.5,pos.z+.5).relativeToBlockOrigin(room.clayPos!!.x.toDouble(),room.clayPos!!.z.toDouble(),room.rotation!!)
                    val record=RoomTargetData.Target(point,BuiltInRegistries.BLOCK.getKey(mc.level!!.getBlockState(pos).block).toString())
                    require(rows.none {it.point()==record.point()&&it.block()==record.block()}){ "That block is already saved for this room." }
                    rows.add(record);message("Saved target ${rows.size} for ${room.name}: ${pos.x}, ${pos.y}, ${pos.z}.")
                }
                "remove" -> {require(index in 1..rows.size){ "Choose a target number from 1 to ${rows.size}." };rows.removeAt(index-1);message("Removed target $index from ${room.name}.")}
                "clear" -> {rows.clear();message("Cleared targets for ${room.name}.")}
                "list" -> {
                    message("${room.name}: ${rows.size} saved targets, visited in recorded order.")
                    rows.forEachIndexed {i,row->val pos=row.point().worldFromBlockOrigin(room.clayPos!!.x.toDouble(),room.clayPos!!.z.toDouble(),room.rotation!!);message("${i+1}: ${kotlin.math.floor(pos.x()).toInt()}, ${kotlin.math.floor(pos.y()).toInt()}, ${kotlin.math.floor(pos.z()).toInt()} (${row.block()})")}
                    return
                }
                else -> error("Unknown target action.")
            }
            if(rows.isEmpty())all.remove(key)else all[key]=rows
            MapFeature.saveTargets(RoomTargetData.write(all));mc.execute {ConfigManager.save()}
        }.onFailure {message(it.message ?: "Room target operation failed.")}
    }
    fun route(target:Int,action:String,kind:String="",number:Int=0) {
        runCatching {
            require(!DungeonRoomTravel.running()){ "Stop map travel before editing a secret route." }
            val p=mc.player ?: error("Join a dungeon first.")
            require(com.github.noamm9.utils.location.LocationUtils.inDungeon){ "Record routes inside dungeons." }
            val room=ScanUtils.getRoomFromPos(p.position()) ?: error("Stand in an identified room.");frame(room)
            val key=BloodCampProfile.layout(room);val all=LinkedHashMap(data());val targets=all[key].orEmpty().toMutableList()
            require(target in 1..targets.size){ "Choose a saved target number from 1 to ${targets.size}." }
            val record=targets[target-1];val steps=record.steps().toMutableList()
            when(action) {
                "list" -> {message("${room.name} target $target: ${steps.size} secret-route steps.");steps.forEachIndexed {i,s->message("${i+1}: ${s.kind()} ${s.value()}")};return}
                "clear" -> steps.clear()
                "remove" -> {require(number in 1..steps.size){ "Choose a step from 1 to ${steps.size}." };steps.removeAt(number-1)}
                "add" -> {
                    require(steps.size<64){ "Each target supports up to 64 secret steps." }
                    val hit=mc.hitResult as? BlockHitResult
                    val type=when(kind){"move"->RoomTargetData.Kind.MOVE;"break"->RoomTargetData.Kind.BREAK;"click"->RoomTargetData.Kind.INTERACT;"item"->RoomTargetData.Kind.PICKUP;else->error("Unknown step type.")}
                    var point:net.minecraft.world.phys.Vec3
                    var value:String
                    if(type==RoomTargetData.Kind.PICKUP) {
                        val aim=hit?.takeIf {it.type==HitResult.Type.BLOCK}?.location ?: p.position()
                        val drop=mc.level!!.entitiesForRendering().filterIsInstance<net.minecraft.world.entity.item.ItemEntity>().filter {
                            com.github.noamm9.untitled.autoclear.DungeonClearPolicy.plain(it.item.hoverName.string) in com.github.noamm9.utils.dungeons.DungeonUtils.dungeonItemDrops&&it.position().distanceTo(aim)<4
                        }.minByOrNull {it.position().distanceTo(aim)}
                        val known=room.secretCoords[com.github.noamm9.utils.dungeons.enums.SecretType.ITEM]?.minByOrNull {net.minecraft.world.phys.Vec3.atCenterOf(it).distanceTo(aim)}?.takeIf {net.minecraft.world.phys.Vec3.atCenterOf(it).distanceTo(aim)<4}
                        require(drop!=null||known!=null){ "Look near a visible secret drop or a known Noamm item-secret location." }
                        point=drop?.position() ?: net.minecraft.world.phys.Vec3.atCenterOf(known!!)
                        value=drop?.let {com.github.noamm9.untitled.autoclear.DungeonClearPolicy.plain(it.item.hoverName.string)} ?: ""
                    } else {
                        require(hit!=null&&hit.type==HitResult.Type.BLOCK){ "Look at the block to record." }
                        val block=hit.blockPos;val state=mc.level!!.getBlockState(block)
                        point=net.minecraft.world.phys.Vec3.atCenterOf(block);value=BuiltInRegistries.BLOCK.getKey(state.block).toString()
                        if(type==RoomTargetData.Kind.INTERACT) {
                            val profile=(mc.level!!.getBlockEntity(block) as? net.minecraft.world.level.block.entity.SkullBlockEntity)?.ownerProfile?.partialProfile()?.id.toString()
                            val knownHead=profile in com.github.noamm9.utils.dungeons.DungeonUtils.WITHER_ESSENCE||profile in com.github.noamm9.utils.dungeons.DungeonUtils.REDSTONE_KEY
                            require(com.github.noamm9.utils.dungeons.DungeonUtils.isSecret(block)||knownHead){ "That is not a chest, known secret head or lever recognized by Noamm." }
                        }
                        if(type==RoomTargetData.Kind.BREAK)require(SecretRouteExecutor.breakable(state.block)){ "That block is excluded from Dungeon Breaker routes." }
                        if(type==RoomTargetData.Kind.MOVE) {
                            val item=(0..8).map {p.inventory.getItem(it)}.firstOrNull {Planner.itemPlanningRules(it)!=null} ?: error("Put an Etherwarp item in the hotbar.")
                            val capture=EtherwarpSnapshotCapture(mc.level!!,Block(block.x-1,block.y-1,block.z-1),3,5,3,0);capture.advance(10_000_000,128)
                            require(capture.done&&EtherwarpLandingValidator().validate(Block(block.x,block.y,block.z),com.github.noamm9.untitled.etherwarp.EtherwarpNpcLandings.apply(capture.freeze()),Planner.itemPlanningRules(item)!!.forExecution()).valid()){ "The movement support is not a valid landing." }
                        }
                    }
                    require(ScanUtils.getRoomFromPos(point)===room){ "The step must be in your current room." }
                    val relative=Point(point.x,point.y,point.z).relativeToBlockOrigin(room.clayPos!!.x.toDouble(),room.clayPos!!.z.toDouble(),room.rotation!!)
                    steps.add(RoomTargetData.Step(type,relative,value))
                }
                else -> error("Unknown route edit.")
            }
            targets[target-1]=RoomTargetData.Target(record.point(),record.block(),steps);all[key]=targets
            MapFeature.saveTargets(RoomTargetData.write(all));mc.execute {ConfigManager.save()}
            message("${room.name} target $target now has ${steps.size} secret-route steps.")
        }.onFailure {message(it.message ?: "Could not edit secret route.")}
    }
    private fun message(text:String)=ChatUtils.modMessage("[Crits Targets] $text")
}
