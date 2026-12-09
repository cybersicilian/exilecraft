package com.cybersicilian.exile_tinkers.act0.client;

import com.cybersicilian.exile.rules.knapping.CarveGrid;
import com.cybersicilian.exile.rules.knapping.PixelMask;
import com.cybersicilian.exile_tinkers.act0.carving.CarvingBlock;
import com.cybersicilian.exile_tinkers.act0.carving.CarvingBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.List;
import com.cybersicilian.exile_tinkers.forge.PixelFace;
import com.cybersicilian.exile_tinkers.forge.client.PixelCells;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Draws a carving at the pixel: each cell of stock left is a sixteenth-of-a-block column of the stock's own texture,
 * that very pixel of it, so the piece on the ground is the part's sprite being cut out. Pixels splintered by a tear are
 * darker; the part's outline is drawn round its pixels, charcoal on pale bone and chalk on wood
 * ({@link PixelCells#inkFor}), and the finished part turns above it ({@link TargetGhost}),
 * until it is done.
 */
public class CarvingRenderer implements BlockEntityRenderer<CarvingBlockEntity> {
    private static final float CELL = PixelCells.CELL;
    private static final float H = 1.5F / 16.0F;

    public CarvingRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(CarvingBlockEntity carving, float partialTick, PoseStack pose, MultiBufferSource buffers,
                       int light, int overlay) {
        Direction facing = carving.getBlockState().getValue(CarvingBlock.FACING);
        CarveGrid.Work work = carving.work();
        TextureAtlasSprite sprite = sprite(carving.display().defaultBlockState());
        VertexConsumer solid = buffers.getBuffer(RenderType.entitySolid(TextureAtlas.LOCATION_BLOCKS));
        PoseStack.Pose last = pose.last();
        PixelMask stock = work.stock();
        for (int y = 0; y < PixelMask.SIZE; y++) {
            for (int x = 0; x < PixelMask.SIZE; x++) {
                if (!stock.has(x, y)) {
                    continue;
                }
                int[] c = PixelFace.toBlock(facing, x, y);
                int shade = work.rough().has(x, y) ? 150 : 255;
                float u0 = sprite.getU(x * CELL);
                float u1 = sprite.getU((x + 1) * CELL);
                float v0 = sprite.getV(y * CELL);
                float v1 = sprite.getV((y + 1) * CELL);
                float x0 = c[0] * CELL;
                float z0 = c[1] * CELL;
                float x1 = x0 + CELL;
                float z1 = z0 + CELL;
                PixelCells.quad(solid, last, light, overlay, shade, u0, v0, u1, v1, 0, 1, 0,
                        x0, H, z0, x0, H, z1, x1, H, z1, x1, H, z0);
                int side = shade * 3 / 4;
                if (!PixelCells.in(facing, stock, c[0], c[1] - 1)) {
                    PixelCells.quad(solid, last, light, overlay, side, u0, v0, u1, v1, 0, 0, -1,
                            x1, H, z0, x1, 0, z0, x0, 0, z0, x0, H, z0);
                }
                if (!PixelCells.in(facing, stock, c[0], c[1] + 1)) {
                    PixelCells.quad(solid, last, light, overlay, side, u0, v0, u1, v1, 0, 0, 1,
                            x0, H, z1, x0, 0, z1, x1, 0, z1, x1, H, z1);
                }
                if (!PixelCells.in(facing, stock, c[0] - 1, c[1])) {
                    PixelCells.quad(solid, last, light, overlay, side, u0, v0, u1, v1, -1, 0, 0,
                            x0, H, z0, x0, 0, z0, x0, 0, z1, x0, H, z1);
                }
                if (!PixelCells.in(facing, stock, c[0] + 1, c[1])) {
                    PixelCells.quad(solid, last, light, overlay, side, u0, v0, u1, v1, 1, 0, 0,
                            x1, H, z1, x1, 0, z1, x1, 0, z0, x1, H, z0);
                }
            }
        }
        if (!work.done()) {
            PixelCells.outline(facing, work.piece(), H + 0.004F, pose, buffers.getBuffer(RenderType.lines()),
                    PixelCells.inkFor(carving.display()));
            if (carving.getLevel() != null) {
                TargetGhost.render(carving.target(), Component.empty(), carving.getBlockPos(), H, partialTick,
                        carving.getLevel(), pose, buffers, light, overlay);
            }
        }
    }

    /** The stock's side texture: wood's grain, bone's. */
    private static TextureAtlasSprite sprite(BlockState state) {
        var model = Minecraft.getInstance().getBlockRenderer().getBlockModel(state);
        List<BakedQuad> quads = model.getQuads(state, Direction.NORTH, RandomSource.create(42));
        return quads.isEmpty() ? model.getParticleIcon() : quads.getFirst().getSprite();
    }
}
