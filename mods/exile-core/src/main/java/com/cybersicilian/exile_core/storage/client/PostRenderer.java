package com.cybersicilian.exile_core.storage.client;

import com.cybersicilian.exile_core.storage.StickPostBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

/**
 * A stick post in the world. Each rope tied to it is drawn by the post at its lower-keyed end: twine strung from
 * post top to post top, sagging in the middle, as two crossed ribbons so it reads from any side. The corner post that
 * owns a stockpile also draws its trodden floor (a scatter of coarse earth over the ground inside the posts, drawn
 * only, the real blocks unchanged) and hangs the tally slate on its outward side: a chalk bar for how full the
 * stockpile is out of cells x per_cell, and a chalk line per kind (most first) with a little picture of the block and
 * tally marks, or a number past 20. Everything is lit by the world, so it reads by day and by torchlight.
 *
 * <p>Buffers: a {@link MultiBufferSource} may end a batch when another render type is asked for, so each group of
 * geometry fetches its buffer right before drawing and never holds it across another type.
 */
public final class PostRenderer implements BlockEntityRenderer<StickPostBlockEntity> {
    private static final ResourceLocation WOOD = CordonMesh.tex("tally_frame"), SLATE = CordonMesh.tex("tally_slate"),
            CHALK = CordonMesh.tex("tally_chalk");

    /** Slate units: 1/120 of a block, about a sign's text pixel. */
    private static final float PX = 1 / 120f;
    private static final int CHALK_INK = 0xFFE6E2D6, FLOOR_ALPHA = 150;

    private final Font font;
    private final ItemRenderer items;

    public PostRenderer(BlockEntityRendererProvider.Context ctx) {
        this.font = ctx.getFont();
        this.items = ctx.getItemRenderer();
    }

