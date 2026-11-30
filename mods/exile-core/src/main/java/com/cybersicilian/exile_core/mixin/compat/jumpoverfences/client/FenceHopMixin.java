package com.cybersicilian.exile_core.mixin.compat.jumpoverfences.client;

import com.cybersicilian.exile.rules.agility.AgilityRules.Move;
import com.cybersicilian.exile_core.agility.AgilitySync;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Jump Over Fences' hop is earned through Agility (#670, Ian 2026-11-29): below the fence-hop level, or with a hurt
 * leg, a jump beside a fence or wall is a plain jump. The hop runs on the client, so it asks the synced moves.
 */
@Mixin(targets = "com.kreezcraft.jumpoverfences.CommonClass", remap = false)
public abstract class FenceHopMixin {
    @Inject(method = "onJump", at = @At("HEAD"), cancellable = true)
    private static void exile$earnedHop(LivingEntity entity, CallbackInfo ci) {
        if (!AgilitySync.clientAllowed(Move.FENCE_HOP)) ci.cancel();
    }
}
