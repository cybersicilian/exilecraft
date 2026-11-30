package com.cybersicilian.exile_core.storage.client;

import com.cybersicilian.exile_core.storage.StockpilePileBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A pile: half-size copies of its block, two by two by two, filling the bottom layer first, so you can count a pile
 * at a glance (eight is a full cell). Uses the block's own model, so any block reads as itself.
 */
public final class PileRenderer implements BlockEntityRenderer<StockpilePileBlockEntity> {
    private final BlockRenderDispatcher blocks;

    public PileRenderer(BlockEntityRendererProvider.Context ctx) { this.blocks = ctx.getBlockRenderDispatcher(); }

    @Override
    public void render(StockpilePileBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (!(be.item() instanceof BlockItem bi)) return;
        BlockState state = bi.getBlock().defaultBlockState();
        int n = Math.min(8, be.count());
        for (int k = 0; k < n; k++) {
            int iy = k / 4, ix = k % 2, iz = (k / 2) % 2;
            pose.pushPose();
            pose.translate(ix * 0.5f, iy * 0.5f, iz * 0.5f);
            pose.scale(0.5f, 0.5f, 0.5f);
            blocks.renderSingleBlock(state, pose, buffers, light, overlay);
            pose.popPose();
        }
    }
}
