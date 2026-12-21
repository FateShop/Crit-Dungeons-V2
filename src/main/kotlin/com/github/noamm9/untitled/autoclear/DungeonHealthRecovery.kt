package com.github.noamm9.untitled.autoclear

import com.github.noamm9.NoammAddons
import com.github.noamm9.event.EventBus
import com.github.noamm9.event.impl.*
import com.github.noamm9.init.types.ISelfInit
import com.github.noamm9.untitled.features.impl.untitled.DungeonAutoClear
import com.github.noamm9.untitled.features.impl.untitled.DungeonBloodClear
import com.github.noamm9.untitled.features.impl.untitled.EtherwarpPathFinder as Planner
import com.github.noamm9.untitled.dungeonmap.DungeonRoomTravel
import com.github.noamm9.untitled.etherwarp.EtherwarpPacketDiagnostics
import com.github.noamm9.untitled.etherwarp.core.*
import com.github.noamm9.utils.ActionBarParser
import com.github.noamm9.utils.dungeons.DungeonListener
import com.github.noamm9.utils.dungeons.map.utils.ScanUtils
import com.github.noamm9.utils.items.ItemUtils.skyblockId
import com.github.noamm9.utils.items.ItemUtils.lore
import net.minecraft.core.BlockPos
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket
import net.minecraft.world.entity.PositionMoveRotation
import net.minecraft.world.phys.Vec3

