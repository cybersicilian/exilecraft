package com.cybersicilian.exile_frontier.client;

import com.cybersicilian.exile_frontier.boss.prism.EchoBellEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;

/**
 * Draws an echo bell (#3199) as a small block of bronze glass, swaying a little, until the Tolling Ring's bell model
 * is lent to it with a glass texture (the plan's renderer). A stand-in, not the art. Not compiled.
 */
public class EchoBellRenderer extends EntityRenderer<EchoBellEntity> {
    private static final float SIZE = 0.6F;
    private final BlockRenderDispatcher blocks;

    public EchoBellRenderer(EntityRendererProvider.Context context) {
        super(context);
        blocks = context.getBlockRenderDispatcher();
        shadowRadius = 0.3F;
    }

    @Override
    public void render(EchoBellEntity bell, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        pose.pushPose();
        float sway = (float) Math.sin((bell.tickCount + partialTick) * 0.15F) * 8.0F;
        pose.translate(0.0F, SIZE / 2.0F + 0.1F, 0.0F);
        pose.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(sway));
        pose.scale(SIZE, SIZE, SIZE);
        pose.translate(-0.5F, -0.5F, -0.5F);
        blocks.renderSingleBlock(Blocks.ORANGE_STAINED_GLASS.defaultBlockState(), pose, buffers, light,
                OverlayTexture.NO_OVERLAY);
        pose.popPose();
        super.render(bell, yaw, partialTick, pose, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(EchoBellEntity bell) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
