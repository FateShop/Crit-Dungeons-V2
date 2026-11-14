package com.github.noamm9.untitled.crit.control

import net.minecraft.client.Minecraft
import com.github.noamm9.utils.location.LocationUtils
import com.github.noamm9.utils.dungeons.DungeonListener
import com.github.noamm9.ui.notification.NotificationManager
import com.github.noamm9.untitled.mixins.ActionUtilsAccessor
import com.github.noamm9.utils.dungeons.map.utils.ScanUtils
import com.github.noamm9.untitled.features.impl.critaddons.DungeonMapScreen
import com.github.noamm9.untitled.crit.movement.*

/** Raw observations are marshalled; no native input callback touches world or networking. */
object ClientControlAdapter {
    val coordinator = SessionCoordinator()
    val lifecycle = LifecycleAdapter(coordinator)
    private val tickListeners = mutableSetOf<() -> Unit>()
    private val input = ManualInputState()
    private var tick = 0L
    private var travelSequence = 0L
    private val travelTasks = linkedMapOf<String, TravelTask>()
    fun initialize() = Unit // Object bootstrap; authoritative state is sampled on the client thread.
    private fun observe(action: () -> Unit) {
        val mc = Minecraft.getInstance()
        if (mc.isSameThread) action() else mc.execute(action)
    }
    @JvmStatic fun key(code: Int, action: Int) = observe {
        val pressed = input.key(code, action)
        if (code == 256 && pressed) {
            coordinator.state.runEpoch?.let(coordinator::emergencyStop)
            travelTasks.clear()
        }
        updateManual()
    }
    @JvmStatic fun button(code: Int, action: Int) = observe { input.button(code, action); updateManual() }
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
    fun travelStatus(): TravelStatusSnapshot? = coordinator.state.activeTaskId?.let { travelTasks[it]?.snapshot }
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
    }
    fun select(selection: String?) { coordinator.select(selection); pruneTravel() }
    @JvmStatic fun worldChanging() {
        lifecycle.observe(false, false, false, false, null)
        travelTasks.clear()
        closeMap()
    }
    private fun closeMap() {
        val mc = Minecraft.getInstance()
        if (mc.gui.screen() is DungeonMapScreen) mc.gui.setScreen(null)
    }
    fun fatal(reason: String, correction: String) {
        coordinator.state.runEpoch?.let(coordinator::fatalStop)
        travelTasks.clear()
        NotificationManager.push("Crit Addons stopped", "$reason. $correction. Current work was cleared.", 5000)
    }
    private fun refreshFacts() {
        val mc = Minecraft.getInstance()
        lifecycle.observe(mc.level != null && mc.connection != null, LocationUtils.inDungeon,
            LocationUtils.inBoss, DungeonListener.dungeonEnded, DungeonListener.dungeonStartTime?.real)
        if (lifecycle.terminated) { travelTasks.clear(); closeMap() }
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
            actual.floor, actual.room, null, null)
    }
}

data class ClientActualState(val x: Double, val y: Double, val z: Double, val yaw: Float, val pitch: Float,
    val dimension: String, val floor: String?, val room: String?, val epoch: Long): ActualState
