package com.hbm.ntm.rbmk.client;

import com.hbm.ntm.rbmk.DisplayBlock;
import com.hbm.ntm.rbmk.DisplayBlockEntity;
import com.hbm.ntm.rbmk.RbmkReactor;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;

/**
 * Draws a gauge's or keypad's figures on its face, as upstream's Numitron displays did: numbers only, in the status's
 * colour (icons before words). Gauge: the hottest column in °C over the heat limit, with a bar of the share. Keypad:
 * the band's low end on the top row and its high end on the bottom, each between its − and + keys. A dark face shows
 * dashes when no reactor is in reach.
 */
public final class DisplayRenderer implements BlockEntityRenderer<DisplayBlockEntity> {
    private static final float SCALE = 1 / 96f;
    private static final int OFF = 0xFF5A5A5A, COLD = 0xFF7FB2FF, RUN = 0xFF6BE06B, HOT = 0xFFFF9A3C, ALARM = 0xFFFF4040;

    private final Font font;

    public DisplayRenderer(BlockEntityRendererProvider.Context ctx) { this.font = ctx.getFont(); }

    @Override
    public void render(DisplayBlockEntity be, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        Direction front = be.getBlockState().getValue(HorizontalDirectionalBlock.FACING);
        pose.pushPose();
        pose.translate(0.5, 0.5, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-front.toYRot()));
        pose.translate(0, 0, 0.502);
        pose.scale(-SCALE, -SCALE, SCALE);
        RbmkReactor.Status status = be.status();
        int colour = colour(status);
        int full = LightTexture.FULL_BRIGHT;
        if (be.kind() == DisplayBlock.Kind.GAUGE) {
            String heat = status == null ? "----" : be.first() + "°";
            line(pose, buffers, heat, -14, colour, full);
            line(pose, buffers, status == null ? "" : "/ " + be.second() + "°", 2, 0xFFA0A0A0, full);
            if (status != null) bar(pose, buffers, be.second() <= 0 ? 0 : be.first() / (float) be.second(), colour, full);
        } else {
            String low = status == null ? "---" : be.first() + "°", high = status == null ? "---" : be.second() + "°";
            line(pose, buffers, "−  " + low + "  +", -18, colour, full);
            line(pose, buffers, "−  " + high + "  +", 14, colour, full);
        }
        pose.popPose();
    }

    private void line(PoseStack pose, MultiBufferSource buffers, String text, int y, int colour, int light) {
        font.drawInBatch(text, -font.width(text) / 2f, y, colour, false, pose.last().pose(), buffers, Font.DisplayMode.POLYGON_OFFSET, 0, light);
    }

    /** A bar of block characters under the figure, filled to {@code share}. */
    private void bar(PoseStack pose, MultiBufferSource buffers, float share, int colour, int light) {
        int cells = 10, lit = Math.max(0, Math.min(cells, Math.round(share * cells)));
        String bar = "|".repeat(lit) + ".".repeat(cells - lit);
        line(pose, buffers, bar, 16, colour, light);
    }

    private static int colour(RbmkReactor.Status s) {
        if (s == null) return OFF;
        return switch (s) {
            case COLD -> COLD;
            case RUNNING -> RUN;
            case HOT -> HOT;
            case SCRAMMED, TOO_BIG, MELTED -> ALARM;
        };
    }
}
