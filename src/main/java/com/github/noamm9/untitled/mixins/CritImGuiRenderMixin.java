package com.github.noamm9.untitled.mixins;

import com.github.noamm9.untitled.ui.CritImGuiBackend;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Draw after the game's GUI pass, into its main color target before presentation. */
@Mixin(GameRenderer.class)
public class CritImGuiRenderMixin {
    @Inject(method = "render", at = @At("TAIL"))
    private void crits$drawMenu(DeltaTracker delta, boolean tick, CallbackInfo ci) {
        CritImGuiBackend.render();
    }
}
