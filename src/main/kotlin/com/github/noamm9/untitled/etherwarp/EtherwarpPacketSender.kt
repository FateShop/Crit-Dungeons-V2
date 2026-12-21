package com.github.noamm9.untitled.etherwarp

import com.github.noamm9.NoammAddons
import com.github.noamm9.event.impl.PacketEvent
import com.github.noamm9.untitled.etherwarp.core.Geometry.Rotation
import com.github.noamm9.untitled.mixins.PacketGameModeAccessor
import net.minecraft.client.player.LocalPlayer
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket
import net.minecraft.network.protocol.game.ServerboundPlayerInputPacket
import net.minecraft.network.protocol.game.ServerboundUseItemPacket
import net.minecraft.world.InteractionHand
import net.minecraft.world.entity.player.Input

/** Hold server-facing input/look across ticks; never change local camera, pose, keys or cursor. */
object EtherwarpPacketSender {
    private val pacer=com.github.noamm9.untitled.etherwarp.core.EtherwarpSendPacer()
    private var pacingConnection:net.minecraft.network.Connection?=null
    private fun pacingTime()=System.nanoTime()/1_000_000
    private fun syncPacingConnection(){val connection=NoammAddons.mc.connection?.connection;if(connection!==pacingConnection){pacingConnection=connection;pacer.reset()}}
    fun pacingWaitMillis():Long {syncPacingConnection();return pacer.waitMillis(pacingTime())}
    @Volatile var legacyRotationPackets = false
    private data class Hold(val owner: LocalPlayer, val rotation: Rotation, val sneak: Boolean)
    @Volatile private var hold: Hold? = null
    private val replacing = ThreadLocal.withInitial { false }

    /** No reservation for a no-op preparation between confirmed hops with the same sneak hold. */
    fun preparationCost(rotation:Rotation,sneak:Boolean):Int {
        val previous=hold
        val player=NoammAddons.mc.player
        var cost=0
        if(previous!=null && previous.owner===player && previous.sneak!=sneak)
            cost+=(if(previous.sneak)1 else 0)+(if(legacyRotationPackets)1 else 0)
        if(sneak && (previous==null || previous.owner!==player || !previous.sneak))cost++
        if(legacyRotationPackets && (previous==null || previous.owner!==player || previous.rotation!=rotation))cost++
        return cost
    }

    fun prepare(rotation: Rotation, sneak: Boolean) {
        check(!com.github.noamm9.untitled.autoclear.AutomationServerGuard.blocked()) {"Server-warning automation stop is active"}
        val player = checkNotNull(NoammAddons.mc.player)
        val previous = hold
        if (previous != null && (previous.owner !== player || previous.sneak != sneak)) release()
        hold = Hold(player, rotation, sneak)
        if (sneak && (previous == null || previous.owner !== player || !previous.sneak))
            player.connection.send(ServerboundPlayerInputPacket(Input(false, false, false, false, false, true, false)))
        if (legacyRotationPackets && (previous == null || previous.owner !== player || previous.rotation != rotation))
            player.connection.send(ServerboundMovePlayerPacket.Rot(rotation.yaw(), rotation.pitch(), player.onGround(), player.horizontalCollision))
    }

    /** Prevent ordinary client updates from undoing the server state before ability processing. */
    fun enforce(event: PacketEvent.Sent) {
        val state = hold ?: return
        if (replacing.get() || NoammAddons.mc.player !== state.owner) return
        val packet = event.packet
        val replacement = when {
            legacyRotationPackets && packet is ServerboundMovePlayerPacket && packet.hasRotation() &&
                (packet.getYRot(0f) != state.rotation.yaw() || packet.getXRot(0f) != state.rotation.pitch()) -> {
                if (packet.hasPosition()) ServerboundMovePlayerPacket.PosRot(
                    packet.getX(0.0), packet.getY(0.0), packet.getZ(0.0), state.rotation.yaw(), state.rotation.pitch(),
                    packet.isOnGround, packet.horizontalCollision())
                else ServerboundMovePlayerPacket.Rot(state.rotation.yaw(), state.rotation.pitch(), packet.isOnGround, packet.horizontalCollision())
            }
            packet is ServerboundPlayerInputPacket && state.sneak && !packet.input().shift() -> {
                val input = packet.input()
                ServerboundPlayerInputPacket(Input(input.forward(), input.backward(), input.left(), input.right(), input.jump(), true, input.sprint()))
            }
            else -> null
        } ?: return
        event.cancel()
        replacing.set(true)
        try { state.owner.connection.send(replacement) } finally { replacing.set(false) }
    }

    fun use(): Int {
        check(!com.github.noamm9.untitled.autoclear.AutomationServerGuard.blocked()) {"Server-warning automation stop is active"}
        syncPacingConnection()
        check(pacer.commit(pacingTime())) {"Etherwarp pacing window is not ready"}
        val state = checkNotNull(hold)
        val mc = NoammAddons.mc
        check(mc.player === state.owner)
        val mode = checkNotNull(mc.gameMode) as PacketGameModeAccessor
        val level = checkNotNull(mc.level)
        mode.`crits$syncCarriedItem`()
        var sentSequence = -1
        mode.`crits$startPrediction`(level) { sequence ->
            sentSequence = sequence
            ServerboundUseItemPacket(InteractionHand.MAIN_HAND, sequence, state.rotation.yaw(), state.rotation.pitch())
        }
        return sentSequence
    }

    fun release() {
        val state = hold ?: return
        hold = null
        val player = NoammAddons.mc.player
        if (player !== state.owner || NoammAddons.mc.level == null) return
        if (legacyRotationPackets) player.connection.send(ServerboundMovePlayerPacket.Rot(player.yRot, player.xRot, player.onGround(), player.horizontalCollision))
        if (state.sneak) player.connection.send(ServerboundPlayerInputPacket(player.lastSentInput))
    }
}
