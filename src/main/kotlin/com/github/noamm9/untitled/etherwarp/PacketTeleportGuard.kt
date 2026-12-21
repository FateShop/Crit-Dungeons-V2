package com.github.noamm9.untitled.etherwarp

import com.github.noamm9.NoammAddons
import com.github.noamm9.utils.items.TeleportUtils
import net.minecraft.world.level.ClipContext
import net.minecraft.world.phys.Vec3

/** Adapt the pinned upstream camera-selection check to an unchanged-camera packet aim.
 * Main client thread only: the upstream call is synchronous and the selection is restored even on error.
 * No packets, events or render callbacks run inside this scope.
 */
internal object PacketTeleportGuard {
    fun canTeleport(yaw:Float,pitch:Float):Boolean {
        val mc=NoammAddons.mc
        check(mc.isSameThread) {"Packet teleport guard must run on the client thread"}
        val player=mc.player ?: return false
        val level=mc.level ?: return false
        val look=Vec3.directionFromRotation(pitch,yaw)
        val eye=player.eyePosition
        val selected=level.clip(ClipContext(eye,eye.add(look.scale(player.blockInteractionRange())),ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,player))
        val cameraSelection=mc.hitResult
        return try {
            mc.hitResult=selected
            TeleportUtils.canTeleport(yaw,pitch)
        } finally {mc.hitResult=cameraSelection}
    }
}
