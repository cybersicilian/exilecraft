package com.cybersicilian.exile_core.mixin.compat.betterfishtanks;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The tank adds a same-id item for every aquatic creature before consulting the six egg pools.
 * Leave that extra list empty. The aquarist and the recipe viewer both use the pack's configured
 * rolls, and a stormfish, cave fish or shipwreck catch still has to come from the water.
 */
@Mixin(targets = "net.mint_gaming_studios.betterfishtanksmod.loot.FishClassLootManager", remap = false)
abstract class EggRewardsMixin {
    @Inject(method = "generateLoot()V", at = @At("HEAD"), cancellable = true, require = 1)
    private static void exile$keepEggRewardsLocal(CallbackInfo ci) {
        ci.cancel();
    }
}
