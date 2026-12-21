package com.github.noamm9.untitled.dungeonmap

import com.github.noamm9.NoammAddons
import com.github.noamm9.event.EventBus
import com.github.noamm9.event.impl.*
import com.github.noamm9.init.types.ISelfInit
import com.github.noamm9.untitled.autoclear.AutomationJournal
import com.github.noamm9.untitled.autoclear.DungeonClearCombat
import com.github.noamm9.untitled.autoclear.DungeonClearPolicy
import com.github.noamm9.untitled.etherwarp.EtherwarpPacketDiagnostics
import com.github.noamm9.untitled.etherwarp.core.*
import com.github.noamm9.untitled.features.impl.untitled.EtherwarpPathFinder as Planner
import com.github.noamm9.untitled.mixins.PacketGameModeAccessor
import com.github.noamm9.utils.dungeons.DungeonUtils
import com.github.noamm9.utils.dungeons.map.core.UniqueRoom
import com.github.noamm9.utils.dungeons.map.utils.ScanUtils
import com.github.noamm9.utils.items.ItemUtils.skyblockId
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.network.protocol.game.*
import net.minecraft.world.InteractionHand
import net.minecraft.world.entity.item.ItemEntity
import net.minecraft.world.level.ClipContext
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.HitResult
import net.minecraft.world.phys.Vec3

