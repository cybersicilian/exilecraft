package io.github.stainlessstasis.manifold.client.util;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

public final class GuiRenderUtils {
    private GuiRenderUtils() {}

    public static void border(GuiGraphics graphics, int x, int y, int width, int height, int color) {
        graphics.fill(x, y, x + width, y + 1, color);
        graphics.fill(x, y + height - 1, x + width, y + height, color);
        graphics.fill(x, y, x + 1, y + height, color);
        graphics.fill(x + width - 1, y, x + width, y + height, color);
    }

    public static void text(GuiGraphics graphics, Font font, Component text, int x, int y, int color) {
        graphics.drawString(font, text, x, y, color, false);
    }

    public static void centeredText(GuiGraphics graphics, Font font, Component text, int centerX, int y, int color) {
        int width = font.width(text);
        graphics.drawString(font, text, centerX - width / 2, y, color, false);
    }

    public static void scaledCenteredText(GuiGraphics graphics, Font font, Component text, int centerX, int y, int color, float scale) {
        var charSequence = text.getVisualOrderText();
        int width = font.width(charSequence);
        graphics.pose().pushPose();
        graphics.pose().translate(centerX, y, 0);
        graphics.pose().scale(scale, scale, 1);
        graphics.drawString(font, charSequence, -(width + 1) / 2, 0, color, false);
        graphics.pose().popPose();
    }

    public static void scaledItem(GuiGraphics graphics, ItemStack stack, float cx, float cy, float scale) {
        graphics.pose().pushPose();
        graphics.pose().translate(cx, cy, 0);
        graphics.pose().scale(scale, scale, 1);
        graphics.renderItem(stack, -8, -8);
        graphics.pose().popPose();
    }
}