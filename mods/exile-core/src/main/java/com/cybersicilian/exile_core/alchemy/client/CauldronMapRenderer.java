package com.cybersicilian.exile_core.alchemy.client;

import com.cybersicilian.exile_core.alchemy.AlchemistCauldronBlock;
import com.cybersicilian.exile_core.alchemy.AlchemistCauldronBlockEntity;
import com.cybersicilian.exile_core.alchemy.CauldronView;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import org.joml.Matrix4f;

/**
 * The cauldron's liquid: its base's colour (sludge goes murky, heat lightens it). The brew map itself is read off the
 * parchment scheme held up beside the cauldron ({@link SchemeOverlay}), Potion Craft style (Ian, 28 Nov 2026).
 *
 * <p>The cauldron's own volume is the brew's depth (#1219), no gauge: a brew a reagent has lifted shows as a bright mote
 * in a column of steam over the liquid, higher the higher it sits; one a reagent has sunk shows as a glint in the
 * liquid over where it lies, dimmer and smaller the deeper it has settled into the sediment.
 */
public class CauldronMapRenderer implements BlockEntityRenderer<AlchemistCauldronBlockEntity> {
    private static final int SEGMENTS = 32;
    /** How far above the liquid, in blocks, the steam column reaches at the map's full depth. */
    private static final float STEAM = 0.55f;
    private static final int MOTE = 0xF0FFF4C8, VAPOUR = 0x30FFFFFF, GLINT = 0xFFE8C060;

    @Override
    public void render(AlchemistCauldronBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers,
                       int light, int overlay) {
        CauldronView v = be.view();
        if (!v.liquid()) return;
        VertexConsumer vc = buffers.getBuffer(RenderType.debugQuads());
        Matrix4f m = pose.last().pose();
        int colour = v.sludge() ? 0xE04A5A2A : baseColour(v.base());
        if (v.heat() > 0) colour = (colour & 0xFF000000) | (mix(colour & 0xFFFFFF, 0xFFE0C0, 0.25f));
        AlchemistCauldronBlock.Vessel vessel = AlchemistCauldronBlock.vessel(be.getBlockState());
        // a third of water stands lower, as in the old cauldron: two sixteenths a third
        float surface = vessel.surface() - 2f * (3 - Math.min(3, v.water()));
        disc(vc, m, 0, 0, vessel.radius() / 16f, surface / 16f, colour);
        if (!v.sludge()) depthCue(vc, m, v, vessel, surface / 16f, be.getLevel() == null ? 0 : be.getLevel().getGameTime() + partialTick);
    }

    /** The marker's depth, shown in the vessel: a mote in the steam above, or a glint sinking into the sediment. */
    private static void depthCue(VertexConsumer vc, Matrix4f m, CauldronView v, AlchemistCauldronBlock.Vessel vessel,
                                 float surface, float t) {
        float share = Math.max(-1, Math.min(1, v.markerZ() / v.depth()));
        if (Math.abs(share) < 0.02f) return;
        float k = vessel.radius() / 16f / v.outer();
        float mx = v.markerX() * k, mn = v.markerY() * k;
        if (share > 0) {
            float top = surface + share * STEAM + (float) Math.sin(t * 0.12f) * 0.01f;
            for (int i = 1; i <= 4; i++) {   // the steam the mote rides up in, thinning as it climbs
                float y = surface + (top - surface) * i / 5f;
                disc(vc, m, mx, mn, 0.06f - i * 0.008f, y, VAPOUR);
            }
            mote(vc, m, mx, mn, top, 0.035f, MOTE);
        } else {
            float deep = -share;
            int alpha = Math.round(0xE0 * (1 - 0.75f * deep));
            disc(vc, m, mx, mn, 0.045f * (1 - 0.5f * deep), surface + 0.002f, (alpha << 24) | (GLINT & 0xFFFFFF));
        }
    }

    /** A small bright point seen from any side: two crossed upright quads and a flat one. */
    private static void mote(VertexConsumer vc, Matrix4f m, float cx, float cn, float y, float r, int argb) {
        quad(vc, m, cx - r, cn, y - r, cx + r, cn, y + r, argb);
        quad(vc, m, cx, cn - r, y - r, cx, cn + r, y + r, argb);
        disc(vc, m, cx, cn, r, y, argb);
    }

    /** An upright quad from (ax, an, y0) to (bx, bn, y1), in map (east, north) offsets. */
    private static void quad(VertexConsumer vc, Matrix4f m, float ax, float an, float y0, float bx, float bn, float y1, int argb) {
        vertex(vc, m, ax, an, y0, argb);
        vertex(vc, m, bx, bn, y0, argb);
        vertex(vc, m, bx, bn, y1, argb);
        vertex(vc, m, ax, an, y1, argb);
    }

    private static int mix(int a, int b, float t) {
        int r = Math.round(((a >> 16) & 0xFF) * (1 - t) + ((b >> 16) & 0xFF) * t);
        int g = Math.round(((a >> 8) & 0xFF) * (1 - t) + ((b >> 8) & 0xFF) * t);
        int bl = Math.round((a & 0xFF) * (1 - t) + (b & 0xFF) * t);
        return (r << 16) | (g << 8) | bl;
    }

    private static int baseColour(String base) {
        return switch (base) {
            case "tincture" -> 0xE0B07A30;
            case "oil" -> 0xE08A7A20;
            case "resonant" -> 0xE09AD0FF;
            case "brine" -> 0xE0307A78;
            case "milk" -> 0xE0EDE6D6;
            case "gravewater" -> 0xE03E3350;
            default -> 0xE02A5FA8;
        };
    }

    /** Map (east, north) to block-local (x, z): north is -z. */
    private static void vertex(VertexConsumer vc, Matrix4f m, float mx, float mn, float y, int argb) {
        vc.addVertex(m, 0.5f + mx, y, 0.5f - mn).setColor((argb >> 16) & 0xFF, (argb >> 8) & 0xFF, argb & 0xFF, (argb >>> 24) & 0xFF);
    }

    private static void disc(VertexConsumer vc, Matrix4f m, float cx, float cn, float r, float y, int argb) {
        for (int i = 0; i < SEGMENTS; i++) {
            double a0 = Math.PI * 2 * i / SEGMENTS, a1 = Math.PI * 2 * (i + 1) / SEGMENTS;
            vertex(vc, m, cx, cn, y, argb);
            vertex(vc, m, cx + (float) Math.sin(a1) * r, cn + (float) Math.cos(a1) * r, y, argb);
            vertex(vc, m, cx + (float) Math.sin(a0) * r, cn + (float) Math.cos(a0) * r, y, argb);
            vertex(vc, m, cx, cn, y, argb);
        }
    }

}
