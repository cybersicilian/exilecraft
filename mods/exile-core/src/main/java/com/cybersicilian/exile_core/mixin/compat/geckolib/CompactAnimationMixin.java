package com.cybersicilian.exile_core.mixin.compat.geckolib;

import com.cybersicilian.exile_core.client.optional.CompactAnimationKeys;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import software.bernie.geckolib.cache.GeckoLibCache;
import software.bernie.geckolib.loading.object.BakedAnimations;

/** Both client profiles use the finished bake, including all timing, easing, controller and event data. */
@Mixin(value = GeckoLibCache.class, remap = false)
abstract class CompactAnimationMixin {
    @ModifyExpressionValue(method = "lambda$loadAnimations$2", require = 0, allow = 1,
            at = @At(value = "INVOKE", target = "Lsoftware/bernie/geckolib/loading/FileLoader;"
                    + "loadAnimationsFile(Lnet/minecraft/resources/ResourceLocation;"
                    + "Lnet/minecraft/server/packs/resources/ResourceManager;)"
                    + "Lsoftware/bernie/geckolib/loading/object/BakedAnimations;"))
    private static BakedAnimations exile$shareAnimationKeys(BakedAnimations file, ResourceManager manager, ResourceLocation id) {
        String namespace = id.getNamespace();
        if (!namespace.equals("exile_frontier") && !namespace.equals("exile_core")) return file;
        var origin = manager.getResource(id).orElse(null);
        if (origin != null && origin.source() != null && ("mod/" + namespace).equals(origin.sourcePackId()))
            CompactAnimationKeys.compact(file);
        return file;
    }
}
