package com.cybersicilian.exile_core.pottery.client;

import com.cybersicilian.exile.rules.pottery.ClayForm;
import com.cybersicilian.exile.rules.pottery.ClayPattern;
import com.cybersicilian.exile_core.pottery.ClayFormingBlock;
import com.cybersicilian.exile_core.pottery.ClayFormingBlockEntity;
import com.cybersicilian.exile_core.pottery.PotteryRegistry;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.client.event.RenderHighlightEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Where your hands land on clay being formed. In place of vanilla's outline round the whole block, the clay actually
 * laid is outlined as one shape, faint, hugging what is left of it as it is pinched down (Ian, 2026-12-07: "clay needs
 * a better outline for clay that's already pinched"); over it, the one voxel an attack would pinch away is outlined
 * strongly (dark, like any block outline; red when it is clay the form doesn't want). Holding clay, the cell a use
 * would fill is outlined too, in white.
 */
public final class ClayAim {
    private ClayAim() {}

    private static final float V = 1f / ClayPattern.SIZE;

    public static void init() { NeoForge.EVENT_BUS.addListener(ClayAim::draw); }

    private static void draw(RenderHighlightEvent.Block e) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        BlockPos pos = e.getTarget().getBlockPos();
        if (mc.level == null || player == null
                || !(mc.level.getBlockEntity(pos) instanceof ClayFormingBlockEntity be)) return;
        e.setCanceled(true);
        ClayForm form = be.form();
        ClayPattern pattern = be.pattern();
        int[] c = ClayFormingBlock.column(e.getTarget(), pos);
        int x = c[0], z = c[1];
        Vec3 eye = e.getCamera().getPosition();
        PoseStack pose = e.getPoseStack();
        VertexConsumer lines = e.getMultiBufferSource().getBuffer(RenderType.lines());

        edges(pose, lines, be.formShape(), pos.getX() - eye.x, pos.getY() - eye.y, pos.getZ() - eye.z, 0f, 0f, 0f, 0.35f);
        int top = form.top(x, z);
        if (top >= 0) {
            boolean wrong = pattern != null && (form.extra(pattern, top) & ClayPattern.bit(x, z)) != 0;
            AABB box = voxel(pos, eye, x, top, z, 0.004);
            if (wrong) LevelRenderer.renderLineBox(pose, lines, box, 0.85f, 0.2f, 0.15f, 0.9f);
            else LevelRenderer.renderLineBox(pose, lines, box, 0f, 0f, 0f, 0.9f);
        }
        boolean clay = player.getMainHandItem().is(PotteryRegistry.CLAY) || player.getOffhandItem().is(PotteryRegistry.CLAY);
        int add = clay ? form.addLayer(pattern, x, z) : -1;
        if (add >= 0) LevelRenderer.renderLineBox(pose, lines, voxel(pos, eye, x, add, z, 0.002), 1f, 1f, 1f, 0.7f);
    }

    /** The outer edges of a merged shape as lines, like vanilla's block outline, offset to camera space. */
    private static void edges(PoseStack pose, VertexConsumer lines, VoxelShape shape, double ox, double oy, double oz,
                              float r, float g, float b, float a) {
        if (shape.isEmpty()) return;
        PoseStack.Pose p = pose.last();
        shape.forAllEdges((x0, y0, z0, x1, y1, z1) -> {
            float dx = (float) (x1 - x0), dy = (float) (y1 - y0), dz = (float) (z1 - z0);
            float len = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (len < 1e-6f) return;
            dx /= len;
            dy /= len;
            dz /= len;
            lines.addVertex(p, (float) (x0 + ox), (float) (y0 + oy), (float) (z0 + oz)).setColor(r, g, b, a).setNormal(p, dx, dy, dz);
            lines.addVertex(p, (float) (x1 + ox), (float) (y1 + oy), (float) (z1 + oz)).setColor(r, g, b, a).setNormal(p, dx, dy, dz);
        });
    }

    /** Voxel (x, y, z) of the spot at {@code pos}, camera-relative, grown by {@code grow} so its lines sit outside the clay. */
    private static AABB voxel(BlockPos pos, Vec3 eye, int x, int y, int z, double grow) {
        return new AABB(x * V, y * V, z * V, (x + 1) * V, (y + 1) * V, (z + 1) * V).inflate(grow)
                .move(pos.getX() - eye.x, pos.getY() - eye.y, pos.getZ() - eye.z);
    }
}
