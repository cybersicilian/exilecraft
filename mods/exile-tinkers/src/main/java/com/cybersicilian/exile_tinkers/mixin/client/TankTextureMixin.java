package com.cybersicilian.exile_tinkers.mixin.client;

import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(targets = "slimeknights.tconstruct.library.client.model.block.TankModel$Baked", remap = false)
abstract class TankTextureMixin {
    // Mod fluids may omit either texture. A null sprite ID crashes the atlas lookup.
    @ModifyArg(
        method = "getModel",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/resources/model/Material;<init>(Lnet/minecraft/resources/ResourceLocation;Lnet/minecraft/resources/ResourceLocation;)V"),
        index = 1, require = 2
    )
    private ResourceLocation exile$tankTexture(ResourceLocation texture) {
        return texture == null ? MissingTextureAtlasSprite.getLocation() : texture;
    }
}
