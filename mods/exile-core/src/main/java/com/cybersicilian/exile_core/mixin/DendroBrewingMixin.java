package com.cybersicilian.exile_core.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Dynamic Trees' dendro agents leave the brewing stand (#809): one brewing method, so the tree verbs are the tree
 * tonics on the cauldron map ({@code compat.TreeTonics}). Its brewing-stand recipes are registered in code, not data,
 * so they are skipped here. Pseudo: skipped without Dynamic Trees.
 */
@Pseudo
@Mixin(targets = "com.dtteam.dynamictrees.event.handler.CommonGameEventHandler")
abstract class DendroBrewingMixin {
    @Inject(method = "registerBrewingRecipes", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private static void exile$noBrewingStand(net.neoforged.neoforge.event.brewing.RegisterBrewingRecipesEvent event, CallbackInfo ci) {
        ci.cancel();
    }
}
