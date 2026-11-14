package com.github.noamm9.untitled.features.impl.critaddons

import com.github.noamm9.config.types.SliderSetting
import com.github.noamm9.event.impl.MainThreadPacketReceivedEvent
import com.github.noamm9.event.impl.PacketEvent
import com.github.noamm9.features.Feature
import com.github.noamm9.untitled.crit.loadout.LoadoutBootstrapCapture
import com.github.noamm9.untitled.crit.movement.EncounterLoadout
import com.github.noamm9.untitled.crit.control.ClientControlAdapter

/** Native persisted configuration and passive manual-operation observation; no loadout actuator. */
object TravelLoadouts : Feature("Configure Noamm loadout slots and observe manual loadout operations.", toggled = true) {
    private val lcmLoadout by SliderSetting("LCM Loadout", 1, 1, 9, 1)
        .withDescription("Noamm /loadout slot for minibosses and designated LCM encounters (1–9). Application must be confirmed before combat.")
    private val rcmLoadout by SliderSetting("RCM Loadout", 1, 1, 9, 1)
        .withDescription("Noamm /loadout slot for normal enemies and between encounters (1–9). Application must be confirmed before continuing.")

    fun configuredSlot(mode: EncounterLoadout): Int =
        (if (mode == EncounterLoadout.LCM) lcmLoadout.value else rcmLoadout.value).also { require(it in 1..9) }

    override fun init() {
        register<MainThreadPacketReceivedEvent.Post> { LoadoutBootstrapCapture.afterPacket(event.packet) }
        register<PacketEvent.Sent> { LoadoutBootstrapCapture.sent(event.packet) }
        ClientControlAdapter.addTickListener(LoadoutBootstrapCapture::tick)
    }

    override fun onDisable() {
        super.onDisable()
        LoadoutBootstrapCapture.cancel()
    }
}
