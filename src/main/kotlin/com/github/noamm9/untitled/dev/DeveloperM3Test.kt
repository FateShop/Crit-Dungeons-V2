package com.github.noamm9.untitled.dev

import com.github.noamm9.NoammAddons
import com.github.noamm9.event.EventBus
import com.github.noamm9.event.impl.TickEvent
import com.github.noamm9.init.types.ISelfInit
import com.github.noamm9.untitled.autoclear.DungeonClearPolicy
import com.github.noamm9.untitled.etherwarp.EtherwarpNpcLandings
import com.github.noamm9.untitled.etherwarp.EtherwarpPacketDiagnostics
import com.github.noamm9.untitled.features.impl.untitled.*
import com.github.noamm9.utils.ChatUtils
import com.github.noamm9.utils.GuiUtils
import com.github.noamm9.utils.dungeons.DungeonListener
import com.github.noamm9.utils.items.EtherwarpHelper
import com.github.noamm9.utils.items.ItemUtils.lore
import com.github.noamm9.utils.location.LocationUtils
import com.github.noamm9.utils.location.WorldType
import net.minecraft.core.BlockPos
import net.minecraft.world.InteractionHand
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.decoration.ArmorStand
import net.minecraft.world.level.block.CarpetBlock
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.EntityHitResult
import net.minecraft.world.phys.Vec3

