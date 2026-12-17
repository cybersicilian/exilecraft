package com.cybersicilian.exile_core.compat.supplementaries.client;

import com.cybersicilian.exile.rules.weather.Flutter;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import javax.annotation.Nullable;
import net.mehvahdjukaar.supplementaries.client.ModMaterials;
import net.mehvahdjukaar.supplementaries.common.block.tiles.FlagBlockTile;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.resources.model.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BannerPatternLayers;
import net.minecraft.world.phys.AABB;

/**
 * Draws Supplementaries' flags in the wind ({@link FlagWind}). Its own renderer turned the pose stack for each of 24
 * strips of every pattern layer; here the cloth is worked out once for a flag and each layer only lays its vertices,
 * in fewer columns the farther off it is.
 *
 * <p>Up to {@link #MOST} matching flags (colour, facing and patterns) stacked on one pole fly as a single cloth that
 * many times the size, a castle's flag. The top one draws it.
 */
public final class FlagCloth {
    /** The most flags that join into one cloth. */
    private static final int MOST = 3;
    /** How far up a pole to look for the top of a stack: a whole number of cloths. */
    private static final int TALLEST = 20 * MOST;
    /** One flag's cloth in blocks, its thickness, and its share of the 32 by 16 pattern texture. */
    private static final float LENGTH = 1.5f, HEIGHT = 1, HALF_THICK = 1 / 32f, U = 0.75f, PIXEL_U = 1 / 32f, PIXEL_V = 1 / 16f;
    /** Columns and reach (in blocks, for one flag; a bigger cloth keeps its detail farther off). */
    private static final int NEAR_COLUMNS = 12, MID_COLUMNS = 6, FAR_COLUMNS = 3;
    private static final double NEAR = 24, MID = 56;
    private static final double GUST = 0.2;

    /** The cloth being drawn. Only the render thread draws, one flag at a time. */
    private static final float[] EDGES = new float[(NEAR_COLUMNS + 1) * Flutter.STRIDE];
    private static final BlockPos.MutableBlockPos AT = new BlockPos.MutableBlockPos();

    private FlagCloth() {}

    public static void draw(FlagBlockTile flag, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        int size = size(flag);
        Level level = flag.getLevel();
        if (size == 0 || level == null) return;
        BlockPos pos = flag.getBlockPos();
        double away = Math.sqrt(Minecraft.getInstance().gameRenderer.getMainCamera().getPosition()
                .distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5)) / size;
        boolean near = away < NEAR;
        int columns = near ? NEAR_COLUMNS : away < MID ? MID_COLUMNS : FAR_COLUMNS;

        // neighbours fly out of step, and gusts cross a wall of flags one after another
        double offset = pos.getX() * 2.45 + pos.getZ() * 4.55;
        double gust = 1 + GUST * Math.sin((level.getGameTime() % 24_000 + partialTick) * Math.PI / 60 - (pos.getX() + pos.getZ()) * 0.15);
        double strength = Flutter.strength(FlagWind.strength() * Flutter.shelter(LightTexture.sky(light)) * gust);
        Flutter.cloth(EDGES, columns, LENGTH * size, strength, FlagWind.phase(partialTick) + offset);

