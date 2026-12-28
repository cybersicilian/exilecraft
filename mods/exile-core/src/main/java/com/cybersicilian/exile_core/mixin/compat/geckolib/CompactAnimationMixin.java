package com.cybersicilian.exile_core.mixin.compat.geckolib;

import com.cybersicilian.exile_core.client.optional.ColdClips;
import com.cybersicilian.exile_core.client.optional.CompactAnimationKeys;
import com.cybersicilian.exile_core.client.optional.CompactAnimationKeys.PackedGeometry;
import com.cybersicilian.exile_core.client.optional.PackedKeyframes;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import software.bernie.geckolib.cache.GeckoLibCache;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.loading.object.BakedAnimations;
import software.bernie.geckolib.loading.object.BakedModelFactory;
import software.bernie.geckolib.loading.object.GeometryTree;

/** Both client profiles use the finished bake, including all timing, easing, controller and event data. */
@Mixin(value = GeckoLibCache.class, remap = false)
abstract class CompactAnimationMixin {
    @ModifyExpressionValue(method = "lambda$loadAnimations$2", require = 0, allow = 1,
            at = @At(value = "INVOKE", target = "Lsoftware/bernie/geckolib/loading/FileLoader;"
                    + "loadAnimationsFile(Lnet/minecraft/resources/ResourceLocation;"
                    + "Lnet/minecraft/server/packs/resources/ResourceManager;)"
                    + "Lsoftware/bernie/geckolib/loading/object/BakedAnimations;"))
    private static BakedAnimations exile$shareAnimationKeys(BakedAnimations file, ResourceManager manager, ResourceLocation id) {
        if (Boolean.parseBoolean(System.getProperty("exilecraft.optimize.animationKeys", "true"))
                && CompactAnimationKeys.bundled(manager, id) != null) {
            CompactAnimationKeys.compact(file);
            if (id.getNamespace().equals("exile_frontier")) {
                if (Boolean.getBoolean("exilecraft.optimize.coldClips")) return ColdClips.pack(file);
                PackedKeyframes.compact(file);
            }
        }
        return file;
    }

    // Capture the actual factory here so custom registrations always retain their own mesh.
    @WrapOperation(method = "lambda$loadModels$5", require = 0, allow = 1,
            at = @At(value = "INVOKE", target = "Lsoftware/bernie/geckolib/loading/object/BakedModelFactory;"
                    + "constructGeoModel(Lsoftware/bernie/geckolib/loading/object/GeometryTree;)"
                    + "Lsoftware/bernie/geckolib/cache/object/BakedGeoModel;"))
    private static BakedGeoModel exile$packMesh(BakedModelFactory factory, GeometryTree tree,
            Operation<BakedGeoModel> original, @Local(argsOnly = true) ResourceManager manager,
            @Local(argsOnly = true) ResourceLocation id) {
        var model = original.call(factory, tree);
        if (factory != BakedModelFactory.DEFAULT_FACTORY || Boolean.getBoolean("exilecraft.eagerMeshes")
                || !Boolean.parseBoolean(System.getProperty("exilecraft.optimize.geometry", "true"))
                || CompactAnimationKeys.bundled(manager, id) == null) return model;
        return PackedGeometry.pack(model, id.getNamespace().equals("superbwarfare")
                ? CompactAnimationKeys::attachmentBranch : null);
    }
}
