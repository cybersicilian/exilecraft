package com.cybersicilian.exile_core.storage.client;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.storage.StickPostBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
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
    static final ResourceLocation ROPE = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "textures/entity/stockpile_rope.png");
    private static final ResourceLocation WOOD = ResourceLocation.withDefaultNamespace("textures/block/stripped_spruce_log.png");
    private static final ResourceLocation SLATE = ResourceLocation.withDefaultNamespace("textures/block/smooth_basalt.png");
    private static final ResourceLocation CHALK = ResourceLocation.withDefaultNamespace("textures/block/calcite.png");
    private static final ResourceLocation FLOOR = ResourceLocation.withDefaultNamespace("textures/block/coarse_dirt.png");

    /** Rope height above the post's floor (the post is 13/16 tall) and its half-thickness. */
    private static final float ROPE_Y = 0.75f, ROPE_W = 0.04f;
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
            VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(ROPE));
            for (StickPostBlockEntity.Rope r : ropes) {
                if (r.to().asLong() < p.asLong()) continue;   // the other end draws it
                rope(vc, pose.last(), level, p, 0.5f, 0.5f, r.to().getX() - p.getX() + 0.5f, r.to().getZ() - p.getZ() + 0.5f);
            }
        }
        AABB ground = be.ground();
        if (ground != null) {
            floor(pose, buffers, level, p, ground);
            slate(be, pose, buffers, light, ground);
        }
    }

    // --- rope -------------------------------------------------------------------------------------------------

    /** One sagging span of rope from (ax, az) to (bx, bz), both at rope height, in the post's local space. */
    private static void rope(VertexConsumer vc, PoseStack.Pose pose, Level level, BlockPos o, float ax, float az, float bx, float bz) {
        float dx = bx - ax, dz = bz - az, len = Mth.sqrt(dx * dx + dz * dz);
        if (len < 1.0e-3f) return;
        int n = Math.max(2, Mth.ceil(len * 3));
        float sag = Math.min(0.3f, 0.04f * len);
        float nx = -dz / len, nz = dx / len;              // horizontal, across the span
        float px = nx * ROPE_W, pz = nz * ROPE_W;
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int i = 0; i < n; i++) {
            float t0 = i / (float) n, t1 = (i + 1) / (float) n;
            float sx = ax + dx * t0, sz = az + dz * t0, sy = ROPE_Y - sag * 4 * t0 * (1 - t0);
            float ex = ax + dx * t1, ez = az + dz * t1, ey = ROPE_Y - sag * 4 * t1 * (1 - t1);
            at.set(o.getX() + Mth.floor((sx + ex) / 2), o.getY() + Mth.floor((sy + ey) / 2), o.getZ() + Mth.floor((sz + ez) / 2));
            int light = LevelRenderer.getLightColor(level, at);
            // Upright ribbon.
            v(vc, pose, sx, sy - ROPE_W, sz, 0, 0, 255, light, nx, 0, nz);
            v(vc, pose, ex, ey - ROPE_W, ez, 0, 1, 255, light, nx, 0, nz);
            v(vc, pose, ex, ey + ROPE_W, ez, 1, 1, 255, light, nx, 0, nz);
            v(vc, pose, sx, sy + ROPE_W, sz, 1, 0, 255, light, nx, 0, nz);
            // Flat ribbon.
            v(vc, pose, sx - px, sy, sz - pz, 0, 0, 255, light, 0, 1, 0);
            v(vc, pose, ex - px, ey, ez - pz, 0, 1, 255, light, 0, 1, 0);
            v(vc, pose, ex + px, ey, ez + pz, 1, 1, 255, light, 0, 1, 0);
            v(vc, pose, sx + px, sy, sz + pz, 1, 0, 255, light, 0, 1, 0);
        }
    }

    private static void v(VertexConsumer vc, PoseStack.Pose pose, float x, float y, float z, float u, float v, int alpha,
                          int light, float nx, float ny, float nz) {
        vc.addVertex(pose, x, y, z).setColor(255, 255, 255, alpha).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light).setNormal(pose, nx, ny, nz);
    }

    // --- floor ------------------------------------------------------------------------------------------------

    /** Trodden earth over each ground cell that stands on something, just above the floor. */
    private static void floor(PoseStack pose, MultiBufferSource buffers, Level level, BlockPos o, AABB ground) {
        VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucent(FLOOR));
        PoseStack.Pose last = pose.last();
        BlockPos.MutableBlockPos cell = new BlockPos.MutableBlockPos();
        int y = o.getY();
        float fy = 0.02f;
        for (int x = (int) ground.minX; x < (int) ground.maxX; x++) {
            for (int z = (int) ground.minZ; z < (int) ground.maxZ; z++) {
                cell.set(x, y - 1, z);
                if (level.getBlockState(cell).isAir()) continue;
                cell.set(x, y, z);
                int light = LevelRenderer.getLightColor(level, cell);
                float x0 = x - o.getX(), z0 = z - o.getZ();
                v(vc, last, x0, fy, z0, 0, 0, FLOOR_ALPHA, light, 0, 1, 0);
                v(vc, last, x0, fy, z0 + 1, 0, 1, FLOOR_ALPHA, light, 0, 1, 0);
                v(vc, last, x0 + 1, fy, z0 + 1, 1, 1, FLOOR_ALPHA, light, 0, 1, 0);
                v(vc, last, x0 + 1, fy, z0, 1, 0, FLOOR_ALPHA, light, 0, 1, 0);
            }
        }
    }

    // --- the tally slate --------------------------------------------------------------------------------------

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

        rect(buffers.getBuffer(RenderType.entityCutoutNoCull(WOOD)), last, -30, -24, 30, 24, 0, light);
        rect(buffers.getBuffer(RenderType.entityCutoutNoCull(SLATE)), last, -27, -21, 27, 21, 0.5f, light);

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
