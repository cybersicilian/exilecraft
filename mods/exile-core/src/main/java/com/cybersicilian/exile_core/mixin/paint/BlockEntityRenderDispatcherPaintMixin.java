package com.cybersicilian.exile_core.mixin.paint;

import com.cybersicilian.exile_core.paint.Paint;
import com.cybersicilian.exile_core.paint.client.PaintBufferSource;
import com.cybersicilian.exile_core.paint.client.PaintView;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * Paint on block entity renderers (#1554): chests, signs, beds, banners, and Create's parts when Flywheel is off. Every
 * world block entity is drawn through {@code setupAndRender} (vanilla's loop and Sodium's both call the dispatcher),
 * so a painted one gets a tinting buffer source and, with the Glow Coat, full light; a hidden Ghost is not drawn at all.
 */
@Mixin(BlockEntityRenderDispatcher.class)
abstract class BlockEntityRenderDispatcherPaintMixin {
    private static final String RENDER = "Lnet/minecraft/client/renderer/blockentity/BlockEntityRenderer;render("
            + "Lnet/minecraft/world/level/block/entity/BlockEntity;FLcom/mojang/blaze3d/vertex/PoseStack;"
            + "Lnet/minecraft/client/renderer/MultiBufferSource;II)V";

    @WrapWithCondition(method = "setupAndRender", at = @At(value = "INVOKE", target = RENDER))
    private static boolean exile$ghost(BlockEntityRenderer<BlockEntity> renderer, BlockEntity be, float partialTick, PoseStack pose,
                                       MultiBufferSource buffers, int light, int overlay) {
        return !PaintView.hidden(PaintView.at(be));
    }

    @ModifyArg(method = "setupAndRender", at = @At(value = "INVOKE", target = RENDER), index = 3)
    private static MultiBufferSource exile$tint(MultiBufferSource buffers, @Local(argsOnly = true) BlockEntity be) {
        int paint = PaintView.at(be);
        return Paint.hasColour(paint) || Paint.glow(paint) ? new PaintBufferSource(buffers, paint) : buffers;
    }

    @ModifyArg(method = "setupAndRender", at = @At(value = "INVOKE", target = RENDER), index = 4)
    private static int exile$glow(int light, @Local(argsOnly = true) BlockEntity be) {
        return Paint.glow(PaintView.at(be)) ? Paint.FULL_BRIGHT : light;
    }
}
