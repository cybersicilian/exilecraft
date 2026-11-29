package com.cybersicilian.exile_legends.storied.client;

import com.cybersicilian.exile_legends.storied.DisplayCaseBlock;
import com.cybersicilian.exile_legends.storied.DisplayCaseBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** Lays the case's item on its cloth, turned to face the front, still: a keepsake, not a showroom spinner. */
public class DisplayCaseRenderer implements BlockEntityRenderer<DisplayCaseBlockEntity> {
    private final ItemRenderer items;

    public DisplayCaseRenderer(BlockEntityRendererProvider.Context context) {
        this.items = context.getItemRenderer();
    }

    @Override
    public void render(DisplayCaseBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers,
                       int light, int overlay) {
        ItemStack stack = be.item();
        if (stack.isEmpty()) return;
        float yaw = be.getBlockState().hasProperty(DisplayCaseBlock.FACING)
                ? -be.getBlockState().getValue(DisplayCaseBlock.FACING).toYRot() : 0;
        pose.pushPose();
        pose.translate(0.5, 0.4, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(yaw));
        pose.mulPose(Axis.XP.rotationDegrees(-20));
        pose.scale(0.6F, 0.6F, 0.6F);
        items.renderStatic(stack, ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY, pose, buffers,
                be.getLevel(), (int) be.getBlockPos().asLong());
        pose.popPose();
    }
}
