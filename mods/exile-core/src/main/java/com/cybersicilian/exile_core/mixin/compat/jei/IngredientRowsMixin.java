package com.cybersicilian.exile_core.mixin.compat.jei;

import com.cybersicilian.exile_core.client.perf.RecipeRows;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The pinned factory always creates a default fastutil map, including temporary per-recipe rows. */
@Mixin(targets = "mezz.jei.library.recipes.collect.IngredientUidIndex", remap = false)
abstract class IngredientRowsMixin {
    @Shadow @Final @Mutable private Map<?, ?> rows;

    @Inject(method = "<init>", at = @At("RETURN"), require = 1, allow = 1)
    private void exile$ingredientTypes(CallbackInfo ci) {
        if (rows.getClass() == HashMap.class && rows.isEmpty()) rows = new RecipeRows.Row<>(HashMap::new);
    }

    @ModifyArg(method = "getOrCreateRow", at = @At(value = "INVOKE",
            target = "Ljava/util/Map;computeIfAbsent(Ljava/lang/Object;Ljava/util/function/Function;)Ljava/lang/Object;"),
            index = 1, require = 1, allow = 1)
    private Function<Object, Map<Object, Object>> exile$ingredientRow(Function<Object, Map<Object, Object>> original) {
        return unused -> new RecipeRows.Row<>(Object2ObjectOpenHashMap::new);
    }
}
