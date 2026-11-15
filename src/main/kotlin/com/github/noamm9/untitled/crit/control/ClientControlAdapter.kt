package com.github.noamm9.untitled.crit.control

import net.minecraft.client.Minecraft
import com.github.noamm9.utils.location.LocationUtils
import com.github.noamm9.utils.dungeons.DungeonListener
import com.github.noamm9.ui.notification.NotificationManager
import com.github.noamm9.untitled.mixins.ActionUtilsAccessor
import com.github.noamm9.utils.dungeons.map.utils.ScanUtils
import com.github.noamm9.untitled.features.impl.critaddons.DungeonMapScreen
import com.github.noamm9.untitled.crit.movement.*
import com.github.noamm9.NoammAddons
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest
import java.util.HexFormat
import java.util.concurrent.CompletableFuture

/** Raw observations are marshalled; no native input callback touches world or networking. */
object ClientControlAdapter {
    val coordinator = SessionCoordinator()
    val lifecycle = LifecycleAdapter(coordinator)
    private val tickListeners = mutableSetOf<() -> Unit>()
    private val input = ManualInputState()
    private val keyboardInput = SessionKeyboardInput(input, coordinator)
    private var tick = 0L
    private var travelSequence = 0L
    private var mapInputSequence = 0L
    private var escapeDiagnosticCount = 0
    private var stopDiagnosticCount = 0
    private val travelTasks = linkedMapOf<String, TravelTask>()
    private var loadoutObservation: Pair<BootstrapContext, String>? = null
    @Volatile private var dependencySha256: String? = null
    @Volatile private var dependencyHashStarted = false
    fun initialize() {
        if (dependencyHashStarted) return
        dependencyHashStarted = true
        // Only dependency file bytes are read here; all world/server/request reads remain client-thread.
        val source = NoammAddons::class.java.protectionDomain?.codeSource?.location
        CompletableFuture.runAsync {
            dependencySha256 = runCatching {
                if (source?.protocol != "file") return@runCatching null
                val path = Path.of(source.toURI())
                if (!Files.isRegularFile(path)) return@runCatching null
                val digest = MessageDigest.getInstance("SHA-256")
                Files.newInputStream(path).use { input ->
                    val buffer = ByteArray(65536)
                    while (true) {
                        val size = input.read(buffer)
                        if (size < 0) break
                        digest.update(buffer, 0, size)
                    }
                }
                HexFormat.of().formatHex(digest.digest())
            }.getOrNull()
        }
    }
    private fun observe(action: () -> Unit) {
        val mc = Minecraft.getInstance()
        if (mc.isSameThread) action() else mc.execute(action)
    }
    @JvmStatic fun key(window: Long, code: Int, action: Int) {
        // Capture only Escape's class/method call path at the original boundary, before marshalling.
        val origin = if (code == 256 && action == 1) Thread.currentThread().stackTrace.drop(2).take(8)
            .joinToString("<-") { "${it.className}.${it.methodName}" } else null
        observe {
            val mc = Minecraft.getInstance()
            val windowMatches = window == mc.window.handle()
            val before = coordinator.state
            // Capture the actual screen before vanilla handles Escape and dismisses it.
            val guiOpen = mc.gui.screen() != null
            val routeRunning = coordinator.hasActiveRouteWork()
            val result = keyboardInput.observe(windowMatches, code, action, guiOpen)
            if (result.escapePress) clearTravelInspection()
            if (result.accepted) updateManual()
            if (origin != null && escapeDiagnosticCount < 64) {
                escapeDiagnosticCount++
                NoammAddons.logger.info("Crit escape input serial=$escapeDiagnosticCount action=$action " +
                    "windowMatch=$windowMatches accepted=${result.accepted} emergencyPress=${result.escapePress} " +
                    "guiOpen=$guiOpen routeRunning=$routeRunning guiClosePress=${result.guiClosePress} " +
                    "epoch=${before.runEpoch} beforeGeneration=${before.executionGeneration} " +
                    "afterGeneration=${coordinator.state.executionGeneration} beforeStopped=${before.stoppedRunEpoch} " +
                    "afterStopped=${coordinator.state.stoppedRunEpoch} focused=${mc.isWindowActive} " +
                    "screen=${mc.gui.screen()?.javaClass?.name ?: "none"} origin=$origin")
            }
            if (result.stoppedTransition) logStop("RAW_ESCAPE", before)
        }
    }
    private fun logStop(source: String, before: SessionState) {
        if (stopDiagnosticCount >= 64) return
        stopDiagnosticCount++
        NoammAddons.logger.info("Crit run stop source=$source epoch=${before.runEpoch} " +
            "beforeGeneration=${before.executionGeneration} afterGeneration=${coordinator.state.executionGeneration} " +
            "stoppedEpoch=${coordinator.state.stoppedRunEpoch} priorActive=${before.activeTaskId != null} " +
            "priorQueued=${before.pendingTaskIds.size} screen=${Minecraft.getInstance().gui.screen()?.javaClass?.name ?: "none"}")
    }
    @JvmStatic fun button(code: Int, action: Int) = observe {
        input.button(code, action)
        updateManual()
        if (code == 0 && action == 1 && Minecraft.getInstance().gui.screen() is DungeonMapScreen) {
            mapInputSequence++
            // Developer observation only. A missing matching screen decision identifies upstream delivery loss.
            if (mapInputSequence <= 64) NoammAddons.logger.info(
                "Crit map input boundary=native serial=$mapInputSequence epoch=${coordinator.state.runEpoch} " +
                    "generation=${coordinator.state.executionGeneration} pauses=${coordinator.state.pauseReasons}")
        }
    }
    /** Correlates bounded native/screen diagnostics; never grants an effect token. */
    fun mapInputSerial(): Long {
        check(Minecraft.getInstance().isSameThread)
        return mapInputSequence
    }
    @JvmStatic fun motion() = observe { input.motion(tick); updateManual() }
    @JvmStatic fun focus(active: Boolean) = observe { input.focus(active); updateManual() }
    private fun updateManual() { coordinator.state.runEpoch?.let { coordinator.pause(it, PauseReason.MANUAL, input.paused(tick)) } }
    fun addTickListener(listener: () -> Unit) { tickListeners.add(listener) }
    fun removeTickListener(listener: () -> Unit) { tickListeners.remove(listener) }
    /** Map dispatch carries its rendered epoch/generation so stale UI cannot create work. */
    fun enqueueTravel(room: TravelRoom, epoch: Long, generation: Long): TravelEnqueueResult {
        check(Minecraft.getInstance().isSameThread)
        refreshFacts()
        val state = coordinator.state
        if (state.runEpoch != epoch || state.executionGeneration != generation || state.stoppedRunEpoch == epoch)
            return TravelEnqueueResult(false)
        val request = TravelRequest("travel-${++travelSequence}", room, epoch, generation)
        val task = TravelTask(request)
        if (!coordinator.enqueue(epoch, task)) return TravelEnqueueResult(false)
        travelTasks[request.requestId] = task
        inspectTravel()
        val position = coordinator.state.pendingTaskIds.indexOf(request.requestId).let { if (it < 0) 0 else it + 1 }
        return TravelEnqueueResult(true, position, request.requestId)
    }
    fun travelStatus(): TravelStatusSnapshot? {
        val status = coordinator.state.activeTaskId?.let { travelTasks[it]?.snapshot } ?: return null
        val observed = loadoutObservation ?: return status
        if (observed.first != currentBootstrapContext()) { loadoutObservation = null; return status }
        val reason = observed.second
        return status.copy(gates = status.gates.copy(loadoutAcknowledgement = CapabilityEvidence.unknown(reason)),
            missingInputs = status.missingInputs.filterNot { it == status.gates.loadoutAcknowledgement.reason } + reason)
    }
    /** Adds an UNKNOWN diagnostic only. A manual trace cannot promote capability/application. */
    fun publishLoadoutObservation(origin: BootstrapContext, detail: String) {
        check(Minecraft.getInstance().isSameThread)
        require(detail.isNotBlank() && detail.length <= 1024)
        if (origin != bootstrapContext()) return
        loadoutObservation = origin to detail
    }
    /** GUI/manual pauses allow observation only; this identity never grants selection or combat. */
    fun bootstrapContext(): BootstrapContext? {
        val mc = Minecraft.getInstance()
        check(mc.isSameThread)
        refreshFacts()
        return currentBootstrapContext()
    }
    private fun currentBootstrapContext(): BootstrapContext? {
        val mc = Minecraft.getInstance()
        check(mc.isSameThread)
        val state = coordinator.state
        val epoch = state.runEpoch ?: return null
        if (state.stoppedRunEpoch == epoch) return null
        val task = travelTasks[state.activeTaskId] ?: return null
        if (task.request.epoch != epoch) return null
        val artifact = dependencySha256 ?: return null
        val server = mc.currentServer?.ip?.takeIf { it.isNotBlank() } ?: return null
        return BootstrapContext(epoch, state.executionGeneration, task.request.requestId, artifact, server)
    }
    private fun inspectTravel() {
        pruneTravel()
        val observation = captureTravelObservation() ?: return
        // Read-only inspection may proceed under a GUI; no actor or world mutation is called here.
        travelTasks.values.forEach { task -> task.inspect(observation, TravelGateSnapshot(context = null)) }
    }
    private fun pruneTravel() {
        val state = coordinator.state
        val retained = state.pendingTaskIds.toSet() + listOfNotNull(state.activeTaskId)
        travelTasks.keys.retainAll(retained)
        if (loadoutObservation?.first?.requestId !in retained) loadoutObservation = null
    }
    private fun clearTravelInspection() { travelTasks.clear(); loadoutObservation = null }
    fun select(selection: String?) { coordinator.select(selection); pruneTravel() }
    @JvmStatic fun worldChanging() {
        lifecycle.observe(false, false, false, false, null)
        clearTravelInspection()
        closeMap()
    }
    private fun closeMap() {
        val mc = Minecraft.getInstance()
        if (mc.gui.screen() is DungeonMapScreen) mc.gui.setScreen(null)
    }
    fun fatal(reason: String, correction: String) {
        val before = coordinator.state
        before.runEpoch?.let(coordinator::fatalStop)
        if (before.runEpoch != null && before.stoppedRunEpoch != before.runEpoch &&
            coordinator.state.stoppedRunEpoch == before.runEpoch) logStop("FATAL", before)
        clearTravelInspection()
        NotificationManager.push("Crit Addons stopped", "$reason. $correction. Current work was cleared.", 5000)
    }
    private fun refreshFacts() {
        val mc = Minecraft.getInstance()
        lifecycle.observe(mc.level != null && mc.connection != null, LocationUtils.inDungeon,
            LocationUtils.inBoss, DungeonListener.dungeonEnded, DungeonListener.dungeonStartTime?.real)
        if (lifecycle.terminated) { clearTravelInspection(); closeMap() }
        input.focus(mc.isWindowActive)
        updateManual()
        coordinator.state.runEpoch?.let {
            coordinator.pause(it, PauseReason.GUI, mc.gui.screen() != null)
            coordinator.pause(it, PauseReason.DEATH, mc.player?.isDeadOrDying != false || DungeonListener.thePlayer?.isDead == true)
        }
    }
    fun externalBusy(): Boolean = synchronized(ActionUtilsAccessor.critLock()) {
        ExternalActionState(ActionUtilsAccessor.critQueue().isNotEmpty(), ActionUtilsAccessor.critRunning(), ActionUtilsAccessor.critBlocked()).busy
    }
    /** Every side effect refreshes actual terminal/pause facts and the supported Noamm queue boundary. */
    fun effect(lease: ResourceLease, resource: Resource, perform: () -> Unit): Boolean {
        check(Minecraft.getInstance().isSameThread)
        refreshFacts()
        return synchronized(ActionUtilsAccessor.critLock()) {
            coordinator.externalBusy(if (externalBusy()) Resource.entries.toSet() else emptySet())
            coordinator.effect(lease, resource, perform)
        }
    }
    @JvmStatic fun tick() {
        tick++
        refreshFacts()
        coordinator.externalBusy(if (externalBusy()) Resource.entries.toSet() else emptySet())
        if (coordinator.state.requiresRevalidation && coordinator.state.pauseReasons.isEmpty()) {
            val actual = if (coordinator.state.activeTaskId in travelTasks) captureTravelObservation() else captureActual()
            actual?.let(coordinator::revalidate)
        }
        inspectTravel()
        tickListeners.toList().forEach { it() }
    }
    fun captureActual(): ClientActualState? {
        val mc = Minecraft.getInstance()
        val p = mc.player ?: return null
        return ClientActualState(p.x, p.y, p.z, p.yRot, p.xRot, mc.level?.dimension()?.identifier().toString(),
            LocationUtils.dungeonFloor, ScanUtils.currentRoom?.let { "${it.name}@${it.centerPos}/rotation=${it.rotation}" }, coordinator.state.runEpoch ?: return null)
    }
    fun captureTravelObservation(): TravelObservation? {
        check(Minecraft.getInstance().isSameThread)
        val actual = captureActual() ?: return null
        return TravelObservation(actual.epoch, coordinator.state.executionGeneration,
            TravelPose(actual.x, actual.y, actual.z, actual.yaw, actual.pitch), actual.dimension,
            actual.floor, actual.room, Minecraft.getInstance().currentServer?.ip?.takeIf { it.isNotBlank() }, dependencySha256)
    }
}

data class ClientActualState(val x: Double, val y: Double, val z: Double, val yaw: Float, val pitch: Float,
    val dimension: String, val floor: String?, val room: String?, val epoch: Long): ActualState
