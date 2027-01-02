package com.cybersicilian.exile_core.mixin.anim;

import com.cybersicilian.exile_core.anim.WorkBeat;
import com.cybersicilian.exile_core.anim.client.HeldRod;
import com.cybersicilian.exile_core.anim.client.HeldTool;
import com.cybersicilian.exile_core.anim.client.ToolParts;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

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
        if (!WorkBeat.animationsEnabled()) {
            draw.call(renderer, stack, view, left, pose, buffers, light, overlay, model);
            return;
        }
        if (HeldRod.draw(owner, stack, view, left, pose, buffers, light, overlay, model)) return;
        LivingEntity previous = exile$holder;
        exile$holder = owner;
        try {
            draw.call(renderer, stack, view, left, pose, buffers, light, overlay, model);
        } finally {
            exile$holder = previous;
        }
    }

    @WrapOperation(method = EXILE_DRAW, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/entity/ItemRenderer;renderModelLists("
                    + "Lnet/minecraft/client/resources/model/BakedModel;Lnet/minecraft/world/item/ItemStack;"
                    + "IILcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;)V"))
    private void exile$toolStroke(ItemRenderer renderer, BakedModel model, ItemStack stack, int light, int overlay,
            PoseStack pose, VertexConsumer buffer, Operation<Void> draw, @Local(argsOnly = true) ItemDisplayContext view) {
        if (exile$holder == null) {
            draw.call(renderer, model, stack, light, overlay, pose, buffer);
            return;
        }
        pose.pushPose();
        try {
            // Rigid gestures turn about the item centre. Joint coordinates start at the model's corner.
            pose.translate(.5f, .5f, .5f);
            ToolParts parts = HeldTool.apply(exile$holder, stack, view, pose);
            pose.translate(-.5f, -.5f, -.5f);
            if (parts == null || !parts.draw(renderer, model, stack, light, overlay, pose, buffer))
                draw.call(renderer, model, stack, light, overlay, pose, buffer);
        } finally {
            pose.popPose();
        }
    }
}
