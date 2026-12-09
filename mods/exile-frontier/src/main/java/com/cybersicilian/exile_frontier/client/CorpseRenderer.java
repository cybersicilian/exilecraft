package com.cybersicilian.exile_frontier.client;

import com.cybersicilian.exile_frontier.corpse.LootedCorpseBlock;
import com.cybersicilian.exile_frontier.corpse.LootedCorpseBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.SkeletonModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.monster.AbstractSkeleton;

/**
 * A looted corpse: the skeleton's own model, sat on the ground with its back to what it leant on, legs out and
 * splayed, head dropped to one side, one hand in its lap and the other on the ground. Drawn still; it is long dead.
 */
public class CorpseRenderer implements BlockEntityRenderer<LootedCorpseBlockEntity> {
    private static final ResourceLocation SKIN = ResourceLocation.withDefaultNamespace("textures/entity/skeleton/skeleton.png");
    /** How far the hips sit below a standing skeleton's: legs (12 px) out flat, less the half-width of a leg. */
    private static final float SIT = 0.67f;
    /** How far back from the block's middle it sits, so its back meets the wall behind. */
    private static final float BACK = 0.22f;

    private final SkeletonModel<AbstractSkeleton> model;

    public CorpseRenderer(BlockEntityRendererProvider.Context context) {
        model = new SkeletonModel<>(context.bakeLayer(ModelLayers.SKELETON));
        pose();
    }

    /** The slump, set once: the model is ours alone and never animated. */
    private void pose() {
        model.hat.visible = false;
        model.head.xRot = 0.55f;
        model.head.yRot = 0.2f;
        model.head.zRot = 0.3f;
        model.rightArm.xRot = -0.35f;
        model.rightArm.zRot = 0.18f;
        model.leftArm.xRot = -0.95f;
        model.leftArm.yRot = 0.3f;
        model.leftArm.zRot = -0.1f;
        model.rightLeg.xRot = -1.41f;
        model.rightLeg.yRot = 0.35f;
        model.leftLeg.xRot = -1.35f;
        model.leftLeg.yRot = -0.25f;
    }

    @Override
    public void render(LootedCorpseBlockEntity corpse, float partialTick, PoseStack pose, MultiBufferSource buffers,
                       int light, int overlay) {
        Direction facing = corpse.getBlockState().getValue(LootedCorpseBlock.FACING);
        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(180 - facing.toYRot())); // as a living entity facing that way
        pose.translate(0, 0, BACK);
        pose.scale(-1, -1, 1);
        pose.translate(0, -1.501 + SIT, 0);
        model.renderToBuffer(pose, buffers.getBuffer(model.renderType(SKIN)), light, OverlayTexture.NO_OVERLAY);
        pose.popPose();
    }
}
