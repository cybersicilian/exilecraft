package com.cybersicilian.exile_core.recipes;

import java.util.List;
import java.util.stream.Stream;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * Anything a recipe page can show: an item, a fluid, or another mod's own kind of thing. Two things with the same
 * {@link #key} are the same thing to look up, whatever their amounts.
 */
public interface Thing {
    /** What it is looked up by: its kind, its id and, where its variants are looked up apart, its variant. */
    String key();

    /** What it is remembered by once met ({@link Known}): the key without the variant. */
    default String family() { return key(); }

    ResourceLocation id();

    Component name();

    List<Component> tooltip();

    Stream<ResourceLocation> tags();

    long amount();

    Thing times(long amount);

    /** Its 16 x 16 picture. */
    void draw(GuiGraphics g, int x, int y);

    /** How many, in the corner of the picture. */
    default void drawAmount(GuiGraphics g, Font font, int x, int y) {
        if (amount() == 1) return;
        String n = short_(amount());
        g.pose().pushPose();
        g.pose().translate(0, 0, 200);
        g.drawString(font, n, x + 17 - font.width(n), y + 9, 0xFFFFFFFF, true);
        g.pose().popPose();
    }

    /** Its tooltip at the mouse, with more lines under it. */
    default void tip(GuiGraphics g, Font font, List<Component> more, int x, int y) {
        g.renderComponentTooltip(font, Stream.concat(tooltip().stream(), more.stream()).toList(), x, y);
    }

    /** The item it is, or an empty stack. */
    default ItemStack stack() { return ItemStack.EMPTY; }

    /** The fluid it is, or an empty stack. */
    default FluidStack fluid() { return FluidStack.EMPTY; }

    /** 1500 as 1.5k: four characters at the most. */
    static String short_(long n) {
        if (n < 10_000) return Long.toString(n);
        if (n < 1_000_000) return n / 1000 + "k";
        return n / 1_000_000 + "M";
    }
}
