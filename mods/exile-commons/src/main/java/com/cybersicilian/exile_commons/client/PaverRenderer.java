package com.cybersicilian.exile_commons.client;

import com.cybersicilian.exile_commons.world.AsphaltPaver;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** Open driving platform, front hopper, twin tracks and a full-width trailing screed. */
final class PaverRenderer extends EntityRenderer<AsphaltPaver> {
    PaverRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = 1.2f;
    }

    @Override public ResourceLocation getTextureLocation(AsphaltPaver paver) { return InventoryMenu.BLOCK_ATLAS; }

    @Override
    public void render(AsphaltPaver paver, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-yaw));
        body(pose, buffers, light, Blocks.IRON_BLOCK, -1.05f, .48f, -1.15f, 2.1f, .3f, 2.3f);
        for (int side : new int[]{-1, 1}) {
            float x = side * .84f;
            body(pose, buffers, light, Blocks.POLISHED_BLACKSTONE, x - .24f, .04f, -1.08f, .48f, .48f, 2.16f);
            body(pose, buffers, light, Blocks.YELLOW_CONCRETE, x - .12f, .78f, .18f, .24f, .71f, .97f);
            body(pose, buffers, light, Blocks.IRON_BLOCK, x - .06f, .78f, -.85f, .12f, .55f, .12f);
        }
        body(pose, buffers, light, Blocks.YELLOW_CONCRETE, -.72f, .78f, 1.04f, 1.44f, .45f, .14f);
        body(pose, buffers, light, Blocks.BLACK_CONCRETE, -.37f, .78f, -.31f, .74f, .15f, .62f);
        body(pose, buffers, light, Blocks.IRON_BLOCK, -.48f, .78f, .53f, .96f, .48f, .24f);
        body(pose, buffers, light, Blocks.IRON_BLOCK, -1.48f, .05f, -1.38f, 2.96f, .28f, .26f);
        body(pose, buffers, light, Blocks.YELLOW_CONCRETE, -1.35f, .33f, -1.31f, 2.7f, .13f, .15f);
        if (paver.load() > 0)
            body(pose, buffers, light, Blocks.COAL_BLOCK, -.7f, .79f, .79f, 1.4f, .1f + .35f * paver.load() / 256, .25f);
        pose.popPose();
        super.render(paver, yaw, partial, pose, buffers, light);
    }

    private static void body(PoseStack pose, MultiBufferSource buffers, int light, Block block,
                             float x, float y, float z, float width, float height, float length) {
        pose.pushPose();
        pose.translate(x, y, z);
        pose.scale(width, height, length);
        Minecraft.getInstance().getBlockRenderer().renderSingleBlock(block.defaultBlockState(), pose, buffers,
                light, OverlayTexture.NO_OVERLAY);
        pose.popPose();
    }
}
