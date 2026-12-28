package com.cybersicilian.exile_core.ui.client.machine;

import com.cybersicilian.exile_core.cue.client.CueRenderer;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePlates;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * A formed machine's plate in the world (#2552, docs/multiblock-look-and-panels.md, Ian's pick 2: "the machine's plate
 * stands on it in the world for a glance, seen by everyone near"): a plate in its era's material on the control part's
 * face, a dial per gauge (the cue kit's brass dial, {@link CueRenderer#dial}) with its figure under it. Drawn by the
 * machine's own renderer from its synced data ({@link MachinePlates}), so everyone near sees the same plate.
 */
public final class MachinePlate {
    /** Beyond this, the plate isn't drawn. */
    static final double SEEN = MachinePlates.SEEN;
    static final float HALF_W = MachinePlates.HALF_W, HALF_H = MachinePlates.HALF_H, BORDER = 0.03f, OUT = 0.502f;

    /** The plate's look by era: rim, face, rivets, lettering (ARGB). */
    private record Look(int rim, int face, int rivet, int ink) {}

    private MachinePlate() {}

    private static Look look(MachinePanel.Era era) {
        return switch (era) {
            case HEARTH -> new Look(0xFF3B2A1A, 0xFF6B4A2B, 0xFF2A1C10, 0xFFE8DCC0);   // timber and rawhide, chalk
            case MILL -> new Look(0xFF5A3D14, 0xFFB08440, 0xFFF0D58E, 0xFF2A1C08);     // brass, riveted
            case FOUNDRY -> new Look(0xFF2B2E31, 0xFF5E6468, 0xFF9AA0A4, 0xFFF0ECE0);  // cast iron and enamel
            case STAR -> new Look(0xFFC9A45A, 0xFFE8E2D4, 0xFFF0D58E, 0xFF3A2E5A);     // ceramic, gilt
        };
    }

    /** Draws the plate; the pose is at the controller cell's corner, world axes (the master renderer's). */
    public static void draw(FormedMasterBlockEntity be, PoseStack pose, MultiBufferSource buffers) {
        Optional<MachinePlates.Plate> found = MachinePlates.of(be.data());
        if (found.isPresent() && be.getLevel() != null) draw(be.getLevel(), be.getBlockPos(), found.get(), pose, buffers);
    }

    /**
     * Draws a plate whose control cell is an offset from {@code origin}; the pose is at {@code origin}'s corner, world
     * axes. A formed machine's renderer and the block entity hosts' plates (#2588, {@link HostPlateRenderer}) share it.
     */
    public static void draw(Level level, BlockPos origin, MachinePlates.Plate plate, PoseStack pose, MultiBufferSource buffers) {
        if (!seen(origin, plate)) return;
        var custom = PlateStyles.of(plate.era());   // an add-on's style for this era (#705)
        if (custom.isPresent() && custom.get().draw(level, origin, plate, pose, buffers)) return;
        Minecraft mc = Minecraft.getInstance();
        BlockPos at = origin.offset(plate.control());
        int light = LevelRenderer.getLightColor(level, at.relative(plate.face()));
        float lit = 0.35f + 0.65f * Math.max(LightTexture.block(light), LightTexture.sky(light) * skyShare(mc)) / 15f;
        Look look = look(plate.era());

        pose.pushPose();
        pose.translate(plate.control().getX() + 0.5, plate.control().getY() + 0.5, plate.control().getZ() + 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-plate.face().toYRot()));   // the plate's +z out of the face
        MachinePlates.Mount mount = plate.mount();   // a slate or small plate on a part of the block (#2589)
        pose.translate(0, mount.rise(), OUT - mount.inset());
        pose.scale(mount.scale(), mount.scale(), 1f);
        VertexConsumer v = buffers.getBuffer(RenderType.debugQuads());
        Matrix4f m = pose.last().pose();
        rect(v, m, -HALF_W, -HALF_H, HALF_W, HALF_H, 0f, dim(look.rim(), lit));
        rect(v, m, -HALF_W + BORDER, -HALF_H + BORDER, HALF_W - BORDER, HALF_H - BORDER, 0.001f, dim(look.face(), lit));
        float rx = HALF_W - 0.06f, ry = HALF_H - 0.06f, r = 0.012f;
        for (int sx = -1; sx <= 1; sx += 2) for (int sy = -1; sy <= 1; sy += 2)
            rect(v, m, sx * rx - r, sy * ry - r, sx * rx + r, sy * ry + r, 0.002f, dim(look.rivet(), lit));
        // Inlaid lower rail. Each dial gets its own continuous fill and fixed quarter divisions.
        int count = plate.gauges().size();
        for (int i = 0; i < count; i++) {
            float pitch = (2 * HALF_W - 0.17f) / count;
            float x = -HALF_W + 0.092f + pitch * i, width = pitch - 0.014f;
            var gauge = plate.gauges().get(i);
            float fill = Math.clamp(gauge.share(), 0f, 1f);
            rect(v, m, x, -0.219f, x + width, -0.188f, 0.002f, dim(look.rim(), lit));
            if (fill > 0) rect(v, m, x, -0.215f, x + width * fill, -0.192f, 0.003f, dim(look.ink(), lit));
            for (int j = 1; j < 4; j++) {
                float t = x + j * width * 0.25f;
                rect(v, m, t - 0.003f, -0.219f, t + 0.003f, -0.201f, 0.004f, dim(look.face(), lit));
            }
            float needle = x + width * fill;
            rect(v, m, needle - 0.006f, -0.229f, needle + 0.006f, -0.181f, 0.005f, dim(look.rivet(), lit));
        }
        gauges(pose, buffers, mc, plate.gauges(), dim(look.ink(), lit), light);
        pose.popPose();
    }

    /**
     * Whether a plate at {@code origin} is drawn this frame: not with the GUI hidden (F1), and not beyond {@link #SEEN}
     * of the camera from its control cell. Callers test it before setting up a pose (#3089).
     */
    public static boolean seen(BlockPos origin, MachinePlates.Plate plate) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui) return false;
        Vec3 eye = mc.gameRenderer.getMainCamera().getPosition();
        return eye.distanceToSqr(Vec3.atCenterOf(origin.offset(plate.control()))) <= SEEN * SEEN;
    }

    private static void gauges(PoseStack pose, MultiBufferSource buffers, Minecraft mc, List<MachinePanel.Gauge> gauges, int ink, int light) {
        int n = gauges.size();
        if (n == 0) return;
        float span = 2 * (HALF_W - BORDER), step = span / n;
        float scale = Math.min(0.8f, step / 0.48f);
        Font font = mc.font;
        for (int i = 0; i < n; i++) {
            MachinePanel.Gauge g = gauges.get(i);
            float cx = -span / 2 + step * (i + 0.5f);
            pose.pushPose();
            pose.translate(cx, 0.05f, 0.003f);
            pose.scale(scale, scale, scale);
            CueRenderer.dial(pose, buffers, mc, g.kind().tint, List.of(new ItemStack(g.icon())), 0L, g.share());
            pose.popPose();

            String text = g.unit().isEmpty() ? g.figure() : g.figure() + " " + Component.translatable(g.unit()).getString();
            pose.pushPose();
            pose.translate(cx, -0.13f, 0.004f);
            float ts = Math.min(0.006f, step * 0.9f / Math.max(1, font.width(text)));
            pose.scale(ts, -ts, ts);
            font.drawInBatch(text, -font.width(text) / 2f, 0, ink, false, pose.last().pose(), buffers,
                    Font.DisplayMode.POLYGON_OFFSET, 0, light);
            pose.popPose();
        }
    }

    /** How bright the sky is now, 0 at midnight to 1 at noon. */
    private static float skyShare(Minecraft mc) {
        return mc.level == null ? 1f : 1f - mc.level.getSkyDarken() / 11f;
    }

    private static int dim(int argb, float lit) {
        int r = Math.round((argb >> 16 & 255) * lit), g = Math.round((argb >> 8 & 255) * lit), b = Math.round((argb & 255) * lit);
        return argb & 0xFF000000 | r << 16 | g << 8 | b;
    }

    private static void rect(VertexConsumer v, Matrix4f m, float x0, float y0, float x1, float y1, float z, int argb) {
        float a = (argb >>> 24) / 255f, r = (argb >> 16 & 255) / 255f, g = (argb >> 8 & 255) / 255f, b = (argb & 255) / 255f;
        v.addVertex(m, x0, y0, z).setColor(r, g, b, a);
        v.addVertex(m, x1, y0, z).setColor(r, g, b, a);
        v.addVertex(m, x1, y1, z).setColor(r, g, b, a);
        v.addVertex(m, x0, y1, z).setColor(r, g, b, a);
    }
}
