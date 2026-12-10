package com.cybersicilian.exile_frontier.client;

import com.cybersicilian.exile_frontier.moon.SurveyorEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The Surveyor (#1164), drawn from blocks until its model is made: a verdigris copper hull, a dish plate tilted on
 * its nose, its lamp (lit while it sends) and the mast standing on top, gone once cut. Reads at a distance as what
 * matters in the chase: whether the mast still stands, and whether it is sending.
 */
public class SurveyorRenderer extends EntityRenderer<SurveyorEntity> {
    private static final BlockState HULL = Blocks.WAXED_OXIDIZED_CUT_COPPER.defaultBlockState();
    private static final BlockState DISH = Blocks.DAYLIGHT_DETECTOR.defaultBlockState();
    private static final BlockState MAST = Blocks.LIGHTNING_ROD.defaultBlockState();
    private static final BlockState LAMP = Blocks.REDSTONE_LAMP.defaultBlockState();

    private final BlockRenderDispatcher blocks;

    public SurveyorRenderer(EntityRendererProvider.Context context) {
        super(context);
        blocks = context.getBlockRenderDispatcher();
        shadowRadius = 0.6F;
    }

    @Override
    public ResourceLocation getTextureLocation(SurveyorEntity surveyor) {
        return InventoryMenu.BLOCK_ATLAS;
    }

    @Override
    public void render(SurveyorEntity surveyor, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-Mth.rotLerp(partial, surveyor.yBodyRotO, surveyor.yBodyRot)));
        block(pose, buffers, light, HULL, -0.5F, 0.1F, -0.5F, 1.0F, 0.7F, 1.0F);
        // The dish plate on its nose, tilted up toward the sky it maps.
        pose.pushPose();
        pose.translate(0.0F, 0.45F, 0.5F);
        pose.mulPose(Axis.XP.rotationDegrees(-60.0F));
        block(pose, buffers, light, DISH, -0.45F, 0.0F, -0.45F, 0.9F, 1.0F, 0.9F);
        pose.popPose();
        block(pose, buffers, light, LAMP.setValue(RedstoneLampBlock.LIT, surveyor.sending()), -0.2F, 0.8F, -0.45F, 0.4F, 0.3F, 0.4F);
        if (surveyor.mastUp()) block(pose, buffers, light, MAST, -0.5F, 0.8F, -0.5F, 1.0F, 1.0F, 1.0F);
        pose.popPose();
        super.render(surveyor, yaw, partial, pose, buffers, light);
    }

    /** One block, its corner at {@code (x, y, z)}, scaled by {@code (sx, sy, sz)}. */
    private void block(PoseStack pose, MultiBufferSource buffers, int light, BlockState state, float x, float y, float z,
                       float sx, float sy, float sz) {
        pose.pushPose();
        pose.translate(x, y, z);
        pose.scale(sx, sy, sz);
        blocks.renderSingleBlock(state, pose, buffers, light, OverlayTexture.NO_OVERLAY);
        pose.popPose();
    }
}
