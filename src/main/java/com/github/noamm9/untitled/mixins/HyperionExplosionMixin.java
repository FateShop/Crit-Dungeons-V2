package com.github.noamm9.untitled.mixins;

import com.github.noamm9.untitled.features.impl.misc.NoHyperionExplosion;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.util.random.WeightedList;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ClientPacketListener.class)
public class HyperionExplosionMixin {
    @WrapWithCondition(method = "handleExplosion", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/multiplayer/ClientLevel;addParticle(Lnet/minecraft/core/particles/ParticleOptions;DDDDDD)V"))
    private boolean crits$showExplosion(ClientLevel level, ParticleOptions particle, double x, double y, double z,
                                       double dx, double dy, double dz) {
        return !NoHyperionExplosion.INSTANCE.suppress(x, y, z);
    }

    @WrapWithCondition(method = "handleExplosion", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/multiplayer/ClientLevel;trackExplosionEffects(Lnet/minecraft/world/phys/Vec3;FILnet/minecraft/util/random/WeightedList;)V"))
    private boolean crits$showDebris(ClientLevel level, Vec3 center, float radius, int count, WeightedList<?> particles) {
        return !NoHyperionExplosion.INSTANCE.suppress(center.x, center.y, center.z);
    }
}
