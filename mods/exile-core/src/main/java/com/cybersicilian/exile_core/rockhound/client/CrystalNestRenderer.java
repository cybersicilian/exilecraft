package com.cybersicilian.exile_core.rockhound.client;

import com.cybersicilian.exile_core.rockhound.CrystalNestBlockEntity;
import com.cybersicilian.exile_core.rockhound.CrystalNests;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/**
 * Draws a crystal nest (#1513) as a cluster of its gem's rough sprite: {@link #POINTS} sprites splayed out from the
 * face it grows on, the middle one tallest, each turned so the cluster reads from every side.
 */
public final class CrystalNestRenderer implements BlockEntityRenderer<CrystalNestBlockEntity> {
    private static final int POINTS = 3;
    /** Each point's scale, lean (degrees out from the face's normal) and turn about it: one tall middle, two leaning. */
    private static final float[][] SHAPE = {{0.6f, 0, 0}, {0.45f, 28, 120}, {0.45f, 28, 240}};
    private final ItemRenderer items;

    public CrystalNestRenderer(BlockEntityRendererProvider.Context ctx) { this.items = ctx.getItemRenderer(); }

    public static void init(IEventBus modBus) {
        modBus.addListener((EntityRenderersEvent.RegisterRenderers e) -> e.registerBlockEntityRenderer(CrystalNests.BE.get(), CrystalNestRenderer::new));
    }

    @Override
    public void render(CrystalNestBlockEntity nest, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        ItemStack stack = nest.shown();
        if (stack.isEmpty()) return;
        pose.pushPose();
        pose.translate(0.5, 0.5, 0.5);
        pose.mulPose(nest.getBlockState().getValue(AmethystClusterBlock.FACING).getRotation());   // up becomes the face's normal
        pose.translate(0, -0.5, 0);
        int seed = (int) nest.getBlockPos().asLong();
        for (int i = 0; i < POINTS; i++) {
            float[] p = SHAPE[i];
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(p[2] + (seed & 31)));
            pose.mulPose(Axis.ZP.rotationDegrees(p[1]));
            pose.translate(0, p[0] / 2, 0);
            pose.scale(p[0], p[0], p[0]);
            items.renderStatic(stack, ItemDisplayContext.FIXED, light, overlay, pose, buffers, nest.getLevel(), seed + i);
            pose.popPose();
        }
        pose.popPose();
    }
}
