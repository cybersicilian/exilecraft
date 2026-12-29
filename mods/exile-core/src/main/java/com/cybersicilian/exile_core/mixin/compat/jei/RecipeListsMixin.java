package com.cybersicilian.exile_core.mixin.compat.jei;

import java.util.ArrayList;
import java.util.function.Supplier;
import mezz.jei.library.recipes.collect.IngredientToRecipesMap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Allocate one slot for the common single match. JEI still trims and can append after compacting. */
@Mixin(value = IngredientToRecipesMap.class, remap = false)
abstract class RecipeListsMixin {
    @ModifyArg(method = "addExact", at = @At(value = "INVOKE",
            target = "Lmezz/jei/library/recipes/collect/IngredientUidIndex;computeExactIfAbsent("
                    + "Lmezz/jei/api/ingredients/IIngredientType;Ljava/lang/Object;Ljava/util/function/Supplier;)Ljava/lang/Object;"),
            index = 2, require = 1, allow = 1)
    private Supplier<ArrayList<?>> exile$recipeList(Supplier<ArrayList<?>> original) {
        return () -> new ArrayList<>(1);
    }
}
