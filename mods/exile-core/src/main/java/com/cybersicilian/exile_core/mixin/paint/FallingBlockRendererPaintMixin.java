package com.cybersicilian.exile_core.mixin.paint;

import com.cybersicilian.exile_core.paint.Paint;
import com.cybersicilian.exile_core.paint.Paints;
import com.cybersicilian.exile_core.paint.client.PaintBufferSource;
import com.cybersicilian.exile_core.paint.client.PaintView;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.FallingBlockRenderer;
import net.minecraft.world.entity.item.FallingBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A falling block is drawn with the paint it carries (#1555, its synced {@code exile_core:falling_paint}): its colour and
 * Glow through a painted buffer source; a hidden Ghost is not drawn, as it would not be where it lay.
 */
@Mixin(FallingBlockRenderer.class)
abstract class FallingBlockRendererPaintMixin {
    @Inject(method = "render(Lnet/minecraft/world/entity/item/FallingBlockEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;"
            + "Lnet/minecraft/client/renderer/MultiBufferSource;I)V", at = @At("HEAD"), cancellable = true)
    private void exile$ghost(FallingBlockEntity entity, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers,
                             int light, CallbackInfo ci) {
        if (PaintView.hidden(carried(entity))) ci.cancel();
    }

    @ModifyVariable(method = "render(Lnet/minecraft/world/entity/item/FallingBlockEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;"
            + "Lnet/minecraft/client/renderer/MultiBufferSource;I)V", at = @At("HEAD"), argsOnly = true)
    private MultiBufferSource exile$paint(MultiBufferSource buffers, @Local(argsOnly = true) FallingBlockEntity entity) {
        return PaintBufferSource.of(buffers, carried(entity));
    }

    @Unique
    private static int carried(FallingBlockEntity entity) {
        Integer paint = entity.getExistingDataOrNull(Paints.FALLING.get());
        return paint == null ? Paint.NONE : paint;
    }
}
