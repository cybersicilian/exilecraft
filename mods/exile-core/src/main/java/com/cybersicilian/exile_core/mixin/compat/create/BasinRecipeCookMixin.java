package com.cybersicilian.exile_core.mixin.compat.create;

import com.cybersicilian.exile_core.progress.WorkEvidence;
import com.simibubi.create.content.kinetics.mixer.MixingRecipe;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import com.cybersicilian.exile_core.compat.BasinCooking;
import com.cybersicilian.exile_core.compat.BasinAlloys;
import com.simibubi.create.content.processing.basin.BasinBlockEntity;
import com.simibubi.create.content.processing.basin.BasinRecipe;
import net.minecraft.world.item.crafting.Recipe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * What a basin recipe uses up (#3032): the basin's inputs are noted before a real (not test) run, so the dish it makes
 * is flavoured by them ({@link BasinCooking}, {@link BasinCookMixin}).
 */
@Mixin(value = BasinRecipe.class, remap = false)
abstract class BasinRecipeCookMixin {
    @Inject(method = "apply(Lcom/simibubi/create/content/processing/basin/BasinBlockEntity;Lnet/minecraft/world/item/crafting/Recipe;Z)Z", at = @At("HEAD"), cancellable = true)
    private static void exile$noteInputs(BasinBlockEntity basin, Recipe<?> recipe, boolean test, CallbackInfoReturnable<Boolean> cir) {
        // Create uses this overload for both recipe selection and execution. Recheck before consuming inputs.
        if (recipe instanceof MixingRecipe mix && !BasinAlloys.allowed(basin, mix)) {
            cir.setReturnValue(false);
            return;
        }
        if (!test) BasinCooking.applying(basin);
    }

    @Inject(method = "apply(Lcom/simibubi/create/content/processing/basin/BasinBlockEntity;Lnet/minecraft/world/item/crafting/Recipe;Z)Z", at = @At("RETURN"))
    private static void exile$forgetInputs(BasinBlockEntity basin, Recipe<?> recipe, boolean test, CallbackInfoReturnable<Boolean> cir) {
        if (test) return;
        BasinCooking.applied();
        if (cir.getReturnValueZ() && recipe instanceof MixingRecipe && basin.getLevel() instanceof ServerLevel level
                && BuiltInRegistries.ITEM.getKey(recipe.getResultItem(level.registryAccess()).getItem())
                        .toString().equals("create:brass_ingot"))
            WorkEvidence.nearby(level, basin.getBlockPos(), "brass");
    }
}
