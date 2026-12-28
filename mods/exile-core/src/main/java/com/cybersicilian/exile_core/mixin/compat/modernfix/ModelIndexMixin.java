package com.cybersicilian.exile_core.mixin.compat.modernfix;

import com.cybersicilian.exile_core.client.perf.ModelFiles;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import java.util.Map;
import net.minecraft.client.resources.model.ModelManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** ModernFix 5.28.0. Its merged lambda has a generated name and this unique descriptor.
 * Keep its Map.copyOf order, parser, missing-model fallback and loading cache. */
@Mixin(value = ModelManager.class, priority = 1500, remap = false)
abstract class ModelIndexMixin {
    @ModifyExpressionValue(method = "(Lnet/minecraft/server/packs/resources/ResourceManager;Ljava/util/Map;)"
            + "Ljava/util/concurrent/CompletionStage;", require = 0, allow = 1,
            at = @At(value = "INVOKE", target = "Ljava/util/Map;copyOf(Ljava/util/Map;)Ljava/util/Map;"))
    private static Map<ResourceLocation, Resource> exile$indexModels(Map<ResourceLocation, Resource> frozen) {
        return ModelFiles.compact(frozen);
    }
}
