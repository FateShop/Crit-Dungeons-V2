package com.github.noamm9.untitled.mixins;

import com.github.noamm9.untitled.etherwarp.EtherwarpSpeculativeRunner;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Match upstream's camera-only prediction: do not move the local physics entity or change view rotation. */
@Mixin(Camera.class)
public class SpeculativeCameraMixin {
    @ModifyVariable(method="setPosition(DDD)V",at=@At("HEAD"),argsOnly=true,ordinal=0)
    private double crits$predictedX(double original){var p=EtherwarpSpeculativeRunner.cameraPosition();return p==null?original:p.x;}
    @ModifyVariable(method="setPosition(DDD)V",at=@At("HEAD"),argsOnly=true,ordinal=1)
    private double crits$predictedY(double original){var p=EtherwarpSpeculativeRunner.cameraPosition();return p==null?original:p.y;}
    @ModifyVariable(method="setPosition(DDD)V",at=@At("HEAD"),argsOnly=true,ordinal=2)
    private double crits$predictedZ(double original){var p=EtherwarpSpeculativeRunner.cameraPosition();return p==null?original:p.z;}
}
