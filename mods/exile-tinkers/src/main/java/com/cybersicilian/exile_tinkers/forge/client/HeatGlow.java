package com.cybersicilian.exile_tinkers.forge.client;

import com.cybersicilian.exile.rules.knapping.PixelMask;
import com.cybersicilian.exile_core.render.client.TintingConsumer;
import com.cybersicilian.exile_tinkers.forge.Forge;
import com.cybersicilian.exile_tinkers.forge.Heat;
import com.cybersicilian.exile_tinkers.forge.WorkpieceBlock;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.IItemDecorator;
import net.neoforged.neoforge.client.event.RegisterItemDecorationsEvent;
import org.joml.Matrix4f;

/**
 * Hot metal glows its heat's colour (#300): dull red where it starts to show, through cherry and orange to yellow-white,
 * stronger the hotter. On the anvil the colour washes over the metal's own pixels; in a slot (hotbar, inventory) over
 * the icon, so a piece in hand reads hot at a glance (icons before words); in the hand, first and third person (#2852),
 * the held model is tinted the heat's colour and drawn at full light ({@link #held}). Nothing below
 * {@link WorkpieceBlock#GLOW_AT}.
 */
public final class HeatGlow implements IItemDecorator {
    /** The colour stops, °C and RGB: the smith's heat colours. */
    private static final double[] AT = {WorkpieceBlock.GLOW_AT, 750, 950, 1150, 1350};
    private static final int[] RGB = {0x7A1404, 0xC8280A, 0xF26A12, 0xFFB43C, 0xFFF0B4};
    /** Alpha from the first stop to the last. */
    private static final int ALPHA_MIN = 70, ALPHA_MAX = 150;
    /** How far a held model's colour goes toward the heat's at the hottest (a multiply: 1 would be the glow's own colour). */
    private static final double HELD_TINT = 0.8;

    private HeatGlow() {
    }

    /** Registered on every item: it only draws on a stack that carries heat. */
    static void decorators(RegisterItemDecorationsEvent event) {
        HeatGlow glow = new HeatGlow();
        for (Item item : BuiltInRegistries.ITEM) {
            event.register(item, glow);
        }
    }

    /** The glow of metal at {@code celsius} (ARGB), or 0 when it is too cool to show. */
    public static int colour(double celsius) {
        if (celsius < AT[0]) {
            return 0;
        }
        int last = AT.length - 1;
        double t = Math.min(1.0, (celsius - AT[0]) / (AT[last] - AT[0]));
        int alpha = (int) (ALPHA_MIN + (ALPHA_MAX - ALPHA_MIN) * t);
        if (celsius >= AT[last]) {
            return alpha << 24 | RGB[last];
        }
        int i = 0;
        while (celsius >= AT[i + 1]) {
            i++;
        }
        double f = (celsius - AT[i]) / (AT[i + 1] - AT[i]);
        int r = mix(RGB[i] >> 16 & 0xFF, RGB[i + 1] >> 16 & 0xFF, f);
        int g = mix(RGB[i] >> 8 & 0xFF, RGB[i + 1] >> 8 & 0xFF, f);
        int b = mix(RGB[i] & 0xFF, RGB[i + 1] & 0xFF, f);
        return alpha << 24 | r << 16 | g << 8 | b;
    }

    /**
     * The buffers a held piece is drawn through so it glows (#2852): every vertex multiplied toward the heat's colour,
     * harder the hotter, or {@code null} when {@code stack} is not in a hand or too cool to show. Drawn with
     * {@link LightTexture#FULL_BRIGHT}, as the anvil draws it, so the piece lights itself in the dark.
     */
    public static MultiBufferSource held(ItemStack stack, ItemDisplayContext context, MultiBufferSource buffers) {
        if (!inHand(context) || !stack.has(Forge.HEAT.get())) {
            return null;
        }
        var level = Minecraft.getInstance().level;
        if (level == null) {
            return null;
        }
        int argb = colour(Heat.of(stack, level.getGameTime()));
        if (argb == 0) {
            return null;
        }
        double k = HELD_TINT * Math.min(1.0, (argb >>> 24) / (double) ALPHA_MAX);
        int tint = toward(argb >> 16 & 0xFF, k) << 16 | toward(argb >> 8 & 0xFF, k) << 8 | toward(argb & 0xFF, k);
        return type -> new TintingConsumer().multiply(buffers.getBuffer(type), tint, TintingConsumer.KEEP_LIGHT);
    }

    private static boolean inHand(ItemDisplayContext context) {
        return context == ItemDisplayContext.FIRST_PERSON_LEFT_HAND || context == ItemDisplayContext.FIRST_PERSON_RIGHT_HAND
                || context == ItemDisplayContext.THIRD_PERSON_LEFT_HAND || context == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;
    }

    /** One channel of the multiply: white moved {@code k} of the way to {@code c}. */
    private static int toward(int c, double k) {
        return (int) Math.round(255 - (255 - c) * k);
    }

    private static int mix(int a, int b, double f) {
        return (int) Math.round(a + (b - a) * f);
    }

    /** The glow over {@code metal}'s pixels as it lies on the anvil, at height {@code h}. */
    static void anvil(Direction facing, PixelMask metal, double celsius, float h, PoseStack pose,
                      MultiBufferSource buffers) {
        int argb = colour(celsius);
        if (argb == 0) {
            return;
        }
        int a = argb >>> 24, r = argb >> 16 & 0xFF, g = argb >> 8 & 0xFF, b = argb & 0xFF;
        VertexConsumer v = buffers.getBuffer(RenderType.debugQuads());
        Matrix4f m = pose.last().pose();
        float c = PixelCells.CELL;
        for (int bz = 0; bz < PixelMask.SIZE; bz++) {
            for (int bx = 0; bx < PixelMask.SIZE; bx++) {
                if (!PixelCells.in(facing, metal, bx, bz)) {
                    continue;
                }
                float x0 = bx * c, z0 = bz * c, x1 = x0 + c, z1 = z0 + c;
                v.addVertex(m, x0, h, z0).setColor(r, g, b, a);
                v.addVertex(m, x0, h, z1).setColor(r, g, b, a);
                v.addVertex(m, x1, h, z1).setColor(r, g, b, a);
                v.addVertex(m, x1, h, z0).setColor(r, g, b, a);
            }
        }
    }

    @Override
    public boolean render(GuiGraphics g, Font font, ItemStack stack, int x, int y) {
        var level = Minecraft.getInstance().level;
        if (level == null || !stack.has(Forge.HEAT.get())) {
            return false;
        }
        int argb = colour(Heat.of(stack, level.getGameTime()));
        if (argb == 0) {
            return false;
        }
        PoseStack pose = g.pose();
        pose.pushPose();
        pose.translate(0, 0, 200);
        g.fill(x, y, x + 16, y + 16, argb);
        pose.popPose();
        return true;
    }
}
