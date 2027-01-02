package com.cybersicilian.exile_core.mixin.character;

import com.cybersicilian.exile.rules.look.Build;
import com.cybersicilian.exile_core.character.client.SpeciesBody;
import com.cybersicilian.exile_core.anim.client.TwoHandedTool;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * What a species' hand holds keeps its own size (docs/characters.md, Species bodies): the hand is where the scaled arm
 * ends, but the arm's scale is taken off the item.
 */
@Mixin(ItemInHandLayer.class)
public abstract class SpeciesHeldMixin {
    @Inject(method = "renderArmWithItem", at = @At("HEAD"), cancellable = true)
    private void exile$twoHands(LivingEntity entity, ItemStack stack, ItemDisplayContext context, HumanoidArm side,
                               PoseStack pose, MultiBufferSource buffer, int light, CallbackInfo ci) {
        if (TwoHandedTool.third(entity, stack, side, pose, buffer, light)) ci.cancel();
    }

    @Inject(method = "renderArmWithItem", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/ItemInHandRenderer;renderItem(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;ZLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V"))
    private void exile$heldSize(LivingEntity entity, ItemStack stack, ItemDisplayContext context, HumanoidArm side,
                                PoseStack pose, MultiBufferSource buffer, int light, CallbackInfo ci) {
        if (SpeciesBody.of(entity).equals(Build.HUMAN)) return;
        if (((RenderLayer<?, ?>) (Object) this).getParentModel() instanceof HumanoidModel<?> m)
            SpeciesBody.unscaleHeld(pose, side == HumanoidArm.LEFT ? m.leftArm : m.rightArm);
    }
}