        pose.pushPose();
        pose.translate(0.5, 1 - size, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-flag.getDirection().toYRot()));
        pose.translate(0, 0, 1 / 16f);
        PoseStack.Pose last = pose.last();
        layer(buffers, last, ModMaterials.FLAG_BASE_MATERIAL, flag.getColor(), true, near, columns, size, light, overlay);
        for (BannerPatternLayers.Layer l : flag.getPatterns().layers()) {
            layer(buffers, last, ModMaterials.FLAG_MATERIALS.apply(l.pattern().value()), l.color(), false, near, columns, size, light, overlay);
        }
        pose.popPose();
    }

    /** The space the cloth can swing through, for culling. */
    public static AABB bounds(FlagBlockTile flag) {
        int size = size(flag);
        AABB block = new AABB(flag.getBlockPos());
        if (size == 0) return block;
        Direction out = flag.getDirection();
        double reach = LENGTH * size, side = 0.4 * size;
        return block.expandTowards(0, 1 - size - 0.3 * size, 0)
                .expandTowards(out.getStepX() * reach, 0, out.getStepZ() * reach)
                .inflate(out.getStepX() == 0 ? side : 0, 0, out.getStepZ() == 0 ? side : 0);
    }

    /** How many flags this one draws for, itself included; 0 when a flag above it draws it. */
    private static int size(FlagBlockTile flag) {
        Level level = flag.getLevel();
        if (level == null) return 1;
        int above = 0;
        while (above < TALLEST && matches(level, flag, above + 1)) above++;
        if (above % MOST != 0) return 0;
        int size = 1;
        while (size < MOST && matches(level, flag, -size)) size++;
        return size;
    }

    private static boolean matches(Level level, FlagBlockTile flag, int up) {
        AT.setWithOffset(flag.getBlockPos(), 0, up, 0);
        return level.getBlockState(AT) == flag.getBlockState()
                && level.getBlockEntity(AT) instanceof FlagBlockTile other && other.getPatterns().equals(flag.getPatterns());
    }

    /** One layer over the cloth: both faces and the hems when {@code thick}, else a single sheet seen from both sides. */
    private static void layer(MultiBufferSource buffers, PoseStack.Pose pose, @Nullable Material material, DyeColor dye, boolean base,
                              boolean thick, int columns, int size, int light, int overlay) {
        if (material == null) return;
        VertexConsumer out = material.buffer(buffers,
                !base ? RenderType::entityNoOutline : thick ? RenderType::entitySolid : RenderType::entityCutoutNoCull);
        int color = dye.getTextureDiffuseColor();
        float top = HEIGHT * size, half = thick ? HALF_THICK * size : 0;
        for (int i = 0; i < columns; i++) {
            int a = i * Flutter.STRIDE, b = a + Flutter.STRIDE;
            float u0 = U * i / columns, u1 = U * (i + 1) / columns;
            edge(out, pose, a, half, 0, u0, 1, 1, color, light, overlay);
            edge(out, pose, a, half, top, u0, 0, 1, color, light, overlay);
            edge(out, pose, b, half, top, u1, 0, 1, color, light, overlay);
            edge(out, pose, b, half, 0, u1, 1, 1, color, light, overlay);
            if (!thick) continue;
            edge(out, pose, a, -half, top, u0, 0, -1, color, light, overlay);
            edge(out, pose, a, -half, 0, u0, 1, -1, color, light, overlay);
            edge(out, pose, b, -half, 0, u1, 1, -1, color, light, overlay);
            edge(out, pose, b, -half, top, u1, 0, -1, color, light, overlay);
            hem(out, pose, a, b, half, top, u0, u1, 0, PIXEL_V, 1, color, light, overlay);
            hem(out, pose, a, b, -half, 0, u0, u1, 1 - PIXEL_V, 1, -1, color, light, overlay);
        }
        if (!thick) return;
        int end = columns * Flutter.STRIDE;
        vertex(out, pose, end, -half, top, U - PIXEL_U, 0, 0, 0, 1, color, light, overlay);
        vertex(out, pose, end, -half, 0, U - PIXEL_U, 1, 0, 0, 1, color, light, overlay);
        vertex(out, pose, end, half, 0, U, 1, 0, 0, 1, color, light, overlay);
        vertex(out, pose, end, half, top, U, 0, 0, 0, 1, color, light, overlay);
    }

    /** A vertex on a face, its normal square to the cloth there. */
    private static void edge(VertexConsumer out, PoseStack.Pose pose, int edge, float side, float y, float u, float v, int facing,
                             int color, int light, int overlay) {
        float angle = EDGES[edge + 3];
        vertex(out, pose, edge, side, y, u, v, facing * Mth.cos(angle), 0,
                -facing * Mth.sin(angle), color, light, overlay);
    }

    /** The cloth's thickness along its top ({@code up} 1) or bottom (-1), from the {@code side} face to the other. */
    private static void hem(VertexConsumer out, PoseStack.Pose pose, int a, int b, float side, float y, float u0, float u1,
                            float v0, float v1, int up, int color, int light, int overlay) {
        vertex(out, pose, a, side, y, u0, v0, 0, up, 0, color, light, overlay);
        vertex(out, pose, a, -side, y, u0, v1, 0, up, 0, color, light, overlay);
        vertex(out, pose, b, -side, y, u1, v1, 0, up, 0, color, light, overlay);
        vertex(out, pose, b, side, y, u1, v0, 0, up, 0, color, light, overlay);
    }

    private static void vertex(VertexConsumer out, PoseStack.Pose pose, int edge, float side, float y, float u, float v,
                               float nx, float ny, float nz, int color, int light, int overlay) {
        out.addVertex(pose, EDGES[edge + 1] + side, y - EDGES[edge + 2], EDGES[edge]).setColor(color).setUv(u, v)
                .setOverlay(overlay).setLight(light).setNormal(pose, nx, ny, nz);
    }
}
