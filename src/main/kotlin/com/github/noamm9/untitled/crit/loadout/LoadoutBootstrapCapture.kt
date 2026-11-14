package com.github.noamm9.untitled.crit.loadout

import com.github.noamm9.NoammAddons
import com.github.noamm9.config.PogObject
import com.github.noamm9.untitled.crit.control.ClientControlAdapter
import com.github.noamm9.untitled.crit.movement.*
import com.github.noamm9.utils.ChatUtils.unformattedText
import com.github.noamm9.utils.items.ItemUtils.itemUUID
import com.github.noamm9.utils.items.ItemUtils.skyblockId
import net.minecraft.client.Minecraft
import net.minecraft.network.protocol.Packet
import net.minecraft.network.protocol.game.*
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.item.ItemStack
import net.minecraft.world.inventory.ContainerInput
import java.security.MessageDigest
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

/** Actual Noamm event observer. It never invokes click, close, command, effect, or item-use operations. */
object LoadoutBootstrapCapture {
    private val menuSlots = listOf(14, 15, 16, 23, 24, 25, 32, 33, 34)
    private val menuRegex = Regex("^\\(\\d+/\\d+\\) Loadouts$")
    private var sequence = 0L
    private var session: LoadoutObservationSession? = null
    private var origin: BootstrapContext? = null
    private val missedOffThreadSelection = AtomicBoolean()
    private var lastSaved: LoadoutCaptureSnapshot? = null
    private var lastSaveMillis = 0L
    private val history = ArrayDeque<LoadoutCaptureSnapshot>()

    private fun begin(packet: ClientboundOpenScreenPacket) {
        check(Minecraft.getInstance().isSameThread)
        val current = ClientControlAdapter.bootstrapContext() ?: return
        record(LoadoutObservationEvent(LoadoutObservationKind.MENU_REOPENED, now(), packet.containerId))
        session?.finish(LoadoutCaptureEnd.REPLACED)
        save()
        val context = current.evidence("manual-loadout-${++sequence}")
        origin = current
        session = LoadoutObservationSession(context, packet.containerId, packet.title.unformattedText, preEquipment())
        record(LoadoutObservationEvent(LoadoutObservationKind.MENU_OPEN, now(), packet.containerId))
    }

    fun afterPacket(packet: Packet<*>) {
        check(Minecraft.getInstance().isSameThread)
        // Starting after vanilla opened the GUI binds the journal to its already-fenced GUI-pause generation.
        if (packet is ClientboundOpenScreenPacket && packet.title.unformattedText.matches(menuRegex)) {
            begin(packet)
            return
        }
        val capture = currentSession() ?: return
        val snapshot = capture.snapshot()
        when (packet) {
            is ClientboundContainerSetContentPacket -> {
                if (packet.containerId() == snapshot.containerId) record(LoadoutObservationEvent(
                    LoadoutObservationKind.MENU_CONTENT, now(), packet.containerId(), packet.stateId(),
                    items = menuSlots.filter { it < packet.items().size }.map { item(it, packet.items()[it]) }))
                else if (packet.containerId() == 0 && snapshot.selectedSlot != null) {
                    val selected = (5..8).toList() + (36..44).toList()
                    record(LoadoutObservationEvent(LoadoutObservationKind.PLAYER_SLOT, now(), 0, packet.stateId(),
                        items = selected.filter { it < packet.items().size }.map { item(it, packet.items()[it]) }))
                }
            }
            is ClientboundContainerSetSlotPacket -> {
                if (packet.containerId == snapshot.containerId && packet.slot in menuSlots)
                    record(LoadoutObservationEvent(LoadoutObservationKind.MENU_SLOT, now(), packet.containerId,
                        packet.stateId, items = listOf(item(packet.slot, packet.item))))
                else if (snapshot.selectedSlot != null && packet.containerId == 0 && (packet.slot in 5..8 || packet.slot in 36..44))
                    record(LoadoutObservationEvent(LoadoutObservationKind.PLAYER_SLOT, now(), 0,
                        packet.stateId, items = listOf(item(packet.slot, packet.item))))
            }
            is ClientboundSetPlayerInventoryPacket -> if (snapshot.selectedSlot != null && (packet.slot() in 0..8 || packet.slot() in 36..39))
                record(LoadoutObservationEvent(LoadoutObservationKind.PLAYER_SLOT, now(),
                    items = listOf(item(packet.slot(), packet.contents()))))
            is ClientboundContainerClosePacket -> record(LoadoutObservationEvent(LoadoutObservationKind.SERVER_CLOSE, now(), packet.containerId))
            is ClientboundSystemChatPacket -> {
                // Retain no chat text/history. Fingerprints are observations, never semantic success/rejection.
                val text = packet.content().unformattedText
                if (snapshot.selectedSlot != null && text.contains("loadout", true)) {
                    val fingerprint = MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
                        .joinToString("") { "%02x".format(it) }
                    record(LoadoutObservationEvent(LoadoutObservationKind.SYSTEM_RESPONSE, now(),
                        response = "loadout-system-response sha256=$fingerprint length=${text.length}; text redacted"))
                }
            }
        }
    }

