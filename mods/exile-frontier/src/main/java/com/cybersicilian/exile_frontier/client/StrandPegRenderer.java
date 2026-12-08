package com.cybersicilian.exile_frontier.client;

import com.cybersicilian.exile_frontier.boss.matriarch.StrandPegEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * A peg of the Splinter Matriarch's web: an amethyst spike pointing out of the wall, chipped smaller with each crack
 * stage (cluster, then large, medium and small bud), standing on a column of amethyst where it has a post of its own.
 * The strand's low peg draws the strand, from itself round the knot to the high peg, and its share of the web's silk
 * round it (hub, knot ring, capture spiral): {@link WebSilk}.
 */
public class StrandPegRenderer extends EntityRenderer<StrandPegEntity> {
    private static final BlockState[] STAGES = {Blocks.AMETHYST_CLUSTER.defaultBlockState(),
            Blocks.LARGE_AMETHYST_BUD.defaultBlockState(), Blocks.MEDIUM_AMETHYST_BUD.defaultBlockState(),
            Blocks.SMALL_AMETHYST_BUD.defaultBlockState()};
    private static final BlockState POST = Blocks.AMETHYST_BLOCK.defaultBlockState();

    private final BlockRenderDispatcher blocks;

    public StrandPegRenderer(EntityRendererProvider.Context context) {
        super(context);
        blocks = context.getBlockRenderDispatcher();
        shadowRadius = 0.0F;
    }

    @Override
    public ResourceLocation getTextureLocation(StrandPegEntity peg) {
        return InventoryMenu.BLOCK_ATLAS;
    }

    @Override
    public void render(StrandPegEntity peg, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        Direction facing = peg.facing();
        BlockState spike = STAGES[Math.min(STAGES.length - 1, peg.crack())].setValue(AmethystClusterBlock.FACING, facing);
        // The spike's base sits on the wall (or the post's top): the block is drawn a fifth of a block back along its facing.
        pose.pushPose();
        Vec3 out = Vec3.atLowerCornerOf(facing.getNormal()).scale(0.2);
        pose.translate(-0.5 + out.x, -0.2 + out.y, -0.5 + out.z);
        blocks.renderSingleBlock(spike, pose, buffers, light, OverlayTexture.NO_OVERLAY);
        for (int i = 1; i <= peg.post(); i++) {
            pose.translate(0, -1, 0);
            blocks.renderSingleBlock(POST, pose, buffers, light, OverlayTexture.NO_OVERLAY);
        }
        pose.popPose();
        if (peg.draws()) WebSilk.draw(peg, pose, buffers);
        super.render(peg, yaw, partial, pose, buffers, light);
    }
}
