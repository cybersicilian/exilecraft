package com.cybersicilian.exile_frontier.client;

import com.cybersicilian.exile_frontier.boss.kaplan.KaplanEntity;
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
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Vector3f;

/**
 * Kaplan until his GeckoLib model (#2067; docs/bosses/23-kaplan.md, Model): a stand-in of stretched blocks at his true
 * size, so a fight can be read in a client. His feet (5 by 6) and legs stand where his stride puts them along the Span,
 * a plunged leg down through the deck while he is brought low; his body, the clamp on his back, his hood and mask and
 * his axe turn with him. Kneeling, or pitched forward on his hand, he is drawn lower.
 */
public class KaplanStandInRenderer extends EntityRenderer<KaplanEntity> {
    private static final BlockState FOOT = Blocks.POLISHED_BLACKSTONE.defaultBlockState();
    private static final BlockState LEG = Blocks.DARK_OAK_LOG.defaultBlockState();
    private static final BlockState COAT = Blocks.BROWN_TERRACOTTA.defaultBlockState();
    private static final BlockState CLAMP = Blocks.COAL_BLOCK.defaultBlockState();
    private static final BlockState HOOD = Blocks.BLACK_WOOL.defaultBlockState();
    private static final BlockState IRON = Blocks.IRON_BLOCK.defaultBlockState();
    private static final BlockState HAFT = Blocks.STRIPPED_OAK_LOG.defaultBlockState();
    /** His feet either side of his middle, as the stride has them. */
    private static final float FOOT_X = 5.0F;
    /** His leg's length, hip to sole: what a plunged leg drops and what kneeling folds. */
    private static final float LEG_LENGTH = 15.0F;

    private final BlockRenderDispatcher blocks;

    public KaplanStandInRenderer(EntityRendererProvider.Context context) {
        super(context);
        blocks = context.getBlockRenderDispatcher();
        shadowRadius = 0.0F;
    }

    @Override
    public ResourceLocation getTextureLocation(KaplanEntity him) {
        return InventoryMenu.BLOCK_ATLAS;
    }

    @Override
    public void render(KaplanEntity him, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        Vector3f feet = him.feet();
        KaplanEntity.Mode mode = him.mode();
        float lower = mode == KaplanEntity.Mode.KNEEL ? 8.0F : mode == KaplanEntity.Mode.LOW ? 12.0F : 0.0F;
        for (int foot = 0; foot < 2; foot++) {
            float x = foot == 0 ? -FOOT_X : FOOT_X;
            float z = foot == 0 ? feet.x : feet.y;
            float drop = Math.round(feet.z) == foot + 1 ? LEG_LENGTH + 1.0F : 0.0F;
            box(pose, buffers, light, FOOT, x - 2.5F, -drop, z - 3.0F, 5.0F, 2.0F, 6.0F);
            float leg = Math.max(2.0F, LEG_LENGTH - (drop > 0 ? 0.0F : lower));
            box(pose, buffers, light, LEG, x - 1.5F, 2.0F - drop, z - 1.5F, 3.0F, leg, 3.0F);
        }
        pose.pushPose();
        pose.translate(0.0F, -lower, 0.0F);
        pose.mulPose(Axis.YP.rotationDegrees(-Mth.rotLerp(partial, him.yBodyRotO, him.yBodyRot)));
        box(pose, buffers, light, COAT, -7.0F, 17.0F, -4.0F, 14.0F, 14.0F, 8.0F);
        box(pose, buffers, light, CLAMP, -6.0F, 19.0F, -10.0F, 12.0F, 10.0F, 6.0F);
        box(pose, buffers, light, COAT, -10.0F, 19.0F, -2.0F, 3.0F, 12.0F, 3.0F);
        box(pose, buffers, light, COAT, 7.0F, 19.0F, -2.0F, 3.0F, 12.0F, 3.0F);
        box(pose, buffers, light, HOOD, -3.5F, 31.0F, -3.5F, 7.0F, 7.0F, 7.0F);
        box(pose, buffers, light, IRON, -2.5F, 32.5F, 3.5F, 5.0F, 3.5F, 0.25F);
        box(pose, buffers, light, HAFT, 8.0F, 2.0F, 1.0F, 1.0F, 30.0F, 1.0F);
        box(pose, buffers, light, IRON, 8.0F, 26.0F, 2.0F, 1.0F, 5.0F, 5.0F);
        pose.popPose();
        super.render(him, yaw, partial, pose, buffers, light);
    }

    /** A block stretched to {@code w x h x d} with its low corner at (x, y, z) from his feet. */
    private void box(PoseStack pose, MultiBufferSource buffers, int light, BlockState state, float x, float y, float z,
            float w, float h, float d) {
        pose.pushPose();
        pose.translate(x, y, z);
        pose.scale(w, h, d);
        blocks.renderSingleBlock(state, pose, buffers, light, OverlayTexture.NO_OVERLAY);
        pose.popPose();
    }
}
