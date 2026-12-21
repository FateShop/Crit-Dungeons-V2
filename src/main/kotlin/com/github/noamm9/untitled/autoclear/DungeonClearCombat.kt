package com.github.noamm9.untitled.autoclear

import com.github.noamm9.NoammAddons
import com.github.noamm9.event.EventBus
import com.github.noamm9.event.impl.*
import com.github.noamm9.init.types.ISelfInit
import com.github.noamm9.untitled.etherwarp.EtherwarpPacketDiagnostics
import com.github.noamm9.utils.items.ItemUtils.skyblockId
import com.github.noamm9.untitled.etherwarp.core.Geometry
import com.github.noamm9.untitled.etherwarp.core.Geometry.Vec
import com.github.noamm9.untitled.mixins.PacketGameModeAccessor
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket
import net.minecraft.network.protocol.game.ServerboundSwingPacket
import net.minecraft.network.protocol.game.ServerboundUseItemPacket
import net.minecraft.world.InteractionHand
import net.minecraft.world.phys.Vec3

internal object DungeonClearCombat:ISelfInit {
    val shieldCooldown=WitherShieldCooldown()
    private val beamAim=BeamAimLease()
    private val replacing=ThreadLocal.withInitial {false}
    @Volatile private var restoreBeam=false
    private fun now()=System.nanoTime()/1_000_000
    fun releaseBeam(){if(beamAim.clear())restoreBeam=true}
    override fun init() {
        EventBus.register<WorldChangeEvent>{beamAim.clear();restoreBeam=false}
        EventBus.register<PacketEvent.Sent> {
            val p=NoammAddons.mc.player ?: return@register
            if(replacing.get())return@register
            val packet=event.packet
            if(packet is net.minecraft.network.protocol.game.ServerboundAcceptTeleportationPacket){beamAim.clear();restoreBeam=false;return@register}
            if(packet is net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket){releaseBeam();return@register}
            if(packet !is ServerboundMovePlayerPacket||!packet.hasRotation())return@register
            val camera=Geometry.Rotation(p.yRot,p.xRot)
            val outgoing=Geometry.Rotation(packet.getYRot(0f),packet.getXRot(0f))
            val held=beamAim.get(p.inventory.selectedSlot,now())
            if(held==null||p.mainHandItem.skyblockId!="DARK_CLAYMORE") {
                if(BeamAimLease.same(outgoing,camera)){beamAim.clear();restoreBeam=false}
                return@register
            }
            if(BeamAimLease.same(outgoing,held))return@register
            // Only replace native camera look-back packets; another controller's aim takes ownership.
            if(!BeamAimLease.same(outgoing,camera)){beamAim.clear();restoreBeam=false;return@register}
            // Vanilla still compares its camera rotation with its last sent camera rotation.
            // Repeating the already-held server aim adds no information. Never drop position/flag changes.
            if(beamAim.redundantLook(packet.hasPosition(),packet.isOnGround,packet.horizontalCollision())) {
                event.cancel();return@register
            }
            val replacement=if(packet.hasPosition())ServerboundMovePlayerPacket.PosRot(packet.getX(0.0),packet.getY(0.0),packet.getZ(0.0),held.yaw(),held.pitch(),packet.isOnGround,packet.horizontalCollision())
                else ServerboundMovePlayerPacket.Rot(held.yaw(),held.pitch(),packet.isOnGround,packet.horizontalCollision())
            event.cancel();replacing.set(true)
            try {p.connection.send(replacement);beamAim.sentLook(packet.isOnGround,packet.horizontalCollision())}finally {replacing.set(false)}
        }
        EventBus.register<TickEvent.Start> {
            val p=NoammAddons.mc.player ?: return@register
            if(beamAim.held()&&(beamAim.get(p.inventory.selectedSlot,now())==null||p.mainHandItem.skyblockId!="DARK_CLAYMORE"))releaseBeam()
            if(restoreBeam&&!beamAim.held()&&EtherwarpPacketDiagnostics.allowAction("restore beam look",1)) {
                restoreBeam=false;p.connection.send(ServerboundMovePlayerPacket.Rot(p.yRot,p.xRot,p.onGround(),p.horizontalCollision))
            }
        }
    }
    fun syncSlot() { (NoammAddons.mc.gameMode as? PacketGameModeAccessor)?.`crits$syncCarriedItem`() }
    fun cast(point: Vec3):Boolean {
        if(AutomationServerGuard.blocked())return false
        releaseBeam()
        val mc=NoammAddons.mc; val player=mc.player ?: return false; val level=mc.level ?: return false
        val mode=mc.gameMode as? PacketGameModeAccessor ?: return false
        val eye=player.eyePosition
        val rotation=Geometry.aim(Vec(eye.x,eye.y,eye.z),Vec(point.x,point.y,point.z))
        mode.`crits$syncCarriedItem`()
        mode.`crits$startPrediction`(level) { sequence -> ServerboundUseItemPacket(InteractionHand.MAIN_HAND,sequence,rotation.yaw(),rotation.pitch()) }
        if(com.github.noamm9.utils.items.TeleportUtils.getInfo(player.mainHandItem)?.type==com.github.noamm9.utils.items.TeleportUtils.WitherImpact)
            shieldCooldown.castAttempt(System.nanoTime()/1_000_000)
        return true
    }
    private fun rotation(point:Vec3):Geometry.Rotation {
        val eye=NoammAddons.mc.player!!.eyePosition
        return Geometry.aim(Vec(eye.x,eye.y,eye.z),Vec(point.x,point.y,point.z))
    }
    fun beamCost(point:Vec3):Int {
        val p=NoammAddons.mc.player ?: return 3
        if(p.mainHandItem.skyblockId!="DARK_CLAYMORE")return 3
        return beamAim.cost(rotation(point),Geometry.Rotation(p.yRot,p.xRot),p.inventory.selectedSlot,now())
    }
    fun beam(point: Vec3) {
        if(AutomationServerGuard.blocked())return
        val player=NoammAddons.mc.player ?: return
        val eye=player.eyePosition
        val rotation=Geometry.aim(Vec(eye.x,eye.y,eye.z),Vec(point.x,point.y,point.z))
        syncSlot()
        if(player.mainHandItem.skyblockId=="DARK_CLAYMORE") {
            val cost=beamAim.cost(rotation,Geometry.Rotation(player.yRot,player.xRot),player.inventory.selectedSlot,now())
            beamAim.hold(rotation,player.inventory.selectedSlot,now());restoreBeam=false
            if(cost==2) {
                player.connection.send(ServerboundMovePlayerPacket.Rot(rotation.yaw(),rotation.pitch(),player.onGround(),player.horizontalCollision))
                beamAim.sentLook(player.onGround(),player.horizontalCollision)
            }
            player.connection.send(ServerboundSwingPacket(InteractionHand.MAIN_HAND))
            return
        }
        // Mage left clicks at range are arm swings, not out-of-reach vanilla entity attacks.
        val rotate=kotlin.math.abs(net.minecraft.util.Mth.wrapDegrees(rotation.yaw()-player.yRot))>.001f || kotlin.math.abs(rotation.pitch()-player.xRot)>.001f
        if(rotate)player.connection.send(ServerboundMovePlayerPacket.Rot(rotation.yaw(),rotation.pitch(),player.onGround(),player.horizontalCollision))
        player.connection.send(ServerboundSwingPacket(InteractionHand.MAIN_HAND))
        if(rotate)player.connection.send(ServerboundMovePlayerPacket.Rot(player.yRot,player.xRot,player.onGround(),player.horizontalCollision))
    }
}
