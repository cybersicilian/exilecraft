package com.cybersicilian.exile_core.mixin.compat.create;

import com.cybersicilian.exile_core.paint.Paint;
import com.cybersicilian.exile_core.paint.client.PaintBufferSource;
import com.cybersicilian.exile_core.paint.client.PaintView;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.foundation.render.BlockEntityRenderHelper;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Block entities riding a Create contraption are drawn with their paint (#1597). Create draws them through its own
 * helper, not the dispatcher ({@code BlockEntityRenderDispatcherPaintMixin}), so the same three rules go on here: a
 * hidden Ghost is not drawn, a colour tints the buffer source, the Glow Coat draws at full light. A riding block
 * entity's level is the contraption's render copy, which carries the paint ({@code VirtualRenderWorldPaintMixin}), so
 * {@link PaintView#at(BlockEntity)} reads it by its local position. Anything else the helper draws (schematics, Ponder)
 * reads no paint and is drawn as it was. Client only; applied only with Create loaded.
 */
@Mixin(value = BlockEntityRenderHelper.class, remap = false)
abstract class ContraptionBlockEntityPaintMixin {
    private static final String RENDER = "Lnet/minecraft/client/renderer/blockentity/BlockEntityRenderer;render("
            + "Lnet/minecraft/world/level/block/entity/BlockEntity;FLcom/mojang/blaze3d/vertex/PoseStack;"
            + "Lnet/minecraft/client/renderer/MultiBufferSource;II)V";

    @WrapOperation(method = "renderBlockEntities", at = @At(value = "INVOKE", target = RENDER))
    private static void exile$paint(BlockEntityRenderer<BlockEntity> renderer, BlockEntity be, float partialTick, PoseStack pose,
                                    MultiBufferSource buffers, int light, int overlay, Operation<Void> original) {
        int paint = PaintView.at(be);
        if (PaintView.hidden(paint)) return;
        original.call(renderer, be, partialTick, pose, PaintBufferSource.of(buffers, paint),
                Paint.glow(paint) ? Paint.FULL_BRIGHT : light, overlay);
    }
}
