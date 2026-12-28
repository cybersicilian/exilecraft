package com.cybersicilian.exile_tinkers.forge.client;

import com.cybersicilian.exile_tinkers.act0.client.TargetGhost;
import com.cybersicilian.exile.rules.forging.DrawGrid;
import com.cybersicilian.exile.rules.knapping.PixelMask;
import com.cybersicilian.exile_tinkers.forge.Forge;
import com.cybersicilian.exile_tinkers.forge.Heat;
import com.cybersicilian.exile_tinkers.forge.PixelFace;
import com.cybersicilian.exile_tinkers.forge.Work;
import com.cybersicilian.exile_tinkers.forge.WorkpieceBlock;
import com.cybersicilian.exile_tinkers.forge.WorkpieceBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Draws the metal on the anvil. Before a part is chosen, the ingots lying across the face. Once it is, the part itself
 * lying flat over the whole face, a sixteenth of a block per pixel (its model's icon offset taken back out, so each
 * pixel sits on the cell a blow on it lands on) and its top away from the smith, drawn only as far
 * as the metal has reached and thinned pixels darker (the same marks the finished part carries, through
 * {@link MarkedModels}); the lump of ingot at its root, shrinking as it is drawn out; burrs as flecks over the line;
 * the part's outline chalked round it; and the finished part turning above the anvil ({@link TargetGhost}). Hot metal
 * is drawn full bright, so it glows on a dark anvil.
 */
public class WorkpieceRenderer implements BlockEntityRenderer<WorkpieceBlockEntity> {
    /** The part lies flat: its pixels are a sixteenth thick, centred this high. */
    private static final float LIE = 1.0F / 32.0F + 0.002F;
    private static final float TOP = WorkpieceBlock.FACE;

    public WorkpieceRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(WorkpieceBlockEntity entity, float partialTick, PoseStack pose, MultiBufferSource buffers,
                       int light, int overlay) {
        ItemStack piece = entity.piece();
        Level level = entity.getLevel();
        if (piece.isEmpty() || level == null) {
            return;
        }
        double temp = Heat.of(piece, level.getGameTime());
        int lit = temp >= WorkpieceBlock.GLOW_AT ? LightTexture.FULL_BRIGHT : light;
        Work work = piece.get(Forge.WORK.get());
        ItemStack shown = entity.shown();
        ItemRenderer items = Minecraft.getInstance().getItemRenderer();
        if (work == null || shown.isEmpty()) {
            ingots(entity, piece, pose, buffers, lit, overlay, items, level);
            return;
        }
        Direction facing = WorkpieceBlock.smithFacing(entity.getBlockState());
        DrawGrid.Work draw = work.draw();
        BakedModel model = items.getModel(shown, level, null, 0);
        float[] shift = PixelQuads.spriteShift(model.getQuads(null, null, RandomSource.create(42)));
        pose.pushPose();
        pose.translate(0.5, LIE, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(PixelFace.yaw(facing)));
        pose.mulPose(Axis.XP.rotationDegrees(-90));
        pose.translate(-shift[0], -shift[1], 0.0F);   // the part's own icon offset back out: pixel on cell
        items.renderStatic(shown, ItemDisplayContext.NONE, lit, overlay, pose, buffers, level, 0);
        pose.popPose();

        float left = draw.reserve() / (float) Math.max(1, DrawGrid.Work.startReserve(draw.piece()));
        int[] root = PixelFace.toBlock(facing, draw.rootX(), draw.rootY());
        pose.pushPose();
        pose.translate((root[0] + 0.5) * PixelCells.CELL, TOP + 0.02, (root[1] + 0.5) * PixelCells.CELL);
        pose.mulPose(Axis.YP.rotationDegrees(PixelFace.yaw(facing)));
        pose.mulPose(Axis.XP.rotationDegrees(90));
        float k = 0.15F + 0.3F * Math.max(0.0F, left);
        pose.scale(k, k, k);
        items.renderStatic(piece.copyWithCount(1), ItemDisplayContext.FIXED, lit, overlay, pose, buffers, level, 0);
        pose.popPose();

        HeatGlow.anvil(facing, draw.metal(), temp, TOP + 0.001F, pose, buffers);   // the heat's colour (#300)
        burrs(facing, draw, model.getParticleIcon(), pose, buffers, lit, overlay);
        VertexConsumer lines = buffers.getBuffer(RenderType.lines());
        PixelCells.outline(facing, draw.piece(), TOP, pose, lines);
        marks(facing, draw, pose, lines, entity.workable(level.getGameTime()));
        aim(entity, facing, draw, pose, lines);
        TargetGhost.render(entity.target(), Component.empty(), entity.getBlockPos(), TOP, partialTick, level, pose,
                buffers, light, overlay);
    }

