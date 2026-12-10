package com.cybersicilian.exile_tinkers.mixin.client;

import com.cybersicilian.exile_tinkers.forge.client.HeatGlow;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Hot metal glows in the hand, first and third person (#2852): a held piece at or above the glow heat is drawn again
 * through {@link HeatGlow#held}'s tinting buffers at full light, in place of its plain draw. Both hand layers (the
 * first-person hand and {@code ItemInHandLayer}) reach the model through this one method.
 */
@Mixin(ItemRenderer.class)
abstract class HeldHeatGlowMixin {
    /** Set while the glowing redraw runs, so it is not caught again (render thread only). */
    @Unique
    private static boolean exile_tinkers$glowing;

    @Inject(method = "render(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;Z"
            + "Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;II"
            + "Lnet/minecraft/client/resources/model/BakedModel;)V", at = @At("HEAD"), cancellable = true)
    private void exile_tinkers$heldGlow(ItemStack stack, ItemDisplayContext context, boolean leftHand, PoseStack pose,
                                        MultiBufferSource buffers, int light, int overlay, BakedModel model,
                                        CallbackInfo ci) {
        if (exile_tinkers$glowing || stack.isEmpty()) {
            return;
        }
        MultiBufferSource glow = HeatGlow.held(stack, context, buffers);
        if (glow == null) {
            return;
        }
        exile_tinkers$glowing = true;
        try {
            ((ItemRenderer) (Object) this).render(stack, context, leftHand, pose, glow, LightTexture.FULL_BRIGHT,
                    overlay, model);
        } finally {
            exile_tinkers$glowing = false;
        }
        ci.cancel();
    }
}