    fun sent(packet: Packet<*>) {
        if (packet !is ServerboundContainerClickPacket && packet !is ServerboundContainerClosePacket) return
        if (!Minecraft.getInstance().isSameThread) {
            // Never read client/world or reattribute a delayed event to a newer operation.
            missedOffThreadSelection.set(true)
            return
        }
        val capture = currentSession() ?: return
        when (packet) {
            is ServerboundContainerClickPacket -> {
                val selected = menuSlots.indexOf(packet.slotNum().toInt()) + 1
                if (selected in 1..9 && packet.buttonNum().toInt() == 0 && packet.containerInput() == ContainerInput.PICKUP) record(LoadoutObservationEvent(
                    LoadoutObservationKind.SELECTION_SENT, now(), packet.containerId(), packet.stateId(), selected))
            }
            is ServerboundContainerClosePacket -> record(LoadoutObservationEvent(LoadoutObservationKind.CLIENT_CLOSE, now(), packet.containerId))
        }
    }

    fun tick() {
        check(Minecraft.getInstance().isSameThread)
        if (missedOffThreadSelection.getAndSet(false)) session?.finish(LoadoutCaptureEnd.MISSED_OFF_THREAD_SELECTION)
        currentSession()
        val snapshot = session?.snapshot()
        val startedFrom = origin
        if (snapshot != null && startedFrom != null) ClientControlAdapter.publishLoadoutObservation(startedFrom,
            "Noamm loadout observation: slot ${snapshot.selectedSlot ?: "not selected"}; ${snapshot.events.size} events; ${snapshot.end}. Authoritative application is not validated.")
        if (now() - lastSaveMillis >= 1000) save()
    }

    fun cancel() {
        check(Minecraft.getInstance().isSameThread)
        session?.finish()
        save()
    }

    fun snapshot(): LoadoutCaptureSnapshot? {
        check(Minecraft.getInstance().isSameThread)
        currentSession()
        return session?.snapshot()
    }

    private fun currentSession(): LoadoutObservationSession? {
        val capture = session ?: return null
        val current = ClientControlAdapter.bootstrapContext()
        capture.fence(current?.evidence(capture.context.operationId))
        return capture.takeIf { it.snapshot().end == LoadoutCaptureEnd.RECORDING }
    }
    private fun record(event: LoadoutObservationEvent) {
        val capture = currentSession() ?: return
        capture.observe(ClientControlAdapter.bootstrapContext()?.evidence(capture.context.operationId), event)
    }
    private fun preEquipment(): List<LoadoutObservedItem> {
        val player = Minecraft.getInstance().player ?: return emptyList()
        val hotbar = (0..8).map { item(it, player.inventory.getItem(it)) }
        return hotbar + listOf(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET)
            .mapIndexed { index, slot -> item(100 + index, player.getItemBySlot(slot)) }
    }
    private fun item(slot: Int, stack: ItemStack) = LoadoutObservedItem(slot,
        stack.skyblockId.take(128), stack.itemUUID.take(128))
    private fun now() = System.currentTimeMillis()
    private fun save() {
        val snapshot = session?.snapshot() ?: return
        if (snapshot == lastSaved) return
        lastSaved = snapshot
        lastSaveMillis = now()
        if (history.lastOrNull()?.context == snapshot.context) history.removeLast()
        history.addLast(snapshot)
        while (history.size > 8) history.removeFirst()
        LoadoutCaptureStore.offer(history.toList())
    }

    private fun BootstrapContext.evidence(operationId: String) = EvidenceContext(epoch, generation, requestId,
        operationId, artifactSha256, serverContext)
}

/** Coalesced bounded immutable snapshots; file IO is off the client thread and reuses Noamm persistence. */
private object LoadoutCaptureStore {
    private val latest = AtomicReference<List<LoadoutCaptureSnapshot>?>()
    private val running = AtomicBoolean()
    private val worker = Executors.newSingleThreadExecutor { runnable -> Thread(runnable, "crit-loadout-observation-store").apply { isDaemon = true } }
    private val store by lazy { PogObject("crit-loadout-observations", emptyList<LoadoutCaptureSnapshot>()) }
    fun offer(snapshots: List<LoadoutCaptureSnapshot>) {
        latest.set(snapshots)
        start()
    }
    private fun start() {
        if (!running.compareAndSet(false, true)) return
        worker.execute {
            try {
                while (true) {
                    val value = latest.getAndSet(null) ?: break
                    try { store.set(value) }
                    catch (error: Exception) { NoammAddons.logger.error("Could not persist read-only loadout observations", error) }
                }
            } finally {
                running.set(false)
                if (latest.get() != null) start()
            }
        }
    }
}
