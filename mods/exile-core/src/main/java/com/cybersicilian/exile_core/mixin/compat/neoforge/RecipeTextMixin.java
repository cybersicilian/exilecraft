package com.cybersicilian.exile_core.mixin.compat.neoforge;

import com.cybersicilian.exile_core.budget.RecipeText;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import java.io.Reader;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = SimpleJsonResourceReloadListener.class, remap = false)
abstract class RecipeTextMixin {
    @WrapOperation(method = "scanDirectory", require = 1, allow = 1, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/util/GsonHelper;fromJson(Lcom/google/gson/Gson;Ljava/io/Reader;Ljava/lang/Class;)Ljava/lang/Object;"))
    private static Object exile$recipe(Gson gson, Reader reader, Class<?> type, Operation<Object> original,
            @Local(argsOnly = true) String directory, @Share("recipeText") LocalRef<RecipeText> pool) {
        if (type != JsonElement.class || !RecipeText.supports(directory)) return original.call(gson, reader, type);
        if (pool.get() == null) pool.set(new RecipeText(directory));
        return pool.get().read(gson, reader);
    }
}
