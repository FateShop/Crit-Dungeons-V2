package com.github.noamm9.untitled.mixins;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.multiplayer.prediction.PredictiveAction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Reuse vanilla carried-slot synchronization and prediction sequence allocation. */
@Mixin(MultiPlayerGameMode.class)
public interface PacketGameModeAccessor {
    @Invoker("startPrediction") void crits$startPrediction(ClientLevel level,PredictiveAction action);
    @Invoker("ensureHasSentCarriedItem") void crits$syncCarriedItem();
}
