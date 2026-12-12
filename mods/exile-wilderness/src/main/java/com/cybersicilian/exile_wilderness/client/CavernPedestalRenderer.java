package com.cybersicilian.exile_wilderness.client;

import com.cybersicilian.exile_wilderness.block.cavern.CavernPedestalBlock;
import com.cybersicilian.exile_wilderness.block.cavern.CavernPedestalBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** Stands the pedestal's or plinth's displayed item upright on its capital, facing the block's front. */
public class CavernPedestalRenderer implements BlockEntityRenderer<CavernPedestalBlockEntity> {
    private final ItemRenderer items;

    public CavernPedestalRenderer(BlockEntityRendererProvider.Context context) {
        this.items = context.getItemRenderer();
    }

    @Override
    public void render(CavernPedestalBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers,
                       int light, int overlay) {
        ItemStack stack = be.item();
        if (stack.isEmpty()) return;
        float yaw = be.getBlockState().hasProperty(CavernPedestalBlock.FACING)
                ? -be.getBlockState().getValue(CavernPedestalBlock.FACING).toYRot() : 0.0F;
        pose.pushPose();
        pose.translate(0.5, 1.24, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(yaw));
        pose.scale(0.62F, 0.62F, 0.62F);
        items.renderStatic(stack, ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY, pose, buffers,
                be.getLevel(), (int) be.getBlockPos().asLong());
        pose.popPose();
    }
}