/** Parent map travel owns ticks/cancellation. Only explicit server responses complete actions. */
object SecretRouteExecutor:ISelfInit {
    data class Step(val kind:RoomTargetData.Kind,val point:Vec3,val value:String,val openings:List<BlockPos> = emptyList())
    enum class Result { BUSY, DONE, FAILED }
    private data class Drop(val point:Vec3,val name:String,val count:Int,val at:Long)
    private val noBreak=setOf(Blocks.BARRIER,Blocks.BEDROCK,Blocks.COMMAND_BLOCK,Blocks.TNT,Blocks.CHEST,Blocks.TRAPPED_CHEST,
        Blocks.PLAYER_HEAD,Blocks.PLAYER_WALL_HEAD,Blocks.END_PORTAL_FRAME,Blocks.END_PORTAL,Blocks.STICKY_PISTON,Blocks.PISTON_HEAD,
        Blocks.PISTON,Blocks.MOVING_PISTON,Blocks.LEVER,Blocks.STONE_BUTTON,Blocks.SKELETON_SKULL,Blocks.SKELETON_WALL_SKULL,
        Blocks.WITHER_SKELETON_SKULL,Blocks.WITHER_SKELETON_WALL_SKULL,Blocks.DISPENSER,Blocks.HOPPER,Blocks.DROPPER)
    fun breakable(block:net.minecraft.world.level.block.Block)=block !in noBreak
    private val mc get()=NoammAddons.mc
    private val seen=linkedMapOf<Int,Drop>()
    private val pickups=ArrayDeque<Drop>()
    private val acceptedBlocks=mutableSetOf<BlockPos>()
    private var room:UniqueRoom?=null
    private var automaticKind:SecretVisitPlanner.Kind?=null
    private var steps=emptyList<Step>()
    private var index=0
    private var stage="Idle"
    private var began=0L
    private var stepAt=0L
    private var lastScan=0L
    private var pausedAt=0L
    private var sent=false
    private var sentAt=0L
    private val openUntil = mutableMapOf<BlockPos,Long>()
    private var breakFinished=false
    private var digFace=Direction.UP
    private var digStopAfter=250L
    private var response=false
    private var watchedItem=-1
    private var pickupResponse=false
    private var openedId=-1
    private var slotAt=0L
    private var selected=-1
    private var originalLook:Pair<Float,Float>?=null
    private var moveGoal:BlockPos?=null
    private var actionApproach=false
    private var approaches=0
    private val rejected=mutableSetOf<Geometry.Block>()
    var status="";private set
    private fun now()=System.nanoTime()/1_000_000
    fun active()=stage!="Idle"
    fun ownsScreen()=active()&&openedId>=0&&mc.player?.containerMenu?.containerId==openedId&&
        mc.gui.screen()?.title?.string?.let {DungeonClearPolicy.plain(it) in listOf("Chest","Large Chest")}==true
    private fun current()=steps.getOrNull(index)
    private fun pos()=current()?.point?.let(BlockPos::containing)
    override fun init() {
        EventBus.register<WorldChangeEvent> {cancel();seen.clear();pickups.clear();acceptedBlocks.clear()}
        EventBus.register<DungeonEvent.RunStartedEvent> {seen.clear();pickups.clear();acceptedBlocks.clear()}
        EventBus.register<TickEvent.End> {
            if(!com.github.noamm9.utils.location.LocationUtils.inDungeon||now()-lastScan<250)return@register
            lastScan=now()
            mc.level?.entitiesForRendering()?.filterIsInstance<ItemEntity>()?.forEach {e->
                val name=DungeonClearPolicy.plain(e.item.hoverName.string)
                if(name in DungeonUtils.dungeonItemDrops)seen[e.id]=Drop(e.position(),name,e.item.count,now())
            }
            while(seen.size>256)seen.remove(seen.keys.first())
        }
        EventBus.register<MainThreadPacketReceivedEvent.Pre>(receiveCancelled=true) {
            if(!com.github.noamm9.utils.location.LocationUtils.inDungeon)return@register
            when(val packet=event.packet) {
                is ClientboundTakeItemEntityPacket -> {
                    val e=mc.level?.getEntity(packet.itemId) as? ItemEntity
                    val drop=e?.let {Drop(it.position(),DungeonClearPolicy.plain(it.item.hoverName.string),it.item.count,now())}
                        ?: seen[packet.itemId]?.takeIf {now()-it.at<5000}
                    if(drop!=null&&drop.name in DungeonUtils.dungeonItemDrops&&SecretRoutePolicy.entireStackTaken(packet.amount,drop.count)) {
                        pickups.addLast(drop);while(pickups.size>512)pickups.removeFirst();seen.remove(packet.itemId)
                        if(active()&&current()?.kind==RoomTargetData.Kind.PICKUP&&packet.itemId==watchedItem)pickupResponse=true
                        NoammAddons.logger.info("[Crits Secrets] Server pickup item=${drop.name} pos=${drop.point} collector=${packet.playerId}")
                    }
                }
                is ClientboundBlockUpdatePacket -> serverBlock(packet.pos,packet.blockState)
                is ClientboundSectionBlocksUpdatePacket -> if(active())packet.runUpdates {p,s->serverBlock(p,s)}
                is ClientboundOpenScreenPacket -> if(active()&&sent&&current()?.kind==RoomTargetData.Kind.INTERACT&&
                    DungeonClearPolicy.plain(packet.title.string) in listOf("Chest","Large Chest")) {openedId=packet.containerId}
            }
        }
    }
    private fun serverBlock(p:BlockPos,state:BlockState) {
        if(!state.isAir)openUntil.remove(p)
        if(!active()||!sent||p!=pos())return
        val kind=current()?.kind
        if(kind==RoomTargetData.Kind.BREAK&&state.isAir||kind==RoomTargetData.Kind.INTERACT&&
            (state.isAir||state.block==Blocks.LEVER)) {
            response=true
            if(kind==RoomTargetData.Kind.BREAK)openUntil[p.immutable()]=now()+10_000
            if(kind==RoomTargetData.Kind.INTERACT)acceptedBlocks.add(p.immutable())
        }
    }
    fun begin(room:UniqueRoom,route:List<Step>,kind:SecretVisitPlanner.Kind?=null) {
        if(com.github.noamm9.untitled.autoclear.AutomationServerGuard.blocked())return
        cancel();automaticKind=kind;this.room=room;steps=route.toList();index=0;began=now();stepAt=began;stage=if(steps.isEmpty())"Idle" else "Action"
    }
    fun cancel() {
        com.github.noamm9.untitled.autoclear.InventoryTools.cancel("secret-tools")
        if(sent&&current()?.kind==RoomTargetData.Kind.BREAK&&!breakFinished&&!response)
            pos()?.let {mc.player?.connection?.send(ServerboundPlayerActionPacket(ServerboundPlayerActionPacket.Action.ABORT_DESTROY_BLOCK,it,digFace))}
        restoreLook()
        if(ownsScreen())mc.player?.closeContainer()
        if(stage in setOf("MovePlanning","Moving"))Planner.clear(false)
        openUntil.clear()
        stage="Idle";automaticKind=null;room=null;steps=emptyList();moveGoal=null;sent=false;breakFinished=false;watchedItem=-1;pickupResponse=false;openedId=-1;selected=-1;approaches=0;rejected.clear()
    }
    fun pauseForHealthRecovery() {
        if(!active())return
        pausedAt=now()
        if(sent&&current()?.kind==RoomTargetData.Kind.BREAK&&!breakFinished&&!response)pos()?.let {mc.player?.connection?.send(ServerboundPlayerActionPacket(ServerboundPlayerActionPacket.Action.ABORT_DESTROY_BLOCK,it,digFace))}
        if(current()?.kind==RoomTargetData.Kind.INTERACT&&(response||openedId>=0))pos()?.let {acceptedBlocks.add(it.immutable())}
        restoreLook();if(ownsScreen())mc.player?.closeContainer()
        sent=false;breakFinished=false;response=false;openedId=-1;selected=-1;approaches=0;rejected.clear();stage="Action";stepAt=now()
    }
    fun resumeAfterHealthRecovery(){if(pausedAt>0){began+=now()-pausedAt;stepAt=now();pausedAt=0}}
    private fun restoreLook() {
        val look=originalLook;originalLook=null
        if(look!=null)mc.player?.let {p->p.connection.send(ServerboundMovePlayerPacket.Rot(p.yRot,p.xRot,p.onGround(),p.horizontalCollision))}
    }
    private fun fail(reason:String):Result {
        status=reason
        AutomationJournal.stop("secret-route",reason,mapOf("step" to index+1,"steps" to steps.size,"stage" to stage,"kind" to current()?.kind?.name,"point" to current()?.point?.toString(),"sent" to sent,"serverResponse" to response))
        cancel();return Result.FAILED
    }
    private fun next():Result {
        if(ownsScreen()) {
            if(!EtherwarpPacketDiagnostics.allowAction("close route secret chest",1))return Result.BUSY
            mc.player?.closeContainer()
        }
        if(originalLook!=null&&!EtherwarpPacketDiagnostics.allowAction("restore secret route look",1))return Result.BUSY
        restoreLook()
        NoammAddons.logger.info("[Crits Secrets] Step ${index+1}/${steps.size} complete: ${current()?.kind} at ${current()?.point}")
        index++;sent=false;response=false;watchedItem=-1;pickupResponse=false;openedId=-1;breakFinished=false;selected=-1;stepAt=now();approaches=0;rejected.clear();stage="Action"
        if(index>=steps.size){stage="Idle";return Result.DONE}
        return Result.BUSY
    }
    fun pickupAvailable(point:Vec3)=pickups.any {it.point.distanceTo(point)<2} || mc.level?.entitiesForRendering()?.filterIsInstance<ItemEntity>()?.any {it.position().distanceTo(point)<3 && DungeonClearPolicy.plain(it.item.hoverName.string) in DungeonUtils.dungeonItemDrops}==true
    private fun completeRoom()=room?.let {it.data.secrets>0&&it.foundSecrets>=it.data.secrets}==true
    fun tick():Result {
        if(!active())return Result.DONE
        if(com.github.noamm9.untitled.autoclear.InventoryTools.busy()){status=com.github.noamm9.untitled.autoclear.InventoryTools.status;return Result.BUSY}
        val p=mc.player ?: return fail("Disconnected during secret route")
        val level=mc.level ?: return fail("World unavailable during secret route")
        if(ScanUtils.getRoomFromPos(p.position())!==room)return fail("Left the recorded secret-route room")
        if(!p.isAlive)return fail("Died during secret route")
        if(now()-began>180000)return fail("Secret route exceeded its three-minute limit")
        val step=current() ?: return Result.DONE
        if(step.openings.any { now()>=(openUntil[it] ?: 0L) || !level.getBlockState(it).isAir })
            return fail("Dungeon Breaker opening expired or closed before the hop was confirmed")
        status="Secret route ${index+1}/${steps.size}: ${step.kind.name.lowercase()}"
        if(stage=="MovePlanning") {
            val plan=Planner.menuState();val route=plan.route
            if(route==null){if(!plan.planning||now()-stepAt>10000)return fail("Secret-route approach could not be planned: ${plan.status}");return Result.BUSY}
            if(route.steps().isEmpty()) {
                if(route.status()==EtherwarpPathSearch.Status.OPTIMAL_PROVEN)return movementDone()
                return fail("Secret-route approach unavailable: ${route.detail()}")
            }
            if(route.steps().any {ScanUtils.getRoomFromPos(Vec3(it.landing().x(),it.landing().y(),it.landing().z()))!==room})return fail("Secret-route approach would leave the selected room")
            if(AutoSecretRoutes.verifying() && current()?.kind==RoomTargetData.Kind.MOVE && route.steps().size!=1)
                return fail("Recorded hop to $moveGoal now requires ${route.steps().size} teleports")
            if(!Planner.routeTerrainReady())return Result.BUSY
            if(automaticKind!=null)Planner.runRoute(confirmedOnly=true) else Planner.runAutomaticRoute()
            if(!Planner.menuState().running)return fail("Secret-route approach refused: ${Planner.menuState().status}")
            stage="Moving";return Result.BUSY
        }
        if(stage=="Moving") {
            val plan=Planner.menuState();if(plan.running)return Result.BUSY
            if(plan.route==null||plan.step<plan.route.steps().size)return fail("Secret-route teleport interrupted: ${plan.status}")
            return movementDone()
        }
        if(step.kind==RoomTargetData.Kind.MOVE) {
            val recorded=BlockPos.containing(step.point)
            if(level.hasChunk(recorded.x shr 4,recorded.z shr 4)&&net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(level.getBlockState(recorded).block).toString()!=step.value)return fail("Secret-route movement block changed")
            val goal=BlockPos.containing(step.point)
            if(p.position().distanceTo(Vec3(goal.x+.5,goal.y+1.0,goal.z+.5))<.75)return next()
            return move(goal,false)
        }
        if(step.kind==RoomTargetData.Kind.PICKUP) {
            val collected=pickupResponse||pickups.any {it.point.distanceTo(step.point)<2.0&&(step.value.isBlank()||it.name==step.value)}
            when(SecretRoutePolicy.pickup(collected,completeRoom(),now()-stepAt)) {
                SecretRoutePolicy.Result.COMPLETE -> return next()
                SecretRoutePolicy.Result.FAILED -> return fail("Item pickup unconfirmed at ${step.point}; absence/unloading is not proof of collection")
                else -> Unit
            }
            val drop=level.entitiesForRendering().filterIsInstance<ItemEntity>().filter {e->
                val name=DungeonClearPolicy.plain(e.item.hoverName.string)
                !e.isRemoved&&name in DungeonUtils.dungeonItemDrops&&(step.value.isBlank()||name==step.value)&&e.position().distanceTo(step.point)<3
            }.minByOrNull {it.position().distanceTo(step.point)}
            if(drop==null&&automaticKind!=null){
                val bat=if(automaticKind==SecretVisitPlanner.Kind.BAT)level.entitiesForRendering().filterIsInstance<net.minecraft.world.entity.ambient.Bat>().filter {it.isAlive&&it.position().distanceTo(step.point)<=12}.minByOrNull {it.distanceToSqr(p)} else null
                val point=bat?.position() ?: step.point
                if(p.position().distanceTo(point)>2.5&&approaches<4)return approach(point)
                if(bat!=null&&p.hasLineOfSight(bat)&&p.distanceTo(bat)<3&&p.getAttackStrengthScale(0f)>=1&&EtherwarpPacketDiagnostics.allowAction("attack secret bat",2)){
                    mc.gameMode?.attack(p,bat);p.swing(InteractionHand.MAIN_HAND)
                }
            }
            if(drop!=null)watchedItem=drop.id
            status="Waiting for secret item pickup (${step.value.ifBlank {"known secret drop"}})"
            if(drop!=null&&p.position().distanceTo(drop.position())>1.25&&approaches<3)return approach(drop.position())
            return Result.BUSY
        }
        val at=BlockPos.containing(step.point)
        if(!level.hasChunk(at.x shr 4,at.z shr 4))return fail("Secret action terrain is unloaded")
        val state=level.getBlockState(at)
        if(step.kind==RoomTargetData.Kind.INTERACT&&(at in acceptedBlocks||completeRoom()))return next()
        if(step.kind==RoomTargetData.Kind.BREAK&&!state.isAir&&!breakable(state.block))return fail("Dungeon Breaker target is protected")
        if(!sent&&state.isAir) {
            if(step.kind==RoomTargetData.Kind.BREAK){openUntil.putIfAbsent(at,now()+10_000);return next()}
            return fail("Recorded secret is absent and collection is not confirmed")
        }
        if(!sent&&net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.block).toString()!=step.value)return fail("Recorded secret-route block changed at $at")
        if(sent) {
            if(step.kind==RoomTargetData.Kind.BREAK) {
                if(response)return next()
                if(!breakFinished&&now()-sentAt>=digStopAfter) {
                    if(!EtherwarpPacketDiagnostics.allowAction("finish Dungeon Breaker route action",2))return Result.BUSY
                    prediction {sequence->ServerboundPlayerActionPacket(ServerboundPlayerActionPacket.Action.STOP_DESTROY_BLOCK,at,digFace,sequence)}
                    breakFinished=true;restoreLook()
                }
            } else if(SecretRoutePolicy.interaction(response,openedId>=0,state.block==Blocks.CHEST||state.block==Blocks.TRAPPED_CHEST)) {
                acceptedBlocks.add(at.immutable());return next()
            }
            if(now()-sentAt>if(step.kind==RoomTargetData.Kind.BREAK)maxOf(5000,digStopAfter+5000)else 5000)return fail("${step.kind} received no server confirmation at $at; action was not repeated")
            return Result.BUSY
        }
        if(automaticKind!=null&&step.kind==RoomTargetData.Kind.INTERACT&&hit(at)==null&&p.eyePosition.distanceTo(step.point)<=3.5){
            val obstruction=level.clip(ClipContext(p.eyePosition,step.point,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p))
            val block=obstruction.blockPos
            if(obstruction.type==HitResult.Type.BLOCK&&block!=at&&breakable(level.getBlockState(block).block)&&ScanUtils.getRoomFromPos(Vec3.atCenterOf(block))===room){
                val dig=Step(RoomTargetData.Kind.BREAK,Vec3.atCenterOf(block),net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(level.getBlockState(block).block).toString())
                steps=steps.toMutableList().apply {add(index,dig)}
                return Result.BUSY
            }
        }
        val hit=hit(at) ?: return if(approaches<4)approach(step.point) else fail("No reachable visible approach to secret block $at")
        val slot=if(step.kind==RoomTargetData.Kind.BREAK)(0..8).firstOrNull {p.inventory.getItem(it).skyblockId=="DUNGEONBREAKER"}
            else (0..8).firstOrNull {p.inventory.getItem(it).isEmpty} ?: (0..8).firstOrNull {p.inventory.getItem(it).skyblockId in setOf("DARK_CLAYMORE","DUNGEONBREAKER")}
        if(slot==null&&step.kind==RoomTargetData.Kind.BREAK) {
            val supply=com.github.noamm9.untitled.autoclear.InventoryTools.ensure("secret-tools",setOf("DUNGEONBREAKER"))
            if(supply==com.github.noamm9.untitled.autoclear.InventoryTools.State.BUSY)return Result.BUSY
        }
        if(slot==null&&step.kind==RoomTargetData.Kind.INTERACT) {
            if(com.github.noamm9.untitled.autoclear.InventoryTools.ensure("secret-tools",setOf("DARK_CLAYMORE","DUNGEONBREAKER"))==com.github.noamm9.untitled.autoclear.InventoryTools.State.BUSY)return Result.BUSY
        }
        if(slot==null)return fail(if(step.kind==RoomTargetData.Kind.BREAK)"Put Dungeon Breaker in the hotbar" else "Leave an empty hotbar slot or carry Dark Claymore/Dungeon Breaker for secret clicks")
        if(selected!=slot) {
            if(!EtherwarpPacketDiagnostics.allowAction("equip secret-route tool",1))return Result.BUSY
            p.inventory.selectedSlot=slot;DungeonClearCombat.syncSlot();selected=slot;slotAt=now();return Result.BUSY
        }
        val count=if(step.kind==RoomTargetData.Kind.BREAK)2 else 3
        if(!EtherwarpPacketDiagnostics.allowAction("secret-route block action",count,kind=if(step.kind==RoomTargetData.Kind.BREAK)com.github.noamm9.untitled.etherwarp.core.ActionTickPolicy.Group.LEFT_CLICK else com.github.noamm9.untitled.etherwarp.core.ActionTickPolicy.Group.RIGHT_CLICK))return Result.BUSY
        val rotation=Geometry.aim(Geometry.Vec(p.eyePosition.x,p.eyePosition.y,p.eyePosition.z),Geometry.Vec(hit.location.x,hit.location.y,hit.location.z))
        originalLook=p.yRot to p.xRot;p.connection.send(ServerboundMovePlayerPacket.Rot(rotation.yaw(),rotation.pitch(),p.onGround(),p.horizontalCollision))
        sent=true;sentAt=now();response=false;openedId=-1;breakFinished=false
        if(step.kind==RoomTargetData.Kind.BREAK) {
            digFace=hit.direction
            val progress=state.getDestroyProgress(p,level,at).toDouble()
            digStopAfter=if(progress>0)maxOf(250,(kotlin.math.ceil(1.0/progress)*50).toLong()).coerceAtMost(15000) else 1000
            prediction {sequence->ServerboundPlayerActionPacket(ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK,at,digFace,sequence)}
        }
        else {prediction {sequence->ServerboundUseItemOnPacket(InteractionHand.MAIN_HAND,hit,sequence)};restoreLook()}
        return Result.BUSY
    }
    private fun prediction(action:(Int)->net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ServerGamePacketListener>) {
        val level=mc.level ?: return
        (mc.gameMode as PacketGameModeAccessor).`crits$startPrediction`(level) {sequence->action(sequence)}
    }
    private fun hit(pos:BlockPos):BlockHitResult? {
        val p=mc.player ?: return null;val level=mc.level ?: return null
        for(box in level.getBlockState(pos).getShape(level,pos).toAabbs()) {
            val point=Vec3(pos.x+(box.minX+box.maxX)/2,pos.y+(box.minY+box.maxY)/2,pos.z+(box.minZ+box.maxZ)/2)
            if(p.eyePosition.distanceTo(point)>3.5)continue
            val result=level.clip(ClipContext(p.eyePosition,point.add(point.subtract(p.eyePosition).normalize().scale(.02)),ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,p))
            if(result.type==HitResult.Type.BLOCK&&result.blockPos==pos)return result
        }
        return null
    }
    private fun approach(point:Vec3):Result {
        if(AutoSecretRoutes.verifying())return fail("Planned landing cannot reach the secret at $point")
        val world=Planner.roomTerrain();val p=mc.player ?: return Result.BUSY
        val item=(0..8).map {p.inventory.getItem(it)}.firstOrNull {Planner.itemPlanningRules(it)!=null} ?: run {
            if(com.github.noamm9.untitled.autoclear.InventoryTools.ensure("secret-tools",com.github.noamm9.untitled.autoclear.InventoryTools.ETHERWARP)==com.github.noamm9.untitled.autoclear.InventoryTools.State.BUSY)return Result.BUSY
            return fail(com.github.noamm9.untitled.autoclear.InventoryTools.status)
        }
        val rules=Planner.itemPlanningRules(item)!!.forExecution();val validator=EtherwarpLandingValidator()
        val candidates=mutableListOf<Pair<Geometry.Block,Double>>()
        for(dx in -3..3)for(dz in -3..3)for(dy in -4..1) {
            val b=Geometry.Block.at(Geometry.Vec(point.x+dx,point.y+dy,point.z+dz))
            if(b in rejected)continue
            val feet=validator.validate(b,world,rules).feet() ?: continue
            val v=Vec3(feet.x(),feet.y(),feet.z())
            if(ScanUtils.getRoomFromPos(v)!==room||p.position().distanceTo(v)<.75||v.distanceTo(point)>3)continue
            candidates.add(b to (v.distanceTo(point)*4+p.position().distanceTo(v)))
        }
        val goal=candidates.minByOrNull {it.second}?.first ?: return fail("No safe recorded landing near secret step ${index+1}; record an intermediate move")
        val result=move(BlockPos(goal.x(),goal.y(),goal.z()),true)
        if(stage=="MovePlanning"){rejected.add(goal);approaches++}
        return result
    }
    private fun move(goal:BlockPos,approach:Boolean):Result {
        val p=mc.player ?: return Result.BUSY
        val slot=(0..8).firstOrNull {Planner.itemPlanningRules(p.inventory.getItem(it))!=null} ?: run {
            if(com.github.noamm9.untitled.autoclear.InventoryTools.ensure("secret-tools",com.github.noamm9.untitled.autoclear.InventoryTools.ETHERWARP)==com.github.noamm9.untitled.autoclear.InventoryTools.State.BUSY)return Result.BUSY
            return fail(com.github.noamm9.untitled.autoclear.InventoryTools.status)
        }
        if(!EtherwarpPacketDiagnostics.allowAction("secret-route movement tool",1))return Result.BUSY
        p.inventory.selectedSlot=slot;DungeonClearCombat.syncSlot();selected=slot
        moveGoal=goal;actionApproach=approach
        Planner.requestRoomTerrain(listOf(p.blockPosition(),goal));Planner.setTarget(goal,notify=false);Planner.calculate(forPacketRun=true);stage="MovePlanning"
        return Result.BUSY
    }
    private fun movementDone():Result {
        val p=mc.player ?: return fail("Disconnected after secret-route movement")
        val target=moveGoal ?: return fail("Secret-route movement destination was lost")
        val rules=Planner.heldPlanningRules()?.forExecution() ?: return fail("Movement tool changed before arrival")
        val feet=EtherwarpLandingValidator().validate(Geometry.Block(target.x,target.y,target.z),Planner.roomTerrain(),rules).feet() ?: return fail("Secret-route landing became invalid")
        if(p.position().distanceTo(Vec3(feet.x(),feet.y(),feet.z()))>.75)return fail("Secret-route movement ended away from the requested support block")
        if(automaticKind!=null)AutoSecretRoutes.recordLanding(target)
        Planner.clear(false);stage="Action";selected=-1
        return if(actionApproach)Result.BUSY else next()
    }
}