    @Override
    public void render(StickPostBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        Level level = be.getLevel();
        if (level == null) return;
        BlockPos p = be.getBlockPos();
        List<StickPostBlockEntity.Rope> ropes = be.ropes();
        if (!ropes.isEmpty()) {
            VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(CordonMesh.ROPE));
            float y = CordonMesh.ROPE_Y;
            for (StickPostBlockEntity.Rope r : ropes) {
                if (r.to().asLong() < p.asLong()) continue;   // the other end draws it
                CordonMesh.span(vc, pose.last(), level, p.getX(), p.getY(), p.getZ(), 0.5f, y, 0.5f,
                        r.to().getX() - p.getX() + 0.5f, y, r.to().getZ() - p.getZ() + 0.5f, 0xFFFFFF, 255);
            }
        }
        AABB ground = be.ground();
        if (ground != null) {
            floor(pose, buffers, level, p, ground);
            slate(be, pose, buffers, light, ground);
        }
    }

    // --- floor ------------------------------------------------------------------------------------------------

    /** Trodden earth over each ground cell that stands on something, just above the floor. */
    private static void floor(PoseStack pose, MultiBufferSource buffers, Level level, BlockPos o, AABB ground) {
        CordonMesh.floor(buffers.getBuffer(RenderType.entityTranslucent(CordonMesh.FLOOR)), pose.last(), level,
                o.getX(), o.getY(), o.getZ(), (int) ground.minX, (int) ground.minZ, (int) ground.maxX, (int) ground.maxZ,
                o.getY(), FLOOR_ALPHA);
    }

    private static void v(VertexConsumer vc, PoseStack.Pose pose, float x, float y, float z, float u, float v, int alpha,
                          int light, float nx, float ny, float nz) {
        CordonMesh.vertex(vc, pose, x, y, z, u, v, 0xFFFFFF, alpha, light, nx, ny, nz);
    }

    // --- the tally slate --------------------------------------------------------------------------------------

    private static void frame(MultiBufferSource buffers, PoseStack.Pose pose, float w, float h, float rim, int light) {
        rect(buffers.getBuffer(RenderType.entityCutoutNoCull(WOOD)), pose, -w, -h, w, h, 0, light);
        rect(buffers.getBuffer(RenderType.entityCutoutNoCull(SLATE)), pose, rim - w, rim - h, w - rim, h - rim, 0.5f, light);
    }

    /** A small version of the tally. The floor reads across, the double arrow measures usable height. */
    static void dimensions(Font font, PoseStack pose, MultiBufferSource buffers, AABB ground) {
        String floor = (int) ground.getXsize() + "×" + (int) ground.getZsize();
        String height = Integer.toString((int) ground.getYsize());
        int light = LightTexture.FULL_BRIGHT;
        int floorWidth = font.width(floor), heightWidth = font.width(height);
        float left = -(floorWidth + 15 + heightWidth) / 2f;
        PoseStack.Pose face = pose.last();
        frame(buffers, face, 5 - left, 9, 2, light);

        // Draw the arrow in chalk so its weight and alignment survive a font pack change.
        VertexConsumer chalk = buffers.getBuffer(RenderType.entityCutoutNoCull(CHALK));
        float x = left + floorWidth + 10;
        rect(chalk, face, x - 0.5f, -4.5f, x + 0.5f, 4.5f, 1, light);
        for (int end = -1; end <= 1; end += 2) {
            for (int step = 1; step <= 2; step++) {
                float y = end * (4 - step);
                rect(chalk, face, x - step - 0.5f, y - 0.5f, x - step + 0.5f, y + 0.5f, 1, light);
                rect(chalk, face, x + step - 0.5f, y - 0.5f, x + step + 0.5f, y + 0.5f, 1, light);
            }
        }
        pose.pushPose();
        pose.translate(0, 0, 1.2f);
        pose.scale(1, -1, 1);
        font.drawInBatch(floor, left, -3.5f, CHALK_INK, false, pose.last().pose(), buffers, Font.DisplayMode.NORMAL, 0, light);
        font.drawInBatch(height, x + 5, -3.5f, 0xFFFFDE81, false, pose.last().pose(), buffers, Font.DisplayMode.NORMAL, 0, light);
        pose.popPose();
    }

    private void slate(StickPostBlockEntity be, PoseStack pose, MultiBufferSource buffers, int light, AABB ground) {
        BlockPos p = be.getBlockPos();
        // Hang it on the side of the post facing away from the stockpile, so it reads from outside the cordon.
        double ox = p.getX() + 0.5 - ground.getCenter().x, oz = p.getZ() + 0.5 - ground.getCenter().z;
        float yaw = Math.abs(oz) >= Math.abs(ox) ? (oz >= 0 ? 0 : 180) : (ox >= 0 ? 90 : -90);

        pose.pushPose();
        pose.translate(0.5, 0.48, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(yaw));
        pose.translate(0, 0, 0.08);
        pose.scale(PX, PX, PX);
        PoseStack.Pose last = pose.last();

        frame(buffers, last, 30, 24, 3, light);

        List<StickPostBlockEntity.TallyLine> lines = be.lines();
        VertexConsumer chalk = buffers.getBuffer(RenderType.entityCutoutNoCull(CHALK));
        // How full: a chalk box along the top, filled as far as the stockpile is.
        rect(chalk, last, -24, 17, 24, 18, 1, light);
        rect(chalk, last, -24, 12, 24, 13, 1, light);
        rect(chalk, last, -24, 12, -23, 18, 1, light);
        rect(chalk, last, 23, 12, 24, 18, 1, light);
        if (be.capacity() > 0 && be.used() > 0) {
            float w = 46f * Math.min(1f, be.used() / (float) be.capacity());
            rect(chalk, last, -23, 13, -23 + Math.max(1, w), 17, 1, light);
        }
        for (int i = 0; i < lines.size(); i++) {
            int n = lines.get(i).count();
            if (n <= 20) tally(chalk, last, -13, 9 - i * 10, n, light);
        }
        // Then the pictures and the numbers, each its own render type.
        for (int i = 0; i < lines.size(); i++) {
            StickPostBlockEntity.TallyLine line = lines.get(i);
            float top = 9 - i * 10;
            pose.pushPose();
            pose.translate(-20, top - 4, 2.5f);
            pose.scale(8, 8, 0.4f);
            items.renderStatic(new ItemStack(line.item()), ItemDisplayContext.GUI, light, OverlayTexture.NO_OVERLAY, pose,
                    buffers, be.getLevel(), 0);
            pose.popPose();
            if (line.count() > 20) {
                pose.pushPose();
                pose.translate(-13, top - 0.5f, 1.2f);
                pose.scale(1, -1, 1);
                font.drawInBatch(String.valueOf(line.count()), 0, 0, CHALK_INK, false, pose.last().pose(), buffers,
                        Font.DisplayMode.NORMAL, 0, light);
                pose.popPose();
            }
        }
        if (be.kinds() > lines.size()) {
            pose.pushPose();
            pose.translate(14, -12.5f, 1.2f);
            pose.scale(0.75f, -0.75f, 0.75f);
            font.drawInBatch("+" + (be.kinds() - lines.size()), 0, 0, CHALK_INK, false, pose.last().pose(), buffers,
                    Font.DisplayMode.NORMAL, 0, light);
            pose.popPose();
        }
        pose.popPose();
    }

    /** Chalk tally marks, four strokes and a slash per five, starting at {@code x} with the row's top at {@code top}. */
    private static void tally(VertexConsumer vc, PoseStack.Pose pose, float x, float top, int n, int light) {
        for (int g = 0; g * 5 < n; g++) {
            float gx = x + g * 10;
            int strokes = Math.min(4, n - g * 5);
            for (int k = 0; k < strokes; k++) rect(vc, pose, gx + k * 2, top - 8, gx + k * 2 + 1, top - 1, 1, light);
            if (n - g * 5 >= 5) {
                // The fifth mark slashes across the four.
                quad(vc, pose, gx - 1, top - 7, gx + 8, top - 2.5f, gx + 8, top - 1.5f, gx - 1, top - 6, 1.3f, light);
            }
        }
    }

    private static void rect(VertexConsumer vc, PoseStack.Pose pose, float x0, float y0, float x1, float y1, float z, int light) {
        quad(vc, pose, x0, y0, x1, y0, x1, y1, x0, y1, z, light);
    }

    private static void quad(VertexConsumer vc, PoseStack.Pose pose, float ax, float ay, float bx, float by, float cx, float cy,
                             float dx, float dy, float z, int light) {
        float s = 1 / 64f;   // texture: a block texel per ~4 slate units, so grain shows
        v(vc, pose, ax, ay, z, ax * s + 0.5f, 0.5f - ay * s, 255, light, 0, 0, 1);
        v(vc, pose, bx, by, z, bx * s + 0.5f, 0.5f - by * s, 255, light, 0, 0, 1);
        v(vc, pose, cx, cy, z, cx * s + 0.5f, 0.5f - cy * s, 255, light, 0, 0, 1);
        v(vc, pose, dx, dy, z, dx * s + 0.5f, 0.5f - dy * s, 255, light, 0, 0, 1);
    }

    // --- culling ----------------------------------------------------------------------------------------------

    @Override
    public boolean shouldRenderOffScreen(StickPostBlockEntity be) { return true; }

    @Override
    public AABB getRenderBoundingBox(StickPostBlockEntity be) {
        BlockPos p = be.getBlockPos();
        AABB box = new AABB(p);
        for (StickPostBlockEntity.Rope r : be.ropes()) box = box.minmax(new AABB(r.to()));
        AABB ground = be.ground();
        if (ground != null) box = box.minmax(ground);
        return box.inflate(0.5);
    }
}
