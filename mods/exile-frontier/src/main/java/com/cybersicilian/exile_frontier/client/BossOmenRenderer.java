package com.cybersicilian.exile_frontier.client;

import com.cybersicilian.exile_frontier.boss.omen.BossOmenBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.phys.AABB;

/**
 * Draws a boss omen's boss ({@link BossOmenDisplay}) from as far off as a landmark is seen, culled by the boss's own
 * size rather than its block's.
 */
public class BossOmenRenderer implements BlockEntityRenderer<BossOmenBlockEntity> {
    /** Blocks from which an omen is drawn. */
    static final int VIEW = 96;

    public BossOmenRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public void render(BossOmenBlockEntity omen, float partial, PoseStack pose, MultiBufferSource buffers, int light,
            int overlay) {
        if (omen.display() instanceof BossOmenDisplay display) display.render(partial, pose, buffers, light);
    }

    @Override
    public boolean shouldRenderOffScreen(BossOmenBlockEntity omen) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return VIEW;
    }

    @Override
    public AABB getRenderBoundingBox(BossOmenBlockEntity omen) {
        return omen.display() instanceof BossOmenDisplay display ? display.bounds() : new AABB(omen.getBlockPos());
    }
}
