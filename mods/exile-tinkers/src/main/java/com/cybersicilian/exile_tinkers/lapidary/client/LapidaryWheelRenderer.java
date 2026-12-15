package com.cybersicilian.exile_tinkers.lapidary.client;

import com.cybersicilian.exile.rules.gemcutting.LapGrid;
import com.cybersicilian.exile.rules.knapping.PixelMask;
import com.cybersicilian.exile_tinkers.forge.PixelFace;
import com.cybersicilian.exile_tinkers.forge.client.PixelCells;
import com.cybersicilian.exile_tinkers.lapidary.LapidaryWheelBlock;
import com.cybersicilian.exile_tinkers.lapidary.LapidaryWheelBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;

/**
 * Draws what lies on the lapidary wheel (#683). A stone being cut is drawn at the pixel, the way a carving is: each
 * cell left is a sixteenth-of-a-block tile on the lap, the cells to grind pale and the gem's own cells darker, with
 * the gem's outline chalked round them and the heart, which shatters the stone, ringed in charcoal. A cut gem waiting
 * on its materials lies flat in the middle, and what has been laid beside it (or a parcel still short) lies along the
 * near edge.
 */
public class LapidaryWheelRenderer implements BlockEntityRenderer<LapidaryWheelBlockEntity> {
    private static final float CELL = PixelCells.CELL;
    private static final float BASE = (float) LapidaryWheelBlock.HEIGHT;
    /** The stone's thickness on the lap. */
    private static final float THICK = 1.0F / 16.0F;

    public LapidaryWheelRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(LapidaryWheelBlockEntity wheel, float partialTick, PoseStack pose, MultiBufferSource buffers,
                       int light, int overlay) {
        Direction facing = wheel.getBlockState().getValue(LapidaryWheelBlock.FACING);
        LapGrid.Work work = wheel.work();
        if (work != null) {
            stone(work, facing, pose, buffers, light, overlay);
        } else if (!wheel.stone().isEmpty()) {
            flat(wheel.stone(), 0.5F, 0.5F, 0.6F, facing, wheel, pose, buffers, light, overlay);
        }
        List<ItemStack> beside = wheel.beside();
        for (int i = 0; i < beside.size(); i++) {
            // along the near edge, left to right as the cutter sees it
            int[] c = PixelFace.toBlock(facing, 2 + i * 4, 14);
            flat(beside.get(i), (c[0] + 0.5F) * CELL, (c[1] + 0.5F) * CELL, 0.25F, facing, wheel, pose, buffers,
                    light, overlay);
        }
    }

    private static void stone(LapGrid.Work work, Direction facing, PoseStack pose, MultiBufferSource buffers,
                              int light, int overlay) {
        TextureAtlasSprite sprite = Minecraft.getInstance().getBlockRenderer()
                .getBlockModel(Blocks.AMETHYST_BLOCK.defaultBlockState()).getParticleIcon();
        VertexConsumer solid = buffers.getBuffer(RenderType.entitySolid(TextureAtlas.LOCATION_BLOCKS));
        PoseStack.Pose last = pose.last();
        PixelMask left = work.stone();
        float top = BASE + THICK;
        for (int y = 0; y < PixelMask.SIZE; y++) {
            for (int x = 0; x < PixelMask.SIZE; x++) {
                if (!left.has(x, y)) {
                    continue;
                }
                int[] c = PixelFace.toBlock(facing, x, y);
                int shade = work.body().has(x, y) ? 170 : 255;
                float u0 = sprite.getU(x * CELL);
                float u1 = sprite.getU((x + 1) * CELL);
                float v0 = sprite.getV(y * CELL);
                float v1 = sprite.getV((y + 1) * CELL);
                float x0 = c[0] * CELL;
                float z0 = c[1] * CELL;
                float x1 = x0 + CELL;
                float z1 = z0 + CELL;
                PixelCells.quad(solid, last, light, overlay, shade, u0, v0, u1, v1, 0, 1, 0,
                        x0, top, z0, x0, top, z1, x1, top, z1, x1, top, z0);
                int side = shade * 3 / 4;
                if (!PixelCells.in(facing, left, c[0], c[1] - 1)) {
                    PixelCells.quad(solid, last, light, overlay, side, u0, v0, u1, v1, 0, 0, -1,
                            x1, top, z0, x1, BASE, z0, x0, BASE, z0, x0, top, z0);
                }
                if (!PixelCells.in(facing, left, c[0], c[1] + 1)) {
                    PixelCells.quad(solid, last, light, overlay, side, u0, v0, u1, v1, 0, 0, 1,
                            x0, top, z1, x0, BASE, z1, x1, BASE, z1, x1, top, z1);
                }
                if (!PixelCells.in(facing, left, c[0] - 1, c[1])) {
                    PixelCells.quad(solid, last, light, overlay, side, u0, v0, u1, v1, -1, 0, 0,
                            x0, top, z0, x0, BASE, z0, x0, BASE, z1, x0, top, z1);
                }
                if (!PixelCells.in(facing, left, c[0] + 1, c[1])) {
                    PixelCells.quad(solid, last, light, overlay, side, u0, v0, u1, v1, 1, 0, 0,
                            x1, top, z1, x1, BASE, z1, x1, BASE, z0, x1, top, z0);
                }
            }
        }
        VertexConsumer lines = buffers.getBuffer(RenderType.lines());
        PixelCells.outline(facing, work.body(), top + 0.004F, pose, lines, PixelCells.CHALK);
        if (!work.heart().isEmpty()) {
            PixelCells.outline(facing, work.heart(), top + 0.005F, pose, lines, PixelCells.CHARCOAL);
        }
    }

    /** An item lying flat on the lap at block (x, z), its top away from the cutter. */
    private static void flat(ItemStack stack, float x, float z, float scale, Direction facing,
                             LapidaryWheelBlockEntity wheel, PoseStack pose, MultiBufferSource buffers, int light,
                             int overlay) {
        pose.pushPose();
        pose.translate(x, BASE + 0.02F, z);
        pose.mulPose(Axis.YP.rotationDegrees(PixelFace.yaw(facing)));
        pose.mulPose(Axis.XP.rotationDegrees(90.0F));
        pose.scale(scale, scale, scale);
        Minecraft.getInstance().getItemRenderer().renderStatic(stack, ItemDisplayContext.FIXED, light, overlay, pose,
                buffers, wheel.getLevel(), 0);
        pose.popPose();
    }
}
