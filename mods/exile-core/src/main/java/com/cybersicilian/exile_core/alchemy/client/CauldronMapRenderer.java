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
 */
public class CauldronMapRenderer implements BlockEntityRenderer<AlchemistCauldronBlockEntity> {
    private static final int SEGMENTS = 32;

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
