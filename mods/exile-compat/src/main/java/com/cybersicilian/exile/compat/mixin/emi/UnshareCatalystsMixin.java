package com.cybersicilian.exile.compat.mixin.emi;

import com.cybersicilian.exile.compat.emi.SharedTagStacks;
import com.llamalad7.mixinextras.sugar.Local;
import dev.emi.emi.api.recipe.EmiWorldInteractionRecipe;
import dev.emi.emi.api.stack.EmiIngredient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * A world-interaction recipe marks its catalysts "not consumed" by setting each stack's remainder to itself; a catalyst
 * gets its own stacks first, so the mark stays on that recipe ({@link SharedTagStacks}, #1358).
 */
@Mixin(value = EmiWorldInteractionRecipe.Builder.class, remap = false)
public abstract class UnshareCatalystsMixin {
    @ModifyVariable(method = "rightInput(Ldev/emi/emi/api/stack/EmiIngredient;Z)"
            + "Ldev/emi/emi/api/recipe/EmiWorldInteractionRecipe$Builder;", at = @At("HEAD"), argsOnly = true)
    private EmiIngredient exile_compat$ownCatalyst(EmiIngredient stack, @Local(argsOnly = true) boolean catalyst) {
        return catalyst ? SharedTagStacks.unshare(stack) : stack;
    }

    @ModifyVariable(method = "rightInput(Ldev/emi/emi/api/stack/EmiIngredient;ZLjava/util/function/Function;)"
            + "Ldev/emi/emi/api/recipe/EmiWorldInteractionRecipe$Builder;", at = @At("HEAD"), argsOnly = true)
    private EmiIngredient exile_compat$ownCatalystSlot(EmiIngredient stack, @Local(argsOnly = true) boolean catalyst) {
        return catalyst ? SharedTagStacks.unshare(stack) : stack;
    }
}