/** Shared interrupt: finish outstanding movement, retreat once, heal, restore the tool and resume. */
object DungeonHealthRecovery:ISelfInit {
    enum class Result { NONE, BUSY, RECOVERED, FAILED }
    private val mc get()=NoammAddons.mc
    private var stage="Idle"
    private var owner=""
    private var threshold=35.0
    private var began=0L
    private var lastCast=0L
    private var healEquippedAt=0L
    private var healingStarted=0L
    private val dodge=DungeonImpactController()
    private var healingCasts=0
    private var combatUntil=0L
    private var combatRoom:com.github.noamm9.utils.dungeons.map.core.UniqueRoom?=null
    private var retreatGoal:Geometry.Block?=null
    private var originalSlot=0
    private var originalIds=emptySet<String>()
    private var room:com.github.noamm9.utils.dungeons.map.core.UniqueRoom?=null
    var status="";private set
    private fun now()=System.nanoTime()/1_000_000
    fun active()=stage!="Idle"
    override fun init() {
        EventBus.register<TickEvent.Start> {if(stage !in setOf("Idle","Done","Failed"))pump()}
        EventBus.register<MainThreadPacketReceivedEvent.Pre>(priority=com.github.noamm9.event.priority.EventPriority.HIGHEST,receiveCancelled=true) {
            if(stage!="ImpactDodge"||dodge.state()!=DungeonImpactController.State.WAITING)return@register
            val packet=event.packet as? ClientboundPlayerPositionPacket ?: return@register
            val player=mc.player ?: return@register
            val position=PositionMoveRotation.calculateAbsolute(PositionMoveRotation.of(player),packet.change,packet.relatives).position()
            dodge.confirm(packet.id,Geometry.Vec(position.x,position.y,position.z))
        }
        EventBus.register<WorldChangeEvent> {cancel();combatUntil=0;combatRoom=null;DungeonClearCombat.shieldCooldown.reset()}
        EventBus.register<ChatMessageEvent> {
            if(stage !in setOf("Idle","Done","Failed") &&
                (event.unformattedText.contains("You were killed by")||event.unformattedText.contains("You died")))
                fail("Died during health recovery; automatic revival does not confirm healing")
        }
    }
    fun handle(who:String,trigger:Double):Result {
        val p=mc.player ?: return Result.FAILED
        if(stage=="Done"&&owner==who){stage="Idle";return Result.RECOVERED}
        if(stage=="Failed")return Result.FAILED
        if(active())return Result.BUSY
        if(HealthRecoveryPolicy.combatWindow(now(),combatUntil)&&!DungeonClearCombat.shieldCooldown.ready(now())&&ScanUtils.getRoomFromPos(p.position())===combatRoom)return Result.NONE
        if(!HealthRecoveryPolicy.needed(p.health,p.maxHealth,trigger))return Result.NONE
        owner=who;threshold=trigger;began=now();lastCast=0;healEquippedAt=0;healingStarted=0;healingCasts=0;dodge.reset();retreatGoal=null;originalSlot=p.inventory.selectedSlot
        originalIds=if(Planner.itemPlanningRules(p.mainHandItem)!=null)InventoryTools.ETHERWARP else if(p.mainHandItem.isEmpty)emptySet() else if(MinibossIceController.wand(p.mainHandItem.skyblockId))InventoryTools.ICE else setOf(p.mainHandItem.skyblockId)
        room=ScanUtils.getRoomFromPos(p.position())
        stage="Settle";status="Low health: pausing to retreat and heal"
        NoammAddons.logger.info("[Crits Recovery] Begin owner=$owner health=${p.health}/${p.maxHealth} room=${room?.name}")
        return Result.BUSY
    }
    private fun fail(reason:String) {
        status=reason;stage="Failed"
        AutomationJournal.stop("health-recovery",reason,mapOf("owner" to owner,"room" to room?.name))
        Planner.clear(false)
    }
    fun cancel(who:String?=null) {if(who!=null&&owner!=who)return;stage="Idle";room=null;dodge.clear()}
    private fun threats(r:com.github.noamm9.utils.dungeons.map.core.UniqueRoom):List<DungeonClearWorld.Mob> {
        val p=mc.player ?: return emptyList()
        return (DungeonClearWorld.nearbyHostiles(r,24.0)+DungeonClearWorld.scan(r,24.0))
            .filter {it.entity.position().distanceTo(p.position())<=24.0}.distinctBy {it.entity.id}
    }
    private fun pump() {
        val p=mc.player ?: return fail("Disconnected during health recovery")
        val r=room ?: return fail("Recovery room is unmapped")
        if(!Planner.enabled)return fail("Etherwarp planner disabled during recovery")
        if(!p.isAlive||DungeonListener.thePlayer?.isDead==true)return fail("Died during health recovery")
        if(ScanUtils.getRoomFromPos(p.position())!==r)return fail("Room changed during health recovery")
        if(now()-began>20000)return fail("Health did not recover within 20 seconds")
        if(mc.options.keyUp.isDown||mc.options.keyDown.isDown||mc.options.keyLeft.isDown||mc.options.keyRight.isDown||mc.options.keyJump.isDown||mc.options.keyAttack.isDown||mc.options.keyUse.isDown)return fail("Manual input during health recovery")
        if(InventoryTools.busy()){status=InventoryTools.status;return}
        if(stage=="Settle") {
            if(DungeonRoomLoadouts.busy())return
            if(Planner.menuState().pendingUse){Planner.requestCombatPause();status="Waiting for outstanding landing before healing";return}
            if(!DungeonAutoClear.readyForHealthRecovery())return
            DungeonAutoClear.pauseForHealthRecovery();DungeonRoomTravel.pauseForHealthRecovery();DungeonBloodClear.pauseForHealthRecovery();com.github.noamm9.untitled.features.impl.untitled.DungeonBloodCamp.pauseForHealthRecovery()
            Planner.clear(false)
            stage="Choose"
        }
        if(stage=="Choose"&&DungeonClearCombat.shieldCooldown.ready(now())&&
            (0..8).any {p.inventory.getItem(it).skyblockId in InventoryTools.BLADES}&&
            threats(r).any {it.entity.position().distanceTo(p.position())<=12}) {
            stage="Heal";status="Using a bounded healing escape before another Etherwarp plan"
        }
        if(stage=="Choose") {
            val supply=InventoryTools.ensure("recovery-tools",InventoryTools.ETHERWARP)
            if(supply==InventoryTools.State.BUSY){status=InventoryTools.status;return}
            if(supply!=InventoryTools.State.READY){stage="Heal";status="No retreat tool available; healing at current ground";return}
            val snapshot=Planner.roomTerrain()
            val warp=(0..8).firstOrNull {Planner.itemPlanningRules(p.inventory.getItem(it))!=null} ?: return fail("Recovery Etherwarp item missing")
            retreatGoal?.let {best->
                if(p.inventory.selectedSlot!=warp) {
                    if(!EtherwarpPacketDiagnostics.allowAction("equip recovery movement",1))return
                    p.inventory.selectedSlot=warp;DungeonClearCombat.syncSlot()
                }
                Planner.setTarget(BlockPos(best.x(),best.y(),best.z()),notify=false);Planner.calculate(forPacketRun=true)
                stage="Plan";status="Pathfinding to a safer healing position";return
            }
            val rules=Planner.itemPlanningRules(p.inventory.getItem(warp))!!.forExecution()
            val source=Geometry.Vec(p.x,p.y,p.z)
            val threats=threats(r).map {Geometry.Vec(it.entity.x,it.entity.y,it.entity.z)}
            val before=threats.minOfOrNull {it.distance(source)} ?: 30.0
            val candidates=mutableListOf<Pair<Geometry.Block,Double>>()
            val validator=EtherwarpLandingValidator()
            for(radius in listOf(6,10,14))for(i in 0 until 12)for(dy in -3..2) {
                val angle=i*Math.PI/6
                val b=Geometry.Block(kotlin.math.floor(p.x+kotlin.math.cos(angle)*radius).toInt(),p.blockY+dy-1,kotlin.math.floor(p.z+kotlin.math.sin(angle)*radius).toInt())
                val feet=validator.validate(b,snapshot,rules).feet() ?: continue
                if(ScanUtils.getRoomFromPos(Vec3(feet.x(),feet.y(),feet.z()))!==r)continue
                val separation=threats.minOfOrNull {it.distance(feet)} ?: 30.0
                if(threats.isNotEmpty()&&separation<before+2)continue
                candidates.add(b to (separation-source.distance(feet)*.15))
            }
            val deadline=System.nanoTime()+25_000_000
            val targeting=EtherwarpTargeting()
            val best=candidates.sortedByDescending {it.second}.take(16).firstOrNull {(block,_)->
                System.nanoTime()<deadline&&targeting.findValidEtherwarpAim(source,block,snapshot,rules){System.nanoTime()>=deadline}.aim()!=null
            }?.first
            if(best!=null){retreatGoal=best;return}
            stage="Heal";status="No safer direct landing found; healing at the current safe ground"
        }
        if(stage=="Plan") {
            val view=Planner.menuState();val route=view.route
            if(route==null){if(!view.planning){Planner.clear(false);stage="Heal"};return}
            if(route.steps().isEmpty()){Planner.clear(false);stage="Heal";return}
            if(!Planner.routeTerrainReady())return
            Planner.runAutomaticRoute(allowRecovery=false)
            if(!Planner.menuState().running){Planner.clear(false);stage="Heal";return}
            stage="Move";status="Retreating for Wither Impact healing";return
        }
        if(stage=="Move") {
            val view=Planner.menuState();if(view.running)return
            // Reconcile from the actual position; never assume a failed retreat landed.
            Planner.clear(false);stage="Heal"
        }
        if(stage=="ImpactDodge") {
            val result=dodge.poll(now())
            if(result==DungeonImpactController.State.WAITING){status="Waiting for server-confirmed healing escape";return}
            NoammAddons.logger.info("[Crits Recovery] Wither Impact escape result=$result actual=${p.position()}; no blind retry")
            dodge.clear();stage="Heal"
        }
        if(stage=="Heal") {
            if(healingStarted==0L)healingStarted=now()
            val currentThreats=threats(r)
            val lcmThreat=currentThreats.any {it.lcmTarget&&it.entity.position().distanceTo(p.position())<=18.0}
            val underPressure=currentThreats.any {it.entity.position().distanceTo(p.position())<8.0||
                DungeonClearPolicy.rangedThreatName(it.entity.name.string)&&it.entity.position().distanceTo(p.position())<=12.0}
            val combatHandoff=HealthRecoveryPolicy.turnFinished(healingCasts,now()-lastCast,now()-healingStarted)||HealthRecoveryPolicy.yieldToLcm(lcmThreat||underPressure,healingCasts,now()-lastCast,now()-healingStarted,DungeonClearCombat.shieldCooldown.ready(now()))
            if(HealthRecoveryPolicy.recovered(p.health,p.maxHealth,threshold)||combatHandoff) {
                val restoreIds=if(combatHandoff&&lcmThreat)setOf("DARK_CLAYMORE")else if(combatHandoff&&underPressure)InventoryTools.BLADES else originalIds
                // Combat reselects its own tool. A temporary crowd-control item must not gate recovery.
                val present=(0..8).firstOrNull {p.inventory.getItem(it).skyblockId in restoreIds}
                if(present!=null)originalSlot=present
                else if(restoreIds.any {it in InventoryTools.CLEAR.flatten()}) {
                    val supply=InventoryTools.ensure("recovery-tools",restoreIds)
                    if(supply==InventoryTools.State.BUSY)return
                    if(supply!=InventoryTools.State.READY)return fail(InventoryTools.status)
                    originalSlot=(0..8).firstOrNull {p.inventory.getItem(it).skyblockId in restoreIds} ?: originalSlot
                } else {
                    originalSlot=p.inventory.selectedSlot
                    NoammAddons.logger.info("[Crits Recovery] Resume without restoring temporary tool $originalIds; combat will request its next tool")
                }
                if(p.inventory.selectedSlot!=originalSlot) {
                    if(!EtherwarpPacketDiagnostics.allowAction("restore tool after healing",1))return
                    p.inventory.selectedSlot=originalSlot;DungeonClearCombat.syncSlot()
                }
                if(combatHandoff){combatUntil=now()+maxOf(if(lcmThreat)4000L else 1500L,DungeonClearCombat.shieldCooldown.remaining(now()));combatRoom=r}
                DungeonAutoClear.resumeAfterHealthRecovery();DungeonRoomTravel.resumeAfterHealthRecovery();DungeonBloodClear.resumeAfterHealthRecovery();com.github.noamm9.untitled.features.impl.untitled.DungeonBloodCamp.resumeAfterHealthRecovery()
                stage="Done";status=if(combatHandoff) {
                    if(healingCasts>0)"Healing cast sent; resuming combat"else "Shield cooldown active; defending until healing is available"
                } else "Health recovered; resuming task"
                NoammAddons.logger.info("[Crits Recovery] Resume owner=$owner health=${p.health}/${p.maxHealth} combatHandoff=$combatHandoff casts=$healingCasts healingMs=${now()-healingStarted}");return
            }
            if(healingCasts>0){status="Settling healing cast before returning to mage beams";return}
            val supply=InventoryTools.ensure("recovery-tools",InventoryTools.BLADES)
            if(supply==InventoryTools.State.BUSY)return
            if(supply!=InventoryTools.State.READY)return fail(InventoryTools.status)
            val slot=(0..8).firstOrNull {p.inventory.getItem(it).skyblockId in InventoryTools.BLADES&&com.github.noamm9.utils.items.TeleportUtils.getInfo(p.inventory.getItem(it))?.type==com.github.noamm9.utils.items.TeleportUtils.WitherImpact} ?: return fail("Wither Blade missing for healing")
            if(p.inventory.selectedSlot!=slot) {
                if(!EtherwarpPacketDiagnostics.allowAction("equip healing Wither Blade",1,urgent=true))return
                p.inventory.selectedSlot=slot;DungeonClearCombat.syncSlot();healEquippedAt=now();return
            }
            val item=p.inventory.getItem(slot)
            val mana=item.lore.map(DungeonClearPolicy::plain).firstOrNull {it.contains("Mana Cost:")}?.substringAfter("Mana Cost:")?.let {Regex("[\\d,.]+").find(it)?.value?.replace(",","")?.toDoubleOrNull()}
                ?: return fail("Cannot read Wither Impact mana cost")
            val escape=if(underPressure)DungeonImpactMovement.retreat(r,currentThreats)else null
            val aim=escape?.aim ?: p.position().add(0.0,-.2,0.0)
            val predicted=escape?.landing ?: DungeonImpactMovement.predict(aim)
            val ground=predicted!=null&&(escape!=null||predicted.distanceTo(p.position())<=1.25)&&DungeonImpactMovement.safeLanding(predicted,r)
            status=if(escape!=null)"Escaping with healing Wither Impact" else "Emergency ground heal: ${(p.health/p.maxHealth*100).toInt()}%"
            if(underPressure&&escape==null&&healingCasts==0)NoammAddons.logger.debug("[Crits Recovery] No valid escape from ${p.position()}; one emergency heal before returning to combat")
            if(!HealthRecoveryPolicy.mayCast(now(),lastCast,p.cooldowns.isOnCooldown(item)||!DungeonClearCombat.shieldCooldown.ready(now()),ActionBarParser.currentMana+ActionBarParser.overflowMana>=mana,ground))return
            val cost=1+(if(p.inventory.selectedSlot!=slot)1 else 0)
            if(!EtherwarpPacketDiagnostics.allowAction("recovery ground Wither Impact",cost))return
            p.inventory.selectedSlot=slot;DungeonClearCombat.syncSlot()
            if(escape!=null)dodge.begin(Geometry.Vec(escape.landing.x,escape.landing.y,escape.landing.z),now())
            if(!DungeonClearCombat.cast(aim))return fail("Could not send healing ability")
            if(escape!=null){stage="ImpactDodge";NoammAddons.logger.info("[Crits Recovery] Healing escape requested source=${p.position()} expected=${escape.landing} threats=${currentThreats.map {it.entity.id}}") }
            lastCast=now();healingCasts++
            NoammAddons.logger.info("[Crits Recovery] Healing cast owner=$owner health=${p.health}/${p.maxHealth} lcmThreat=$lcmThreat casts=$healingCasts")
        }
    }
}
