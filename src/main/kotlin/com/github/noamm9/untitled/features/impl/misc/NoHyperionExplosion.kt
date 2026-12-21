package com.github.noamm9.untitled.features.impl.misc

import com.github.noamm9.event.impl.*
import com.github.noamm9.features.Feature
import com.github.noamm9.untitled.autoclear.InventoryTools
import com.github.noamm9.utils.items.ItemUtils.skyblockId
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket
import net.minecraft.network.protocol.game.ServerboundUseItemPacket
import net.minecraft.network.protocol.game.ServerboundUseItemOnPacket
import net.minecraft.world.phys.Vec3

object NoHyperionExplosion : Feature(
    name = "No Hyperion Explosion", description = "Hide nearby explosion particles after using a Wither Impact blade.",
    toggled = false, jsonName = "crits_no_hyperion_explosion"
) {
    private var origin: Vec3? = null
    private var expires = 0L

    override fun init() {
        register<PacketEvent.Sent> {
            val hand = when (val packet = event.packet) {
                is ServerboundUseItemPacket -> packet.hand
                is ServerboundUseItemOnPacket -> packet.hand
                else -> return@register
            }
            if (!mc.isSameThread) return@register
            val player = mc.player ?: return@register
            if (player.getItemInHand(hand).skyblockId in InventoryTools.BLADES) {
                origin = player.position()
                expires = System.nanoTime() + 750_000_000L
            }
        }
        register<MainThreadPacketReceivedEvent.Pre> {
            val packet = event.packet as? ClientboundLevelParticlesPacket ?: return@register
            val type = packet.particle.type
            if ((type == ParticleTypes.EXPLOSION || type == ParticleTypes.EXPLOSION_EMITTER) &&
                suppress(packet.x, packet.y, packet.z)) event.isCanceled = true
        }
        register<WorldChangeEvent> { origin = null }
    }

    fun suppress(x: Double, y: Double, z: Double): Boolean =
        enabled && System.nanoTime() < expires && (origin?.distanceToSqr(x, y, z) ?: Double.MAX_VALUE) <= 16.0 * 16.0

    override fun onDisable() {
        super.onDisable()
        origin = null
    }
}
