package com.cybersicilian.exile_core.power.lumen.client;

import com.cybersicilian.exile.rules.belt.Lumen;
import com.cybersicilian.exile_core.power.lumen.LumenCargo;
import com.cybersicilian.exile_core.power.lumen.LumenLensBlockEntity;
import com.cybersicilian.exile_core.power.lumen.LumenPath;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;

/**
 * Draws a lumen (#2419) as one translucent strip of boxes, one a straight run, glowing pale cyan; on its 2-second warning
 * it flickers. Carried items turn slowly in the channel and fluid and gas parcels are small tinted globes. Where each is
 * follows from the time it entered ({@link LumenCargo#at}), so nothing is sent per tick.
 */
public final class LumenRenderer implements BlockEntityRenderer<LumenLensBlockEntity> {
    private static final float HALF = 0.3f;
    private static final float GLOBE = 0.16f;
    private static final float R = 0.62f, G = 0.92f, B = 1.0f;

    public LumenRenderer(BlockEntityRendererProvider.Context ctx) {}

    @Override
    public void render(LumenLensBlockEntity be, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        Level level = be.getLevel();
        LumenPath path = be.path();
        if (level == null || path.isEmpty() || be.phase() == Lumen.Phase.OUT) return;
        long now = level.getGameTime();
        float alpha = be.phase() == Lumen.Phase.LIT ? 0.28f : (Math.floorMod(now / 2 + be.getBlockPos().asLong(), 3) == 0 ? 0.04f : 0.2f);
        Vec3 origin = Vec3.atLowerCornerOf(be.getBlockPos());
        PoseStack.Pose last = pose.last();
        VertexConsumer glow = buffers.getBuffer(RenderType.lightning());
        drawRuns(glow, last, path, origin, alpha);
        double length = path.length();
        List<LumenCargo> cargo = be.cargo();
        for (LumenCargo c : cargo) {
            if (c.isItem()) continue;
            Vec3 p = path.point(at(c, now, partial, length, be.reversed())).subtract(origin);
            int tint = IClientFluidTypeExtensions.of(c.fluid().getFluid()).getTintColor(c.fluid());
            box(glow, last, new AABB(p, p).inflate(GLOBE), ((tint >> 16) & 0xFF) / 255f, ((tint >> 8) & 0xFF) / 255f,
                    (tint & 0xFF) / 255f, 0.8f);
        }
        // Items last: their render types end the glow's batch.
        var items = Minecraft.getInstance().getItemRenderer();
        for (LumenCargo c : cargo) {
            if (!c.isItem()) continue;
            Vec3 p = path.point(at(c, now, partial, length, be.reversed())).subtract(origin);
            pose.pushPose();
            pose.translate(p.x, p.y - 0.12, p.z);
            pose.mulPose(Axis.YP.rotationDegrees((now + partial) * 4f + (c.since() % 360)));
            pose.scale(0.7f, 0.7f, 0.7f);
            items.renderStatic(c.item(), ItemDisplayContext.GROUND, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, pose,
                    buffers, level, (int) c.since());
            pose.popPose();
        }
    }

    /** Where {@code c} is between this tick and the next. */
    private static double at(LumenCargo c, long now, float partial, double length, boolean reversed) {
        double a = c.at(now, length, reversed);
        double b = c.at(now + 1, length, reversed);
        return a + (b - a) * partial;
    }

    /** One box a straight run, from the lens's front face to the far cell's far face, overlapping at the turns. */
    private static void drawRuns(VertexConsumer vc, PoseStack.Pose last, LumenPath path, Vec3 origin, float alpha) {
        List<BlockPos> cells = path.cells();
        Direction dir = path.dir(0);
        Vec3 start = path.point(0.5);
        for (int i = 1; i <= cells.size(); i++) {
            if (i < cells.size() && path.dir(i) == dir) continue;
            Vec3 end = Vec3.atCenterOf(cells.get(i - 1));
            if (i == cells.size()) end = end.add(Vec3.atLowerCornerOf(dir.getNormal()).scale(0.5));
            box(vc, last, new AABB(start.subtract(origin), end.subtract(origin)).inflate(HALF), R, G, B, alpha);
            if (i < cells.size()) {
                start = Vec3.atCenterOf(cells.get(i - 1));
                dir = path.dir(i);
            }
        }
    }

    /** The six faces of {@code b}, each wound both ways so it shows from inside the channel too. */
    private static void box(VertexConsumer vc, PoseStack.Pose last, AABB b, float r, float g, float bl, float a) {
        float x0 = (float) b.minX, y0 = (float) b.minY, z0 = (float) b.minZ;
        float x1 = (float) b.maxX, y1 = (float) b.maxY, z1 = (float) b.maxZ;
        float[][] faces = {
                {x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1},
                {x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0},
                {x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0},
                {x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1},
                {x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0},
                {x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1}};
        for (float[] f : faces) {
            for (int k = 0; k < 4; k++) vc.addVertex(last, f[k * 3], f[k * 3 + 1], f[k * 3 + 2]).setColor(r, g, bl, a);
            for (int k = 3; k >= 0; k--) vc.addVertex(last, f[k * 3], f[k * 3 + 1], f[k * 3 + 2]).setColor(r, g, bl, a);
        }
    }

    @Override
    public boolean shouldRenderOffScreen(LumenLensBlockEntity be) { return true; }

    @Override
    public int getViewDistance() { return 96; }

    @Override
    public AABB getRenderBoundingBox(LumenLensBlockEntity be) {
        AABB box = new AABB(be.getBlockPos());
        AABB cells = be.path().bounds();
        return (cells == null ? box : box.minmax(cells)).inflate(1);
    }
}
