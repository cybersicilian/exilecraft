package com.cybersicilian.exile_core.mixin.anim;

import com.cybersicilian.exile_core.anim.client.HeldTool;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** ItemRenderer drops the holder between model lookup and drawing. Scope it to that draw, including nested renders. */
@Mixin(ItemRenderer.class)
abstract class HeldToolMixin {
    @Unique private LivingEntity exile$holder;
    @Unique private static final String EXILE_DRAW = "render(Lnet/minecraft/world/item/ItemStack;"
            + "Lnet/minecraft/world/item/ItemDisplayContext;ZLcom/mojang/blaze3d/vertex/PoseStack;"
            + "Lnet/minecraft/client/renderer/MultiBufferSource;IILnet/minecraft/client/resources/model/BakedModel;)V";

    @WrapOperation(method = "renderStatic(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;"
            + "Lnet/minecraft/world/item/ItemDisplayContext;ZLcom/mojang/blaze3d/vertex/PoseStack;"
            + "Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/world/level/Level;III)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/ItemRenderer;" + EXILE_DRAW))
    private void exile$withHolder(ItemRenderer renderer, ItemStack stack, ItemDisplayContext view, boolean left,
            PoseStack pose, MultiBufferSource buffers, int light, int overlay, BakedModel model,
            Operation<Void> draw, @Local(argsOnly = true) LivingEntity owner) {
        LivingEntity previous = exile$holder;
        exile$holder = owner;
        try {
            draw.call(renderer, stack, view, left, pose, buffers, light, overlay, model);
        } finally {
            exile$holder = previous;
        }
    }

    // The renderer has pushed its pose and applied the item display transform, but has yet to offset the unit cube.
    @Inject(method = EXILE_DRAW, at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/vertex/PoseStack;translate(FFF)V"))
    private void exile$toolStroke(ItemStack stack, ItemDisplayContext view, boolean left, PoseStack pose,
            MultiBufferSource buffers, int light, int overlay, BakedModel model, CallbackInfo ci) {
        if (exile$holder != null) HeldTool.apply(exile$holder, stack, view, pose);
    }
}
