package com.cybersicilian.exile_core.mixin.compat.weathering;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Twilight Forest borrows vanilla leaf models. Prefer an actual pack texture when one exists. */
@Mixin(targets = "com.ordana.immersive_weathering.dynamicpack.ClientDynamicResourcesHandler", remap = false)
abstract class LeafPileTexturesMixin {
    @ModifyArg(method = "lambda$regenerateDynamicAssets$3", index = 1, require = 0,
            at = @At(value = "INVOKE", target = "Lnet/mehvahdjukaar/moonlight/api/resources/textures/TextureImage;open(Lnet/minecraft/server/packs/resources/ResourceManager;Lnet/minecraft/resources/ResourceLocation;)Lnet/mehvahdjukaar/moonlight/api/resources/textures/TextureImage;"))
    private ResourceLocation exile$leafTexture(ResourceManager resources, ResourceLocation id) {
        String parent = switch (id.toString()) {
            case "twilightforest:block/thorn_leaves" -> "block/oak_leaves";
            case "twilightforest:block/beanstalk_leaves" -> "block/azalea_leaves";
            default -> null;
        };
        if (parent == null || resources.getResource(id.withPath(p -> "textures/" + p + ".png")).isPresent()) return id;
        return ResourceLocation.withDefaultNamespace(parent);
    }
}
