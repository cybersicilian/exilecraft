package com.cybersicilian.exile_core.ui.client.machine;

import com.cybersicilian.exile_core.cue.client.CueRenderer;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePlates.Lever;
import com.cybersicilian.exile_core.multiblock.panel.MachinePlates;
import com.cybersicilian.exile_core.ui.client.dusk.Dusk;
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
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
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
    static final float HALF_W = MachinePlates.HALF_W, HALF_H = MachinePlates.HALF_H, BORDER = MachinePlates.BORDER, OUT = 0.502f;

    private MachinePlate() {}

    static Dusk.Material material(MachinePanel.Era era) {
        return switch (era) {
            case HEARTH -> Dusk.TIMBER;
            case MILL -> Dusk.BRASS;
            case FOUNDRY -> Dusk.IRON;
            case STAR -> Dusk.CERAMIC;
        };
    }

    /** Draws the plate; the pose is at the controller cell's corner, world axes (the master renderer's). */
    public static void draw(FormedMasterBlockEntity be, PoseStack pose, MultiBufferSource buffers) {
        Optional<MachinePlates.Plate> found = MachinePlates.of(be.data());
        if (found.isPresent() && be.getLevel() != null) draw(be.getLevel(), be.getBlockPos(), found.get(), pose, buffers, be.body().state());
    }

    /**
     * Draws a plate whose control cell is an offset from {@code origin}; the pose is at {@code origin}'s corner, world
     * axes. A formed machine's renderer and the block entity hosts' plates (#2588, {@link HostPlateRenderer}) share it.
     */
    public static void draw(Level level, BlockPos origin, MachinePlates.Plate plate, PoseStack pose, MultiBufferSource buffers) {
        draw(level, origin, plate, pose, buffers, null);
    }

    private static void draw(Level level, BlockPos origin, MachinePlates.Plate plate, PoseStack pose,
                             MultiBufferSource buffers, @javax.annotation.Nullable MachinePanel.Kind state) {
        if (!seen(origin, plate)) return;
        var custom = PlateStyles.of(plate.era());   // an add-on's style for this era (#705)
        Minecraft mc = Minecraft.getInstance();
        var operator=PlateOperator.target(mc,origin,plate);
        if (operator==null && custom.isPresent() && custom.get().draw(level, origin, plate, pose, buffers)) return;
        if (WorldCabinet.draw(level,origin,plate,pose,buffers,state,operator)) return;
        BlockPos at = origin.offset(plate.control());
        int light = LevelRenderer.getLightColor(level, at.relative(plate.face()));
        float lit = 0.35f + 0.65f * Math.max(LightTexture.block(light), LightTexture.sky(light) * skyShare(mc)) / 15f;
        var look = material(plate.era());

        pose.pushPose();
        pose.translate(plate.control().getX() + 0.5, plate.control().getY() + 0.5, plate.control().getZ() + 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-plate.face().toYRot()));   // the plate's +z out of the face
        MachinePlates.Mount mount = plate.mount();   // a slate or small plate on a part of the block (#2589)
        pose.translate(0, mount.rise(), OUT - mount.inset());
        pose.scale(mount.scale(), mount.scale(), 1f);
        pose.pushPose();
        hardware(pose, buffers.getBuffer(RenderType.debugQuads()), plate, look, state!=null?state:plate.glance().state(), lit);
        gauges(pose, buffers, mc, plate.gauges(), dim(Dusk.TEXT, lit), light);
        pose.popPose();
        if (mc.screen == null && mc.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK
                && hit.getBlockPos().equals(at) && hit.getDirection() == plate.face()) {
            var point = hit.getLocation().subtract(Vec3.atCenterOf(at));
            var focus = label(plate, point);
            if (focus != null) inscription(pose, buffers, mc.font, focus, look, light, lit);
        }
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

    // All three marks on an instrument share a centre. The run handle scales the entire row uniformly.
    private static float pitch(int count) { return 2 * (HALF_W - BORDER) / count; }
    static float dialCentre(int count, int i) { return pitch(count) * (i + 0.5f - count * 0.5f); }
    static float dialScale(int count) { return Math.min(0.72f, pitch(count) / 0.48f); }

    private static void gauges(PoseStack pose, MultiBufferSource buffers, Minecraft mc, List<MachinePanel.Gauge> gauges, int ink, int light) {
        int n = gauges.size();
        if (n == 0) return;
        float step = pitch(n), scale = dialScale(n);
        Font font = mc.font;
        for (int i = 0; i < n; i++) {
            MachinePanel.Gauge g = gauges.get(i);
            float cx = dialCentre(n, i);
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
        return 0xFF000000 | r << 16 | g << 8 | b;
    }

    private static void rect(VertexConsumer v, Matrix4f m, float x0, float y0, float x1, float y1, float z, int argb) {
        float a = (argb >>> 24) / 255f, r = (argb >> 16 & 255) / 255f, g = (argb >> 8 & 255) / 255f, b = (argb & 255) / 255f;
        v.addVertex(m, x0, y0, z).setColor(r, g, b, a);
        v.addVertex(m, x1, y0, z).setColor(r, g, b, a);
        v.addVertex(m, x1, y1, z).setColor(r, g, b, a);
        v.addVertex(m, x0, y1, z).setColor(r, g, b, a);
    }

    /** A sliding handle between a single run stroke and a double hold stroke. Its position survives a reload. */
    private static void lever(VertexConsumer v, Matrix4f m, Lever lever, Dusk.Material look, float lit) {
        int rim = dim(Dusk.MARK, lit), ink = dim(Dusk.PANEL, lit), pin = dim(look.accent(), lit);
        float x = (Lever.LEFT + Lever.RIGHT) / 2, h = Lever.HALF_HEIGHT;
        rect(v, m, Lever.LEFT, -h, Lever.RIGHT, h, 0.004f, rim);
        rect(v, m, Lever.LEFT + 0.006f, -h + 0.006f, Lever.RIGHT - 0.006f, h - 0.006f, 0.0045f, dim(Dusk.SLOT, lit));
        rect(v, m, x - 0.012f, -0.091f, x + 0.012f, 0.091f, 0.005f, rim);
        rect(v, m, x - 0.009f, 0.109f, x + 0.009f, 0.145f, 0.005f, pin);
        rect(v, m, x - 0.026f, -0.145f, x - 0.008f, -0.109f, 0.005f, pin);
        rect(v, m, x + 0.008f, -0.145f, x + 0.026f, -0.109f, 0.005f, pin);
        float y = lever == Lever.RUN ? 0.061f : -0.061f;
        rect(v, m, x - 0.064f, y - 0.032f, x + 0.064f, y + 0.032f, 0.006f, pin);
        rect(v, m, x - 0.055f, y - 0.008f, x + 0.055f, y + 0.008f, 0.007f, ink);
    }

    /** Read the pointed instrument on the block itself. This uses the synced plate, without a poll or a HUD layer. */
    @javax.annotation.Nullable
    private static Component label(MachinePlates.Plate plate, Vec3 point) {
        if (plate.hitsLever(plate.face(), point)) {
            int now = plate.lever() == Lever.RUN ? 0 : 1;
            String key = "exile_core.machine.setting.run.";
            return Component.translatable(key + now).append(" → ").append(Component.translatable(key + (1 - now)));
        }
        int dial = plate.reading(point);
        if (dial < 0) return null;
        var gauge = plate.gauges().get(dial);
        var text = Component.translatable(gauge.label()).append("  ").append(gauge.figure());
        return gauge.unit().isEmpty() ? text : text.append(" ").append(Component.translatable(gauge.unit()));
    }

    private static void inscription(PoseStack pose, MultiBufferSource buffers, Font font, Component label,
                                    Dusk.Material look, int light, float lit) {
        int width = Math.max(1, font.width(label));
        float scale = Math.min(0.0085f, 0.88f / width);
        float half = width * scale * 0.5f + 0.03f;
        var v = buffers.getBuffer(RenderType.debugQuads());
        var matrix = pose.last().pose();
        rect(v, matrix, -half, HALF_H - 0.01f, half, HALF_H + 0.103f, 0.012f, dim(look.rim(), lit));
        rect(v, matrix, -half + 0.009f, HALF_H, half - 0.009f, HALF_H + 0.094f, 0.013f, dim(look.face(), lit));
        pose.pushPose();
        pose.translate(0, HALF_H + 0.047f + scale * 4, 0.015f);
        pose.scale(scale, -scale, scale);
        font.drawInBatch(label, -width / 2f, 0, dim(look.ink(), lit), false, pose.last().pose(), buffers,
                Font.DisplayMode.POLYGON_OFFSET, 0, light);
        pose.popPose();
    }

    /** Adjacent strokes share one plane. Stacking full quads here can shimmer at a distance. */
    private static void border(VertexConsumer v, Matrix4f m, float outer, float inner, int colour) {
        float w = HALF_W - outer, h = HALF_H - outer, x = HALF_W - inner, y = HALF_H - inner;
        rect(v, m, -w, -h, w, -y, 0f, colour);
        rect(v, m, -w, y, w, h, 0f, colour);
        rect(v, m, -w, -y, -x, y, 0f, colour);
        rect(v, m, x, -y, w, y, 0f, colour);
    }

    /** Leave the pose in dial space for the caller. The lamp uses the body's synced state without a new query. */
    static void hardware(PoseStack pose, VertexConsumer v, MachinePlates.Plate plate, Dusk.Material look,
                         @javax.annotation.Nullable MachinePanel.Kind state, float lit) {
        Matrix4f m = pose.last().pose();
        // The era belongs to the surround. Keep the dial bed and lettering readable even in white ceramic.
        float w = HALF_W - BORDER, h = HALF_H - BORDER;
        border(v, m, 0, 0.008f, dim(look.rim(), lit));
        border(v, m, 0.008f, BORDER - 0.007f, dim(look.face(), lit));
        border(v, m, BORDER - 0.007f, BORDER, dim(Dusk.LINE, lit));
        rect(v, m, -w, -h, w, h, 0f, dim(Dusk.PANEL, lit));
        int point = dim(look.accent(), lit);
        for (int sx = -1; sx <= 1; sx += 2) for (int sy = -1; sy <= 1; sy += 2) {
            float x = sx * w, y = sy * h;
            rect(v, m, x - 0.016f, y - 0.005f, x + 0.016f, y + 0.005f, 0.0016f, point);
            rect(v, m, x - 0.005f, y - 0.016f, x + 0.005f, y + 0.016f, 0.0016f, point);
        }
        if (state != null) lamp(v, m, state, lit);
        if (plate.lever() != Lever.NONE) {
            lever(v, m, plate.lever(), look, lit);
            pose.translate(MachinePlates.DIAL_SHIFT, 0, 0);
            pose.scale(MachinePlates.DIAL_SCALE, MachinePlates.DIAL_SCALE, 1);
            m = pose.last().pose();
        }
        // Inlaid lower rail. Each dial gets its own continuous fill and fixed quarter divisions.
        int count = plate.gauges().size();
        for (int i = 0; i < count; i++) {
            float width = Math.min(0.60f, 0.82f * pitch(count));
            float x = dialCentre(count, i) - width * 0.5f;
            var gauge = plate.gauges().get(i);
            float fill = Math.clamp(gauge.share(), 0f, 1f);
            rect(v, m, x, -0.219f, x + width, -0.196f, 0.002f, dim(Dusk.SLOT_EDGE, lit));
            if (fill > 0) rect(v, m, x, -0.219f, x + width * fill, -0.196f, 0.003f, dim(gauge.kind().tint, lit));
            for (int j = 1; j < 4; j++) {
                float t = x + j * width * 0.25f;
                rect(v, m, t - 0.003f, -0.219f, t + 0.003f, -0.207f, 0.004f, dim(Dusk.SLOT, lit));
            }
            float needle = x + width * fill;
            rect(v, m, needle - 0.005f, -0.229f, needle + 0.005f, -0.186f, 0.005f, dim(Dusk.TEXT, lit));
        }
    }

    private static void lamp(VertexConsumer v, Matrix4f m, MachinePanel.Kind state, float lit) {
        float pitch = 0.009f, cy = HALF_H - 0.033f;
        int dark = dim(Dusk.EDGE, lit), glass = dim(MachineKit.colour(state), Math.max(0.78f, lit));
        int[] glyph = MachineKit.symbol(state).rows();
        for (int row = -5; row <= 5; row++) {
            float y = cy - pitch * (row + 0.5f), half = pitch * (5.5f - Math.abs(row));
            rect(v, m, -half, y, half, y + pitch, 0.008f, dark);
            if (Math.abs(row) < 5) rect(v, m, pitch - half, y, half - pitch, y + pitch, 0.009f, glass);
            if (Math.abs(row) > 2) continue;
            for (int bit = 0; bit < 5; bit++) if ((glyph[row + 2] & (1 << bit)) != 0) {
                float x = pitch * (bit - 2.5f);
                rect(v, m, x, y, x + pitch, y + pitch, 0.010f, dark);
            }
        }
    }
}