/** Explicit test entry through Mort's real menus; never sends a guessed joininstance shortcut. */
object DeveloperM3Test:ISelfInit {
    private val mc get()=NoammAddons.mc
    private val anchor=Vec3(-61.5,123.5,3.5)
    private var active=false
    private var phase="Idle"
    private var began=0L
    private var phaseAt=0L
    private var nextAction=0L
    private var goal:BlockPos?=null
    private val tried=mutableSetOf<BlockPos>()
    private var interactions=0
    private var lastMenu=""
    private var lastClick=""
    var status="Idle";private set
    fun view()=mapOf("active" to active,"phase" to phase,"status" to status,"landingsTried" to tried.size)
    override fun init(){EventBus.register<TickEvent.End>{if(active)runCatching {tick()}.onFailure {stop("Test setup failed: ${it.message}")}}}
    private fun step(value:String,text:String){phase=value;phaseAt=System.currentTimeMillis();status=text;NoammAddons.logger.info("[Crits M3 Test] $value: $text")}
    fun start() {
        if(com.github.noamm9.untitled.autoclear.AutomationServerGuard.blocked())return ChatUtils.modMessage(com.github.noamm9.untitled.autoclear.AutomationServerGuard.reason())
        check(mc.connection!=null){"Connect to Hypixel first"}
        check(!active){"M3 test setup is already active"}
        check(com.github.noamm9.utils.PartyUtils.partySize<=1){"Solo test requires leaving any multi-player party first"}
        check(!DungeonBloodClear.view().running&&!DungeonAutoClear.view().running&&!DungeonBloodCamp.running()&&!EtherwarpPathFinder.menuState().running){"Stop the current automation before starting a new test"}
        DeveloperM3Trials.begin()
        active=true;began=System.currentTimeMillis();phaseAt=began;nextAction=0;goal=null;tried.clear();interactions=0;lastMenu="";lastClick=""
        step("Skyblock","Entering SkyBlock before warping to the Dungeon Hub")
    }
    fun stop(reason:String="Developer M3 setup stopped") {
        DeveloperM3Trials.fail(reason)
        if(!active)return
        if(phase=="Planning"||phase=="Moving")EtherwarpPathFinder.clear(false)
        active=false;step("Stopped",reason);ChatUtils.modMessage("[Crits M3 Test] $reason")
    }
    private fun mort():Entity? {
        val entities=mc.level?.entitiesForRendering()?.toList() ?: return null
        // NPCs can have zero health in client metadata; combat liveness is not NPC validity.
        val named=entities.filter {!it.isRemoved&&listOfNotNull(it.name.string,it.customName?.string)
            .any {name->DungeonClearPolicy.plain(name).trim()=="Mort"}&&it.position().distanceTo(anchor)<15}
        named.firstOrNull {it !is ArmorStand}?.let {return it}
        val label=named.firstOrNull() ?: return null
        // In the live hub Mort's hologram shares his feet Y; subtracting 2.2 selected other players.
        fun score(entity:Entity)=MortNpcBodyPolicy.score(entity.uuid.version(),
            kotlin.math.hypot(entity.x-label.x,entity.z-label.z),entity.y-label.y)
        return entities.filter {it!==mc.player&&it !is ArmorStand&&!it.isRemoved&&score(it).isFinite()}
            .minByOrNull(::score)
    }
    private fun prepareLanding(npc:Entity?):Boolean {
        val p=mc.player ?: return false;val level=mc.level ?: return false
        if(tried.size>=10)return false
        val candidates=mutableListOf<BlockPos>()
        for(x in -65..-57)for(z in -1..8)for(y in 120..125) {
            val block=BlockPos(x,y,z);if(block in tried||!level.hasChunk(x shr 4,z shr 4))continue
            val state=level.getBlockState(block);val above=level.getBlockState(block.above())
            if(state.getCollisionShape(level,block).isEmpty||state.block is CarpetBlock||above.block is CarpetBlock||state.block==Blocks.SLIME_BLOCK)continue
            val feet=Vec3(x+.5,y+1.0,z+.5)
            if(npc!=null&&feet.add(0.0,p.eyeHeight.toDouble(),0.0).distanceTo(npc.boundingBox.center)>4)continue
            if(EtherwarpNpcLandings.blocked(feet))continue
            if(npc!=null&&!com.github.noamm9.untitled.autoclear.DungeonClearWorld.visible(
                feet.add(0.0,p.eyeHeight.toDouble(),0.0),npc.boundingBox.center))continue
            val half=p.bbWidth/2.0
            if(!level.noCollision(p,AABB(feet.x-half,feet.y+.001,feet.z-half,feet.x+half,feet.y+p.bbHeight,feet.z+half)))continue
            candidates.add(block)
        }
        val chosen=candidates.minByOrNull {Vec3(it.x+.5,it.y+1.0,it.z+.5).distanceTo(anchor)} ?: return false
        tried.add(chosen);goal=chosen
        EtherwarpPathFinder.requestRoomTerrain(listOf(chosen))
        if(!EtherwarpPathFinder.enabled)EtherwarpPathFinder.toggle()
        EtherwarpPathFinder.setTarget(chosen,notify=false)
        EtherwarpPathFinder.calculate(forPacketRun=true)
        step("Planning","Planning Mort approach $chosen (${tried.size}/10)")
        return true
    }
    private fun clickMenu(kind:String,time:Long):Boolean {
        val p=mc.player ?: return false;val screen=mc.gui.screen() ?: return false
        val title=screen.title.string
        val slots=p.containerMenu.slots.filter {it.container!==p.inventory&&!it.item.isEmpty}
        val fingerprint="$title:${p.containerMenu.containerId}:${slots.joinToString {it.item.hoverName.string}}"
        if(fingerprint==lastClick)return false
        if(fingerprint!=lastMenu){lastMenu=fingerprint;NoammAddons.logger.info("[Crits M3 Menu] title=$title items=${slots.joinToString {it.index.toString()+":"+it.item.hoverName.string+":"+it.item.lore.joinToString(" | ")}}")}
        val slot=slots.firstOrNull {s->when(kind){
            "Master"->MortMenuPolicy.master(title,s.item.hoverName.string)
            "Floor"->MortMenuPolicy.floorThree(title,s.item.hoverName.string)
            else->MortMenuPolicy.confirm(title,s.item.hoverName.string,s.item.lore)
        }} ?: return false
        if(!EtherwarpPacketDiagnostics.allowAction("developer inventory click",1))return false
        val clickedName=slot.item.hoverName.string
        lastClick=fingerprint
        GuiUtils.clickSlot(slot.index,GuiUtils.ButtonType.LEFT)
        nextAction=time+350
        step(when(kind){"Master"->"Floor";"Floor"->"Confirm";else->"Entering"},"Clicked $clickedName")
        return true
    }
    private fun tick() {
        val time=System.currentTimeMillis();val p=mc.player
        if(time-began>180000)return stop("M3 setup timed out; inspect the last menu/state in logs")
        if(mc.connection==null)return stop("Disconnected during M3 setup")
        if(p==null||time<nextAction)return
        if(LocationUtils.inDungeon) {
            if(LocationUtils.dungeonFloorNumber!=3||!LocationUtils.isMasterMode)return stop("Entered a different dungeon; M3 test not started")
            if(DungeonListener.dungeonStarted) {
                if(DungeonStartOpener.running()){status="Waiting for initial loadout confirmation";return}
                if(!DungeonBloodClear.view().running&&!DungeonAutoClear.view().running&&!DungeonBloodCamp.running()) {
                    if(time<nextAction)return
                    DungeonBloodClear.start();nextAction=time+1000
                    if(!DungeonBloodClear.view().running){status="Waiting for mapped room before Blood Rush";return}
                }
                active=false;step("Running","M3 started; Blood Rush owns the run")
                return
            }
            status="M3 entered; waiting for dungeon readiness/countdown"
            return
        }
        when(phase) {
            "Skyblock"->{
                if(LocationUtils.inSkyblock){step("Warp","Warping to Dungeon Hub");return}
                if(!EtherwarpPacketDiagnostics.allowAction("developer skyblock command",1))return
                p.connection.sendCommand("skyblock");nextAction=time+3000;step("WaitSkyblock","Waiting for SkyBlock")
            }
            "WaitSkyblock"->{if(LocationUtils.inSkyblock)step("Warp","SkyBlock confirmed")else if(time-phaseAt>15000)stop("SkyBlock did not load")}
            "Warp"->{
                if(!EtherwarpPacketDiagnostics.allowAction("developer dungeon hub command",1))return
                p.connection.sendCommand("warp dhub");nextAction=time+1500;step("WaitHub","Waiting for Dungeon Hub terrain")
            }
            "WaitHub"->{if(LocationUtils.world==WorldType.DungeonHub&&time-phaseAt>1500)step("Approach","Dungeon Hub confirmed")else if(time-phaseAt>20000)stop("Dungeon Hub did not load")}
            "Approach"->{
                val npc=mort()
                if(npc!=null&&p.eyePosition.distanceTo(npc.boundingBox.center)<=3.5) {step("Interact","Within Mort interaction range");return}
                val slot=(0..8).firstOrNull {EtherwarpHelper.getEtherwarpDistance(p.inventory.getItem(it))!=null} ?: return stop("Etherwarp item is not in the hotbar")
                if(p.inventory.selectedSlot!=slot) {
                    if(!EtherwarpPacketDiagnostics.allowAction("developer movement tool equip",1))return
                    p.inventory.selectedSlot=slot;com.github.noamm9.untitled.autoclear.DungeonClearCombat.syncSlot();nextAction=time+50;return
                }
                if(!prepareLanding(npc))stop("No further safe landing near Mort after ${tried.size} candidates")
            }
            "Planning"->{
                val state=EtherwarpPathFinder.menuState()
                if(state.planning)return
                val route=state.route
                if(route==null||route.steps().isEmpty()){step("Approach","Trying another Mort approach");return}
                if(!EtherwarpPathFinder.routeTerrainReady())return
                EtherwarpPathFinder.runAutomaticRoute()
                if(EtherwarpPathFinder.menuState().running)step("Moving","Waiting for confirmed Mort approach")else step("Approach","Approach did not start; trying another landing")
            }
            "Moving"->{
                val state=EtherwarpPathFinder.menuState();if(state.running)return
                if(state.route!=null&&state.step>=state.route.steps().size)step("Interact","Mort approach confirmed")else step("Approach","Trying another Mort approach after interrupted movement")
            }
            "Interact"->{
                if(mc.gui.screen()!=null){step("Master","Inspecting Mort's menu");return}
                val npc=mort() ?: run {
                    NoammAddons.logger.info("[Crits Mort Lookup] Nearby=${mc.level?.entitiesForRendering()?.filter {it.position().distanceTo(anchor)<8}?.joinToString {"${it.id}:${it.javaClass.simpleName}:${it.name.string}:alive=${it.isAlive}:pos=${it.position()}"}}")
                    step("Approach","Waiting for Mort's entity");nextAction=time+1000;return
                }
                if(p.eyePosition.distanceTo(npc.boundingBox.center)>3.5){step("Approach","Mort is outside interaction reach");return}
                if(!com.github.noamm9.untitled.autoclear.DungeonClearWorld.visible(p.eyePosition,npc.boundingBox.center)) {
                    step("Approach","Mort interaction is occluded; trying another landing");return
                }
                if(!EtherwarpPacketDiagnostics.allowAction("developer Mort right click",3))return
                val point=npc.boundingBox.center
                val rotation=com.github.noamm9.untitled.etherwarp.core.Geometry.aim(
                    com.github.noamm9.untitled.etherwarp.core.Geometry.Vec(p.eyePosition.x,p.eyePosition.y,p.eyePosition.z),
                    com.github.noamm9.untitled.etherwarp.core.Geometry.Vec(point.x,point.y,point.z))
                p.connection.send(net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.Rot(rotation.yaw(),rotation.pitch(),p.onGround(),p.horizontalCollision))
                val result=mc.gameMode?.interact(p,npc,EntityHitResult(npc,point),InteractionHand.MAIN_HAND)
                p.connection.send(net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.Rot(p.yRot,p.xRot,p.onGround(),p.horizontalCollision))
                NoammAddons.logger.info("[Crits Mort Interaction] id=${npc.id} type=${npc.javaClass.simpleName} name=${npc.name.string} pos=${npc.position()} source=${p.position()} eyeDistance=${p.eyePosition.distanceTo(point)} shift=${p.isShiftKeyDown} result=$result")
                interactions++;nextAction=time+1000;step("WaitMenu","Waiting for Mort's menu")
            }
            "WaitMenu"->{
                if(mc.gui.screen()!=null)step("Master","Mort menu opened")
                else if(time-phaseAt>2000){if(interactions>=10)stop("Mort menu did not open after ten interactions")else if(!prepareLanding(mort()))stop("Mort interaction failed; no further approach landing")}
            }
            "Master","Floor","Confirm"->{
                if(phase=="Master" && mc.gui.screen()?.title?.string?.let {title->
                        p.containerMenu.slots.any {it.container!==p.inventory&&MortMenuPolicy.floorThree(title,it.item.hoverName.string)}
                    }==true){step("Floor","Master Mode menu already selected");return}
                if(!clickMenu(phase,time)&&time-phaseAt>10000)stop("Expected $phase menu entry was not found; menu labels logged")
            }
            "Entering"->{
                if(mc.gui.screen()!=null&&clickMenu("Confirm",time))return
                status="Waiting for the server to enter M3";if(time-phaseAt>30000)stop("M3 entry was not confirmed after clicking Confirm")
            }
        }
    }
}
