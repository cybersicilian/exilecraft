package com.cybersicilian.exile_core.storage.client;

import com.cybersicilian.exile_core.part.client.Arrivals;
import com.cybersicilian.exile_core.storage.StockpilePileBlockEntity;
import com.cybersicilian.exile_core.storage.StorageRegistry;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;

/**
 * A pile: half-size copies of its block, two by two by two, filling the bottom layer first, so you can count a pile
 * at a glance (eight is a full cell). One thrown on comes down and settles; one taken lifts away. Uses the block's own model, so any block reads as itself.
 */
public final class PileRenderer implements BlockEntityRenderer<StockpilePileBlockEntity> {
    private final BlockRenderDispatcher blocks;

    public PileRenderer(BlockEntityRendererProvider.Context ctx) { this.blocks = ctx.getBlockRenderDispatcher(); }

    @Override
    public void render(StockpilePileBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (be.getLevel() == null) return;
        if (be.isCrate()) {
            if (be.count() > 0) blocks.renderSingleBlock(StorageRegistry.CRATES.get("oak").get().defaultBlockState(),
                    pose, buffers, light, overlay);
            return;
        }
        if (!(be.item() instanceof BlockItem)) return;
        ItemStack one = new ItemStack(be.item());
        Arrivals.Seats seats = Arrivals.seats(be, 8, be.getLevel().getGameTime() + (double) partialTick);
        for (int k = 0; k < 8; k++) {
            Arrivals.Seat seat = seats.at(k, k < be.count() ? one : ItemStack.EMPTY);
            if (seat.empty() || !(seat.stack().getItem() instanceof BlockItem bi)) continue;
            int iy = k / 4, ix = k % 2, iz = (k / 2) % 2;
            pose.pushPose();
            pose.translate(ix * 0.5f + 0.25f, iy * 0.5f + seat.above(), iz * 0.5f + 0.25f);
            float scale = 0.5f * seat.size();
            pose.scale(scale, scale, scale);
            pose.translate(-0.5f, 0, -0.5f);
            blocks.renderSingleBlock(bi.getBlock().defaultBlockState(), pose, buffers, light, overlay);
            pose.popPose();
        }
    }
}