    /** Frame the actual cell under the hammer, even at an angle. No hint about which blow is best. */
    private static void aim(WorkpieceBlockEntity entity, Direction facing, DrawGrid.Work draw,
                            PoseStack pose, VertexConsumer lines) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !mc.player.getMainHandItem().is(Forge.HAMMERS)
                || !(mc.hitResult instanceof net.minecraft.world.phys.BlockHitResult hit)
                || hit.getType() != net.minecraft.world.phys.HitResult.Type.BLOCK
                || !hit.getBlockPos().equals(entity.getBlockPos())) return;
        int[] at = WorkpieceBlock.pixel(entity.getBlockState(), hit.getBlockPos(), hit.getLocation());
        int[] block = PixelFace.toBlock(facing, at[0], at[1]);
        float c = PixelCells.CELL, x = block[0] * c, z = block[1] * c, y = TOP + 0.008f;
        int ink = 0xFFFFDB78;
        PoseStack.Pose p = pose.last();
        PixelCells.line(lines, p, ink, x, y, z, x + c, y, z);
        PixelCells.line(lines, p, ink, x + c, y, z, x + c, y, z + c);
        PixelCells.line(lines, p, ink, x + c, y, z + c, x, y, z + c);
        PixelCells.line(lines, p, ink, x, y, z + c, x, y, z);
        if (!draw.piece().has(at[0], at[1]) || draw.metal().has(at[0], at[1]))
            PixelCells.line(lines, p, ink, x, y, z, x + c, y, z + c);
    }

    /** Chalk ticks on the drawable edge become short dashes when the work needs reheating. */
    private static void marks(Direction facing, DrawGrid.Work draw, PoseStack pose, VertexConsumer lines, boolean workable) {
        PoseStack.Pose last = pose.last();
        float c = PixelCells.CELL;
        float h = TOP + 0.004F;
        PixelMask frontier = draw.frontier();
        for (int y = 0; y < PixelMask.SIZE; y++) {
            for (int x = 0; x < PixelMask.SIZE; x++) {
                if (!frontier.has(x, y)) continue;
                int[] cell = PixelFace.toBlock(facing, x, y);
                float cx = (cell[0] + 0.5F) * c;
                float cz = (cell[1] + 0.5F) * c;
                PixelCells.line(lines, last, cx - c * 0.22F, h, cz, cx + c * 0.22F, h, cz);
                if (workable) PixelCells.line(lines, last, cx, h, cz - c * 0.22F, cx, h, cz + c * 0.22F);
            }
        }
        // Keep the bar outside the 16x16 working face, on the smith's side.
        float progress = draw.metal().count() / (float) Math.max(1, draw.piece().count());
        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(PixelFace.yaw(facing)));
        PoseStack.Pose bar = pose.last();
        PixelCells.line(lines, bar, -0.4F, h, 0.52F, 0.4F, h, 0.52F);
        if (progress > 0) PixelCells.line(lines, bar, -0.4F, h, 0.54F, -0.4F + 0.8F * progress, h, 0.54F);
        pose.popPose();
    }

    /** Metal thrown over the line: a fleck of the part's own colour on each pixel of it. */
    private static void burrs(Direction facing, DrawGrid.Work draw, TextureAtlasSprite sprite, PoseStack pose,
                              MultiBufferSource buffers, int light, int overlay) {
        if (draw.burrs().isEmpty()) {
            return;
        }
        VertexConsumer solid = buffers.getBuffer(RenderType.entitySolid(TextureAtlas.LOCATION_BLOCKS));
        PoseStack.Pose last = pose.last();
        float u = sprite.getU((draw.rootX() + 0.5F) / PixelMask.SIZE);
        float v = sprite.getV((draw.rootY() + 0.5F) / PixelMask.SIZE);
        float c = PixelCells.CELL;
        float h = TOP - 0.01F;
        for (int y = 0; y < PixelMask.SIZE; y++) {
            for (int x = 0; x < PixelMask.SIZE; x++) {
                if (!draw.burrs().has(x, y)) {
                    continue;
                }
                int[] b = PixelFace.toBlock(facing, x, y);
                float x0 = b[0] * c + c * 0.2F;
                float z0 = b[1] * c + c * 0.2F;
                float x1 = x0 + c * 0.6F;
                float z1 = z0 + c * 0.6F;
                PixelCells.quad(solid, last, light, overlay, 170, u, v, u, v, 0, 1, 0,
                        x0, h, z0, x0, h, z1, x1, h, z1, x1, h, z0);
            }
        }
    }

    /** The ingots lying flat across the face, along the smith's left-right axis, one beside the next. */
    private static void ingots(WorkpieceBlockEntity entity, ItemStack piece, PoseStack pose, MultiBufferSource buffers,
                               int light, int overlay, ItemRenderer items, Level level) {
        int shown = Math.min(piece.getCount(), 4);
        Direction right = entity.getBlockState().getValue(WorkpieceBlock.FACING);
        ItemStack one = piece.copyWithCount(1);
        pose.pushPose();
        pose.translate(0.5, 0.04, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-right.toYRot()));
        for (int i = 0; i < shown; i++) {
            pose.pushPose();
            pose.translate(0.0, i * 0.03, (i - (shown - 1) / 2.0) * 0.12);
            pose.mulPose(Axis.XP.rotationDegrees(90));
            pose.scale(0.55F, 0.55F, 0.55F);
            items.renderStatic(one, ItemDisplayContext.FIXED, light, overlay, pose, buffers, level, 0);
            pose.popPose();
        }
        pose.popPose();
    }
}
