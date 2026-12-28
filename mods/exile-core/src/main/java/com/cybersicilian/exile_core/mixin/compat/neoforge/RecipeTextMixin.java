package com.cybersicilian.exile_core.mixin.compat.neoforge;

import com.cybersicilian.exile_core.budget.RecipeText;
import com.google.gson.JsonElement;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import java.util.Map;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = SimpleJsonResourceReloadListener.class, remap = false)
abstract class RecipeTextMixin {
    @WrapOperation(method = "scanDirectory", require = 1, allow = 1, at = @At(value = "INVOKE",
            target = "Ljava/util/Map;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"))
    private static Object exile$recipe(Map<?, ?> target, Object id, Object value, Operation<Object> original,
            @Local(argsOnly = true) String directory, @Share("recipeText") LocalRef<RecipeText> pool) {
        if ("recipe".equals(directory) && value instanceof JsonElement json) {
            if (pool.get() == null) pool.set(new RecipeText());
            value = pool.get().compact(json);
        }
        return original.call(target, id, value);
    }
}
