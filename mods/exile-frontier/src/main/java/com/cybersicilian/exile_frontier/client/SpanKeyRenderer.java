package com.cybersicilian.exile_frontier.client;

import com.cybersicilian.exile_frontier.boss.kaplan.SpanKey;
import com.mojang.blaze3d.vertex.PoseStack;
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
 * A key of Kaplan's Span (docs/bosses/23-kaplan.md, Summon and arena): an iron wedge driven down through a bearer's end,
 * standing proud of the deck, with a chain run through its eye. Each crack stage knocks a sixth off its height, so a key
 * nearly out reads as one from across the Span.
 */
public class SpanKeyRenderer extends EntityRenderer<SpanKey> {
    private static final BlockState WEDGE = Blocks.IRON_BLOCK.defaultBlockState();
    private static final BlockState CHAIN = Blocks.CHAIN.defaultBlockState();

    private final BlockRenderDispatcher blocks;

    public SpanKeyRenderer(EntityRendererProvider.Context context) {
        super(context);
        blocks = context.getBlockRenderDispatcher();
        shadowRadius = 0.3F;
    }

    @Override
    public ResourceLocation getTextureLocation(SpanKey key) {
        return InventoryMenu.BLOCK_ATLAS;
    }

    @Override
    public void render(SpanKey key, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        float height = SpanKey.HEIGHT * (1.0F - key.crack() / 6.0F);
        pose.pushPose();
        pose.translate(-0.3F, 0.0F, -0.3F);
        pose.scale(0.6F, height, 0.6F);
        blocks.renderSingleBlock(WEDGE, pose, buffers, light, OverlayTexture.NO_OVERLAY);
        pose.popPose();
        pose.pushPose();
        pose.translate(-0.5F, height - 0.5F, -0.5F);
        blocks.renderSingleBlock(CHAIN, pose, buffers, light, OverlayTexture.NO_OVERLAY);
        pose.popPose();
        super.render(key, yaw, partial, pose, buffers, light);
    }
}
