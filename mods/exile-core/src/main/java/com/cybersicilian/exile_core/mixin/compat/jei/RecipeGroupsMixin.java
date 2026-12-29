package com.cybersicilian.exile_core.mixin.compat.jei;

import com.cybersicilian.exile_core.client.perf.RecipeRows;
import java.util.Set;
import java.util.function.Supplier;
import mezz.jei.library.recipes.collect.RecipeMap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(value = RecipeMap.class, remap = false)
abstract class RecipeGroupsMixin {
    @ModifyArg(method = "lambda$addRecipe$1", at = @At(value = "INVOKE",
            target = "Lmezz/jei/library/recipes/collect/IngredientUidIndex;computeExactIfAbsent("
                    + "Lmezz/jei/api/ingredients/IIngredientType;Ljava/lang/Object;Ljava/util/function/Supplier;)Ljava/lang/Object;"),
            index = 2, require = 1, allow = 1)
    private Supplier<Set<?>> exile$recipeCategories(Supplier<Set<?>> original) {
        return RecipeRows.Categories::new;
    }
}
