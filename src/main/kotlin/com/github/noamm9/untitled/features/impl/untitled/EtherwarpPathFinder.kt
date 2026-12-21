package com.github.noamm9.untitled.features.impl.untitled

import com.github.noamm9.config.types.*
import com.github.noamm9.event.impl.*
import com.github.noamm9.event.priority.EventPriority
import com.github.noamm9.features.Feature
import com.github.noamm9.untitled.etherwarp.*
import com.github.noamm9.untitled.etherwarp.core.*
import com.github.noamm9.untitled.etherwarp.core.Geometry.Block
import com.github.noamm9.untitled.etherwarp.core.Geometry.Vec
import com.github.noamm9.utils.ChatUtils
import com.github.noamm9.utils.items.EtherwarpHelper
import com.github.noamm9.utils.items.ItemUtils.skyblockId
import com.github.noamm9.utils.items.ItemUtils.itemUUID
import com.github.noamm9.utils.items.TeleportUtils
import com.github.noamm9.features.impl.misc.ZeroPingCamera
import com.github.noamm9.utils.dungeons.map.handlers.DungeonScanner
import com.github.noamm9.utils.dungeons.map.core.RoomTile
import com.github.noamm9.utils.dungeons.map.core.DoorTile
import com.github.noamm9.utils.location.LocationUtils
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket
import net.minecraft.world.entity.PositionMoveRotation
import net.minecraft.world.entity.Pose
import net.minecraft.world.item.ItemStack
import net.minecraft.core.BlockPos
import com.github.noamm9.untitled.dungeonmap.AutoSecretRoutes
import com.github.noamm9.utils.render.Render2D.drawString
import com.github.noamm9.utils.render.RenderHelper.width
import java.awt.Color
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.*

