package com.cybersicilian.exile_frontier.client;

import com.cybersicilian.exile_frontier.boss.kaplan.BaileyClamp;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The heart of a Bailey clamp (docs/bosses/23-kaplan.md § Adds; #1942): a glowing knot of the burn at the mound's
 * crown, drawn full bright so a runner finds it through the smoke. Each crack stage shrinks it by a sixth, so one
 * nearly out reads from across the yard. A stand-in cube of magma until it has a model of its own.
 */
public class BaileyClampRenderer extends EntityRenderer<BaileyClamp> {
    private static final BlockState HEART = Blocks.MAGMA_BLOCK.defaultBlockState();

    private final BlockRenderDispatcher blocks;

    public BaileyClampRenderer(EntityRendererProvider.Context context) {
        super(context);
        blocks = context.getBlockRenderDispatcher();
        shadowRadius = 0.0F;
    }

    @Override
    public ResourceLocation getTextureLocation(BaileyClamp heart) {
        return InventoryMenu.BLOCK_ATLAS;
    }

    @Override
    public void render(BaileyClamp heart, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        float size = BaileyClamp.SIZE * (1.0F - heart.crack() / 6.0F);
        pose.pushPose();
        pose.translate(-size / 2.0F, (BaileyClamp.SIZE - size) / 2.0F, -size / 2.0F);
        pose.scale(size, size, size);
        blocks.renderSingleBlock(HEART, pose, buffers, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
        pose.popPose();
        super.render(heart, yaw, partial, pose, buffers, light);
    }
}
