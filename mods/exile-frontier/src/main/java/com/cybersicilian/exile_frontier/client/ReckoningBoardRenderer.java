package com.cybersicilian.exile_frontier.client;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.wake.BossLadder;
import com.cybersicilian.exile_frontier.wake.ReckoningBoardBlock;
import com.cybersicilian.exile_frontier.wake.ReckoningBoardBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Lights the Reckoning Board's tubes: acts 1-5 along the top row, 6-10 along the bottom, as the plate's texture
 * (tools/textures/wake_hall.py, {@code reckoning_board}) draws them. A tube burns full Resonance blue once every boss
 * on its act's rung has fallen, and glows faintly while only some have; both breathe slowly, like the pods' lights.
 */
public class ReckoningBoardRenderer implements BlockEntityRenderer<ReckoningBoardBlockEntity> {
    private static final ResourceLocation GLOW = ExileFrontier.id("textures/block/reckoning_glow.png");
    /** Texture pixels: tube k of a row sits in column 2 + 3k; the top row's tubes span rows 2-5, the bottom's 10-13. */
    static final int FIRST_COLUMN = 2;
    static final int COLUMN_STEP = 3;
    static final int TOP_ROW = 2;
    static final int BOTTOM_ROW = 10;
    static final int TUBE_ROWS = 4;
    static final int PER_ROW = BossLadder.ACTS / 2;

    public ReckoningBoardRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(ReckoningBoardBlockEntity board, float partialTick, PoseStack pose, MultiBufferSource buffers,
                       int light, int overlay) {
        BlockState state = board.getBlockState();
        if (!(state.getBlock() instanceof ReckoningBoardBlock) || board.rungs().isEmpty()) {
            return;
        }
        Direction facing = state.getValue(ReckoningBoardBlock.FACING);
        float yRot = (facing.toYRot() + 180.0F) % 360.0F; // north = 0, as the block model is turned
        float t = board.getLevel() == null ? 0.0F : board.getLevel().getGameTime() + partialTick;
        float breath = 0.85F + 0.15F * Mth.sin(t / 30.0F);
        pose.pushPose();
        pose.translate(0.5, 0.0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-yRot));
        pose.translate(-0.5, 0.0, -0.5);
        VertexConsumer glow = buffers.getBuffer(RenderType.eyes(GLOW));
        PoseStack.Pose last = pose.last();
        for (int act = 1; act <= BossLadder.ACTS; act++) {
            int lit = board.lit(act);
            if (lit == 0) {
                continue;
            }
            int k = (act - 1) % PER_ROW;
            int row = act <= PER_ROW ? TOP_ROW : BOTTOM_ROW;
            int column = FIRST_COLUMN + COLUMN_STEP * k;
            float strength = (lit == 2 ? 1.0F : 0.4F) * breath;
            // The north face is seen from outside, so texture column c is block x from 16 - c - 1 to 16 - c.
            float x0 = (15 - column) / 16.0F;
            float x1 = (16 - column) / 16.0F;
            float y1 = (16 - row) / 16.0F;
            float y0 = (16 - row - TUBE_ROWS) / 16.0F;
            quad(glow, last, x0, y0, x1, y1, -0.002F, strength);
            if (lit == 2) { // a full tube throws a soft halo onto the plate beside it
                quad(glow, last, x0 - 1 / 16.0F, y0, x1 + 1 / 16.0F, y1, -0.001F, 0.25F * breath);
            }
        }
        pose.popPose();
    }

    /** A glowing rectangle on the board's face, both windings so it shows whatever the render type culls. */
    private static void quad(VertexConsumer vc, PoseStack.Pose pose, float x0, float y0, float x1, float y1, float z,
                             float strength) {
        int r = (int) (0x9F * strength);
        int g = (int) (0xD8 * strength);
        int b = (int) (0xFF * strength);
        vertex(vc, pose, x1, y0, z, r, g, b, 0, 1);
        vertex(vc, pose, x0, y0, z, r, g, b, 1, 1);
        vertex(vc, pose, x0, y1, z, r, g, b, 1, 0);
        vertex(vc, pose, x1, y1, z, r, g, b, 0, 0);
        vertex(vc, pose, x1, y1, z, r, g, b, 0, 0);
        vertex(vc, pose, x0, y1, z, r, g, b, 1, 0);
        vertex(vc, pose, x0, y0, z, r, g, b, 1, 1);
        vertex(vc, pose, x1, y0, z, r, g, b, 0, 1);
    }

    private static void vertex(VertexConsumer vc, PoseStack.Pose pose, float x, float y, float z, int r, int g, int b,
                               float u, float v) {
        vc.addVertex(pose, x, y, z).setColor(r, g, b, 255).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0.0F, 0.0F, -1.0F);
    }
}