object EtherwarpPathFinder : Feature(
    name = "Etherwarp Path Finder",
    description = "Minimum-hop Etherwarp planning and manual guidance. Server mechanics and visibility are unverified.",
    toggled = false,
    jsonName = "crits_etherwarp_path_finder"
) {
    private val maxRange by SliderSetting("Maximum Etherwarp Range", 61, 1, 61, 1).section("Mechanics")
    private val includeHalf by ToggleSetting("Include Half-height Targets", true)
    private val shapeTargeting by ToggleSetting("Shape Targeting (Experimental)", false)
        .withDescription("Use outline shapes instead of upstream whole-cell targeting. Hypixel behavior is unverified.")
    private val surfaceLanding by ToggleSetting("Surface Landing (Experimental)", false)
        .withDescription("Predict slab-top landings instead of upstream rounded-up clearance height. Requires manual verification.")
    private val showRoute by ToggleSetting("Show World Route", true).section("Display")
    private val showMarker by ToggleSetting("Show Aiming Marker", true)
    private val showAngles by ToggleSetting("Show Yaw and Pitch", true)
    private val showHud by ToggleSetting("Show Route HUD", true)
    private val debug by ToggleSetting("Enable Debug Visualization", false)
    private val routeColor by ColorSetting("Route Color", Color(125, 140, 255))
    private val precision by SliderSetting("Angle Precision", 3, 0, 6, 1)
    private val autoProgress by ToggleSetting("Automatic Route Progression", true).section("Guidance")
    private val speculativeChaining by ToggleSetting("Speculative Chaining", true)
        .withDescription("Send up to four predicted hops before confirmation. Requires ZeroPingCamera disabled; server acceptance is unverified.")
    private val predictionCamera by ToggleSetting("Predict Run Camera", true)
    private val legacyRotation by ToggleSetting("Legacy Rotation Packets", false)
        .withDescription("Compatibility fallback. Off sends aim in the modern item-use packet without extra movement/rotation packets.")
    private val searchBudget by SliderSetting("Search Budget", 3000, 100, 30000, 100, " ms").section("Performance")
    private val nodeBudget by SliderSetting("Maximum Search Nodes", 10000, 100, 100000, 100)
    private val horizontalRadius by SliderSetting("Snapshot Horizontal Radius", 64, 16, 128, 16, " blocks")
    private val verticalRadius by SliderSetting("Snapshot Vertical Radius", 48, 16, 96, 16, " blocks")
    private val visibilityBudget by SliderSetting("Aim Samples Per Edge", 768, 200, 4096, 64)

    private var target: Block? = null
    private var snapshot: EtherwarpWorldSnapshot? = null
    private var rules: EtherwarpRules? = null
    private var route: EtherwarpPathSearch.Route? = null
    private var currentAim: EtherwarpTargeting.Aim? = null
    private var step = 0
    private var status = "Set a target with /crit etherwarp target"
    private var generation = 0L
    private var cancelled = AtomicBoolean(false)
    private var source: Vec? = null
    private var previousPosition: Vec? = null
    private var configStamp: List<Any>? = null
    private val targeting = EtherwarpTargeting()
    private val runController = EtherwarpRunController(3000, 0)
    private var running = false
    private var runItem: ItemStack? = null
    private var runSlot = -1
    private var runIdentity:EtherwarpItemGuard.Identity?=null
    private var metadataRefreshLogged=false
    private var runPreparedAim: EtherwarpTargeting.Aim? = null
    private var replanUnsentAim=false
    private var pauseAfterLanding=false
    fun requestCombatPause(){if(running){if(EtherwarpSpeculativeRunner.active)EtherwarpSpeculativeRunner.pauseAfterBatch()else pauseAfterLanding=true}}
    private var capturedLocalEye = 1.62
    private var modeledSneakEye = false
    private var packetPlan=false
    private var recoveryBusy=false
    private var recoveryOriginal:List<EtherwarpTargeting.Aim>?=null
    private val recoveryTried=mutableSetOf<Block>()
    private var recoveryReturnStep=0
    @Volatile private var recoverySerial=0L
    private var runRecoveryAllowed=true
    private var automaticRun=false
    private var rejectedChainConnection:net.minecraft.network.Connection?=null
    private val serverConfirmations=linkedMapOf<Int,()->Unit>()
    private var sentFeet:Vec?=null
    private var requestedAt=0L
    private val terrain = EtherwarpDungeonTerrain()
    private var pendingCalculate = false
    private var mappingDeadline = 0L
    private var searchRevision = -1L
    private var routeGuard: EtherwarpRouteGuard? = null
    private var validationBusy = false
    private var terrainWaitStarted = 0L
    private val worker by lazy { Executors.newSingleThreadExecutor { work -> Thread(work, "Crits Etherwarp Search").apply { isDaemon = true } } }

    private val calculationHud = hudElement(name = "crits_secret_calculation_hud") { ctx, example ->
        val lines = if (example) listOf("Secret route · Spider · 2.4 s", "3/6 · chest · testing Etherwarp approach 1/4")
                    else AutoSecretRoutes.calculationLines()
        lines.forEachIndexed { i, line ->
            ctx.drawString(line, 0, i * 11, if (i == 0) Color(201, 168, 255) else Color.WHITE)
        }
        (lines.maxOfOrNull { it.width() } ?: 0) to lines.size * 11
    } defaults { x = 12f; y = 85f; scale = 1f }

    private val routeHud = hudElement(name = "crits_etherwarp_route_hud", enabled = { showHud.value }) { ctx, example ->
        EtherwarpPathHUD.draw(ctx, example, route, step, currentAim, status, precision.value, showAngles.value)
    }

    /** Client-thread, read-only view for the menu; execution remains owned by this feature. */
    private var searchActive=false
    data class MenuState(val target: Block?, val status: String, val route: EtherwarpPathSearch.Route?, val step: Int, val running: Boolean,val planning:Boolean,val replanUnsentAim:Boolean=false,val pendingUse:Boolean=false)
    fun menuState() = MenuState(target, status, route, step, running,pendingCalculate || searchActive || validationBusy,replanUnsentAim,
        running&&(runController.waiting()||EtherwarpSpeculativeRunner.active&&EtherwarpSpeculativeRunner.queue.pending()>0))
    fun routeTerrainReady()=!validationBusy && routeGuard?.changed(npcSnapshot())!=true

    /** Read-only/incremental terrain bridge for map destination resolution. Client thread only. */
    private fun npcSnapshot()=com.github.noamm9.untitled.etherwarp.EtherwarpNpcLandings.apply(terrain.cache.snapshot())
    fun roomTerrain() = npcSnapshot()
    fun pendingRoomTerrain() = terrain.pendingCount
    fun requestRoomTerrain(positions: List<BlockPos>) {
        val level=mc.level ?: return
        positions.forEach { terrain.request(level,it,1,3) }
    }
    fun heldPlanningRules(): EtherwarpRules? {
        val player=mc.player ?: return null
        return itemPlanningRules(player.mainHandItem)
    }
    fun itemPlanningRules(item: net.minecraft.world.item.ItemStack): EtherwarpRules? {
        val player=mc.player ?: return null
        val distance=EtherwarpHelper.getEtherwarpDistance(item) ?: return null
        val eye=if(item.skyblockId!="ETHERWARP_CONDUIT") player.getEyeHeight(Pose.CROUCHING).toDouble() else player.eyeHeight.toDouble()
        return EtherwarpRules(min(maxRange.value.toDouble(),distance).coerceAtMost(61.0),includeHalf.value,shapeTargeting.value,
            surfaceLanding.value,eye,player.bbWidth.toDouble(),player.bbHeight.toDouble(),visibilityBudget.value).forExecution()
    }

    override fun init() {
        com.github.noamm9.NoammAddons.logger.info("Crits Etherwarp planner registered; Hypixel mechanics remain unverified")
        register<TickEvent.Start> { tick() }
        register<PacketEvent.Sent>(priority = EventPriority.LOWEST) { EtherwarpPacketSender.enforce(event) }
        register<MainThreadPacketReceivedEvent.Pre>(priority = EventPriority.HIGHEST, receiveCancelled = true) {
            val packet = event.packet as? ClientboundPlayerPositionPacket ?: return@register
            val player = mc.player ?: return@register
            if (!running || (!runController.waiting() && !(EtherwarpSpeculativeRunner.active && EtherwarpSpeculativeRunner.queue.pending() > 0))) return@register
            val serverPosition = PositionMoveRotation.calculateAbsolute(PositionMoveRotation.of(player), packet.change, packet.relatives).position().core()
            val viewYaw = player.yRot
            val viewPitch = player.xRot
            val token = generation
            com.github.noamm9.NoammAddons.logger.info("[Crits Etherwarp] Server teleport received for step ${step + 1}: $serverPosition")
            serverConfirmations[packet.id] = confirm@{
                if (running && token == generation) {
                    if (EtherwarpSpeculativeRunner.active) {
                        if (!EtherwarpSpeculativeRunner.confirm(packet.id, serverPosition)) {
                            if(automaticRun)rejectedChainConnection=mc.connection?.connection
                            failRun("Server prediction mismatch; speculative chain stopped and resynchronized")
                            return@confirm
                        }
                        step = EtherwarpSpeculativeRunner.queue.confirmed()
                        mc.player?.let { it.yRot = viewYaw; it.xRot = viewPitch }
                        if (EtherwarpSpeculativeRunner.queue.complete()) {
                            DungeonBloodClear.timingRouteSucceeded()
                            stopRun(false); currentAim = null
                            status = "Speculative route complete (all server confirmed)"; message(status)
                        }
                        return@confirm
                    }
                    runController.confirm(serverPosition, nowMillis())
                    if (runController.active() && !runController.waiting()) {
                        // Keep the view that existed before the server teleport packet was applied.
                        mc.player?.let { currentPlayer -> currentPlayer.yRot = viewYaw; currentPlayer.xRot = viewPitch }
                        route?.let {tickRun(it)}
                    }
                    if (!runController.active()) EtherwarpPacketSender.release()
                }
            }
        }
        register<MainThreadPacketReceivedEvent.Post>(priority=EventPriority.LOWEST,receiveCancelled=true) {
            val packet=event.packet as? ClientboundPlayerPositionPacket ?: return@register
            // Vanilla has queued its teleport acknowledgement before another item use is sent.
            serverConfirmations.remove(packet.id)?.invoke()
        }
        register<WorldChangeEvent> { clear(false); terrain.reset(); target = null; status = "World changed; select a new target" }
        register<DungeonEvent.RunStartedEvent> {
            mc.execute { clear(false); terrain.reset(); target = null; status = "New dungeon run; recording terrain" }
        }
        register<BlockChangeEvent> {
            val pos = event.pos.immutable()
            val old = event.oldState
            val new = event.newState
            mc.execute {
                if (enabled) {
                    val level = mc.level ?: return@execute
                    // Ignore state changes that do not alter targeting, collision or block-specific rules.
                    if (old.block === new.block &&
                        old.getCollisionShape(level,pos).toAabbs() == new.getCollisionShape(level,pos).toAabbs() &&
                        old.getShape(level,pos).toAabbs() == new.getShape(level,pos).toAabbs()) return@execute
                    terrain.changed(pos)

                }
            }
        }
        register<RenderWorldEvent> {
            val current = route ?: return@register
            val player = mc.player ?: return@register
            val rayEye=currentAim?.sourceEye() ?: rules?.eyeAt(player.position().core()) ?: return@register
            EtherwarpRouteRenderer.draw(event.ctx, current, step, rayEye, currentAim?.point(),
                showRoute.value, showMarker.value, debug.value, routeColor.value)
        }
    }

    override fun onDisable() { super.onDisable(); clear(false); terrain.reset() }

    fun runAutomaticRoute(allowRecovery:Boolean=true) {
        val batch=EtherwarpChainPolicy.automaticBatch((route?.steps()?.size ?: 0)-step,speculativeChaining.value&&rejectedChainConnection!==mc.connection?.connection,ZeroPingCamera.enabled,ZeroPingCamera.getPredictedPosition() != null)
        runRoute(confirmedOnly=!batch,allowRecovery=allowRecovery,fallbackToConfirmed=true)
    }
    fun runRoute(confirmedOnly: Boolean = false,allowRecovery:Boolean=true,fallbackToConfirmed:Boolean=false) {
        if(com.github.noamm9.untitled.autoclear.AutomationServerGuard.blocked())return message(com.github.noamm9.untitled.autoclear.AutomationServerGuard.reason())
        if(com.github.noamm9.untitled.autoclear.DungeonRoomLoadouts.busy())return message("Wait for the doorway loadout switch to finish.")
        if(DungeonStartOpener.running())return message("Wait for the dungeon opener or /crit opener cancel.")
        if(DungeonBloodCamp.running()&&!DungeonBloodCamp.plannerAccess)DungeonBloodCamp.stop("Manual Etherwarp execution requested",false)
        if (!enabled) return message("Enable Etherwarp Path Finder first.")
        if (running) return message("Already running. Use /crit etherwarp stop to cancel.")
        val current = route ?: return message("Calculate a route first.")
        if(rules?.let {it.shapeTargeting()||it.surfaceLanding()}==true) {
            calculate(forPacketRun=true)
            return message("Recalculating with Noamm-compatible execution geometry; run again when ready.")
        }
        val player = mc.player ?: return message("Enter a world first.")
        if (step >= current.steps().size) return message("No remaining teleports. Calculate a route first.")
        if (snapshot == null) return message("World snapshot unavailable; recalculate.")
        if (validationBusy || routeGuard?.changed(npcSnapshot()) == true) return message("Route terrain is refreshing; wait for validation before running.")
        val expectedSource = if (step == 0) source else current.steps()[step - 1].landing()
        if (expectedSource == null || player.position().core().distance(expectedSource) > .75)
            return message("Move back to the route's starting position or recalculate before running.")
        if (EtherwarpHelper.getEtherwarpDistance(player.mainHandItem) == null) return message("Hold your Etherwarp item first.")
        runSlot = player.inventory.selectedSlot
        runItem = player.mainHandItem.copy()
        runIdentity=itemIdentity(player.mainHandItem)
        metadataRefreshLogged=false
        EtherwarpPacketSender.legacyRotationPackets = legacyRotation.value
        if (speculativeChaining.value && !confirmedOnly) {
            if (ZeroPingCamera.enabled || ZeroPingCamera.getPredictedPosition() != null) {
                stopRun(false)
                return message("Disable NoammAddons ZeroPingCamera and wait for its pending teleports before speculative execution, or use /crit etherwarp run confirmed.")
            }
            val r = rules ?: return message("Route rules missing")
            val sneak = player.mainHandItem.skyblockId != "ETHERWARP_CONDUIT"
            val eyeHeight = if (sneak) player.getEyeHeight(Pose.CROUCHING).toDouble() else player.eyeHeight.toDouble()
            val packetRules = EtherwarpRules(min(r.range(), EtherwarpHelper.getEtherwarpDistance(player.mainHandItem)!!), r.includeHalfBlocks(),
                r.shapeTargeting(), r.surfaceLanding(), eyeHeight, r.playerWidth(), r.playerHeight(), r.visibilityBudget())
            try {
                EtherwarpSpeculativeRunner.predictCamera = predictionCamera.value
                EtherwarpPacketDiagnostics.begin("speculative")
                EtherwarpSpeculativeRunner.start(current.steps(), step, player.position().core(), snapshot!!, packetRules, sneak, nowMillis())
            } catch (error: Exception) {
                if(!fallbackToConfirmed)return failRun("Speculative preflight failed: ${error.message}")
                EtherwarpSpeculativeRunner.stop()
                EtherwarpPacketDiagnostics.begin("confirmed")
                runController.start(current.steps().size,step,nowMillis())
                com.github.noamm9.NoammAddons.logger.info("[Crits Etherwarp] Chain preflight unavailable; retaining confirmed execution: ${error.message}")
            }
        } else {
            EtherwarpPacketDiagnostics.begin("confirmed")
            runController.start(current.steps().size, step, nowMillis())
        }
        automaticRun=fallbackToConfirmed;runRecoveryAllowed=allowRecovery;replanUnsentAim=false;running = true
        message("${if (EtherwarpSpeculativeRunner.active) "Speculative" else "Confirmed"} packet run started on an unverified route. /crit etherwarp stop cancels.")
    }

    fun stopRun(notify: Boolean = true,reason:String="Automatic run stopped") {
        if(reason.contains("route complete",true))DungeonBloodClear.timingRouteSucceeded()
        pauseAfterLanding=false
        replanUnsentAim=false
        val wasRunning = running
        serverConfirmations.clear()
        if(wasRunning)com.github.noamm9.untitled.autoclear.AutomationJournal.stop("etherwarp",reason,mapOf("step" to step,"routeSteps" to route?.steps()?.size,"status" to status,"target" to target?.toString(),"recoveryAttempts" to recoveryTried.size))
        recoveryBusy=false;recoveryOriginal=null;recoveryTried.clear();sentFeet=null;recoveryReturnStep=0;recoverySerial++
        running = false
        runController.stop("")
        runPreparedAim = null
        try { EtherwarpSpeculativeRunner.stop(); EtherwarpPacketSender.release() }
        catch (error: Exception) { com.github.noamm9.NoammAddons.logger.warn("[Crits Etherwarp] Input restoration failed", error) }
        EtherwarpPacketDiagnostics.end()
        runItem = null
        runSlot = -1;runIdentity=null
        if (wasRunning) { status = "Automatic run stopped"; if (notify) message(status) }
    }

    private fun nowMillis() = System.nanoTime() / 1_000_000

    private fun failRun(reason: String,replanBeforeUse:Boolean=false) {
        DungeonBloodClear.timingRouteFailed(reason)
        val safe=replanBeforeUse&&runController.canReplanBeforeUse()
        // During an active detour, a live pre-use rejection consumes this candidate, not the whole recovery.
        // No item use is outstanding here, so the current confirmed position is a safe new source.
        if(safe&&recoveryOriginal!=null) {
            val current=route
            val position=mc.player?.position()?.core()
            if(current!=null&&position!=null) {
                sentFeet=position
                if(beginDetour(current))return
            }
        }
        stopRun(false,reason);replanUnsentAim=safe;status=reason;message(reason)
    }

    private fun itemIdentity(stack:ItemStack):EtherwarpItemGuard.Identity? {
        val range=EtherwarpHelper.getEtherwarpDistance(stack) ?: return null
        return EtherwarpItemGuard.Identity(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.item).toString(),stack.skyblockId,stack.itemUUID,range)
    }

    private fun beginDetour(current:EtherwarpPathSearch.Route):Boolean {
        if(!runRecoveryAllowed)return false
        val player=mc.player ?: return false
        val original=recoveryOriginal ?: current.steps().drop(step)
        val failed=original.firstOrNull() ?: return false
        val sent=sentFeet ?: return false
        val start=player.position().core()
        // A timed-out request is not proof of arrival. Reconcile against the actual unchanged position.
        if(!EtherwarpDetourPlanner.canRecover(sent,start,recoveryTried.size))return false
        val world=npcSnapshot();val r=rules?.forExecution() ?: return false
        val token=generation;val serial=++recoverySerial
        val tried=recoveryTried.toSet()
        val sourceRoom=com.github.noamm9.utils.dungeons.map.utils.ScanUtils.getRoomFromPos(player.position())
        val tiles=sourceRoom?.tiles?.filterNot {it.isSeparator}?.map {it.x to it.z}.orEmpty()
        DungeonBloodClear.timingRouteFailed("Landing timeout / alternate route recovery")
        DungeonBloodClear.timingRouteStarted()
        recoveryOriginal=original;recoveryBusy=true
        EtherwarpPacketSender.release()
        status="RECOVERING · checking alternate ${tried.size+1}/10 and its onward route"
        worker.execute {
            try {
                val detour=EtherwarpDetourPlanner.find(start,failed.target(),world,r,tried,
                    {b->tiles.isEmpty()||tiles.any {(x,z)->b.x()>=x-15&&b.x()<=x+15&&b.z()>=z-15&&b.z()<=z+15}},
                    {generation!=token||recoverySerial!=serial})
                mc.execute {
                    if(!running||!recoveryBusy||generation!=token||recoverySerial!=serial)return@execute
                    recoveryBusy=false
                    if((mc.player?.position()?.core()?.distance(start) ?: Double.MAX_VALUE)>.35) {
                        failRun("Position changed during recovery; stopped for resynchronization");return@execute
                    }
                    if(detour==null){failRun("No safe alternate with a verified onward route; recovery stopped");return@execute}
                    val steps=detour.steps()+original.drop(1)
                    val live=npcSnapshot()
                    if(!EtherwarpRouteGuard.validate(steps,live,r)){failRun("Recovery terrain changed before use");return@execute}
                    recoveryTried.add(detour.via());recoveryReturnStep=detour.steps().size
                    route=EtherwarpPathSearch.Route(EtherwarpPathSearch.Status.ROUTE_FOUND_UNVERIFIED,steps,
                        "Bounded two-leg recovery; both ray witnesses validated; server acceptance unverified",0,0,live.revision)
                    snapshot=live;routeGuard=EtherwarpRouteGuard(live,steps);rules=r;source=start;step=0;runPreparedAim=null
                    runController.start(steps.size,0,nowMillis())
                    status="RECOVERING · alternate ${recoveryTried.size}/10, then original block"
                    message(status)
                }
            } catch(error:Exception) {
                mc.execute {if(running&&generation==token&&recoverySerial==serial)failRun("Recovery failed: ${error.message ?: error.javaClass.simpleName}")}
            }
        }
        return true
    }
    private fun tickRun(current: EtherwarpPathSearch.Route) {
        val player = mc.player ?: return failRun("Disconnected; run stopped")
        if (mc.gui.screen() != null) return failRun("Screen opened; run stopped")
        val held = runItem ?: return failRun("Held item unavailable; run stopped")
        val actualIdentity=itemIdentity(player.mainHandItem)
        val itemRejection=EtherwarpItemGuard.rejection(runSlot,player.inventory.selectedSlot,runIdentity,actualIdentity)
        if(itemRejection!=null) {
            com.github.noamm9.NoammAddons.logger.warn("[Crits Etherwarp] Item guard: $itemRejection; expectedSlot=$runSlot actualSlot=${player.inventory.selectedSlot} expected=$runIdentity actual=$actualIdentity")
            return failRun("$itemRejection; run stopped")
        }
        if(!metadataRefreshLogged && !ItemStack.isSameItemSameComponents(player.mainHandItem,held)) {
            metadataRefreshLogged=true
            com.github.noamm9.NoammAddons.logger.info("[Crits Etherwarp] Continuing after item component refresh: slot, item identity and Etherwarp range unchanged")
        }
        if (!player.isAlive || player.isPassenger) return failRun("Player cannot teleport; run stopped")
        if (player.pose != Pose.STANDING && player.pose != Pose.CROUCHING)
            return failRun("Unsupported player pose; run stopped")
        val input = player.lastSentInput
        if (input.forward() || input.backward() || input.left() || input.right() || input.jump())
            return failRun("Movement input detected; run stopped")
        if(recoveryBusy)return
        if (EtherwarpSpeculativeRunner.active) {
            if (ZeroPingCamera.enabled) return failRun("ZeroPingCamera enabled during speculative execution; stopped")
            try {
                EtherwarpSpeculativeRunner.tick(nowMillis())
                if(EtherwarpSpeculativeRunner.pauseRequested&&EtherwarpSpeculativeRunner.queue.pending()==0) {
                    step=EtherwarpSpeculativeRunner.queue.confirmed()
                    stopRun(false);replanUnsentAim=true;status="Paused at confirmed batch landing for nearby threats";return
                }
                status = "PREDICTED ${EtherwarpSpeculativeRunner.queue.next()}/${current.steps().size} · CONFIRMED ${EtherwarpSpeculativeRunner.queue.confirmed()}"
            } catch (error: Exception) {
                if(automaticRun&&EtherwarpSpeculativeRunner.queue.failure().startsWith("Prediction confirmation timed out")) {
                    rejectedChainConnection=mc.connection?.connection
                    val confirmed=EtherwarpSpeculativeRunner.queue.confirmed()
                    EtherwarpSpeculativeRunner.stop();step=confirmed;runPreparedAim=null
                    runController.start(current.steps().size,step,nowMillis())
                    status="Rechecking remaining route from actual server position"
                    com.github.noamm9.NoammAddons.logger.info("[Crits Etherwarp] Predictive batch rejected after $confirmed confirmed hops; switching this connection to post-ack chaining from ${player.position()}")
                } else failRun("Speculative run stopped: ${error.message}")
            }
            return
        }
        when (runController.poll(nowMillis())) {
            EtherwarpRunController.Action.FAILED -> {
                if(runController.reason().startsWith("No server landing confirmation")&&beginDetour(current))return
                com.github.noamm9.NoammAddons.logger.warn("[Crits Etherwarp] Run failed at step ${step + 1}: ${runController.reason()}; actual=${player.position()} expected=${current.steps().getOrNull(step)?.landing()}")
                return failRun(if(recoveryTried.size>=EtherwarpDetourPlanner.MAX_ATTEMPTS)"Recovery exhausted ten different alternate blocks; stopped" else runController.reason())
            }
            EtherwarpRunController.Action.FINISHED -> {
                step = current.steps().size
                stopRun(false,"Automatic route complete (server confirmed)"); currentAim = null; status = "Automatic route complete (server confirmed)"; message(status)
            }
            EtherwarpRunController.Action.ADVANCE -> {
                step=runController.step();currentAim=null
                if(recoveryReturnStep>0&&step>=recoveryReturnStep){recoveryOriginal=null;recoveryTried.clear();recoveryReturnStep=0}
                if(pauseAfterLanding){stopRun(false);replanUnsentAim=true;status="Paused at confirmed landing for nearby threats";return}
                tickRun(current)
            }
            EtherwarpRunController.Action.WAIT -> { status = "RUNNING · waiting for server / cooldown" }
            EtherwarpRunController.Action.PREPARE, EtherwarpRunController.Action.SEND -> {
                val preparing = runController.poll(nowMillis()) == EtherwarpRunController.Action.PREPARE
                if(!preparing) {
                    val pacing=EtherwarpPacketSender.pacingWaitMillis()
                    if(pacing>0){status="RUNNING · pacing Etherwarps ($pacing ms)";return}
                }
                step = runController.step()
                val instruction = current.steps().getOrNull(step) ?: return failRun("Route exhausted")
                val itemRange = EtherwarpHelper.getEtherwarpDistance(player.mainHandItem) ?: return failRun("No Etherwarp item")
                val sneak = player.mainHandItem.skyblockId != "ETHERWARP_CONDUIT"
                // Upstream zero-ping predicts from local key state; do not let it misclassify a packet-only sneak.
                if (sneak && ZeroPingCamera.enabled && !mc.options.keyShift.isDown)
                    return failRun("Disable NoammAddons ZeroPingCamera or hold sneak: its zero-ping predictor uses local sneak state.")
                val r = rules ?: return failRun("Route rules missing")
                val eyeHeight = if (sneak) player.getEyeHeight(Pose.CROUCHING).toDouble() else player.eyeHeight.toDouble()
                val packetRules = EtherwarpRules(min(r.range(), itemRange), r.includeHalfBlocks(), r.shapeTargeting(), r.surfaceLanding(),
                    eyeHeight, r.playerWidth(), r.playerHeight(), r.visibilityBudget())
                val eye = packetRules.eyeAt(player.position().core())
                val world = snapshot ?: return failRun("World snapshot missing")
                if (routeGuard?.changed(npcSnapshot()) == true) { status = "Refreshing route terrain"; return }
                val previousAim=if(preparing)instruction else runPreparedAim ?: return failRun("Prepared aim missing")
                if(!preparing)EtherwarpPreparationMotion.rejection(previousAim.sourceEye(),eye)?.let {
                    com.github.noamm9.NoammAddons.logger.warn("[Crits Etherwarp] Preparation motion rejected: preparedEye=${previousAim.sourceEye()} actualEye=$eye; $it")
                    return failRun(it)
                }
                // Keep the original witness direction; recomputing an angle to a boundary hit can miss by float rounding.
                // After budget waits/server settling, reacquire from the current eye and use this SAME result for sending.
                val freshAim=targeting.revalidateAim(player.position().core(),previousAim,world,packetRules) { false }.aim()
                    ?: return failRun("Next target not selectable from the actual sneak eye; replanning required before use.",replanBeforeUse=true)
                if(com.github.noamm9.untitled.etherwarp.EtherwarpNpcLandings.blocked(freshAim.landing().mc()))
                    return failRun("Mort occupies the next landing; recalculate around the NPC",replanBeforeUse=true)
                val rotation=freshAim.rotation()
                val hit=targeting.trace(eye,rotation.direction(),world,packetRules)
                if (!com.github.noamm9.untitled.etherwarp.PacketTeleportGuard.canTeleport(rotation.yaw(), rotation.pitch())) {
                    val selected=com.github.noamm9.utils.PlayerUtils.getSelectionBlock()
                    val selectedState=selected?.let {mc.level?.getBlockState(it)}
                    val mana=com.github.noamm9.utils.ActionBarParser.currentMana+com.github.noamm9.utils.ActionBarParser.overflowMana
                    val maxMana=com.github.noamm9.utils.ActionBarParser.maxMana
                    val roomName=com.github.noamm9.utils.dungeons.map.utils.ScanUtils.currentRoom?.data?.name
                    com.github.noamm9.NoammAddons.logger.warn("[Crits Etherwarp] Upstream precondition rejected before send: passenger=${player.isPassenger} room=$roomName mana=$mana maxMana=$maxMana belowUpstreamMana=${mana<maxMana*.1} cameraSelection=$selected selectedState=$selectedState cameraInteractable=${selectedState?.block in TeleportUtils.INTERACTABLE_BLOCKS} packetYaw=${rotation.yaw()} packetPitch=${rotation.pitch()} target=${instruction.target()} position=${player.position()} screen=${mc.gui.screen()?.title?.string}; if passenger/mana/room/camera checks pass, inspect upstream NPC ray guard")
                    return failRun("Upstream teleport preconditions rejected the step; run stopped")
                }
                val liveLevel = mc.level ?: return failRun("World unavailable")
                val rayLength = eye.distance(hit.point())
                for (sample in 0..ceil(rayLength * 2).toInt()) {
                    val p = eye.add(rotation.direction().scale(min(rayLength, sample / 2.0)))
                    val block = Block.at(p)
                    if (!liveLevel.hasChunk(block.x() shr 4, block.z() shr 4))
                        return failRun("Next hop crosses currently unloaded terrain; move closer before running.")
                }
                if (preparing) {
                    val cost=EtherwarpPacketSender.preparationCost(rotation,sneak)
                    if(cost>0&&!EtherwarpPacketDiagnostics.allowAction("etherwarp prepare",cost,urgent=automaticRun)){status="RUNNING · waiting for shared packet budget";return}
                    currentAim = freshAim
                    runPreparedAim = currentAim
                    try { EtherwarpPacketSender.prepare(rotation, sneak) }
                    catch (error: Exception) { return failRun("Packet preparation failed: ${error.message}") }
                    runController.prepared(nowMillis())
                    status = "RUNNING · preparing sneak / aim"
                    if (runController.poll(nowMillis()) == EtherwarpRunController.Action.SEND) tickRun(current)
                } else {
                    if(!ZeroPingCamera.enabled) {
                        val upstreamFeet=EtherwarpRules.upstreamFeetForEye(eye, player.eyeHeight.toDouble())
                        val live=EtherwarpHelper.getEtherPos(upstreamFeet.mc(),rotation.direction().mc(),packetRules.range())
                        val livePos=live.pos
                        if(!live.succeeded||livePos==null||livePos.x!=instruction.target().x()||livePos.y!=instruction.target().y()||livePos.z!=instruction.target().z()) {
                            com.github.noamm9.NoammAddons.logger.warn("[Crits Etherwarp] Live upstream target rejected before use: expected=${instruction.target()} actual=$livePos valid=${live.succeeded}")
                            // Changing only the final destination would reuse this stale intermediate hop.
                            val affected=listOfNotNull(livePos?.immutable(),BlockPos(instruction.target().x(),instruction.target().y(),instruction.target().z()),player.blockPosition())
                            affected.forEach {terrain.changed(it)}
                            affected.forEach {terrain.request(liveLevel,it,1,1)}
                            return failRun("Live doorway/landing geometry rejected the next hop; refreshing affected terrain before replanning",replanBeforeUse=true)
                        }
                    }
                    val refreshCost=EtherwarpPacketSender.preparationCost(rotation,sneak)
                    if(!EtherwarpPacketDiagnostics.allowAction("etherwarp use",1+refreshCost,urgent=automaticRun)){status="RUNNING · waiting for shared packet budget";return}
                    try { EtherwarpPacketSender.prepare(rotation,sneak) }
                    catch(error:Exception){return failRun("Packet aim refresh failed: ${error.message}")}
                    if(rotation!=previousAim.rotation())com.github.noamm9.NoammAddons.logger.info("[Crits Etherwarp] Refreshed unsent aim at step ${step+1}; eyeShift=${previousAim.sourceEye().distance(eye)}")
                    currentAim=freshAim;runPreparedAim=freshAim
                    runController.sent(instruction.landing(), nowMillis())
                    sentFeet=player.position().core()
                    try {
                        val sequence = EtherwarpPacketSender.use()
                        com.github.noamm9.NoammAddons.logger.info("[Crits Etherwarp] Use sent step=${step + 1} target=${instruction.target()} eye=$eye modeledEyeHeight=$eyeHeight localCrouching=${player.isCrouching} yaw=${rotation.yaw()} pitch=${rotation.pitch()} sneak=$sneak sequence=$sequence expected=${instruction.landing()}")
                    } catch (error: Exception) { return failRun("Packet send failed: ${error.message}") }
                    status = "RUNNING · awaiting server landing ${step + 1}/${current.steps().size}"
                }
            }
        }
    }

    private fun stamp(): List<Any> = listOf(maxRange.value, includeHalf.value, shapeTargeting.value, surfaceLanding.value,
        horizontalRadius.value, verticalRadius.value, searchBudget.value, nodeBudget.value, visibilityBudget.value)

    fun setTarget(pos: BlockPos, notify: Boolean = true) {
        if(DungeonBloodCamp.running()&&!DungeonBloodCamp.plannerAccess)DungeonBloodCamp.stop("Etherwarp target changed manually",false)
        if (!enabled) return message("Enable Etherwarp Path Finder in /na first.")
        val level = mc.level ?: return message("Enter a world first.")
        if (pos.y < level.minY || pos.y > level.maxY) return message("Target outside world height: ${pos.y}.")
        val loaded = level.hasChunk(pos.x shr 4, pos.z shr 4)
        val state = if (loaded) level.getBlockState(pos) else null
        if (state != null && state.getCollisionShape(level, pos).isEmpty) {
            return message("Target not changed: ${pos.x}, ${pos.y}, ${pos.z} is $state and has no landing surface. Select the solid block beneath your desired feet position; for feet at Y=${pos.y}, the full support block is usually Y=${pos.y - 1}.")
        }
        clear(false)
        target = Block(pos.x, pos.y, pos.z)
        terrain.request(level, pos, 1)
        status = "Target: ${pos.x}, ${pos.y}, ${pos.z}"
        if (notify) message("$status. Use /crit etherwarp calculate.")
    }

    fun calculate(skipMappingWait: Boolean = false, forPacketRun:Boolean = false, requestStartNanos:Long=System.nanoTime()) {
        DungeonBloodClear.timingRouteStarted()
        if(com.github.noamm9.untitled.autoclear.DungeonRoomLoadouts.busy())return message("Wait for the doorway loadout switch to finish.")
        if(DungeonStartOpener.running())return message("Wait for the dungeon opener or /crit opener cancel.")
        if (!enabled) return message("Enable Etherwarp Path Finder in /na first.")
        val goal = target ?: return message("Select a target first: /crit etherwarp target [x y z]")
        val player = mc.player ?: return message("Enter a world first.")
        val level = mc.level ?: return
        val itemRange = EtherwarpHelper.getEtherwarpDistance(player.mainHandItem)
            ?: return message("Hold an Etherwarp-capable item so its actual range can be read.")
        clear(false)
        packetPlan=forPacketRun
        requestedAt=requestStartNanos
        source = player.position().core()
        previousPosition = source
        configStamp = stamp()
        capturedLocalEye = player.eyeHeight.toDouble()
        modeledSneakEye = player.mainHandItem.skyblockId != "ETHERWARP_CONDUIT"
        val planningEye = if (modeledSneakEye)
            player.getEyeHeight(Pose.CROUCHING).toDouble() else capturedLocalEye
        rules = EtherwarpRules(min(maxRange.value.toDouble(), itemRange).coerceAtMost(61.0), includeHalf.value,
            shapeTargeting.value, surfaceLanding.value, planningEye, player.bbWidth.toDouble(),
            player.bbHeight.toDouble(), visibilityBudget.value).let {if(forPacketRun)it.forExecution()else it}
        terrain.request(level, player.blockPosition(), (horizontalRadius.value / 16).coerceAtLeast(1), (verticalRadius.value / 16).coerceAtLeast(1))
        terrain.request(level, BlockPos(goal.x(), goal.y(), goal.z()), 1)
        terrain.prioritize(listOf(Block.at(source),goal,goal.above(2)).flatMap { point ->
            val section=EtherwarpWorldSnapshot.sectionKey(point)
            (-1..1).map { dy -> Block(section.x(),section.y()+dy,section.z()) }
        })
        val known = npcSnapshot()
        if (!known.get(goal).known() || !known.get(goal.above(2)).known() || !known.get(Block.at(source)).known()) {
            pendingCalculate = true
            mappingDeadline = nowMillis() + 15000
            status = "MAPPING loaded terrain; unknown rooms must be visited first"
            message(status)
            return
        }
        snapshot = known
        searchRevision = terrain.cache.revision()
        startSearch()
    }
    private fun tick() {
        val player = mc.player ?: run { if (snapshot != null || route != null || pendingCalculate) invalidate("Disconnected"); terrain.reset(); return }
        val level = mc.level ?: return
        terrain.tick(level, player.blockPosition(), (horizontalRadius.value / 16).coerceAtLeast(1), (verticalRadius.value / 16).coerceAtLeast(1))
        if ((route != null || snapshot != null) && searchRevision != terrain.cache.revision()) {
            val latest = npcSnapshot()
            if (routeGuard?.changed(latest) == true) {
                validateRemainingTerrain(latest)
                return
            }
            searchRevision = terrain.cache.revision()
            return
        }
        if (pendingCalculate) {

            val goal = target
            val known = npcSnapshot()
            if (goal != null && known.get(goal).known() && known.get(goal.above(2)).known() && known.get(Block.at(player.position().core())).known()) {
                pendingCalculate = false
                calculate(true,packetPlan,requestedAt)
            } else if (nowMillis() >= mappingDeadline) {
                pendingCalculate = false
                status = "UNKNOWN TERRAIN: destination/source not recorded. Visit the area with this feature enabled, then retry."
                message(status)
            }
            return
        }
        if (rules != null && configStamp != stamp()) { invalidate("Settings changed; recalculate"); return }
        val activeRules = rules
        val poseInvalid = activeRules?.rejectsLocalPose(player.eyeHeight.toDouble(),capturedLocalEye,packetPlan||modeledSneakEye,
            running || searchActive || pendingCalculate,player.pose==Pose.STANDING || player.pose==Pose.CROUCHING)==true
        if (activeRules != null && poseInvalid) { invalidate("Player pose changed; recalculate"); return }
        val current = route ?: return
        if (validationBusy) return
        val position = player.position().core()
        if (running) { tickRun(current); previousPosition = position; return }
        if (step >= current.steps().size) { previousPosition = position; return }
        val next = current.steps()[step]
        val last = previousPosition
        if (autoProgress.value) {
            when (EtherwarpRouteProgression.classify(last, position, next.landing())) {
                EtherwarpRouteProgression.Movement.ARRIVED -> {
                step++
                if (step == current.steps().size) { currentAim = null; status = "Complete · ${current.status()}"; message("Route complete.") }
                }
                EtherwarpRouteProgression.Movement.DEVIATED -> { invalidate("DEVIATED: /crit etherwarp recalculate"); return }
                else -> Unit
            }
        }
        previousPosition = position
        if (step >= current.steps().size) return
        val instruction = current.steps()[step]
        val world = snapshot ?: return
        val r = rules ?: return
        // Guidance must use the SAME modeled crouch eye and witness as planning/execution.
        // Re-aiming a boundary hit from the standing camera can change the selected block.
        val aim = targeting.revalidateAim(position,instruction,world,r) { false }.aim()
        if (aim==null) {
            currentAim = null
            status = "Aim obstructed/unloaded; recalculate"
        } else {
            currentAim = aim
            status = "UNVERIFIED · Ready (bounded / possibly partial world)"
        }
    }

    private fun startSearch() {
        val start = source ?: return
        val goal = target ?: return
        val r = rules ?: return
        val destinationDescription = "recorded client terrain"
        val immutable = com.github.noamm9.untitled.etherwarp.EtherwarpNpcLandings.apply(snapshot ?: return)
        snapshot = immutable
        val token = generation
        val cancellation = cancelled
        val budget = searchBudget.value.toLong()
        val dungeonMode=LocationUtils.inDungeon
        val nodes = nodeBudget.value
        val requestStarted=requestedAt
        val connectivityScores=RoomConnectivity.priorities(r)
        val dungeonLayout=if(LocationUtils.inDungeon) com.github.noamm9.untitled.etherwarp.EtherwarpDungeonGraph.capture()
            else EtherwarpPortalPlanner.Layout(emptyList(),emptyList())
        status = if(dungeonLayout.rooms().isNotEmpty()) "CALCULATING · Room waypoints" else "CALCULATING · BFS"
        searchActive=true
        worker.execute {
            try {
                val goalLanding = EtherwarpLandingValidator().validate(goal, immutable, r)
                val goalFeet = goalLanding.feet()
                var lastProgressUpdate = 0L
                // Copy NoammAddons map hints on the client thread; the worker receives only Vec values.
                val searchStarted = System.nanoTime()
                val bounded=if(dungeonMode && goalLanding.valid()) EtherwarpDungeonSearch.search(start,goal,immutable,r,dungeonLayout,
                    connectivityScores,budget,nodes) { cancellation.get() } else null
                val graph=if(!dungeonMode) EtherwarpRayGraph(immutable,r,goal,emptyList(),256).prioritize(connectivityScores) else null
                val result=if(!goalLanding.valid()) EtherwarpPathSearch.Route(
                    EtherwarpPathSearch.Status.SEARCH_INCOMPLETE,emptyList(),
                    "Destination ${goal.x()}, ${goal.y()}, ${goal.z()} ($destinationDescription): ${goalLanding.rejection()}",0,0,token)
                else bounded?.route() ?: EtherwarpPathSearch().search(start,goal,goalFeet,graph!!,token,minOf(budget,600),nodes,
                    {cancellation.get()}) { progress ->
                    if(System.nanoTime()-lastProgressUpdate>100_000_000) {
                        lastProgressUpdate=System.nanoTime()
                        mc.execute {if(generation==token)status="CALCULATING · ${progress.expanded()} expanded / ${graph.totalRays()} rays"}
                    }
                }
                val quick=bounded?.quick();val refined=bounded?.refined()
                if(dungeonMode&&result.steps().isEmpty()&&result.status()==EtherwarpPathSearch.Status.SEARCH_INCOMPLETE&&!cancellation.get())
                    com.github.noamm9.untitled.dev.DeveloperSearchCapture.capture(start,goal,immutable,r,dungeonLayout,connectivityScores,result.detail())
                com.github.noamm9.NoammAddons.logger.info("[Crits Etherwarp] Search finished: ${(System.nanoTime()-searchStarted)/1_000_000} ms, ${result.rays()} rays, ${result.expanded()} expanded, ${result.status()}; stage=${bounded?.stage() ?: "local-sampled"}, quick=${quick?.outcome() ?: "none"}/${quick?.waypoints() ?: 0} waypoints, refine=${refined?.outcome() ?: "none"}/${refined?.waypoints() ?: 0} waypoints, requestElapsed=${(System.nanoTime()-requestStarted)/1_000_000}ms; reason=${result.detail()}")
                mc.execute {
                    if (generation != token || !enabled || cancellation.get()) return@execute
                    if ((mc.player?.position()?.core()?.distance(start) ?: Double.MAX_VALUE) > .5) {
                        invalidate("Player moved during calculation; recalculate"); return@execute
                    }
                    val latest = npcSnapshot()
                    val guard = EtherwarpRouteGuard(immutable, result.steps())
                    if (guard.changed(latest) && result.steps().isNotEmpty()) {
                        status = "VALIDATING changed route sections"
                        worker.execute {
                            val valid = EtherwarpRouteGuard.validate(result.steps(), latest, r)
                            val checked = EtherwarpRouteGuard(latest, result.steps())
                            mc.execute {
                                if (generation != token || !enabled || cancellation.get()) return@execute
                                if (!valid || checked.changed(npcSnapshot())) {
                                    invalidate("Route geometry changed during calculation; refresh terrain and recalculate.")
                                } else acceptResult(result, latest)
                            }
                        }
                    } else acceptResult(result, latest)
                }
            } catch (error: Exception) {
                if(!cancellation.get())com.github.noamm9.NoammAddons.logger.error("[Crits Etherwarp] Search exception generation=$token source=$start target=$goal",error)
                val detail=error.message?.takeIf {it.isNotBlank()} ?: error.javaClass.simpleName
                mc.execute { if (generation == token) invalidate("Search failed: $detail") }
            }
        }
    }

    private fun acceptResult(result: EtherwarpPathSearch.Route, acceptedWorld: EtherwarpWorldSnapshot) {
        searchActive=false
        if (source?.let { mc.player?.position()?.core()?.distance(it) }?.let { it > .5 } != false) {
            invalidate("Player moved during route validation; recalculate")
            return
        }
        snapshot = acceptedWorld
        routeGuard = EtherwarpRouteGuard(acceptedWorld, result.steps())
        searchRevision = terrain.cache.revision()
        route = result
        currentAim = result.steps().firstOrNull()
        status = EtherwarpReport.status(result)
        message(status)
        if (debug.value) printRoute()
    }

    private fun validateRemainingTerrain(latest: EtherwarpWorldSnapshot) {
        if (validationBusy) return
        val current = route ?: return
        val originalWorld = snapshot ?: return
        val r = rules ?: return
        val remaining = current.steps().drop(step)
        val guard = EtherwarpRouteGuard(originalWorld, remaining)
        if (!guard.changed(latest)) {
            routeGuard = guard
            searchRevision = terrain.cache.revision()
            terrainWaitStarted = 0
            return
        }
        if (terrainWaitStarted == 0L) terrainWaitStarted = nowMillis()
        val missing = guard.missingSections(latest)
        if (missing.isNotEmpty()) {
            terrain.prioritize(missing)
            status = "Refreshing route sections; execution paused"
            if (nowMillis() - terrainWaitStarted > 5000)
                invalidate("Required route terrain is unavailable; stopped. Let it load and recalculate.")
            return
        }
        val token = generation
        val validationStep = step
        validationBusy = true
        status = "Checking updated route geometry"
        worker.execute {
            val valid = EtherwarpRouteGuard.validate(remaining, latest, r)
            val checked = EtherwarpRouteGuard(latest, remaining)
            mc.execute {
                if (token != generation) return@execute
                validationBusy = false
                if (validationStep != step || checked.changed(npcSnapshot())) return@execute
                if (!valid) {
                    invalidate("A route ray or landing is now blocked; stopped. Recalculate.")
                } else {
                    snapshot = latest
                    routeGuard = checked
                    searchRevision = terrain.cache.revision()
                    terrainWaitStarted = 0
                    status = "Updated terrain checked; route remains valid"
                }
            }
        }
    }

    fun printRoute() {
        val current = route ?: return message(status)
        EtherwarpReport.route(current, ::message)
    }

    fun printMap() {
        message(EtherwarpReport.map(npcSnapshot(), target, terrain.cache.size(), terrain.pendingCount))
    }

    fun clear(notify: Boolean = true) {
        searchActive=false
        packetPlan=false
        modeledSneakEye=false
        validationBusy = false
        terrainWaitStarted = 0L
        pendingCalculate = false
        stopRun(false)
        cancelled.set(true)
        cancelled = AtomicBoolean(false)
        generation++
        snapshot = null
        routeGuard = null
        route = null; currentAim = null; rules = null
        source = null; previousPosition = null; configStamp = null; step = 0
        status = "Route cleared"
        if (notify) message(status)
    }

    private fun invalidate(reason: String) { clear(false); status = reason; message(reason) }
    private fun message(text: String) = ChatUtils.modMessage("[Crits Etherwarp] $text")
}




