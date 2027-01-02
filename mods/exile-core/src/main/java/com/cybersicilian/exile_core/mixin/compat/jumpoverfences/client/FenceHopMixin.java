package com.cybersicilian.exile_core.mixin.compat.jumpoverfences.client;

import com.cybersicilian.exile.rules.agility.AgilityRules.Move;
import com.cybersicilian.exile_core.agility.AgilitySync;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The server shares the leg injury check with Jump Over Fences. */
@Mixin(targets = "com.kreezcraft.jumpoverfences.CommonClass", remap = false)
public abstract class FenceHopMixin {
    @Inject(method = "onJump", at = @At("HEAD"), cancellable = true)
    private static void exile$healthyHop(LivingEntity entity, CallbackInfo ci) {
        if (!AgilitySync.clientAllowed(Move.FENCE_HOP)) ci.cancel();
    }
}
