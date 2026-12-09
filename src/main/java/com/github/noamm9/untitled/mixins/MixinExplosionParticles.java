package com.github.noamm9.untitled.mixins;

import com.github.noamm9.utils.location.LocationUtils;
import com.github.noamm9.untitled.features.impl.critaddons.HideHyperionParticles;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ParticleEngine.class)
public abstract class MixinExplosionParticles {
    @Inject(method = "createParticle", at = @At("HEAD"), cancellable = true)
    private void critHideExplosion(ParticleOptions options, double x, double y, double z,
                                   double vx, double vy, double vz, CallbackInfoReturnable<Particle> ci) {
        var type = options.getType();
        if ((type == ParticleTypes.EXPLOSION || type == ParticleTypes.EXPLOSION_EMITTER)
                && LocationUtils.inSkyblock && HideHyperionParticles.INSTANCE.enabled) {
            ci.setReturnValue(null);
        }
    }
}
