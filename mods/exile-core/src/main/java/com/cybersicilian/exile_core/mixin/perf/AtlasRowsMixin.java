package com.cybersicilian.exile_core.mixin.perf;

import com.cybersicilian.exile_core.client.perf.AtlasRows;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.SpriteLoader;
import net.minecraft.client.renderer.texture.Stitcher;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(SpriteLoader.class)
abstract class AtlasRowsMixin {
    @Shadow @Final private ResourceLocation location;

    @WrapOperation(method = "stitch", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/texture/Stitcher;getHeight()I"), require = 1, allow = 1)
    private int exile$occupiedHeight(Stitcher<SpriteContents> stitcher, Operation<Integer> original,
                                     @Local(argsOnly = true) int mip) {
        int height = original.call(stitcher);
        return location.equals(TextureAtlas.LOCATION_BLOCKS) ? AtlasRows.height(stitcher, height, mip) : height;
    }
}
