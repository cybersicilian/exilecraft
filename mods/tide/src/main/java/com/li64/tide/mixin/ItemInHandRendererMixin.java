package com.li64.tide.mixin;

import com.li64.tide.client.FightCues;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Exilecraft fork (FORK.md, change 21, #3433): in first person a taut line bows the rod, so the hand that holds it is
 * pitched down about the eye by {@link FightCues#rodBow}. The pose is pushed at the head and popped at the return
 * on every call, so the stack stays balanced whether or not the hand is turned.
 */
@Mixin(ItemInHandRenderer.class)
public class ItemInHandRendererMixin {
    @Inject(method = "renderArmWithItem", at = @At("HEAD"))
    private void tide$bowRod(AbstractClientPlayer player, float partialTicks, float pitch, InteractionHand hand,
                             float swingProgress, ItemStack stack, float equippedProgress, PoseStack poseStack,
                             MultiBufferSource buffer, int combinedLight, CallbackInfo ci) {
        poseStack.pushPose();
        float bow = FightCues.rodBow(player, stack, partialTicks);
        if (bow != 0f) poseStack.mulPose(Axis.XP.rotationDegrees(-bow));
    }

    @Inject(method = "renderArmWithItem", at = @At("RETURN"))
    private void tide$unbowRod(AbstractClientPlayer player, float partialTicks, float pitch, InteractionHand hand,
                               float swingProgress, ItemStack stack, float equippedProgress, PoseStack poseStack,
                               MultiBufferSource buffer, int combinedLight, CallbackInfo ci) {
        poseStack.popPose();
    }
}
