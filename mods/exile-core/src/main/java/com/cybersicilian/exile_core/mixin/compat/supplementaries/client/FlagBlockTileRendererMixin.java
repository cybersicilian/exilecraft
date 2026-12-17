package com.cybersicilian.exile_core.mixin.compat.supplementaries.client;

import com.cybersicilian.exile_core.compat.supplementaries.client.FlagCloth;
import com.mojang.blaze3d.vertex.PoseStack;
import net.mehvahdjukaar.supplementaries.client.renderers.tiles.FlagBlockTileRenderer;
import net.mehvahdjukaar.supplementaries.common.block.tiles.FlagBlockTile;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Placed flags fly in the pack's wind, and stacked ones join into one cloth: {@link FlagCloth} draws them instead. */
@Mixin(value = FlagBlockTileRenderer.class, remap = false)
abstract class FlagBlockTileRendererMixin {
    private static final String TILE = "Lnet/mehvahdjukaar/supplementaries/common/block/tiles/FlagBlockTile;";

    @Inject(method = "render(" + TILE + "FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;II)V",
            at = @At("HEAD"), cancellable = true, remap = false)
    private void exile$fly(FlagBlockTile flag, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay,
                           CallbackInfo ci) {
        FlagCloth.draw(flag, partialTick, pose, buffers, light, overlay);
        ci.cancel();
    }

    @Inject(method = "getRenderBoundingBox(" + TILE + ")Lnet/minecraft/world/phys/AABB;", at = @At("HEAD"), cancellable = true, remap = false)
    private void exile$reach(FlagBlockTile flag, CallbackInfoReturnable<AABB> cir) {
        cir.setReturnValue(FlagCloth.bounds(flag));
    }
}
