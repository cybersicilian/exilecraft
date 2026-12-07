package com.cybersicilian.exile_frontier.client;

import com.cybersicilian.exile_frontier.boss.matriarch.StrandPegEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * A peg of the Splinter Matriarch's web: an amethyst spike pointing out of the wall, chipped smaller with each crack
 * stage (cluster, then large, medium and small bud), standing on a column of amethyst where it has a post of its own.
 * The strand's low peg draws the strand as a taut silk ribbon 2 px wide, from itself round the knot to the high peg,
 * lit a little above the light it passes through, so a strand reads in a dark hollow.
 */
public class StrandPegRenderer extends EntityRenderer<StrandPegEntity> {
    private static final BlockState[] STAGES = {Blocks.AMETHYST_CLUSTER.defaultBlockState(),
            Blocks.LARGE_AMETHYST_BUD.defaultBlockState(), Blocks.MEDIUM_AMETHYST_BUD.defaultBlockState(),
            Blocks.SMALL_AMETHYST_BUD.defaultBlockState()};
    private static final BlockState POST = Blocks.AMETHYST_BLOCK.defaultBlockState();
    /** Half the ribbon's width: 2 px. */
    private static final float HALF = 1.0F / 16.0F;
    /** Silk: pale lilac. */
    private static final float R = 0.86F, G = 0.82F, B = 0.98F;
    /** The least block light the silk shows at. */
    private static final int SHEEN = 6;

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
        if (peg.draws()) strand(peg, pose, buffers);
        super.render(peg, yaw, partial, pose, buffers, light);
    }

    /** The strand: two segments, the peg to the knot and the knot to the far peg, each a crossed pair of ribbons. */
    private static void strand(StrandPegEntity peg, PoseStack pose, MultiBufferSource buffers) {
        Vec3 base = peg.position();
        Vec3 from = peg.eye().subtract(base), knot = peg.knot().subtract(base), far = peg.far().subtract(base);
        Matrix4f m = pose.last().pose();
        Level level = peg.level();
        int lightFrom = light(level, peg.eye()), lightKnot = light(level, peg.knot()), lightFar = light(level, peg.far());
        segment(buffers, m, from, knot, lightFrom, lightKnot);
        segment(buffers, m, knot, far, lightKnot, lightFar);
    }

    private static void segment(MultiBufferSource buffers, Matrix4f m, Vec3 a, Vec3 b, int la, int lb) {
        Vec3 along = b.subtract(a);
        Vec3 side = along.cross(new Vec3(0, 1, 0));
        side = side.lengthSqr() < 1.0E-6 ? new Vec3(HALF, 0, 0) : side.normalize().scale(HALF);
        Vec3 up = side.cross(along).normalize().scale(HALF);
        ribbon(buffers.getBuffer(RenderType.leash()), m, a, b, side, la, lb);
        ribbon(buffers.getBuffer(RenderType.leash()), m, a, b, up, la, lb);
    }

    /** One flat ribbon from {@code a} to {@code b}, {@code off} either side: a strip of two triangles. */
    private static void ribbon(VertexConsumer vc, Matrix4f m, Vec3 a, Vec3 b, Vec3 off, int la, int lb) {
        vertex(vc, m, a.subtract(off), la);
        vertex(vc, m, a.add(off), la);
        vertex(vc, m, b.subtract(off), lb);
        vertex(vc, m, b.add(off), lb);
    }

    private static void vertex(VertexConsumer vc, Matrix4f m, Vec3 p, int light) {
        vc.addVertex(m, (float) p.x, (float) p.y, (float) p.z).setColor(R, G, B, 1.0F).setLight(light);
    }

    private static int light(Level level, Vec3 at) {
        BlockPos pos = BlockPos.containing(at);
        return LightTexture.pack(Math.max(SHEEN, level.getBrightness(LightLayer.BLOCK, pos)),
                level.getBrightness(LightLayer.SKY, pos));
    }
}
